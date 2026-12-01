package co.xenastudios.xutilities.minestom

import co.xenastudios.core.api.Location
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.WorldRef
import co.xenastudios.core.common.config.Sound
import co.xenastudios.core.common.family.Afk
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.minestom.MinestomPlatform
import co.xenastudios.core.minestom.MinestomRenderer
import co.xenastudios.core.minestom.MinestomWorlds
import co.xenastudios.core.minestom.PlayerQuitEvent
import co.xenastudios.core.minestom.location
import co.xenastudios.core.minestom.onlinePlayer
import co.xenastudios.core.minestom.onlinePlayers
import co.xenastudios.core.minestom.ref
import co.xenastudios.xutilities.Column
import co.xenastudios.xutilities.Features
import co.xenastudios.xutilities.GameMode
import co.xenastudios.xutilities.MoveListener
import co.xenastudios.xutilities.Server
import co.xenastudios.xutilities.Station
import net.kyori.adventure.key.Key
import net.minestom.server.component.DataComponents
import net.minestom.server.coordinate.Pos
import net.minestom.server.entity.Player
import net.minestom.server.entity.attribute.Attribute
import net.minestom.server.event.player.PlayerDeathEvent
import net.minestom.server.inventory.Inventory
import net.minestom.server.inventory.InventoryType
import net.minestom.server.item.ItemStack
import kotlin.concurrent.Volatile
import net.kyori.adventure.sound.Sound as AdventureSound
import net.minestom.server.entity.GameMode as MinestomGameMode

/**
 * What xUtilities does to players on a Minestom server, through Minestom's own player, inventory
 * and item API. Every call is on a server thread (Minestom's tick scheduler or a player's tick
 * thread), which take turns.
 *
 * Minestom is a server without vanilla's mechanics, so some of xUtilities has nothing to work on:
 * the workstation menus have no logic without vanilla's blocks (an anvil's window is only a
 * window), and Minestom keeps no Ender Chests, so those commands say so. As on Fabric and Sponge,
 * `/back` hears deaths, xUtilities' own teleports and those other plugins report through the API
 * ([Features.teleportEvents] is off): Minestom has no event for a teleport.
 */
internal class MinestomXServer(private val platform: MinestomPlatform) : Server {

    override val features: Features = Features(
        stations = Station.entries.associateWith { "vanilla's ${it.command} logic, which Minestom doesn't have" },
        teleportEvents = false,
        enderChest = "Ender Chests, which Minestom doesn't keep",
    )

    @Volatile
    private var listener: MoveListener? = null

    init {
        // Registered once on the plugin's event node, doing nothing while /back is off.
        platform.listen(PlayerDeathEvent::class.java) { event ->
            val watching = listener ?: return@listen
            val player = event.player
            watching.died(player.ref, player.location)
        }
    }

    private val delivery = platform.delivery

    override fun isOnline(player: PlayerRef): Boolean = onlinePlayer(player) != null

    override fun name(player: PlayerRef): String? = onlinePlayer(player)?.username

    override fun send(player: PlayerRef, message: Component) {
        delivery.deliver(player, MinestomRenderer.draw(message))
    }

    override fun location(player: PlayerRef): Location? = onlinePlayer(player)?.location

    override fun isLoaded(world: WorldRef): Boolean = MinestomWorlds.find(world) != null

    override fun online(): List<PlayerRef> = onlinePlayers().map { it.ref }

    override fun hasPermission(player: PlayerRef, node: String): Boolean = onlinePlayer(player)?.let { platform.permissions.has(it, node) } ?: false

    override fun look(player: PlayerRef): Long {
        val position = onlinePlayer(player)?.position ?: return Afk.NO_LOOK
        return Afk.look(position.yaw(), position.pitch())
    }

    // On the server's thread, as xBans kicks.
    override fun kick(player: PlayerRef, reason: Component) {
        val text = MinestomRenderer.draw(reason)
        platform.scheduler.run(Where.Global) { onlinePlayer(player)?.kick(text) }
    }

