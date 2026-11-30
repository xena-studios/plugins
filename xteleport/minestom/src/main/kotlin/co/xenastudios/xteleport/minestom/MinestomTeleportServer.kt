package co.xenastudios.xteleport.minestom

import co.xenastudios.core.api.Location
import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.WorldRef
import co.xenastudios.core.api.newPending
import co.xenastudios.core.api.pendingOf
import co.xenastudios.core.api.resolve
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.minestom.MinestomPlatform
import co.xenastudios.core.minestom.MinestomRenderer
import co.xenastudios.core.minestom.MinestomWorlds
import co.xenastudios.core.minestom.PlayerJoinEvent
import co.xenastudios.core.minestom.PlayerQuitEvent
import co.xenastudios.core.minestom.location
import co.xenastudios.core.minestom.onlinePlayer
import co.xenastudios.core.minestom.onlinePlayers
import co.xenastudios.core.minestom.ref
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
import net.minestom.server.MinecraftServer
import net.minestom.server.coordinate.Pos
import net.minestom.server.entity.Player
import net.minestom.server.event.entity.EntityDamageEvent
import net.minestom.server.event.player.AsyncPlayerConfigurationEvent
import net.minestom.server.event.player.PlayerRespawnEvent
import net.minestom.server.instance.Chunk
import net.minestom.server.instance.Instance
import net.minestom.server.instance.block.Block
import net.minestom.server.instance.block.BlockFace
import net.minestom.server.thread.MinestomThread
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.Volatile
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * What xTeleport does on a Minestom server, through Minestom's own API. Worlds are the program's
 * instances ([MinestomWorlds]), and their blocks whatever the program generates: `/rtp` loads a
 * candidate's chunk through the instance (generating it with the instance's generator, or with
 * `only-generated` only from its chunk loader) and reads the column on the server thread, with
 * Minestom's block registry telling solid, liquid and full blocks apart. A chunk `/rtp` loaded is
 * unloaded again a minute later if nobody is near it, since Minestom keeps a chunk until told.
 *
 * Minestom has no beds or respawn anchors of its own (no vanilla mechanics), so a home's bed
 * import and `bed` spawns find none, and no first-join record: a first join is a player the
 * family's cache has never seen. An instance has no spawn point of its own either: its spawn is
 * where the program respawns its players (`Player.getRespawnPoint`), else above 0, 0.
 */
internal class MinestomTeleportServer(private val platform: MinestomPlatform) : TeleportServer {

    override val features: Features = Features(actionBar = true, loading = "through the instance's own chunk loading, read on the server thread", spawnOnJoin = false, bossBar = true)

    @Volatile
    private var damage: ((PlayerRef) -> Unit)? = null

    @Volatile
    private var pvp: ((PlayerRef, PlayerRef) -> Unit)? = null

    @Volatile
    private var spawns: SpawnEvents? = null

    // Players joining for the first time, as their configuration began: the family's cache had never seen them.
    private val firstJoins = ConcurrentHashMap.newKeySet<PlayerRef>()

    init {
        // Registered once on the plugin's event node, doing nothing while no one listens.
        platform.listen(EntityDamageEvent::class.java) { event ->
            val entity = event.entity as? Player ?: return@listen
            damage?.invoke(entity.ref)
            // The player who hurt them: an arrow's shooter is its attacker.
            val by = event.damage.attacker
            val hit = pvp
            if (hit != null && by is Player) hit(entity.ref, by.ref)
        }
        platform.listen(AsyncPlayerConfigurationEvent::class.java) { event ->
            if (!event.isFirstConfig) return@listen
            val ref = event.player.ref
            if (platform.family.players[ref] == null) firstJoins.add(ref)
        }
        platform.listen(PlayerRespawnEvent::class.java) { event ->
            val listener = spawns ?: return@listen
            val player = event.player
            val ref = player.ref
            val to = listener.respawn(ref) ?: return@listen
            val instance = MinestomWorlds.find(to.world) ?: return@listen
            // In the same instance, where they respawn; in another, once they're back.
            if (instance === player.instance) {
                event.respawnPosition = Pos(to.x, to.y, to.z, to.yaw, to.pitch)
            } else {
                platform.scheduler.run(Where.Global) { teleport(ref, to) {} }
            }
        }
        platform.events.subscribe(PlayerQuitEvent.TYPE) { firstJoins.remove(it.player) }
    }

    override fun isOnline(player: PlayerRef): Boolean = onlinePlayer(player) != null

    override fun name(player: PlayerRef): String? = onlinePlayer(player)?.username

    override fun online(): List<PlayerRef> = onlinePlayers().map { it.ref }

