package co.xenastudios.xteleport.sponge

import co.xenastudios.core.api.Location
import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.WorldRef
import co.xenastudios.core.api.newPending
import co.xenastudios.core.api.resolve
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.jvm.text.AdventureRenderer
import co.xenastudios.core.sponge.PlayerJoinEvent
import co.xenastudios.core.sponge.PlayerQuitEvent
import co.xenastudios.core.sponge.SpongePlatform
import co.xenastudios.core.sponge.location
import co.xenastudios.core.sponge.player
import co.xenastudios.core.sponge.ref
import co.xenastudios.core.sponge.world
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
import org.spongepowered.api.Sponge
import org.spongepowered.api.block.BlockState
import org.spongepowered.api.block.BlockType
import org.spongepowered.api.data.Keys
import org.spongepowered.api.entity.Entity
import org.spongepowered.api.entity.living.player.server.ServerPlayer
import org.spongepowered.api.event.Event
import org.spongepowered.api.event.entity.DamageEntityEvent
import org.spongepowered.api.event.entity.living.player.RespawnPlayerEvent
import org.spongepowered.api.registry.RegistryTypes
import org.spongepowered.api.world.HeightTypes
import org.spongepowered.api.world.server.ServerLocation
import org.spongepowered.api.world.server.ServerWorld
import org.spongepowered.math.vector.Vector3d
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType
import java.time.Duration
import java.time.Instant
import java.util.IdentityHashMap
import kotlin.concurrent.Volatile

/**
 * What xTeleport does on a Sponge server, through SpongeAPI, one jar for API 8 on. Everything runs
 * on the server thread, Sponge's only one; SpongeAPI loads and generates a chunk only on it, so
 * `/rtp` loads one candidate a tick, as on Spigot. Worlds are dimensions, as on Fabric:
 * `minecraft:overworld`, with the Bukkit names `world`, `world_nether` and `world_the_end` for the
 * vanilla three. Blocks are told apart by their ids (SpongeAPI's block constants moved between
 * lines: `grass_path` became `dirt_path`) and SpongeAPI's solid and full-block keys.
 *
 * A player hurt is heard through `DamageEntityEvent` on API 8, `DamageEntityEvent.Pre` from 17
 * (found by name, as platform-sponge finds `Leave`), and `RegistryTypes.BIOME` is read by reflection.
 */
internal class SpongeTeleportServer(private val platform: SpongePlatform) : TeleportServer {

    override val features: Features = Features(actionBar = true, loading = "on the server thread, one chunk a tick (SpongeAPI loads chunks only there)", spawnOnJoin = false, bossBar = true)

    @Volatile
    private var damage: ((PlayerRef) -> Unit)? = null

    @Volatile
    private var pvp: ((PlayerRef, PlayerRef) -> Unit)? = null

    @Volatile
    private var spawns: SpawnEvents? = null

    init {
        // Sponge's listeners can't be taken back one by one: registered once, doing nothing while
        // no one listens ([watchDamage], [watchSpawn]).
        val hurt = Damage.type
        if (hurt == null) {
            platform.listen(DamageEntityEvent::class.java) { event -> hurt(event.entity(), event) }
        } else {
            platform.listen(hurt) { event -> hurt(Damage.entity(event), event) }
        }
        platform.listen(RespawnPlayerEvent.Recreate::class.java) { event ->
            val listener = spawns ?: return@listen
            // Deaths only, without a bed or anchor: leaving the End goes where the game sends it.
            if (!event.isDeath) return@listen
            val player = event.recreatedPlayer()
            if (respawnPoint(player) != null) return@listen
            val ref = player.ref
            // Once the new player is in the world, as Fabric's respawn callback is after it.
            platform.scheduler.run(Where.Global) { listener.respawn(ref)?.let { teleport(ref, it) {} } }
        }
    }

    private fun hurt(entity: Entity?, event: Event) {
        if (entity !is ServerPlayer) return
        damage?.invoke(entity.ref)
        val hit = pvp ?: return
        Damage.attacker(event)?.let { hit(entity.ref, it.ref) }
    }

    private fun player(ref: PlayerRef): ServerPlayer? = if (Sponge.isServerAvailable()) Sponge.server().player(ref) else null

    override fun isOnline(player: PlayerRef): Boolean = player(player) != null

    override fun name(player: PlayerRef): String? = player(player)?.name()

