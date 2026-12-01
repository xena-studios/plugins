package co.xenastudios.xutilities.hytale

import co.xenastudios.core.api.Location
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.WorldRef
import co.xenastudios.core.common.config.Sound
import co.xenastudios.core.api.javaUuid
import co.xenastudios.core.common.family.Afk
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.hytale.HytalePlatform
import co.xenastudios.core.hytale.HytaleRenderer
import co.xenastudios.core.hytale.PlayerQuitEvent
import co.xenastudios.core.hytale.location
import co.xenastudios.core.hytale.player
import co.xenastudios.core.hytale.ref
import co.xenastudios.core.hytale.world
import co.xenastudios.xutilities.Column
import co.xenastudios.xutilities.Features
import co.xenastudios.xutilities.GameMode
import co.xenastudios.xutilities.MoveListener
import co.xenastudios.xutilities.Server
import co.xenastudios.xutilities.Station
import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.component.query.Query
import com.hypixel.hytale.math.vector.Rotation3f
import com.hypixel.hytale.math.vector.Transform
import com.hypixel.hytale.protocol.BlockMaterial
import com.hypixel.hytale.protocol.FlyMode
import com.hypixel.hytale.protocol.SoundCategory
import com.hypixel.hytale.protocol.packets.connection.PongType
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType
import com.hypixel.hytale.server.core.asset.type.entityeffect.config.EntityEffect
import com.hypixel.hytale.server.core.asset.type.fluid.Fluid
import com.hypixel.hytale.server.core.asset.type.soundevent.config.SoundEvent
import com.hypixel.hytale.server.core.entity.effect.EffectControllerComponent
import com.hypixel.hytale.server.core.entity.entities.Player
import com.hypixel.hytale.server.core.entity.entities.player.movement.MovementManager
import com.hypixel.hytale.server.core.inventory.InventoryComponent
import com.hypixel.hytale.server.core.inventory.ItemStack
import com.hypixel.hytale.server.core.inventory.container.ItemContainer
import com.hypixel.hytale.server.core.io.PacketHandler
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent
import com.hypixel.hytale.server.core.modules.entity.damage.DeathSystems
import com.hypixel.hytale.server.core.modules.entity.teleport.Teleport
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes
import com.hypixel.hytale.server.core.universe.Universe
import com.hypixel.hytale.server.core.universe.world.SoundUtil
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import org.joml.Vector3d
import java.util.concurrent.CompletableFuture
import kotlin.concurrent.Volatile
import com.hypixel.hytale.protocol.GameMode as HytaleGameMode
import com.hypixel.hytale.server.core.universe.PlayerRef as HytalePlayer

/**
 * What xUtilities does to players on a Hytale server (experimental, not yet tried in-game),
 * through Hytale's entity components: [Player], [MovementManager], [EntityStatMap], the
 * inventory, [Teleport]. Every call that touches a player is on their world's thread, where
 * Hytale lets their components be read and changed (the shared code schedules it there).
 *
 * Hytale isn't Minecraft, so some of xUtilities has nothing to work on ([Features.absent]): its
 * modes are Adventure and Creative (no survival or spectator mode), it has no hunger, no Ender
 * Chests and none of Minecraft's workstation menus, and platform-hytale has no chest menus for
 * `/trash`. Each of those commands says it isn't on this server. Hytale's own `/gamemode` is
 * replaced by ours, as a plugin's commands replace the server's (its teleport plugin's `/top` and
 * `/back` are `/tp top` and `/tp back`, which stay). Hytale has no teleport event, so
 * `/back` hears deaths ([deaths]), xUtilities' own teleports and those other plugins report
 * through the API ([Features.teleportEvents] is off), as on Fabric and Sponge.
 */
internal class HytaleXServer(private val platform: HytalePlatform) : Server {

    override val features: Features get() = FEATURES

    @Volatile
    private var listener: MoveListener? = null

    /** Tells `/back` about players' deaths: Hytale marks a dead entity with a [DeathComponent]. */
    val deaths: DeathSystems.OnDeathSystem = object : DeathSystems.OnDeathSystem() {
        override fun getQuery(): Query<EntityStore> = HytalePlayer.getComponentType()

        override fun onComponentAdded(ref: Ref<EntityStore>, component: DeathComponent, store: Store<EntityStore>, buffer: CommandBuffer<EntityStore>) {
            val watching = listener ?: return
            val player = store.getComponent(ref, HytalePlayer.getComponentType()) ?: return
            val at = player.location ?: return
            watching.died(player.ref, at)
        }
    }

