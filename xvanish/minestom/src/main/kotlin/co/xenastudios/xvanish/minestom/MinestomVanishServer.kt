package co.xenastudios.xvanish.minestom

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.event.EventPriority
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.minestom.MinestomPlatform
import co.xenastudios.core.minestom.MinestomRenderer
import co.xenastudios.core.minestom.onlinePlayer
import co.xenastudios.core.minestom.onlinePlayers
import co.xenastudios.core.minestom.ref
import co.xenastudios.xvanish.Effects
import co.xenastudios.xvanish.Switch
import co.xenastudios.xvanish.VanishServer
import co.xenastudios.xvanish.VanishView
import net.kyori.adventure.bossbar.BossBar
import net.minestom.server.entity.GameMode
import net.minestom.server.entity.Player
import net.minestom.server.event.entity.EntityDamageEvent
import net.minestom.server.event.player.PlayerDeathEvent
import net.minestom.server.event.player.PlayerDisconnectEvent
import net.minestom.server.event.player.PlayerSpawnEvent
import net.minestom.server.network.packet.server.SendablePacket
import net.minestom.server.network.packet.server.play.PlayerInfoRemovePacket
import net.minestom.server.potion.Potion
import net.minestom.server.potion.PotionEffect
import net.minestom.server.thread.MinestomThread
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.function.Predicate
import kotlin.concurrent.Volatile
import kotlin.uuid.toJavaUuid

/**
 * What xVanish does on a Minestom server, per viewer, so staff who may see vanished players
 * (`xvanish.see`) still do, as on Bukkit. A player's entity is shown to whom its **viewable rule**
 * allows (`Entity.updateViewableRule`): every player gets one that asks [hidden], and it's asked
 * again whenever someone is hidden or shown, so Minestom spawns and despawns the entity for each
 * viewer itself, as they come into range too. The **tab list** isn't the entity's: Minestom sends
 * every player's entry to everyone as they join, so a hidden player's entry is taken off a viewer's
 * list (`PlayerInfoRemovePacket`) and sent again as they're shown (the player's own entry, which
 * Minestom keeps protected: found once by name).
 *
 * Minestom sends no join, quit or advancement messages of its own, so there's nothing to leave out
 * for those (xVanish's fake join and quit are its own); a vanished player's death message is
 * (`PlayerDeathEvent`'s chat message emptied), they take no damage (`EntityDamageEvent`) and can't
 * chat unless the config allows it. The other switches are vanilla mechanics Minestom doesn't run
 * (mobs, pickups, sculk, raids, containers, the server list's sample) or has no locator bar for.
 * A program's own viewable rule on a player is replaced by xVanish's.
 */
internal class MinestomVanishServer(private val platform: MinestomPlatform) : VanishServer {

    override val features: VanishServer.Features = VanishServer.Features(
        "Minestom's viewable rule and player-info packets, per viewer",
        setOf(Switch.PLAYERS, Switch.DEATH_MESSAGES, Switch.INVULNERABLE, Switch.CHAT),
    )

    // Whom each viewer mustn't see, by uuid. Players' viewable rules read it.
    private val hidden = ConcurrentHashMap<UUID, MutableSet<UUID>>()

    // The switches' listeners: each is registered once and does nothing while its switch is off.
    @Volatile private var players: VanishView? = null
    @Volatile private var deaths: VanishView? = null
    @Volatile private var harmless: VanishView? = null
    @Volatile private var chat: VanishView? = null

    init {
        platform.listen(PlayerSpawnEvent::class.java) { event ->
            if (!event.isFirstSpawn) return@listen
            val player = event.player
            player.updateViewableRule(rule(player))
            // Minestom has just sent this player everyone's entry, and everyone theirs: xVanish
            // decides now, and its hides take the entries off again in the same tick.
            players?.joining(player.ref, player.username)
        }
        platform.listen(PlayerDisconnectEvent::class.java) { event ->
            val player = event.player
            players?.quitting(player.ref)
            hidden.remove(player.uuid)
            for (targets in hidden.values) targets.remove(player.uuid)
        }
        platform.listen(PlayerDeathEvent::class.java) { event ->
            val view = deaths ?: return@listen
            if (!view.nobody && view.isVanished(event.player.ref)) event.chatMessage = null
        }
        platform.listen(EntityDamageEvent::class.java) { event ->
            val view = harmless ?: return@listen
            val player = event.entity as? Player ?: return@listen
            if (!view.nobody && view.isVanished(player.ref)) event.isCancelled = true
        }
        // Before zChat's bridge, which skips a cancelled line.
        platform.chat(EventPriority.LOWEST).listen(EventPriority.LOWEST) { event ->
            val view = chat ?: return@listen
            if (!view.nobody && !view.mayChat(event.sender, event.message)) event.isCancelled = true
        }
    }