    // Minestom sends a player's display name to every tab list; the one before the marker is put back.
    private val displayNames = java.util.concurrent.ConcurrentHashMap<PlayerRef, java.util.Optional<net.kyori.adventure.text.Component>>()

    override fun tabMarker(player: PlayerRef, marker: Component?) {
        val p = onlinePlayer(player) ?: return
        if (marker == null) {
            val before = displayNames.remove(player) ?: return
            p.displayName = before.orElse(null)
            return
        }
        val before = displayNames.getOrPut(player) { java.util.Optional.ofNullable(p.displayName) }
        p.displayName = MinestomRenderer.draw(marker).append(before.orElse(net.kyori.adventure.text.Component.text(p.username)))
    }

    override fun setGameMode(player: PlayerRef, mode: GameMode) {
        onlinePlayer(player)?.gameMode = when (mode) {
            GameMode.SURVIVAL -> MinestomGameMode.SURVIVAL
            GameMode.CREATIVE -> MinestomGameMode.CREATIVE
            GameMode.ADVENTURE -> MinestomGameMode.ADVENTURE
            GameMode.SPECTATOR -> MinestomGameMode.SPECTATOR
        }
    }

    override fun toggleFlight(player: PlayerRef): Boolean {
        val p = onlinePlayer(player) ?: return false
        val on = !p.isAllowFlying
        p.isAllowFlying = on
        if (!on) p.isFlying = false
        return on
    }

    override fun isFlying(player: PlayerRef): Boolean = onlinePlayer(player)?.isFlying == true

    override fun setSpeed(player: PlayerRef, flying: Boolean, speed: Float) {
        val p = onlinePlayer(player) ?: return
        // Minecraft keeps half the speed Bukkit's 0 to 1 scale shows (walking is 0.1, flying 0.05).
        if (flying) p.flyingSpeed = speed / 2 else p.getAttribute(Attribute.MOVEMENT_SPEED).baseValue = (speed / 2).toDouble()
    }

    override fun setRotation(player: PlayerRef, yaw: Float, pitch: Float) {
        onlinePlayer(player)?.setView(yaw, pitch)
    }

    override fun ping(player: PlayerRef): Int = onlinePlayer(player)?.latency ?: 0

    override fun heal(player: PlayerRef, hunger: Boolean, fire: Boolean, harmfulEffects: Boolean): Boolean {
        val p = onlinePlayer(player) ?: return false
        if (p.isDead || p.health <= 0f) return false
        p.health = p.getAttributeValue(Attribute.MAX_HEALTH).toFloat()
        if (hunger) feed(p)
        if (fire) p.fireTicks = 0
        if (harmfulEffects) {
            for (effect in p.activeEffects.toList()) {
                if (effect.potion().effect().key().value() in HARMFUL) p.removeEffect(effect.potion().effect())
            }
        }
        return true
    }

    override fun feed(player: PlayerRef) {
        onlinePlayer(player)?.let(::feed)
    }

    private fun feed(p: Player) {
        p.food = 20
        p.foodSaturation = 20f
    }

    override fun repair(player: PlayerRef, all: Boolean): Int {
        val p = onlinePlayer(player) ?: return 0
        val inventory = p.inventory
        if (!all) {
            val slot = p.heldSlot.toInt()
            val repaired = repaired(inventory.getItemStack(slot)) ?: return 0
            inventory.setItemStack(slot, repaired)
            return 1
        }
        var count = 0
        for (slot in 0 until inventory.size) {
            val repaired = repaired(inventory.getItemStack(slot)) ?: continue
            inventory.setItemStack(slot, repaired)
            count++
        }
        return count
    }

