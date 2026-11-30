package co.xenastudios.xteleport.hytale

import co.xenastudios.core.api.Location
import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.WorldRef
import co.xenastudios.core.api.javaUuid
import co.xenastudios.core.api.newPending
import co.xenastudios.core.api.pendingOf
import co.xenastudios.core.api.resolve
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.hytale.HytalePlatform
import co.xenastudios.core.hytale.HytaleRenderer
import co.xenastudios.core.hytale.PlayerJoinEvent
import co.xenastudios.core.hytale.PlayerQuitEvent
import co.xenastudios.core.hytale.location
import co.xenastudios.core.hytale.player
import co.xenastudios.core.hytale.ref
import co.xenastudios.core.hytale.world
import co.xenastudios.xteleport.BlockKind
import co.xenastudios.xteleport.Blocks
import co.xenastudios.xteleport.Economy
import co.xenastudios.xteleport.Features
import co.xenastudios.xteleport.PlayerEvents
import co.xenastudios.xteleport.SpawnEvents
import co.xenastudios.xteleport.TeleportServer
import co.xenastudios.xteleport.WorldInfo
import co.xenastudios.xteleport.XMoneyEconomy
import co.xenastudios.xteleport.config.BarColor
import co.xenastudios.xteleport.config.BarStyle
import com.hypixel.hytale.component.ArchetypeChunk
import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.component.query.Query
import com.hypixel.hytale.math.vector.Rotation3f
import com.hypixel.hytale.math.vector.Transform
import com.hypixel.hytale.protocol.BlockMaterial
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType
import com.hypixel.hytale.server.core.asset.type.fluid.Fluid
import com.hypixel.hytale.server.core.modules.entity.damage.Damage
import com.hypixel.hytale.server.core.modules.entity.damage.DamageEventSystem
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent
import com.hypixel.hytale.server.core.modules.entity.damage.DeathSystems
import com.hypixel.hytale.server.core.modules.entity.teleport.Teleport
import com.hypixel.hytale.server.core.universe.Universe
import com.hypixel.hytale.server.core.universe.world.World
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import org.joml.Vector3d
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.Volatile
import com.hypixel.hytale.server.core.universe.PlayerRef as HytalePlayer

/**
 * What xTeleport does on a Hytale server (experimental, not yet tried in-game), through Hytale's
 * universe, worlds and entity components. Worlds are Hytale's, by name; a world is 320 blocks
 * high from 0 with no roof, its spawn the first of its spawn provider's points. `/rtp` loads a
 * candidate's column section by section through the world's chunk store (generating what isn't
 * there) and reads blocks with Hytale's `SectionReader`, on the world's thread: solid is
 * `BlockMaterial.Solid`, and a block or fluid that deals damage hurts.
 *
 * Hytale has no action bar, no world border a plugin reads, no Minecraft biomes (its zones are
 * its own), no beds xTeleport can stand a player by, and no first-join record: a first join is a
 * player the family's cache has never seen as they connect. Damage, for warm-ups, is an ECS
 * damage system ([damageSystem]); respawns are a death system's removal ([respawnSystem]), after
 * which xTeleport moves the player where it respawns them. Both are registered as the plugin sets
 * up and do nothing while no one listens.
 */
internal class HytaleTeleportServer(private val platform: HytalePlatform) : TeleportServer {

    override val features: Features = FEATURES

    @Volatile
    private var damage: ((PlayerRef) -> Unit)? = null

    @Volatile
    private var pvp: ((PlayerRef, PlayerRef) -> Unit)? = null

    @Volatile
    private var spawns: SpawnEvents? = null

    // Players connecting for the first time: the family's cache had never seen them.
    private val firstJoins = ConcurrentHashMap.newKeySet<PlayerRef>()

    /** Who connects for the first time, as Hytale sets their connection up; the join comes after. */
    fun connecting(player: PlayerRef) {
        if (platform.family.players[player] == null) firstJoins.add(player)
    }

    init {
        platform.events.subscribe(PlayerQuitEvent.TYPE) { firstJoins.remove(it.player) }
    }