    override fun send(player: PlayerRef, message: Component) {
        platform.delivery.deliver(player, MinestomRenderer.draw(message))
    }

    override fun actionBar(player: PlayerRef, message: Component) {
        onlinePlayer(player)?.sendActionBar(MinestomRenderer.draw(message))
    }

    override fun hasPermission(player: PlayerRef, node: String): Boolean = onlinePlayer(player)?.let { platform.permissions.has(it, node) } ?: false

    override fun homeNumbers(player: PlayerRef): Int {
        val p = onlinePlayer(player) ?: return 0
        for (n in NUMBERS) if (platform.permissions.has(p, "xteleport.homes.$n")) return n
        return 0
    }

    override fun location(player: PlayerRef): Location? = onlinePlayer(player)?.location

    // No beds or respawn anchors on Minestom: nothing to stand on.
    override fun bed(player: PlayerRef): Location? = null

    override fun standOn(block: Location): Location? = null

    private fun instances(): Collection<Instance> = if (MinecraftServer.process() == null) emptyList() else MinecraftServer.getInstanceManager().instances

    override fun worlds(): List<WorldRef> = instances().map { it.ref }

    override fun world(name: String): WorldInfo? {
        val instance = instances().firstOrNull { it.ref.name == name } ?: return null
        val dimension = instance.cachedDimensionType
        val min = dimension.minY()
        val max = min + dimension.height()
        val border = instance.worldBorder
        return WorldInfo(
            instance.ref, min, max, minOf(max, min + dimension.logicalHeight()), dimension.hasCeiling(),
            instance.dimensionType.key().asString() == "minecraft:the_end",
            spawn(instance, min), border.centerX(), border.centerZ(), border.diameter(),
        )
    }

    // Where the program respawns the instance's players, else 0, 0 at the bottom, which a teleport
    // to the spawn lifts onto the top block (XTeleportPlugin.standAtSpawn).
    private fun spawn(instance: Instance, min: Int): Location {
        val point = instance.players.firstOrNull()?.respawnPoint
        return if (point != null) {
            Location(instance.ref, point.x(), point.y(), point.z(), point.yaw(), point.pitch())
        } else {
            Location(instance.ref, 0.5, min.toDouble(), 0.5)
        }
    }

    override fun loadChunk(world: WorldRef, chunkX: Int, chunkZ: Int, generate: Boolean): Pending<Boolean> {
        val instance = MinestomWorlds.find(world) ?: return pendingOf(false)
        if (instance.isChunkLoaded(chunkX, chunkZ)) return pendingOf(true)
        val done = newPending<Boolean>()
        // Generated by the instance's generator; without, only a chunk its loader has.
        val loading = if (generate) instance.loadChunk(chunkX, chunkZ) else instance.loadOptionalChunk(chunkX, chunkZ)
        loading.whenComplete { chunk, error ->
            val loaded = error == null && chunk != null
            if (loaded) platform.scheduler.run(Where.Global, UNLOAD_AFTER) { unloadIfUnseen(instance, chunk) }
            done.resolve(loaded)
        }
        return done
    }

    // Minestom keeps a chunk until it's told: one /rtp loaded and no player came near goes again.
    private fun unloadIfUnseen(instance: Instance, chunk: Chunk) {
        if (!chunk.isLoaded || chunk.viewers.isNotEmpty()) return
        if (instance.players.any { it.chunk === chunk }) return
        instance.unloadChunk(chunk)
    }

    override fun blocks(world: WorldRef): Blocks? {
        val instance = MinestomWorlds.find(world) ?: return null
        return InstanceBlocks(instance)
    }

    private inner class InstanceBlocks(private val instance: Instance) : Blocks {
        private val dimension = instance.cachedDimensionType

        override fun kind(x: Int, y: Int, z: Int): Int {
            val block = instance.getBlock(x, y, z)
            if (block.registry()?.isAir != false) return BlockKind.AIR
            var kind = kinds.of(block)
            if (block.getProperty("waterlogged") == "true") kind = kind or BlockKind.WATER
            return kind
        }

        // The highest block that stops movement, as vanilla's MOTION_BLOCKING heightmap has it: solid or a liquid.
        override fun highest(x: Int, z: Int): Int {
            val min = dimension.minY()
            for (y in min + dimension.height() - 1 downTo min) {
                val entry = instance.getBlock(x, y, z).registry() ?: continue
                if (entry.isSolid || entry.isLiquid) return y
            }
            return Int.MIN_VALUE
        }

        override fun biome(x: Int, y: Int, z: Int): String = instance.getBiome(x, y, z).key().value()
    }

    private val kinds = Kinds()