    // The item made whole, or null if it isn't damaged or can't be.
    private fun repaired(item: ItemStack): ItemStack? {
        if (item.isAir) return null
        val max = item.get(DataComponents.MAX_DAMAGE) ?: return null
        val damage = item.get(DataComponents.DAMAGE) ?: 0
        if (max <= 0 || damage <= 0 || item.has(DataComponents.UNBREAKABLE)) return null
        return item.with(DataComponents.DAMAGE, 0)
    }

    override fun clear(player: PlayerRef, armor: Boolean) {
        val inventory = onlinePlayer(player)?.inventory ?: return
        // Without armor, the hotbar and the 27 slots above it.
        if (armor) inventory.clear() else for (slot in 0 until 36) inventory.setItemStack(slot, ItemStack.AIR)
    }

    // Never called: Features.enderChest says why.
    override fun openEnderChest(viewer: PlayerRef, owner: PlayerRef): Boolean = false

    override fun openStation(player: PlayerRef, station: Station) {
        // Never called: every station has a reason in [features].
    }

    override fun openTrash(player: PlayerRef, title: Component) {
        // A chest of its own nothing holds: whatever's in it is gone once it closes.
        onlinePlayer(player)?.openInventory(Inventory(InventoryType.CHEST_4_ROW, MinestomRenderer.draw(title)))
    }

    override fun playSound(player: PlayerRef, sound: Sound) {
        if (sound.isNone) return
        val p = onlinePlayer(player) ?: return
        val key = try {
            Key.key(sound.name)
        } catch (_: RuntimeException) {
            return
        }
        p.playSound(AdventureSound.sound(key, AdventureSound.Source.BLOCK, sound.volume, sound.pitch))
    }

    // A sound is sent by its key, and the client plays what it knows: a typo plays nothing.
    override fun knowsSound(sound: Sound): Boolean? = null

    override fun column(player: PlayerRef): Column? {
        val p = onlinePlayer(player) ?: return null
        val instance = p.instance ?: return null
        val position = p.position
        val x = position.blockX()
        val z = position.blockZ()
        val dimension = instance.cachedDimensionType
        val ceiling = dimension.hasCeiling()
        val top = if (ceiling) dimension.minY() + dimension.logicalHeight() - 1 else dimension.maxY() - 1
        return object : Column {
            override val top: Int = top
            override val hasCeiling: Boolean = ceiling
            // Through the block's registry entry: Block.isSolid() is solid() from 26.x, the entry's isSolid() on both.
            override fun solid(y: Int): Boolean = instance.getBlock(x, y, z).registry()?.isSolid == true
            override fun passable(y: Int): Boolean = !solid(y)
            override fun type(y: Int): String = instance.getBlock(x, y, z).name()
        }
    }

    override fun teleport(player: PlayerRef, to: Location, done: (Boolean) -> Unit) {
        val p = onlinePlayer(player) ?: return done(false)
        val instance = MinestomWorlds.find(to.world) ?: return done(false)
        val pos = Pos(to.x, to.y, to.z, to.yaw, to.pitch)
        val moving = if (p.instance === instance) p.teleport(pos) else p.setInstance(instance, pos)
        moving.whenComplete { _, error -> done(error == null) }
    }

    override fun watch(listener: MoveListener): AutoCloseable {
        this.listener = listener
        val quits = quitsOf(listener)
        return AutoCloseable {
            this.listener = null
            quits.cancel()
        }
    }

    private val events = platform.events

    private fun quitsOf(listener: MoveListener) = events.subscribe(PlayerQuitEvent.TYPE) { listener.quit(it.player) }

    private companion object {
        // Vanilla's harmful effects (MobEffectCategory.HARMFUL), by key: Minestom doesn't say which.
        val HARMFUL = setOf(
            "slowness", "mining_fatigue", "instant_damage", "nausea", "blindness", "hunger", "weakness", "poison",
            "wither", "levitation", "unluck", "bad_omen", "darkness", "trial_omen", "raid_omen", "wind_charged",
            "weaving", "oozing", "infested",
        )
    }
}