    private val delivery = platform.delivery

    // A player's components, on their world's thread: `null` once they've gone, or between worlds.
    private class On(val player: HytalePlayer, val ref: Ref<EntityStore>, val store: Store<EntityStore>) {
        val entity: Player? get() = store.getComponent(ref, Player.getComponentType())
    }

    private fun on(player: PlayerRef): On? {
        val p = Universe.get()?.player(player) ?: return null
        val ref = p.reference ?: return null
        if (!ref.isValid) return null
        return On(p, ref, ref.store)
    }

    override fun isOnline(player: PlayerRef): Boolean = Universe.get()?.player(player) != null

    override fun name(player: PlayerRef): String? = Universe.get()?.player(player)?.username

    override fun send(player: PlayerRef, message: Component) {
        delivery.deliver(player, HytaleRenderer.draw(message))
    }

    override fun location(player: PlayerRef): Location? = Universe.get()?.player(player)?.location

    override fun isLoaded(world: WorldRef): Boolean = Universe.get()?.world(world)?.isAlive == true

    override fun online(): List<PlayerRef> = Universe.get()?.players.orEmpty().map { it.ref }

    override fun hasPermission(player: PlayerRef, node: String): Boolean =
        Universe.get()?.player(player) != null && platform.permissions.has(player.javaUuid, node)

    override fun look(player: PlayerRef): Long {
        val at = Universe.get()?.player(player)?.location ?: return Afk.NO_LOOK
        return Afk.look(at.yaw, at.pitch)
    }

    // Through the connection, from the plugin's thread, as xBans kicks.
    override fun kick(player: PlayerRef, reason: Component) {
        val text = HytaleRenderer.draw(reason)
        platform.scheduler.run(Where.Global) { Universe.get()?.player(player)?.packetHandler?.disconnect(text) }
    }

    override fun setGameMode(player: PlayerRef, mode: GameMode) {
        val o = on(player) ?: return
        val hytale = when (mode) {
            GameMode.CREATIVE -> HytaleGameMode.Creative
            GameMode.ADVENTURE -> HytaleGameMode.Adventure
            // Never asked: [features] has no survival or spectator mode.
            GameMode.SURVIVAL, GameMode.SPECTATOR -> return
        }
        Player.setGameMode(o.ref, hytale, o.store)
    }

    override fun toggleFlight(player: PlayerRef): Boolean {
        val o = on(player) ?: return false
        val movement = o.store.getComponent(o.ref, MovementManager.getComponentType()) ?: return false
        val settings = movement.settings
        val on = settings.fly == FlyMode.Disabled
        settings.fly = if (on) FlyMode.Allowed else FlyMode.Disabled
        movement.update(o.player.packetHandler)
        if (!on) o.entity?.setFlying(o.ref, false, o.store)
        return on
    }

    override fun isFlying(player: PlayerRef): Boolean {
        val o = on(player) ?: return false
        return o.entity?.isFlying(o.ref, o.store) == true
    }

    override fun setSpeed(player: PlayerRef, flying: Boolean, speed: Float) {
        val o = on(player) ?: return
        val movement = o.store.getComponent(o.ref, MovementManager.getComponentType()) ?: return
        val settings = movement.settings
        val defaults = movement.defaultSettings
        // On Minecraft's scale, walking is 0.2 and flying 0.1: a multiple of Hytale's own defaults.
        val times = times(speed, flying)
        if (flying) {
            settings.horizontalFlySpeed = defaults.horizontalFlySpeed * times
            settings.verticalFlySpeed = defaults.verticalFlySpeed * times
        } else {
            settings.baseSpeed = defaults.baseSpeed * times
        }
        movement.update(o.player.packetHandler)
    }

    override fun setRotation(player: PlayerRef, yaw: Float, pitch: Float) {
        val o = on(player) ?: return
        val position = o.player.transform.position
        val turn = Teleport.createForPlayer(Vector3d(position.x, position.y, position.z), rotation(yaw, pitch)).withoutVelocityReset()
        o.store.addComponent(o.ref, Teleport.getComponentType(), turn)
    }