    /** Tells warm-ups a player was hurt: Hytale's damage is an ECS event on the victim. */
    val damageSystem: DamageEventSystem = object : DamageEventSystem() {
        override fun getQuery(): Query<EntityStore> = HytalePlayer.getComponentType()

        override fun handle(index: Int, chunk: ArchetypeChunk<EntityStore>, store: Store<EntityStore>, buffer: CommandBuffer<EntityStore>, event: Damage) {
            val player = chunk.getComponent(index, HytalePlayer.getComponentType()) ?: return
            damage?.invoke(player.ref)
            // The player who hurt them: a projectile's source is its shooter.
            val hit = pvp ?: return
            val source = (event.source as? Damage.EntitySource)?.ref?.takeIf { it.isValid } ?: return
            val by = store.getComponent(source, HytalePlayer.getComponentType()) ?: return
            hit(player.ref, by.ref)
        }
    }

    /** Moves a player who respawned where xTeleport respawns them: Hytale takes a dead player's [DeathComponent] away as they respawn. */
    val respawnSystem: DeathSystems.OnDeathSystem = object : DeathSystems.OnDeathSystem() {
        override fun getQuery(): Query<EntityStore> = HytalePlayer.getComponentType()

        override fun onComponentAdded(ref: Ref<EntityStore>, component: DeathComponent, store: Store<EntityStore>, buffer: CommandBuffer<EntityStore>) {}

        override fun onComponentRemoved(ref: Ref<EntityStore>, component: DeathComponent, store: Store<EntityStore>, buffer: CommandBuffer<EntityStore>) {
            val listener = spawns ?: return
            val player = store.getComponent(ref, HytalePlayer.getComponentType())?.ref ?: return
            // After Hytale's own respawn has placed them, on their world's thread.
            platform.scheduler.run(Where.on(player)) {
                val to = listener.respawn(player) ?: return@run
                teleport(player, to) {}
            }
        }
    }

    private fun universe(): Universe? = Universe.get()

    private fun online(player: PlayerRef): HytalePlayer? = universe()?.player(player)

    override fun isOnline(player: PlayerRef): Boolean = online(player) != null

    override fun name(player: PlayerRef): String? = online(player)?.username

    override fun online(): List<PlayerRef> = universe()?.players.orEmpty().map { it.ref }

    override fun send(player: PlayerRef, message: Component) {
        platform.delivery.deliver(player, HytaleRenderer.draw(message))
    }

    // Never called: [features] says Hytale has no action bar.
    override fun actionBar(player: PlayerRef, message: Component) {}

    override fun hasPermission(player: PlayerRef, node: String): Boolean = online(player) != null && platform.permissions.has(player.javaUuid, node)

    override fun homeNumbers(player: PlayerRef): Int {
        if (online(player) == null) return 0
        for (n in NUMBERS) if (platform.permissions.has(player.javaUuid, "xteleport.homes.$n")) return n
        return 0
    }

    override fun location(player: PlayerRef): Location? = online(player)?.location

    // No beds xTeleport can read on Hytale: nothing to stand by.
    override fun bed(player: PlayerRef): Location? = null

    override fun standOn(block: Location): Location? = null

    override fun worlds(): List<WorldRef> = universe()?.worlds?.values.orEmpty().filter { it.isAlive }.map { it.ref }

    override fun world(name: String): WorldInfo? {
        val world = named(name) ?: return null
        return WorldInfo(world.ref, 0, HEIGHT, HEIGHT, false, false, spawn(world), 0.0, 0.0, BORDER)
    }

    // A world by its name; `world`, the name xTeleport's config gives the main world, is Hytale's
    // default world (`default` on a new server) unless there's one called that.
    private fun named(name: String): World? {
        val universe = universe() ?: return null
        val world = universe.getWorld(name) ?: if (name == MAIN) universe.defaultWorld else null
        return world?.takeIf { it.isAlive }
    }

