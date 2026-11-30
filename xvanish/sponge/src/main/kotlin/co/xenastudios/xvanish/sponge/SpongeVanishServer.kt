package co.xenastudios.xvanish.sponge

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.event.EventPriority
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.jvm.text.AdventureRenderer
import co.xenastudios.core.sponge.SpongePlatform
import co.xenastudios.core.sponge.ref
import co.xenastudios.xvanish.Effects
import co.xenastudios.xvanish.Switch
import co.xenastudios.xvanish.VanishServer
import co.xenastudios.xvanish.VanishView
import net.kyori.adventure.audience.Audience
import net.kyori.adventure.bossbar.BossBar
import org.spongepowered.api.Sponge
import org.spongepowered.api.data.Keys
import org.spongepowered.api.effect.VanishState
import org.spongepowered.api.effect.potion.PotionEffect
import org.spongepowered.api.effect.potion.PotionEffectTypes
import org.spongepowered.api.entity.living.player.server.ServerPlayer
import org.spongepowered.api.event.Cancellable
import org.spongepowered.api.event.Event
import org.spongepowered.api.event.Order
import org.spongepowered.api.event.advancement.AdvancementEvent
import org.spongepowered.api.event.entity.DestructEntityEvent
import org.spongepowered.api.event.message.AudienceMessageEvent
import org.spongepowered.api.event.network.ServerSideConnectionEvent
import org.spongepowered.api.util.Ticks
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.uuid.toJavaUuid

/**
 * What xVanish does on a Sponge server, through SpongeAPI alone. **SpongeAPI can hide a player only
 * from everyone** (`Keys.VANISH_STATE`: their entity, their tab list entry, their sounds): it has no
 * call to hide one player from one viewer, nor an event for a viewer starting to track an entity.
 * So a vanished player is hidden from everyone at once ([hiddenByDefault]), and the per-viewer
 * [hide] and [show] do nothing: staff who may see vanished players (`xvanish.see`) don't see them
 * in the world or the tab list on Sponge. `/vanish list`, the staff notices, the fake join and quit
 * messages and the family's plugins (zChat, xTeleport ...) work as everywhere.
 *
 * The real join and quit messages, deaths and advancements of a vanished player are sent to no one
 * (each event's audience emptied); a vanished player takes no damage and can't chat unless the
 * config allows it. Everything runs on the server thread, Sponge's only one for players.
 */
internal class SpongeVanishServer(private val platform: SpongePlatform) : VanishServer {

    override val features: VanishServer.Features = VanishServer.Features(
        "SpongeAPI's VANISH_STATE, from everyone at once",
        setOf(Switch.PLAYERS, Switch.DEATH_MESSAGES, Switch.ADVANCEMENT_MESSAGES, Switch.INVULNERABLE, Switch.CHAT),
    )

    // The switches' listeners: Sponge can't take a listener back, so each is registered once and
    // does nothing while its switch is off.
    @Volatile private var players: VanishView? = null
    @Volatile private var deaths: VanishView? = null
    @Volatile private var advancements: VanishView? = null
    @Volatile private var harmless: VanishView? = null
    @Volatile private var chat: VanishView? = null

    init {
        platform.listen(ServerSideConnectionEvent.Join::class.java, Order.EARLY) { event ->
            val view = players ?: return@listen
            val player = event.player()
            if (view.joining(player.ref, player.name())) event.setAudience(Audience.empty())
        }
        // The player who left: ServerSideConnectionEvent.Leave from API 17, Disconnect before it
        // (where Disconnect has the player and its message); found by name, as platform-sponge's quits are.
        platform.listen(Quits.type, Order.EARLY) { event ->
            val view = players ?: return@listen
            val player = Quits.player(event) ?: return@listen
            if (view.quitting(player.ref)) (event as AudienceMessageEvent).setAudience(Audience.empty())
        }
        platform.listen(DestructEntityEvent.Death::class.java, Order.LATE) { event ->
            val view = deaths ?: return@listen
            val player = event.entity() as? ServerPlayer ?: return@listen
            if (!view.nobody && view.isVanished(player.ref)) event.setMessageCancelled(true)
        }
        platform.listen(AdvancementEvent.Grant::class.java, Order.LATE) { event ->
            val view = advancements ?: return@listen
            if (!view.nobody && view.isVanished(event.player().ref)) event.setMessageCancelled(true)
        }
        platform.listen(Damage.type, Order.EARLY) { event ->
            val view = harmless ?: return@listen
            val player = Damage.entity(event) as? ServerPlayer ?: return@listen
            if (!view.nobody && view.isVanished(player.ref)) (event as Cancellable).isCancelled = true
        }
        platform.chat(EventPriority.LOWEST).listen(EventPriority.LOWEST) { event ->
            val view = chat ?: return@listen
            if (!view.nobody && !view.mayChat(event.sender, event.message)) event.isCancelled = true
        }
    }

    private fun player(ref: PlayerRef): ServerPlayer? =
        if (Sponge.isServerAvailable()) Sponge.server().player(ref.uuid.toJavaUuid()).orElse(null) else null

    // On the server thread.
    private fun onServer(work: () -> Unit) {
        if (!Sponge.isServerAvailable()) return
        val server = Sponge.server()
        if (server.onMainThread()) work() else server.scheduler().executor(platform.bootstrap.container).execute(work)
    }

    override fun online(): Collection<PlayerRef> = if (Sponge.isServerAvailable()) Sponge.server().onlinePlayers().map { it.ref } else emptyList()

    override fun name(player: PlayerRef): String? = player(player)?.name()