    override fun ping(player: PlayerRef): Int {
        val p = Universe.get()?.player(player) ?: return 0
        val metric = p.packetHandler.getPingInfo(PongType.Raw).pingMetricSet
        return millis(metric.getAverage(PacketHandler.PingInfo.ONE_SECOND_INDEX))
    }

    override fun heal(player: PlayerRef, hunger: Boolean, fire: Boolean, harmfulEffects: Boolean): Boolean {
        val o = on(player) ?: return false
        // Hytale has no hunger: [hunger] has nothing to restore.
        if (o.store.getComponent(o.ref, DeathComponent.getComponentType()) != null) return false
        val stats = o.store.getComponent(o.ref, EntityStatMap.getComponentType()) ?: return false
        stats.maximizeStatValue(DefaultEntityStatTypes.getHealth())
        if (fire || harmfulEffects) {
            val effects = o.store.getComponent(o.ref, EffectControllerComponent.getComponentType())
            if (effects != null) {
                // Burning is an effect on Hytale, a harmful one (a debuff) as poison is.
                val assets = EntityEffect.getAssetMap()
                for (index in effects.activeEffects.values.map { it.entityEffectIndex }) {
                    val effect = assets.getAsset(index) ?: continue
                    if (!effect.isDebuff) continue
                    val burning = effect.id.contains("burn", ignoreCase = true) || effect.id.contains("fire", ignoreCase = true)
                    if (harmfulEffects || burning) effects.removeEffect(o.ref, index, o.store)
                }
            }
        }
        return true
    }

    // Never called: [features] says Hytale has no hunger.
    override fun feed(player: PlayerRef) {}

    override fun repair(player: PlayerRef, all: Boolean): Int {
        val o = on(player) ?: return 0
        if (!all) {
            val hotbar = o.store.getComponent(o.ref, InventoryComponent.Hotbar.getComponentType()) ?: return 0
            val slot = hotbar.activeSlot.toShort()
            if (slot < 0) return 0
            return if (repair(hotbar.inventory, slot)) 1 else 0
        }
        var count = 0
        for (section in InventoryComponent.EVERYTHING) {
            val container = o.store.getComponent(o.ref, section)?.inventory ?: continue
            for (slot in 0 until container.capacity) if (repair(container, slot.toShort())) count++
        }
        return count
    }

    // Makes the item in [slot] whole, if it's damaged and can be.
    private fun repair(container: ItemContainer, slot: Short): Boolean {
        val item: ItemStack = container.getItemStack(slot) ?: return false
        if (item.isEmpty || item.isUnbreakable) return false
        val max = item.maxDurability
        if (max <= 0.0 || item.durability >= max) return false
        container.setItemStackForSlot(slot, item.withDurability(max))
        return true
    }

    override fun clear(player: PlayerRef, armor: Boolean) {
        val o = on(player) ?: return
        // Without armor: the hotbar, the storage above it and the backpack. With it, every section.
        val sections = if (armor) InventoryComponent.EVERYTHING else InventoryComponent.HOTBAR_STORAGE_BACKPACK
        for (section in sections) o.store.getComponent(o.ref, section)?.inventory?.clear()
    }

    // Never called: [features] says Hytale has no Ender Chests.
    override fun openEnderChest(viewer: PlayerRef, owner: PlayerRef): Boolean = false

    // Never called: [features] says Hytale has none of Minecraft's workstations.
    override fun openStation(player: PlayerRef, station: Station) {}

    // Never called: [features] says there are no chest menus here.
    override fun openTrash(player: PlayerRef, title: Component) {}

    override fun playSound(player: PlayerRef, sound: Sound) {
        if (sound.isNone) return
        val p = Universe.get()?.player(player) ?: return
        // A Hytale sound event by its id (SFX_Sleep_Success); Minecraft's keys play nothing here.
        val index = SoundEvent.getAssetMap().getIndexOrDefault(sound.name, -1)
        if (index < 0) return
        SoundUtil.playSoundEvent2dToPlayer(p, index, SoundCategory.SFX, sound.volume, sound.pitch)
    }

    // xUtilities' default sounds are Minecraft's, which Hytale hasn't: no warning for each of them.
    override fun knowsSound(sound: Sound): Boolean? = null