    // Who may see [target]'s entity: everyone [target] isn't hidden from.
    private fun rule(target: Player): Predicate<Player> {
        val uuid = target.uuid
        return Predicate { viewer -> hidden[viewer.uuid]?.contains(uuid) != true }
    }

    // On the server thread: Minestom's tick threads, or the one that started the plugin before them.
    private fun onServer(work: () -> Unit) {
        if (Thread.currentThread() is MinestomThread) work() else platform.scheduler.run(Where.Global) { work() }
    }

    override fun online(): Collection<PlayerRef> = onlinePlayers().map { it.ref }

    override fun name(player: PlayerRef): String? = onlinePlayer(player)?.username

    override fun hasPermission(player: PlayerRef, node: String): Boolean = onlinePlayer(player)?.let { platform.permissions.has(it, node) } == true

    override fun send(player: PlayerRef, message: Component) {
        platform.delivery.deliver(player, MinestomRenderer.draw(message))
    }

    override fun console(message: Component) {
        platform.log.info(message.plain())
    }

    override fun hide(viewer: PlayerRef, target: PlayerRef) {
        val v = viewer.uuid.toJavaUuid()
        val t = target.uuid.toJavaUuid()
        hidden.computeIfAbsent(v) { ConcurrentHashMap.newKeySet() }.add(t)
        onServer {
            val seer = onlinePlayer(viewer) ?: return@onServer
            seer.sendPacket(PlayerInfoRemovePacket(t))
            onlinePlayer(target)?.updateViewableRule()
        }
    }

    override fun show(viewer: PlayerRef, target: PlayerRef) {
        val v = viewer.uuid.toJavaUuid()
        val t = target.uuid.toJavaUuid()
        if (hidden[v]?.remove(t) != true) return
        onServer {
            val seer = onlinePlayer(viewer) ?: return@onServer
            val shown = onlinePlayer(target) ?: return@onServer
            // The entry first: a client spawns a player only once it has their entry.
            seer.sendPacket(Entries.add(shown))
            shown.updateViewableRule(rule(shown))
        }
    }

    // Each viewer is told one by one ([hide]), so staff can still see.
    override fun hiddenByDefault(target: PlayerRef, hidden: Boolean): Boolean = false

    // What effects changed, per player, to undo exactly that.
    private class Applied(val flew: Boolean, val nightVision: Boolean, val bar: BossBar?)

    private val applied = ConcurrentHashMap<UUID, Applied>()

    override fun effects(player: PlayerRef, effects: Effects?) {
        onServer {
            val p = onlinePlayer(player) ?: return@onServer
            applied.remove(p.uuid)?.let { undo(p, it) }
            if (effects == null) return@onServer
            val couldFly = p.isAllowFlying
            if (effects.fly && !couldFly) p.isAllowFlying = true
            val vision = effects.nightVision && !p.hasEffect(PotionEffect.NIGHT_VISION)
            // No particles, no icon (no flags), for as long as the player stays vanished.
            if (vision) p.addEffect(Potion(PotionEffect.NIGHT_VISION, 0, Potion.INFINITE_DURATION, 0))
            val bar = effects.bossBar?.let { BossBar.bossBar(MinestomRenderer.draw(it), effects.bossBarProgress, BossBar.Color.valueOf(effects.bossBarColor.name), BossBar.Overlay.valueOf(effects.bossBarStyle.name)) }
            bar?.let(p::showBossBar)
            applied[p.uuid] = Applied(couldFly, vision, bar)
        }
    }

    private fun undo(p: Player, was: Applied) {
        if (!was.flew && p.isAllowFlying && p.gameMode != GameMode.CREATIVE && p.gameMode != GameMode.SPECTATOR) {
            p.isFlying = false
            p.isAllowFlying = false
        }
        if (was.nightVision) p.removeEffect(PotionEffect.NIGHT_VISION)
        was.bar?.let(p::hideBossBar)
    }

    override fun listen(switch: Int, view: VanishView): AutoCloseable {
        when (switch) {
            Switch.PLAYERS -> players = view
            Switch.DEATH_MESSAGES -> deaths = view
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
                Switch.INVULNERABLE -> harmless = null
                Switch.CHAT -> chat = null
            }
        }
    }

    /**
     * A player's tab list entry, as Minestom sends it at their join: `Player.getAddPlayerToList()`,
     * protected, on both Minestom lines; found once by name, as an entry's fields differ between them.
     */
    private object Entries {
        private val add: MethodHandle = Player::class.java.getDeclaredMethod("getAddPlayerToList")
            .apply { isAccessible = true }
            .let(MethodHandles.lookup()::unreflect)

        fun add(player: Player): SendablePacket = add.invoke(player) as SendablePacket
    }
}