    override fun hasPermission(player: PlayerRef, node: String): Boolean = player(player)?.let { platform.permissions.has(it, node) } == true

    override fun send(player: PlayerRef, message: Component) {
        val text = AdventureRenderer.draw(message)
        onServer { player(player)?.sendMessage(text) }
    }

    override fun console(message: Component) {
        platform.log.info(message.plain())
    }

    // SpongeAPI hides a player from everyone or no one ([hiddenByDefault]): one viewer can't be told.
    override fun hide(viewer: PlayerRef, target: PlayerRef) {}

    override fun show(viewer: PlayerRef, target: PlayerRef) {}

    override fun hiddenByDefault(target: PlayerRef, hidden: Boolean): Boolean {
        onServer {
            val player = player(target) ?: return@onServer
            player.offer(Keys.VANISH_STATE, if (hidden) VanishState.vanished() else VanishState.unvanished())
        }
        return true
    }

    // What effects changed, per player, to undo exactly that.
    private class Applied(val flew: Boolean, val nightVision: Boolean, val bar: BossBar?)

    private val applied = ConcurrentHashMap<UUID, Applied>()

    override fun effects(player: PlayerRef, effects: Effects?) {
        onServer {
            val p = player(player) ?: return@onServer
            applied.remove(p.uniqueId())?.let { undo(p, it) }
            if (effects == null) return@onServer
            val couldFly = p.get(Keys.CAN_FLY).orElse(false)
            if (effects.fly && !couldFly) p.offer(Keys.CAN_FLY, true)
            val current = p.get(Keys.POTION_EFFECTS).orElse(emptyList())
            val vision = effects.nightVision && current.none { it.type() == PotionEffectTypes.NIGHT_VISION.get() }
            if (vision) p.offer(Keys.POTION_EFFECTS, current + nightVision())
            val bar = effects.bossBar?.let { title -> BossBar.bossBar(AdventureRenderer.draw(title), effects.bossBarProgress, BossBar.Color.valueOf(effects.bossBarColor.name), BossBar.Overlay.valueOf(effects.bossBarStyle.name)) }
            bar?.let(p::showBossBar)
            applied[p.uniqueId()] = Applied(couldFly, vision, bar)
        }
    }

    // Night vision with no particles or icon, for as long as an int of ticks lasts (Ticks.infinite() is API 17's).
    private fun nightVision(): PotionEffect {
        val builder: org.spongepowered.api.util.Builder<*, *> = PotionEffect.builder()
            .potionType(PotionEffectTypes.NIGHT_VISION).amplifier(0).duration(Ticks.of(Int.MAX_VALUE.toLong()))
            .showParticles(false).showIcon(false)
        return builder.build() as PotionEffect
    }

    private fun undo(p: ServerPlayer, was: Applied) {
        if (!was.flew && p.get(Keys.CAN_FLY).orElse(false)) {
            val mode = p.get(Keys.GAME_MODE).map { it.key(org.spongepowered.api.registry.RegistryTypes.GAME_MODE).value() }.orElse("")
            if (mode != "creative" && mode != "spectator") {
                p.offer(Keys.IS_FLYING, false)
                p.offer(Keys.CAN_FLY, false)
            }
        }
        if (was.nightVision) {
            val effects = p.get(Keys.POTION_EFFECTS).orElse(emptyList())
            p.offer(Keys.POTION_EFFECTS, effects.filter { it.type() != PotionEffectTypes.NIGHT_VISION.get() })
        }
        was.bar?.let(p::hideBossBar)
    }

    override fun listen(switch: Int, view: VanishView): AutoCloseable {
        when (switch) {
            Switch.PLAYERS -> players = view
            Switch.DEATH_MESSAGES -> deaths = view
            Switch.ADVANCEMENT_MESSAGES -> advancements = view
            Switch.INVULNERABLE -> harmless = view
            Switch.CHAT -> chat = view
        }
        return Off(switch)
    }

    private inner class Off(private val switch: Int) : AutoCloseable {
        override fun close() {
            when (switch) {
                Switch.PLAYERS -> players = null
                Switch.DEATH_MESSAGES -> deaths = null
                Switch.ADVANCEMENT_MESSAGES -> advancements = null
                Switch.INVULNERABLE -> harmless = null
                Switch.CHAT -> chat = null
            }
        }
    }

    /** The event a player leaves with, and its player: `Leave` from API 17, `Disconnect` before. */
    private object Quits {
        @Suppress("UNCHECKED_CAST")
        val type: Class<out Event> = try {
            Class.forName("org.spongepowered.api.event.network.ServerSideConnectionEvent\$Leave", false, Quits::class.java.classLoader) as Class<out Event>
        } catch (e: ClassNotFoundException) {
            ServerSideConnectionEvent.Disconnect::class.java
        }

        private val player = type.getMethod("player")

        fun player(event: Event): ServerPlayer? = player.invoke(event) as? ServerPlayer
    }

    /** Damage before it's dealt: `DamageEntityEvent.Pre` from API 17, `DamageEntityEvent` before. */
    private object Damage {
        @Suppress("UNCHECKED_CAST")
        val type: Class<out Event> = try {
            Class.forName("org.spongepowered.api.event.entity.DamageEntityEvent\$Pre", false, Damage::class.java.classLoader) as Class<out Event>
        } catch (e: ClassNotFoundException) {
            org.spongepowered.api.event.entity.DamageEntityEvent::class.java
        }

        private val entity = type.getMethod("entity")

        fun entity(event: Event): Any? = entity.invoke(event)
    }
}