    override fun online(): List<PlayerRef> = if (Sponge.isServerAvailable()) Sponge.server().onlinePlayers().map { it.ref } else emptyList()

    override fun send(player: PlayerRef, message: Component) {
        platform.delivery.deliver(player, AdventureRenderer.draw(message))
    }

    override fun actionBar(player: PlayerRef, message: Component) {
        val text = AdventureRenderer.draw(message)
        platform.scheduler.run(Where.Global) { player(player)?.sendActionBar(text) }
    }

    override fun hasPermission(player: PlayerRef, node: String): Boolean {
        val p = player(player) ?: return false
        return platform.permissions.has(p, node)
    }

    override fun homeNumbers(player: PlayerRef): Int {
        val p = player(player) ?: return 0
        for (n in NUMBERS) if (platform.permissions.has(p, "xteleport.homes.$n")) return n
        return 0
    }

    override fun location(player: PlayerRef): Location? = player(player)?.location

    override fun bed(player: PlayerRef): Location? {
        val p = player(player) ?: return null
        val (world, position) = respawnPoint(p) ?: return null
        val loaded = Sponge.server().worldManager().worlds().firstOrNull { it.key().formatted() == world } ?: return null
        return Location(loaded.ref, position.x(), position.y(), position.z())
    }

    // Where the player set their bed or anchor, without loading its chunk.
    private fun respawnPoint(p: ServerPlayer): Pair<String, Vector3d>? {
        val points = p.get(Keys.RESPAWN_LOCATIONS).orElse(null) ?: return null
        val entry = points.entries.firstOrNull() ?: return null
        return entry.key.formatted() to entry.value.position()
    }

    override fun standOn(block: Location): Location? {
        val world = Sponge.server().world(block.world) ?: return null
        val id = id(world.block(block.blockX, block.blockY, block.blockZ).type())
        val bed = id.endsWith("_bed")
        if (!bed && id != "minecraft:respawn_anchor") return null
        // A bed is just over half a block high; an anchor is a full block.
        return Location(block.world, block.blockX + 0.5, block.blockY + if (bed) 0.5625 else 1.0, block.blockZ + 0.5)
    }

    override fun worlds(): List<WorldRef> = if (Sponge.isServerAvailable()) Sponge.server().worldManager().worlds().map { it.ref } else emptyList()

    private fun level(name: String): ServerWorld? {
        if (!Sponge.isServerAvailable()) return null
        val id = ALIASES[name] ?: if (':' in name) name else "minecraft:$name"
        return Sponge.server().worldManager().worlds().firstOrNull { it.key().formatted() == id }
    }

    override fun world(name: String): WorldInfo? {
        val world = level(name) ?: return null
        val type = world.worldType()
        val min = world.min().y()
        val max = world.max().y() + 1
        val spawn = world.properties().spawnPosition()
        // The world's own border (its properties' reads a key API 17 doesn't fill).
        val border = world.border()
        val center = border.center()
        return WorldInfo(
            world.ref, min, max, minOf(max, min + type.logicalHeight()), type.hasCeiling(), world.key().formatted() == "minecraft:the_end",
            Location(world.ref, spawn.x() + 0.5, spawn.y().toDouble(), spawn.z() + 0.5), center.x(), center.y(), border.diameter(),
        )
    }

    override fun loadChunk(world: WorldRef, chunkX: Int, chunkZ: Int, generate: Boolean): Pending<Boolean> {
        val done = newPending<Boolean>()
        // On the server thread, the only place SpongeAPI loads a chunk.
        platform.scheduler.run(Where.Global) {
            val loaded = Sponge.server().world(world)
            done.resolve(loaded != null && loaded.loadChunk(chunkX, 0, chunkZ, generate).isPresent)
        }
        return done
    }

    override fun blocks(world: WorldRef): Blocks? {
        val loaded = Sponge.server().world(world) ?: return null
        return WorldBlocks(loaded)
    }

