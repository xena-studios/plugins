package co.xenastudios.xvanish.hytale

import co.xenastudios.core.api.event.EventPriority
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.javaUuid
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.hytale.HytaleBootstrap
import co.xenastudios.core.hytale.HytalePlatform
import co.xenastudios.core.hytale.HytaleRenderer
import co.xenastudios.core.hytale.player
import co.xenastudios.core.hytale.ref
import co.xenastudios.xvanish.Effects
import co.xenastudios.xvanish.Switch
import co.xenastudios.xvanish.VanishServer
import co.xenastudios.xvanish.VanishView
import com.hypixel.hytale.component.ArchetypeChunk
import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.component.SystemGroup
import com.hypixel.hytale.component.query.Query
import com.hypixel.hytale.protocol.FlyMode
import com.hypixel.hytale.server.core.entity.entities.Player
import com.hypixel.hytale.server.core.entity.entities.player.movement.MovementManager
import com.hypixel.hytale.server.core.event.events.player.AddPlayerToWorldEvent
import com.hypixel.hytale.server.core.event.events.player.PlayerDisconnectEvent
import com.hypixel.hytale.server.core.event.events.player.PlayerSetupConnectEvent
import com.hypixel.hytale.server.core.event.events.player.RemovedPlayerFromWorldEvent
import com.hypixel.hytale.server.core.modules.entity.damage.Damage
import com.hypixel.hytale.server.core.modules.entity.damage.DamageEventSystem
import com.hypixel.hytale.server.core.modules.entity.damage.DamageModule
import com.hypixel.hytale.server.core.universe.Universe
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.Volatile
import com.hypixel.hytale.server.core.universe.PlayerRef as HytalePlayer

/**
 * What xVanish does on a Hytale server (experimental, not yet tried in-game). Hiding is Hytale's
 * own: each viewer's `HiddenPlayersManager`, which keeps a hidden player's entity from them and
 * takes them off their player list, as a vanish plugin on Hytale is meant to.
 *
 * - **Joins and quits:** a player is handled as they're first added to a world
 *   (`AddPlayerToWorldEvent`, on that world's thread, before Hytale broadcasts their join), so
 *   they're hidden before anyone's told and a vanished player's join message isn't broadcast;
 *   a vanished player's leave message isn't either (`RemovedPlayerFromWorldEvent`).
 * - **Invulnerable:** a damage system in Hytale's filter group cancels damage to a vanished player.
 * - **Chat:** through the chat bridge, first among plugins.
 * - **Effects:** flight, through the player's movement settings. Hytale has no night vision,
 *   collisions to turn off, sleeping or spawning a player stops, locator bar or boss bar a plugin
 *   can show, so the rest change nothing here.
 *
 * Switches Hytale has nothing for (the server list, advancements, mobs targeting, pickups, sculk,
 * projectiles, raids, silent containers, death messages a plugin can stop) do nothing here.
 */
