package co.xenastudios.xstats.sponge

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.jvm.text.AdventureRenderer
import co.xenastudios.core.sponge.SpongePlatform
import co.xenastudios.xstats.BoardHost
import co.xenastudios.xstats.store.Store
import org.spongepowered.api.ResourceKey
import org.spongepowered.api.Sponge
import org.spongepowered.api.data.Key
import org.spongepowered.api.data.Keys
import org.spongepowered.api.data.value.Value
import org.spongepowered.api.entity.Entity
import org.spongepowered.api.entity.EntityType
import org.spongepowered.api.event.Event
import org.spongepowered.api.event.world.chunk.ChunkEvent
import org.spongepowered.api.registry.RegistryTypes
import org.spongepowered.api.util.AABB
import org.spongepowered.api.world.server.ServerWorld
import org.spongepowered.math.vector.Vector3d
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.floor
import kotlin.uuid.toJavaUuid
import net.kyori.adventure.text.Component as AdventureComponent

/**
 * Leaderboards in the world on Sponge, as Minecraft's text displays, no hologram plugin: Fabric's
 * boards ([co.xenastudios.xstats.fabric]) through SpongeAPI. Text displays came with Minecraft
 * 1.19.4, so they're SpongeAPI 17 on: [make] gives none on an older server (1.16.5), where
 * `/xstats board` says boards need a newer one, as on Bukkit before 1.19.4. Everything here is
 * looked up by name, since the jar is compiled against API 8: the entity type from the registry
 * (`minecraft:text_display`), the billboard key and its value, and the entities' chunk-load event.
 *
 * Minecraft saves entities with their chunk, so each board's display carries its id in its hidden
 * custom name, `xstats-board:<id>`: one is reused as its chunk's entities load again, and one whose
 * board is gone (removed while its chunk was unloaded) is removed as they load. Its text is the
 * display's `DISPLAY_NAME`, which SpongeAPI maps to the text it shows. All of it on the server thread.
 *
 * A chunk's saved entities are taken from the load event's own chunk ([held]): Sponge fires it
 * before they're in the world's lookups, which for a few ticks don't find them (a lookup then made a
 * second display after a restart). For the same reason nothing is spawned in a chunk whose entities
 * haven't loaded yet ([entitiesLoaded]): its load event will place the board.
 */