    private inner class WorldBlocks(private val world: ServerWorld) : Blocks {
        private val biomes = world.registry(BIOME)

        override fun kind(x: Int, y: Int, z: Int): Int {
            val state = world.block(x, y, z)
            val type = state.type()
            if (kinds.air(type)) return BlockKind.AIR
            var kind = kinds.of(type, state)
            if (state.get(Keys.IS_FULL_BLOCK).orElse(false)) kind = kind or BlockKind.FULL
            if (state.get(Keys.IS_WATERLOGGED).orElse(false)) kind = kind or BlockKind.WATER
            return kind
        }

        // The heightmap gives the first free block above the highest that stops movement, so one below it.
        override fun highest(x: Int, z: Int): Int {
            val y = world.height(HeightTypes.MOTION_BLOCKING.get(), x, z) - 1
            return if (y < world.min().y() || kinds.air(world.block(x, y, z).type())) Int.MIN_VALUE else y
        }

        override fun biome(x: Int, y: Int, z: Int): String = biomes.valueKey(world.biome(x, y, z)).value()
    }

    private val kinds = Kinds()

    override fun teleport(player: PlayerRef, to: Location, done: (Boolean) -> Unit) {
        val p = player(player) ?: return done(false)
        val world = Sponge.server().world(to.world) ?: return done(false)
        done(p.setLocationAndRotation(ServerLocation.of(world, to.x, to.y, to.z), Vector3d(to.pitch.toDouble(), to.yaw.toDouble(), 0.0)))
    }

    override fun watchPlayers(listener: PlayerEvents): AutoCloseable {
        val joins = platform.events.subscribe(PlayerJoinEvent.TYPE) { listener.joined(it.player, it.name) }
        val quits = platform.events.subscribe(PlayerQuitEvent.TYPE) { listener.quit(it.player) }
        return AutoCloseable {
            joins.cancel()
            quits.cancel()
        }
    }