internal class HytaleVanishServer(
    private val platform: HytalePlatform?,
    /** The player online by reference: Hytale's universe, but in tests. */
    private val online: (PlayerRef) -> HytalePlayer? = { Universe.get()?.player(it) },
    private val everyone: () -> Collection<HytalePlayer> = { Universe.get()?.players.orEmpty() },
) : VanishServer {

    override val features: VanishServer.Features = FEATURES

    @Volatile private var players: VanishView? = null
    @Volatile private var harmless: VanishView? = null
    @Volatile private var chat: VanishView? = null

    // Players whose connection is set up but who aren't in a world yet: their first world is their join.
    private val connecting = ConcurrentHashMap.newKeySet<UUID>()

    // Who could fly before vanishing made them, to put back.
    private val flew = ConcurrentHashMap<UUID, Boolean>()

    /** Registers what xVanish listens to on Hytale: done once, as the plugin sets up. */
    fun register(bootstrap: HytaleBootstrap) {
        val events = bootstrap.eventRegistry
        events.register(PlayerSetupConnectEvent::class.java) { event -> if (!event.isCancelled) connecting.add(event.uuid) }
        events.registerGlobal(AddPlayerToWorldEvent::class.java) { event ->
            val player = event.holder.getComponent(HytalePlayer.getComponentType()) ?: return@registerGlobal
            if (!connecting.remove(player.uuid)) return@registerGlobal
            val view = players ?: return@registerGlobal
            if (view.joining(player.ref, player.username)) event.setBroadcastJoinMessage(false)
        }
        events.registerGlobal(RemovedPlayerFromWorldEvent::class.java) { event ->
            val view = players ?: return@registerGlobal
            val player = event.holder.getComponent(HytalePlayer.getComponentType()) ?: return@registerGlobal
            if (!view.nobody && view.isVanished(player.ref)) event.setBroadcastLeaveMessage(false)
        }
        events.register(PlayerDisconnectEvent::class.java) { event ->
            val uuid = event.playerRef.uuid
            connecting.remove(uuid)
            flew.remove(uuid)
            players?.quitting(event.playerRef.ref)
        }
        bootstrap.entityStoreRegistry.registerSystem(damage)
        platform?.chat(EventPriority.LOWEST)?.listen(EventPriority.LOWEST) { event ->
            val view = chat ?: return@listen
            if (!view.nobody && !view.mayChat(event.sender, event.message)) event.isCancelled = true
        }
    }

    /** Cancels damage to a vanished player, among Hytale's damage filters. */
    private val damage: DamageEventSystem = object : DamageEventSystem() {
        override fun getQuery(): Query<EntityStore> = HytalePlayer.getComponentType()

        override fun getGroup(): SystemGroup<EntityStore>? = DamageModule.get()?.filterDamageGroup

        override fun handle(index: Int, chunk: ArchetypeChunk<EntityStore>, store: Store<EntityStore>, buffer: CommandBuffer<EntityStore>, event: Damage) {
            val view = harmless ?: return
            if (view.nobody) return
            val player = chunk.getComponent(index, HytalePlayer.getComponentType()) ?: return
            if (view.isVanished(player.ref)) event.isCancelled = true
        }
    }

    override fun online(): Collection<PlayerRef> = everyone().map { it.ref }

    override fun name(player: PlayerRef): String? = online(player)?.username

    override fun hasPermission(player: PlayerRef, node: String): Boolean =
        online(player) != null && platform?.permissions?.has(player.javaUuid, node) == true

    override fun send(player: PlayerRef, message: Component) {
        platform?.delivery?.deliver(player, HytaleRenderer.draw(message))
    }

    override fun console(message: Component) {
        platform?.delivery?.deliver(null, HytaleRenderer.draw(message))
    }

    override fun hide(viewer: PlayerRef, target: PlayerRef) {
        if (viewer == target) return
        online(viewer)?.hiddenPlayersManager?.hidePlayer(target.javaUuid)
    }

    override fun show(viewer: PlayerRef, target: PlayerRef) {
        if (viewer == target) return
        online(viewer)?.hiddenPlayersManager?.showPlayer(target.javaUuid)
    }

    // Each viewer is told one by one, on their own world's thread.
    override fun hiddenByDefault(target: PlayerRef, hidden: Boolean): Boolean = false

    override fun effects(player: PlayerRef, effects: Effects?) {
        val p = online(player) ?: return
        val ref = p.reference ?: return
        if (!ref.isValid) return
        val store = ref.store
        val movement = store.getComponent(ref, MovementManager.getComponentType()) ?: return
        val settings = movement.settings
        val could = flew.remove(p.uuid)
        if (could != null && !could && effects?.fly != true) {
            settings.fly = FlyMode.Disabled
            store.getComponent(ref, Player.getComponentType())?.setFlying(ref, false, store)
            movement.update(p.packetHandler)
        }
        if (effects == null || !effects.fly) return
        val before = could ?: (settings.fly != FlyMode.Disabled)
        flew[p.uuid] = before
        if (settings.fly == FlyMode.Disabled) {
            settings.fly = FlyMode.Allowed
            movement.update(p.packetHandler)
        }
    }

    override fun listen(switch: Int, view: VanishView): AutoCloseable {
        when (switch) {
            Switch.PLAYERS -> players = view
            Switch.INVULNERABLE -> harmless = view
            Switch.CHAT -> chat = view
        }
        return AutoCloseable {
            when (switch) {
                Switch.PLAYERS -> players = null
                Switch.INVULNERABLE -> harmless = null
                Switch.CHAT -> chat = null
            }
        }
    }

    internal companion object {
        /** Hytale's hiding, and the switches it has something for. */
        val FEATURES: VanishServer.Features = VanishServer.Features(
            "Hytale's HiddenPlayersManager, for each viewer",
            setOf(Switch.PLAYERS, Switch.INVULNERABLE, Switch.CHAT),
        )
    }
}