    override fun teleport(player: PlayerRef, to: Location, done: (Boolean) -> Unit) {
        val p = onlinePlayer(player) ?: return done(false)
        val instance = MinestomWorlds.find(to.world) ?: return done(false)
        val pos = Pos(to.x, to.y, to.z, to.yaw, to.pitch)
        val moving = if (p.instance === instance) p.teleport(pos) else p.setInstance(instance, pos)
        moving.whenComplete { _, error ->
            // On the server's thread, where the player is.
            if (Thread.currentThread() is MinestomThread) done(error == null) else platform.scheduler.run(Where.Global) { done(error == null) }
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

    // The spawn is a teleport just after they join, as on Fabric and Sponge.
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
        val p = onlinePlayer(player) ?: return null
        fun has(node: String) = platform.permissions.has(p, node)
        for (n in candidates) if (has("$prefix$n")) return n
        return null
    }

    override fun meta(player: PlayerRef, key: String): String? = platform.meta.value(player, key)

    // No combat mod or plugin here has an API to ask: an add-on's CombatHook, or the own tag (combat.own-tag).
    override fun combatPlugins(): List<String> = emptyList()

    override fun inCombat(player: PlayerRef): Boolean = false

    override fun bossBar(player: PlayerRef, title: Component, progress: Float, color: BarColor, style: BarStyle): TeleportServer.Bar? {
        val p = onlinePlayer(player) ?: return null
        val bar = net.kyori.adventure.bossbar.BossBar.bossBar(
            MinestomRenderer.draw(title), progress.coerceIn(0f, 1f),
            net.kyori.adventure.bossbar.BossBar.Color.valueOf(color.name), net.kyori.adventure.bossbar.BossBar.Overlay.valueOf(style.name),
        )
        p.showBossBar(bar)
        return object : TeleportServer.Bar {
            override fun update(title: Component?, progress: Float) {
                title?.let { bar.name(MinestomRenderer.draw(it)) }
                bar.progress(progress.coerceIn(0f, 1f))
            }

            override fun hide() {
                onlinePlayer(player)?.hideBossBar(bar)
            }
        }
    }

    // xMoney's API, found as a cost is first needed: every library is on the program's class path.
    @Volatile
    private var economy: XMoneyEconomy? = null

    override fun economy(): Economy? = economy ?: XMoneyEconomy.find(MinestomTeleportServer::class.java.classLoader)?.also { economy = it }

    /** Each block's [BlockKind] but waterlogging, worked out once per block id from its name and Minestom's registry. */
    private class Kinds {
        private val known = ConcurrentHashMap<Int, Int>()

        fun of(block: Block): Int = known.getOrPut(block.id()) { work(block) }

        private fun work(block: Block): Int {
            val id = block.name().removePrefix("minecraft:")
            val entry = block.registry()
            var kind = 0
            if (entry?.isSolid == true) kind = kind or BlockKind.SOLID
            if (entry != null && BlockFace.entries.all { entry.collisionShape().isFaceFull(it) }) kind = kind or BlockKind.FULL
            if (id == "lava") kind = kind or BlockKind.HURTS or BlockKind.LIQUID
            if (id == "water") kind = kind or BlockKind.WATER or BlockKind.LIQUID
            if (id in UNDERWATER) kind = kind or BlockKind.WATER
            if (id in HURTS) kind = kind or BlockKind.HURTS
            if (id in CLIMBABLE) kind = kind or BlockKind.CLIMBABLE
            if (id.endsWith("_leaves")) kind = kind or BlockKind.LEAVES
            if (id == "bedrock") kind = kind or BlockKind.BEDROCK
            if (id == "soul_sand" || id == "mud") kind = kind or BlockKind.SHORT
            if (id == "farmland" || id == "dirt_path") kind = kind or BlockKind.SHORTER
            return kind
        }
    }

    private companion object {
        // The xteleport.homes.<n> asked about, highest first.
        val NUMBERS: IntArray = (listOf(1000, 500, 250, 200, 150, 100, 75, 50) + (40 downTo 1)).toIntArray()

        // A minute: long enough for the player /rtp found it for to arrive.
        val UNLOAD_AFTER: Duration = 1.minutes

        val HURTS = setOf("fire", "soul_fire", "magma_block", "campfire", "soul_campfire", "cactus", "sweet_berry_bush", "wither_rose", "powder_snow", "pointed_dripstone", "lava")
        val UNDERWATER = setOf("bubble_column", "kelp", "kelp_plant", "seagrass", "tall_seagrass")
        val CLIMBABLE = setOf("ladder", "vine", "scaffolding", "weeping_vines", "weeping_vines_plant", "twisting_vines", "twisting_vines_plant", "cave_vines", "cave_vines_plant")
    }
}