internal class SpongeBoards private constructor(
    private val platform: SpongePlatform,
    private val type: EntityType<*>,
    private val entitiesLoad: Class<out Event>?,
) : BoardHost {
    @Volatile
    private var rows: List<Store.BoardRow> = emptyList()

    @Volatile
    private var known = false

    private var registered = false

    private val texts = ConcurrentHashMap<Int, AdventureComponent>()

    private val waiting = ConcurrentHashMap.newKeySet<Int>()

    // Each board's display as its chunk's entities loaded, before the world's lookups find it.
    private val held = ConcurrentHashMap<Int, Entity>()

    override fun spot(player: PlayerRef): Store.BoardRow? {
        if (!Sponge.isServerAvailable()) return null
        val online = Sponge.server().player(player.uuid.toJavaUuid()).orElse(null) ?: return null
        val at = online.blockPosition()
        return Store.BoardRow(0, name(online.world().key()), at.x() + 0.5, at.y() + 2.5, at.z() + 0.5, 0f, "", "")
    }

    override fun hasWorld(world: String): Boolean = world(world) != null

    override fun show(row: Store.BoardRow, text: Component) {
        texts[row.id] = AdventureRenderer.draw(text)
        if (!waiting.add(row.id)) return
        platform.scheduler.run(Where.Global) {
            waiting.remove(row.id)
            place(row)
        }
    }

    private fun place(row: Store.BoardRow) {
        val world = world(row.world) ?: return
        if (!world.isChunkLoaded(floor(row.x).toInt() shr 4, 0, floor(row.z).toInt() shr 4, false)) return
        val text = texts[row.id] ?: return
        val found = (listOfNotNull(held[row.id]?.takeUnless { it.isRemoved }) + displays(world, row)).distinct()
        if (found.isEmpty()) {
            // Its chunk's saved entities (this board's display among them) are still to come.
            if (!entitiesLoaded(world, floor(row.x).toInt() shr 4, floor(row.z).toInt() shr 4)) return
            val display = world.createEntity(type, Vector3d(row.x, row.y, row.z))
            display.offer(Keys.CUSTOM_NAME, AdventureComponent.text(PREFIX + row.id))
            display.offer(Keys.IS_CUSTOM_NAME_VISIBLE, false)
            Billboard.vertical(display)
            display.offer(Keys.DISPLAY_NAME, text)
            world.spawnEntity(display)
            held[row.id] = display
            return
        }
        found[0].offer(Keys.DISPLAY_NAME, text)
        held[row.id] = found[0]
        // A second one, as from a crash before a removal was saved: only one stays.
        for (extra in found.drop(1)) extra.remove()
    }

    override fun remove(row: Store.BoardRow) {
        texts.remove(row.id)
        platform.scheduler.run(Where.Global) {
            held.remove(row.id)?.remove()
            val world = world(row.world) ?: return@run
            for (display in displays(world, row)) display.remove()
        }
    }

    private fun displays(world: ServerWorld, row: Store.BoardRow): List<Entity> {
        val box = AABB.of(Vector3d(row.x - 0.5, row.y - 0.5, row.z - 0.5), Vector3d(row.x + 0.5, row.y + 0.5, row.z + 0.5))
        return world.entities(box) { it.type() == type && board(it) == row.id }.toList()
    }

    @Synchronized
    override fun listen(rows: List<Store.BoardRow>) {
        this.rows = rows
        val first = !known
        known = true
        if (!registered && rows.isNotEmpty() && entitiesLoad != null) {
            // Sponge can't take a listener back: once registered, it does nothing without boards.
            registered = true
            platform.listen(entitiesLoad) { event -> loaded(event as ChunkEvent.WorldScoped) }
        }
        // Displays loaded before the boards were read (the spawn chunks): any whose board is gone.
        if (first) {
            platform.scheduler.run(Where.Global) {
                if (!Sponge.isServerAvailable()) return@run
                for (world in Sponge.server().worldManager().worlds()) {
                    for (entity in world.entities()) if (entity.type() == type) orphan(entity)
                }
            }
        }
    }

    // A chunk's entities loaded: its boards' displays are shown again, orphans removed, next tick.
    // The displays come from the event's chunk, which has them before the world's lookups do.
    private fun loaded(event: ChunkEvent.WorldScoped) {
        val rows = rows
        if (rows.isEmpty()) return
        val key = event.worldKey()
        val chunk = event.chunkPosition()
        val loaded = loadedEntities(event).filter { it.type() == type }
        platform.scheduler.run(Where.Global) {
            Sponge.server().worldManager().world(key).orElse(null) ?: return@run
            for (entity in loaded) {
                if (entity.isRemoved || orphan(entity)) continue
                val id = board(entity) ?: continue
                val before = held.put(id, entity)
                // A second one, as from a crash before a removal was saved: only one stays.
                if (before != null && before !== entity && !before.isRemoved) entity.remove().also { held[id] = before }
            }
            val name = name(key)
            for (row in rows) {
                if (full(row.world) == full(name) && floor(row.x).toInt() shr 4 == chunk.x() && floor(row.z).toInt() shr 4 == chunk.z()) place(row)
            }
        }
    }

    // Removes [display] if its board is gone, and says so.
    private fun orphan(display: Entity): Boolean {
        val id = board(display) ?: return false
        if (!known || rows.any { it.id == id }) return false
        display.remove()
        held.remove(id, display)
        return true
    }

    /** What the load event's chunk holds (`ChunkEvent.Entities.Load.chunk()`, API 17, by name). */
    private fun loadedEntities(event: ChunkEvent.WorldScoped): List<Entity> = try {
        val chunk = event.javaClass.getMethod("chunk").invoke(event) as org.spongepowered.api.world.volume.entity.EntityVolume
        chunk.entities().toList()
    } catch (e: ReflectiveOperationException) {
        emptyList()
    }

    /**
     * Whether the chunk at [chunkX], [chunkZ] has its saved entities loaded: Minecraft's own
     * `ServerLevel.areEntitiesLoaded`, which Sponge's world is, by name (Mojang's on every line).
     * True when it can't be asked, as before.
     */
    private fun entitiesLoaded(world: ServerWorld, chunkX: Int, chunkZ: Int): Boolean {
        val method = areEntitiesLoaded ?: try {
            world.javaClass.getMethod("areEntitiesLoaded", Long::class.javaPrimitiveType).also { areEntitiesLoaded = it }
        } catch (e: ReflectiveOperationException) {
            return true
        }
        return try {
            method.invoke(world, (chunkX.toLong() and 0xFFFFFFFFL) or ((chunkZ.toLong() and 0xFFFFFFFFL) shl 32)) as Boolean
        } catch (e: ReflectiveOperationException) {
            true
        }
    }

    @Volatile
    private var areEntitiesLoaded: java.lang.reflect.Method? = null

    private fun board(entity: Entity): Int? {
        val name = entity.get(Keys.CUSTOM_NAME).orElse(null)?.let(::plain) ?: return null
        return if (name.startsWith(PREFIX)) name.substring(PREFIX.length).toIntOrNull() else null
    }

    private fun plain(text: AdventureComponent): String = co.xenastudios.core.sponge.SpongeText.plain(text)

    /** The world a board names: its id, or `overworld` for `minecraft:overworld`. */
    private fun world(world: String): ServerWorld? {
        if (!Sponge.isServerAvailable()) return null
        val key = try {
            ResourceKey.resolve(full(world))
        } catch (e: RuntimeException) {
            return null
        }
        return Sponge.server().worldManager().world(key).orElse(null)
    }

    private fun full(world: String): String = if (':' in world) world else "minecraft:$world"

    /**
     * The billboard: `Keys.BILLBOARD_TYPE` set to `BillboardTypes.VERTICAL` (it turns to face whoever
     * looks, upright), both from API 17 and read by name.
     */
    private object Billboard {
        @Suppress("UNCHECKED_CAST")
        private val key: Key<Value<Any>>? = try {
            Keys::class.java.getField("BILLBOARD_TYPE").get(null) as Key<Value<Any>>
        } catch (e: ReflectiveOperationException) {
            null
        }

        private val vertical: Any? = try {
            val reference = Class.forName("org.spongepowered.api.entity.display.BillboardTypes", false, Billboard::class.java.classLoader).getField("VERTICAL").get(null)
            reference.javaClass.getMethod("get").invoke(reference)
        } catch (e: ReflectiveOperationException) {
            null
        }

        fun vertical(entity: Entity) {
            if (key != null && vertical != null) entity.offer(key, vertical)
        }
    }

    companion object {
        const val PREFIX = "xstats-board:"

        /** What a board stores for [world]: Minecraft's own by the path of their id, which can be typed. */
        fun name(world: ResourceKey): String = world.formatted().removePrefix("minecraft:")

        /** Boards, where the server has text displays (API 17 on); `null` on an older one. */
        fun make(platform: SpongePlatform): SpongeBoards? {
            val type = try {
                RegistryTypes.ENTITY_TYPE.get().findValue<EntityType<*>>(ResourceKey.minecraft("text_display")).orElse(null)
            } catch (e: RuntimeException) {
                null
            } ?: return null
            @Suppress("UNCHECKED_CAST")
            val entitiesLoad = try {
                Class.forName("org.spongepowered.api.event.world.chunk.ChunkEvent\$Entities\$Load", false, SpongeBoards::class.java.classLoader) as Class<out Event>
            } catch (e: ClassNotFoundException) {
                null
            }
            return SpongeBoards(platform, type, entitiesLoad)
        }
    }
}