    // The spawn is a teleport just after they join, as on Fabric.
    override fun watchSpawn(listener: SpawnEvents): AutoCloseable {
        spawns = listener
        val joins = platform.events.subscribe(PlayerJoinEvent.TYPE) { join ->
            val p = player(join.player) ?: return@subscribe
            // A first join: the date Sponge keeps of it is this moment's.
            val first = p.get(Keys.FIRST_DATE_JOINED).map { Duration.between(it, Instant.now()).abs() < FIRST_JOIN }.orElse(false)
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
        val p = player(player) ?: return null
        fun has(node: String) = platform.permissions.has(p, node)
        for (n in candidates) if (has("$prefix$n")) return n
        return null
    }

    override fun meta(player: PlayerRef, key: String): String? = platform.meta.value(player, key)

    // No combat mod or plugin here has an API to ask: an add-on's CombatHook, or the own tag (combat.own-tag).
    override fun combatPlugins(): List<String> = emptyList()

    override fun inCombat(player: PlayerRef): Boolean = false

    override fun bossBar(player: PlayerRef, title: Component, progress: Float, color: BarColor, style: BarStyle): TeleportServer.Bar? {
        val p = player(player) ?: return null
        val bar = net.kyori.adventure.bossbar.BossBar.bossBar(
            AdventureRenderer.draw(title), progress.coerceIn(0f, 1f),
            net.kyori.adventure.bossbar.BossBar.Color.valueOf(color.name), net.kyori.adventure.bossbar.BossBar.Overlay.valueOf(style.name),
        )
        p.showBossBar(bar)
        return object : TeleportServer.Bar {
            override fun update(title: Component?, progress: Float) {
                title?.let { bar.name(AdventureRenderer.draw(it)) }
                bar.progress(progress.coerceIn(0f, 1f))
            }

            override fun hide() {
                platform.scheduler.run(Where.Global) { player(player)?.hideBossBar(bar) }
            }
        }
    }

    // xMoney's API, found as a cost is first needed: Sponge plugins share one class loader.
    @Volatile
    private var economy: XMoneyEconomy? = null

    override fun economy(): Economy? = economy ?: XMoneyEconomy.find(SpongeTeleportServer::class.java.classLoader)?.also { economy = it }

    private fun id(type: BlockType): String = RegistryTypes.BLOCK_TYPE.get().valueKey(type).formatted()

    /** Each block type's [BlockKind], worked out once from its id and SpongeAPI's keys. */
    private inner class Kinds {
        private val known = IdentityHashMap<BlockType, Int>()
        private val airs = IdentityHashMap<BlockType, Boolean>()

        /** Whether [type] is air, any of Minecraft's three. */
        fun air(type: BlockType): Boolean = airs.getOrPut(type) { id(type) in AIR }

        fun of(type: BlockType, state: BlockState): Int {
            known[type]?.let { return it }
            return work(type, state).also { known[type] = it }
        }

        private fun work(type: BlockType, state: BlockState): Int {
            val id = id(type).removePrefix("minecraft:")
            var kind = 0
            if (state.get(Keys.IS_SOLID).orElse(false)) kind = kind or BlockKind.SOLID
            if (id == "lava") kind = kind or BlockKind.HURTS or BlockKind.LIQUID
            if (id == "water") kind = kind or BlockKind.WATER or BlockKind.LIQUID
            if (id in UNDERWATER) kind = kind or BlockKind.WATER
            if (id in HURTS) kind = kind or BlockKind.HURTS
            if (id in CLIMBABLE) kind = kind or BlockKind.CLIMBABLE
            if (id.endsWith("_leaves")) kind = kind or BlockKind.LEAVES
            if (id == "bedrock") kind = kind or BlockKind.BEDROCK
            if (id == "soul_sand" || id == "mud") kind = kind or BlockKind.SHORT
            if (id == "farmland" || id == "dirt_path" || id == "grass_path") kind = kind or BlockKind.SHORTER
            return kind
        }
    }

    /** `DamageEntityEvent.Pre` from API 17, where `DamageEntityEvent` became the parent of `Pre` and `Post`; `null` before. */
    private object Damage {
        @Suppress("UNCHECKED_CAST")
        val type: Class<out Event>? = try {
            Class.forName("org.spongepowered.api.event.entity.DamageEntityEvent\$Pre", false, Damage::class.java.classLoader) as Class<out Event>
        } catch (_: ClassNotFoundException) {
            null
        }

        private val handle: MethodHandle? = type?.let { MethodHandles.publicLookup().findVirtual(it, "entity", MethodType.methodType(Entity::class.java)) }

        fun entity(event: Event): Entity? = handle?.invoke(event) as Entity?

        /**
         * The player who did the damage, an arrow's shooter too: the damage source in the event's
         * cause, read by name, as its methods changed in API 17 (`source()` and `indirectSource()`
         * return an entity before, an Optional after).
         */
        fun attacker(event: Event): ServerPlayer? {
            for (part in event.cause().all()) {
                for (name in SOURCES) {
                    val method = try {
                        part.javaClass.getMethod(name)
                    } catch (_: NoSuchMethodException) {
                        continue
                    }
                    val value = try {
                        method.invoke(part)
                    } catch (_: ReflectiveOperationException) {
                        continue
                    }
                    val entity = if (value is java.util.Optional<*>) value.orElse(null) else value
                    if (entity is ServerPlayer) return entity
                }
            }
            return null
        }

        private val SOURCES = listOf("indirectSource", "source")
    }

    private companion object {
        val ALIASES = mapOf("world" to "minecraft:overworld", "world_nether" to "minecraft:the_nether", "world_the_end" to "minecraft:the_end")

        // The xteleport.homes.<n> asked about, highest first.
        val NUMBERS: IntArray = (listOf(1000, 500, 250, 200, 150, 100, 75, 50) + (40 downTo 1)).toIntArray()

        /**
         * `RegistryTypes.BIOME`, read by reflection: its declared type became a
         * `DefaultedRegistryType` in API 17, so the field API 8's code names isn't there.
         */
        @Suppress("UNCHECKED_CAST")
        val BIOME: org.spongepowered.api.registry.RegistryType<org.spongepowered.api.world.biome.Biome> =
            RegistryTypes::class.java.getField("BIOME").get(null) as org.spongepowered.api.registry.RegistryType<org.spongepowered.api.world.biome.Biome>

        val AIR = setOf("minecraft:air", "minecraft:cave_air", "minecraft:void_air")

        val FIRST_JOIN: Duration = Duration.ofSeconds(10)

        val HURTS = setOf("fire", "soul_fire", "magma_block", "campfire", "soul_campfire", "cactus", "sweet_berry_bush", "wither_rose", "powder_snow", "pointed_dripstone", "lava")
        val UNDERWATER = setOf("bubble_column", "kelp", "kelp_plant", "seagrass", "tall_seagrass")
        val CLIMBABLE = setOf("ladder", "vine", "scaffolding", "weeping_vines", "weeping_vines_plant", "twisting_vines", "twisting_vines_plant", "cave_vines", "cave_vines_plant")
    }
}