    // The first of the world's spawn points, else above 0, 0 at the bottom, which a teleport to
    // the spawn lifts onto the top block (XTeleportPlugin.standAtSpawn).
    // getSpawnPoints is deprecated for the asynchronous, per-player getSpawnPointAsync; a world's
    // spawn here is read on the spot, for /spawn and /rtp's centre, so the list it still has is used.
    @Suppress("DEPRECATION")
    private fun spawn(world: World): Location {
        val point = try {
            world.worldConfig.spawnProvider?.spawnPoints?.firstOrNull()
        } catch (_: RuntimeException) {
            null
        }
        if (point == null) return Location(world.ref, 0.5, 0.0, 0.5)
        val position = point.position
        val rotation = point.rotation
        return Location(world.ref, position.x, position.y, position.z, degrees(rotation.yaw()), degrees(rotation.pitch()))
    }

    // [chunkX] and [chunkZ] are Minecraft's 16-block chunks; Hytale's sections are loaded by a
    // block in them, whatever their size, from the bottom to the top of the column.
    override fun loadChunk(world: WorldRef, chunkX: Int, chunkZ: Int, generate: Boolean): Pending<Boolean> {
        val w = universe()?.world(world)?.takeIf { it.isAlive } ?: return pendingOf(false)
        val x = chunkX * 16
        val z = chunkZ * 16
        val store = w.chunkStore
        val done = newPending<Boolean>()
        w.execute {
            try {
                if (!generate) {
                    done.resolve(SectionReader(store).hasStorageInMemory(x, 0, z))
                    return@execute
                }
                val sections = (0 until HEIGHT step SECTION).map { y -> store.getChunkSectionReferenceAtBlockAsync(x, y, z) }
                CompletableFuture.allOf(*sections.toTypedArray()).whenComplete { _, error -> done.resolve(error == null) }
            } catch (e: RuntimeException) {
                platform.log.warn("Couldn't load the chunk at $x, $z in ${w.name}: $e")
                done.resolve(false)
            }
        }
        return done
    }

    override fun blocks(world: WorldRef): Blocks? {
        val w = universe()?.world(world)?.takeIf { it.isAlive } ?: return null
        return WorldBlocks(SectionReader(w.chunkStore))
    }

    private class WorldBlocks(private val reader: SectionReader) : Blocks {
        override fun kind(x: Int, y: Int, z: Int): Int {
            if (y < 0 || y >= HEIGHT) return BlockKind.AIR
            val fluid = reader.getFluidId(x, y, z).takeIf { it != 0 }?.let { Fluid.getAssetMap().getAsset(it) }
            val block = BlockType.getAssetMap().getAsset(reader.getBlock(x, y, z))
            return kindOf(block?.material == BlockMaterial.Solid, block?.damageToEntities ?: 0, fluid?.id, fluid?.damageToEntities ?: 0)
        }

        override fun highest(x: Int, z: Int): Int {
            for (y in HEIGHT - 1 downTo 0) {
                if (reader.getFluidId(x, y, z) != 0) return y
                if (BlockType.getAssetMap().getAsset(reader.getBlock(x, y, z))?.material == BlockMaterial.Solid) return y
            }
            return Int.MIN_VALUE
        }

        // Hytale's zones and biomes aren't Minecraft's: none of /rtp's biome names match.
        override fun biome(x: Int, y: Int, z: Int): String = ""
    }

    override fun teleport(player: PlayerRef, to: Location, done: (Boolean) -> Unit) {
        platform.scheduler.run(Where.on(player)) {
            val p = online(player)
            val ref = p?.reference
            val world = universe()?.world(to.world)?.takeIf { it.isAlive }
            if (p == null || ref == null || !ref.isValid || world == null) return@run done(false)
            val move = Teleport.createForPlayer(world, Transform(Vector3d(to.x, to.y, to.z), rotation(to.yaw, to.pitch)))
            val moved = CompletableFuture<Void>()
            move.setOnComplete(moved)
            ref.store.addComponent(ref, Teleport.getComponentType(), move)
            // Hytale moves them on its next tick, perhaps into another world: [done] runs on whichever is theirs then.
            moved.whenComplete { _, error -> platform.scheduler.run(Where.on(player)) { done(error == null) } }
        }
    }

    override fun watchPlayers(listener: PlayerEvents): AutoCloseable {
        val joins = platform.events.subscribe(PlayerJoinEvent.TYPE) { listener.joined(it.player, it.name) }
        val quits = platform.events.subscribe(PlayerQuitEvent.TYPE) { listener.quit(it.player) }
        return AutoCloseable {
            joins.cancel()
            quits.cancel()
        }
    }