    override fun column(player: PlayerRef): Column? {
        val p = Universe.get()?.player(player) ?: return null
        val world = p.worldUuid?.let { Universe.get()?.getWorld(it) } ?: return null
        val position = p.transform.position
        val x = kotlin.math.floor(position.x).toInt()
        val z = kotlin.math.floor(position.z).toInt()
        val blocks = SectionReader(world.chunkStore)
        return object : Column {
            // Hytale's worlds are 320 blocks high, from 0, with no roof.
            override val top: Int = TOP
            override val hasCeiling: Boolean get() = false

            override fun solid(y: Int): Boolean = block(y)?.material == BlockMaterial.Solid

            override fun passable(y: Int): Boolean = !solid(y)

            // Anything that hurts to stand in is lava to [co.xenastudios.xutilities.Top]: Hytale's
            // fire and lava are fluids, its thorny plants blocks that deal damage.
            override fun type(y: Int): String {
                val fluid = blocks.getFluidId(x, y, z).takeIf { it != 0 }?.let { Fluid.getAssetMap().getAsset(it) }
                if (fluid != null && fluid.damageToEntities > 0) return "lava"
                val block = block(y) ?: return "air"
                return if (block.damageToEntities > 0) "lava" else block.id
            }

            private fun block(y: Int): BlockType? = if (y < 0 || y > TOP) null else BlockType.getAssetMap().getAsset(blocks.getBlock(x, y, z))
        }
    }

    override fun teleport(player: PlayerRef, to: Location, done: (Boolean) -> Unit) {
        val o = on(player) ?: return done(false)
        val world = Universe.get()?.world(to.world)?.takeIf { it.isAlive } ?: return done(false)
        val move = Teleport.createForPlayer(world, Transform(Vector3d(to.x, to.y, to.z), rotation(to.yaw, to.pitch)))
        val moved = CompletableFuture<Void>()
        move.setOnComplete(moved)
        o.store.addComponent(o.ref, Teleport.getComponentType(), move)
        // Hytale moves them on its next tick, perhaps into another world: [done] runs on whichever is theirs then.
        moved.whenComplete { _, error -> platform.scheduler.run(Where.on(player)) { done(error == null) } }
    }

    override fun watch(listener: MoveListener): AutoCloseable {
        this.listener = listener
        val quits = platform.events.subscribe(PlayerQuitEvent.TYPE) { listener.quit(it.player) }
        return AutoCloseable {
            this.listener = null
            quits.cancel()
        }
    }

    internal companion object {
        /** What Hytale hasn't. */
        val FEATURES: Features = Features(
            teleportEvents = false,
            tabMarker = "a player list plugins can change, which Hytale hasn't",
            absent = mapOf(
                "survival" to "survival mode: Hytale plays in Adventure mode, /adventure",
                "spectator" to "spectator mode",
                "feed" to "hunger",
                "enderchest" to "Ender Chests",
                "anvil" to "anvil menu",
                "craft" to "crafting table menu",
                "grinder" to "grindstone menu",
                "loom" to "loom menu",
                "smith" to "smithing table menu",
                "stonecutter" to "stonecutter menu",
                "cartography" to "cartography table menu",
                "trash" to "chest menus",
            ),
        )

        /** The highest block of a Hytale world: 320 high, from 0. */
        const val TOP: Int = 319

        /** A speed on Minecraft's 0 to 1 (walking 0.2, flying 0.1) as a multiple of Hytale's default. */
        fun times(speed: Float, flying: Boolean): Float = speed / if (flying) 0.1f else 0.2f

        /** Hytale's average ping, in its [PacketHandler.PingInfo.TIME_UNIT], as whole milliseconds: 0 before any. */
        fun millis(average: Double): Int =
            if (average.isNaN() || average <= 0.0) 0 else PacketHandler.PingInfo.TIME_UNIT.toMillis(average.toLong()).toInt()

        /** The core's degrees as Hytale's radians, which go pitch, yaw, roll. */
        fun rotation(yaw: Float, pitch: Float): Rotation3f = Rotation3f(Math.toRadians(pitch.toDouble()).toFloat(), Math.toRadians(yaw.toDouble()).toFloat(), 0f)
    }
}