    // The spawn is a teleport just after they join, as on Fabric, Sponge and Minestom.
    override fun watchSpawn(listener: SpawnEvents): AutoCloseable {
        spawns = listener
        val joins = platform.events.subscribe(PlayerJoinEvent.TYPE) { join ->
            val first = firstJoins.remove(join.player)
            listener.spawnOnJoin(join.player, first)?.let { teleport(join.player, it) {} }
        }
        return AutoCloseable {
            spawns = null
            joins.cancel()
        }
    }

    override fun watchDamage(hurt: (PlayerRef) -> Unit): AutoCloseable {
        damage = hurt
        return AutoCloseable { damage = null }
    }

    override fun watchPvp(hit: (hurt: PlayerRef, by: PlayerRef) -> Unit): AutoCloseable {
        pvp = hit
        return AutoCloseable { pvp = null }
    }

    override fun lowestNumber(player: PlayerRef, prefix: String, candidates: IntArray): Int? {
        if (online(player) == null) return null
        fun has(node: String) = platform.permissions.has(player.javaUuid, node)
        for (n in candidates) if (has("$prefix$n")) return n
        return null
    }

    override fun meta(player: PlayerRef, key: String): String? = platform.meta.value(player, key)

    // No combat mod or plugin here has an API to ask: an add-on's CombatHook, or the own tag (combat.own-tag).
    override fun combatPlugins(): List<String> = emptyList()

    override fun inCombat(player: PlayerRef): Boolean = false

    // No boss bars a plugin can show on Hytale: the countdown stays as it is (none, with no action bar).
    override fun bossBar(player: PlayerRef, title: Component, progress: Float, color: BarColor, style: BarStyle): TeleportServer.Bar? = null

    // xMoney's API, found as a cost is first needed: xMoney is an optional dependency in the
    // manifest, so Hytale lets xTeleport reach its classes.
    @Volatile
    private var economy: XMoneyEconomy? = null

    override fun economy(): Economy? = economy ?: XMoneyEconomy.find(HytaleTeleportServer::class.java.classLoader)?.also { economy = it }

    internal companion object {
        /** No action bar, chunks through the world's own store, spawn as a teleport after joining. */
        val FEATURES: Features = Features(actionBar = false, loading = "through the world's chunk store, read on the world's thread", spawnOnJoin = false, bossBar = false)

        /** The main world's name in xTeleport's config, as Bukkit's is. */
        const val MAIN: String = "world"

        /** Hytale's worlds: 320 blocks high, from 0. */
        const val HEIGHT: Int = 320

        // Sections are loaded by a block in each, this far apart: Hytale's are 32 high.
        private const val SECTION: Int = 32

        /** No border a plugin reads: /rtp's own radius is the limit. */
        const val BORDER: Double = 60_000_000.0

        // The xteleport.homes.<n> asked about, highest first.
        val NUMBERS: IntArray = (listOf(1000, 500, 250, 200, 150, 100, 75, 50) + (40 downTo 1)).toIntArray()

        /** A block's [BlockKind]: solid ones are full (Hytale says nothing finer), damage hurts, a fluid is liquid, and water or lava by its id. */
        fun kindOf(solid: Boolean, damage: Int, fluid: String?, fluidDamage: Int): Int {
            var kind = BlockKind.AIR
            if (solid) kind = kind or BlockKind.SOLID or BlockKind.FULL
            if (damage > 0) kind = kind or BlockKind.HURTS
            if (fluid != null) {
                kind = kind or BlockKind.LIQUID
                if (fluid.contains("water", ignoreCase = true)) kind = kind or BlockKind.WATER
                if (fluidDamage > 0 || fluid.contains("lava", ignoreCase = true)) kind = kind or BlockKind.HURTS
            }
            return kind
        }

        /** The core's degrees as Hytale's radians, which go pitch, yaw, roll. */
        fun rotation(yaw: Float, pitch: Float): Rotation3f = Rotation3f(Math.toRadians(pitch.toDouble()).toFloat(), Math.toRadians(yaw.toDouble()).toFloat(), 0f)

        fun degrees(radians: Float): Float = Math.toDegrees(radians.toDouble()).toFloat()
    }
}
