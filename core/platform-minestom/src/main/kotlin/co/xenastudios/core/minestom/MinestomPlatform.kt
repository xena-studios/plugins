package co.xenastudios.core.minestom

import co.xenastudios.core.api.event.Event
import co.xenastudios.core.api.event.EventBus
import co.xenastudios.core.api.event.EventPriority
import co.xenastudios.core.api.event.EventType
import co.xenastudios.core.common.chat.ChatBridge
import co.xenastudios.core.common.command.CommandSource
import co.xenastudios.core.common.event.SimpleEventBus
import co.xenastudios.core.common.family.FamilyBoard
import co.xenastudios.core.common.i18n.LanguageTag
import co.xenastudios.core.common.platform.Capability
import co.xenastudios.core.common.platform.Clock
import co.xenastudios.core.common.platform.Log
import co.xenastudios.core.common.platform.Platform
import co.xenastudios.core.common.platform.SystemClock
import co.xenastudios.core.common.platform.Threading
import co.xenastudios.core.jvm.db.DriverFetcher
import co.xenastudios.core.jvm.db.OnDemandDriverFetcher
import co.xenastudios.core.jvm.i18n.LangFolder
import co.xenastudios.core.jvm.platform.FolderStorage
import co.xenastudios.core.jvm.platform.Slf4jLog
import co.xenastudios.core.jvm.scheduler.TickScheduler
import co.xenastudios.core.loader.LibraryCache
import co.xenastudios.core.loader.Manifest
import co.xenastudios.core.loader.OnDemandLibraries
import net.minestom.server.MinecraftServer
import net.minestom.server.event.EventNode
import net.minestom.server.event.player.PlayerDisconnectEvent
import net.minestom.server.event.player.PlayerSpawnEvent
import net.minestom.server.timer.ExecutionType
import net.minestom.server.timer.Task
import net.minestom.server.timer.TaskSchedule
import org.slf4j.LoggerFactory
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentMap
import java.util.function.Supplier
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid
import kotlin.uuid.toJavaUuid
import net.minestom.server.event.Event as MinestomEvent

/**
 * The core's [Platform] on a Minestom server, made by a plugin's entry (`XUtilitiesMinestom.start()`)
 * in the server's own program, after `MinecraftServer.init()` and usually before
 * `server.start(...)`: Minestom has no plugin loader, so each plugin is a library the program
 * starts in a line, and stops with the server or on its own ([stop]).
 *
 * - **Scheduler:** core-jvm's [TickScheduler], ticked by a Minestom task at the start of every
 *   tick, and a small async pool. Minestom's tick scheduler thread and its tick threads (one by
 *   default, `minestom.dispatcher-threads`) take turns within a tick, so global, place and entity
 *   work all count as the server thread's; until the server ticks, the thread that started the
 *   plugin owns it.
 * - **Events:** players joining and leaving, the server starting and stopping, on [events], from
 *   an event node of the plugin's own on Minestom's global handler, taken away as it stops.
 * - **Commands and permissions:** [commands], Minestom's own command API, and [permissions], a
 *   hook the program may give every Xena plugin ([MinestomPermissions.use]), with the plugin's
 *   declared defaults by Minestom's permission level.
 * - **Text:** Minestom's own Adventure ([MinestomRenderer], core-jvm's renderer compiled against it), sent to players and the console alike.
 * - **Files:** `<folder>/<id>/`, `config/<id>/` by default (beside the family's `config/xena/`,
 *   as on Fabric and Sponge), as core-jvm's [FolderStorage].
 * - **Console:** SLF4J, through a logger named after the plugin's id, which Minestom logs through too.
 *
 * The Kotlin stdlib and the YAML parser are ordinary Maven dependencies of each plugin's library
 * (one copy for the whole program); the core is inside it, relocated to the plugin's own package,
 * as on every platform, so two Xena plugins built on different cores never meet.
 */
public class MinestomPlatform @JvmOverloads constructor(
    /** The plugin's id: its folder is `<folder>/<id>/`, its logger `<id>`. */
    public val id: String,
    /** The plugin's name, for its thread names and `/<plugin> debug`: `xSample`. */
    public val displayName: String,
    /** The plugin's version, as its library was built: `1.0.0`. */
    public val version: String,
    /** A class of the plugin's own, whose jar its shipped files ([resource]) are read from: its entry class. */
    private val owner: Class<*>,
    /** The folder holding each plugin's folder and the family's: `config/`, in the program's working directory, unless given. */
    folder: Path = Paths.get("config"),
) : Platform {

    init {
        checkNotNull(MinecraftServer.process()) { "$displayName starts after MinecraftServer.init(): call init() first, then start the plugins, then server.start(...)" }
    }

    // Until the server ticks, the thread that started the plugin owns its state, as the server
    // thread does after.
    private val startupThread = Thread.currentThread()

    @Volatile
    private var ticking = false

    override val log: Log = Slf4jLog(LoggerFactory.getLogger(id))

    override val name: String = "${MinecraftServer.getBrandName()} $minecraftVersion"

    override val threading: Threading get() = Threading.MAIN_THREAD

    // A plugin's database through JDBC, and its API called directly by other plugins.
    override val capabilities: Set<Capability> = setOf(Capability.SQL, Capability.SHARED_API)

    override val clock: Clock get() = SystemClock

    /** The folder holding each plugin's and the family's. */
    public val configRoot: Path = folder.toAbsolutePath()

    override val storage: FolderStorage = FolderStorage(configRoot.resolve(id))

    // Only with -Dxena.development=true: Minestom has no development flag of its own.
    override val development: Boolean = java.lang.Boolean.getBoolean("xena.development")

    override val scheduler: TickScheduler = TickScheduler(
        log,
        isServerThread = { onServerThread() || (!ticking && Thread.currentThread() === startupThread) },
        entityPresent = ::entityPresent,
        asyncName = "$displayName async",
    )

    private val bus = SimpleEventBus(log)

    /** The server's events, for the plugin to listen to: see [PlayerJoinEvent] and the others beside it. */
    public val events: EventBus get() = bus

    /** The plugin's permissions: its [co.xenastudios.core.common.permission.PermissionRegistrar], and every check. */
    public val permissions: MinestomPermissions = MinestomPermissions()

    @kotlin.concurrent.Volatile
    private var madeMeta: co.xenastudios.core.common.permission.PlayerMeta? = null

    /**
     * Players' meta values ([co.xenastudios.core.common.permission.PlayerMeta]): LuckPerms' meta, through its API, where a LuckPerms port runs beside the server; none otherwise. Looked
     * for the first time a value is read, never at startup.
     */
    public val meta: co.xenastudios.core.common.permission.PlayerMeta
        get() = madeMeta ?: synchronized(this) { madeMeta ?: findMeta().also { madeMeta = it } }

    private fun findMeta(): co.xenastudios.core.common.permission.PlayerMeta =
        co.xenastudios.core.jvm.permission.LuckPermsMeta.find(javaClass.classLoader) ?: co.xenastudios.core.common.permission.PlayerMeta.NONE

    /** The plugin's commands: its [co.xenastudios.core.common.command.CommandRegistrar]. */
    public val commands: MinestomCommands = MinestomCommands(permissions, log)

    /** The players online, for player arguments. */
    public val players: MinestomOnlinePlayers = MinestomOnlinePlayers()

    /** Sends drawn messages to players by reference, and to the console. */
    public val delivery: MinestomDelivery = MinestomDelivery()

    // The plugin's own node on Minestom's global event handler: every listener of the plugin's.
    private val node: EventNode<MinestomEvent> = EventNode.all(id)

    /**
     * The family: `<folder>/xena/`, the board the Xena plugins share and the player cache, which
     * records joins, quits and languages. Made on first use, which is as the plugin starts.
     */
    public val family: MinestomFamily by lazy { MinestomFamily(this) }

    /** The family's board, for what the core does for every Xena plugin here (`/xena reload`). */
    override val familyBoard: FamilyBoard get() = family.family.board

    /**
     * Starts hearing chat for the plugin at [priority] among other plugins ([MinestomChat]);
     * nothing listens until this is called. [ChatBridge.close] stops it.
     */
    @JvmOverloads
    public fun chat(priority: EventPriority = EventPriority.NORMAL): ChatBridge = MinestomChat(this, priority, log)

    @Volatile
    private var ticks: Task? = null

    @Volatile
    private var stopped = false

    init {
        MinecraftServer.getGlobalEventHandler().addChild(node)
        listen(PlayerSpawnEvent::class.java) { event ->
            if (event.isFirstSpawn) fire(PlayerJoinEvent.TYPE) { PlayerJoinEvent(event.player.ref, event.player.username) }
        }
        listen(PlayerDisconnectEvent::class.java) { event -> fire(PlayerQuitEvent.TYPE) { PlayerQuitEvent(event.player.ref, event.player.username) } }
        // The scheduler's tick, at the start of every tick from the first: Minestom runs it on its
        // tick scheduler thread, before instances and players tick. Minestom calls the task once
        // as it's submitted, on this thread, for its first schedule: that call only asks for the
        // next tick, so the plugin is set up (and listening) before the server's first tick.
        var submitted = false
        ticks = MinecraftServer.getSchedulerManager().submitTask(Supplier {
            if (!submitted) {
                submitted = true
                return@Supplier TaskSchedule.nextTick()
            }
            if (!ticking) {
                ticking = true
                fire(ServerStartedEvent.TYPE) { ServerStartedEvent() }
            }
            scheduler.tick()
            TaskSchedule.nextTick()
        }, ExecutionType.TICK_START)
        // With the server, as Minestom stops (MinecraftServer.stopCleanly() and the shutdown hook).
        MinecraftServer.getSchedulerManager().buildShutdownTask { stop() }
        running()[id] = version
        val threads = System.getProperty("minestom.dispatcher-threads")?.toIntOrNull() ?: 1
        if (threads > 1) {
            log.warn("Minestom ticks on $threads threads (minestom.dispatcher-threads): $displayName expects one, Minestom's default, so players on different threads could run its commands at once")
        }
    }

    /**
     * Stops the plugin: tells it the server is stopping ([ServerStoppingEvent]), so it saves and
     * turns its modules off, then takes its commands and listeners away and ends its threads,
     * waiting up to 10 seconds for their work. Called as Minestom stops; the program may call it
     * sooner. Calling it again does nothing.
     */
    public fun stop() {
        synchronized(this) {
            if (stopped) return
            stopped = true
        }
        fire(ServerStoppingEvent.TYPE) { ServerStoppingEvent() }
        ticks?.cancel()
        ticks = null
        scheduler.close(wait = 10.seconds)
        commands.clear()
        MinecraftServer.getGlobalEventHandler().removeChild(node)
        running().remove(id, version)
    }

    /** Whether [stop] has run. */
    public val isStopped: Boolean get() = stopped

    /**
     * Listens to Minestom's [type] for the plugin, on its own event node, which [stop] takes away.
     */
    public fun <E : MinestomEvent> listen(type: Class<E>, listener: (E) -> Unit) {
        node.addListener(type) { listener(it) }
    }

    /**
     * The client locale a command source reads in, for the admin subcommands' replies
     * ([co.xenastudios.core.common.admin.AdminText.of]): the player's, as the family's cache has
     * it, or `null` for the console.
     */
    public fun locale(source: CommandSource): String? = source.player?.let { family.players.clientLocale(it) }

    /**
     * A file in this plugin's own jar, such as `lang/en.yml`: every library of the program is on
     * one class path, so a resource found by name could be another plugin's. `null` when the jar
     * hasn't it.
     */
    public fun resource(path: String): ByteArray? {
        val loader = owner.classLoader ?: ClassLoader.getSystemClassLoader()
        val classFile = owner.name.replace('.', '/') + ".class"
        val own = loader.getResource(classFile)?.toString() ?: return null
        val base = own.removeSuffix(classFile)
        val url = loader.getResources(path).toList().firstOrNull { it.toString() == base + path } ?: return null
        return url.openStream().use { it.readBytes() }
    }

    /**
     * The translations this plugin's jar ships, for [tags]: `lang/<tag>.yml` each, or the shrunk
     * jar's one bundle of them ([LangFolder.BUNDLE]), read from the plugin's own jar ([resource]).
     */
    public fun shipped(tags: List<LanguageTag>): Map<LanguageTag, String> {
        val out = LinkedHashMap<LanguageTag, String>()
        val bundle by lazy { resource(LangFolder.BUNDLE)?.let { LangFolder.bundle(String(it, StandardCharsets.UTF_8)) }.orEmpty() }
        for (tag in tags) {
            val file = resource("lang/$tag.yml")
            if (file != null) out[tag] = String(file, StandardCharsets.UTF_8) else bundle[tag.toString()]?.let { out[tag] = it }
        }
        return out
    }

    /**
     * What `/<plugin> debug`'s report says about the server: Java, Minestom and its Minecraft, and
     * the Xena plugins the program started (Minestom has no list of the libraries it runs).
     */
    public fun about(): Map<String, String> {
        val plugins = running().entries.map { "${it.key} ${it.value}" }.sorted()
        return linkedMapOf(
            "Java" to "${System.getProperty("java.version")} (${System.getProperty("java.vendor")})",
            "Server" to name,
            "Xena plugins" to "${plugins.size}: ${plugins.joinToString(", ")}",
        )
    }

    /**
     * Fetches a JDBC driver the program doesn't have, for [co.xenastudios.core.jvm.db.Drivers]:
     * the drivers this plugin's build pinned (`META-INF/xena/on-demand-libraries.txt` in its own
     * jar), downloaded into `<folder>/xena/libraries/` and checked against the pin each time, as on
     * Fabric and Sponge. A driver on the program's class path (sqlite-jdbc, a MySQL connector) is
     * used first. `null` when the jar pins none.
     */
    public fun drivers(): DriverFetcher? {
        val mirror = System.getProperty("xena.libraries.mirror")?.takeIf { it.isNotBlank() }
        val cache = LibraryCache(
            configRoot.resolve(MinestomFamily.FOLDER).resolve("libraries"),
            mirror?.split(',')?.map { it.trim() } ?: LibraryCache.DEFAULT_MIRRORS,
            "Set a Maven mirror with -Dxena.libraries.mirror=<url>, add the driver to the server's own dependencies, or put the jar in ${configRoot.fileName}/xena/libraries/ by hand.",
        )
        val libraries = try {
            OnDemandLibraries(resource(OnDemandLibraries.RESOURCE)?.let { Manifest.parse(ByteArrayInputStream(it)) }.orEmpty(), cache)
        } catch (e: java.io.IOException) {
            log.warn("Couldn't read ${OnDemandLibraries.RESOURCE} from the plugin's jar, so no database driver can be downloaded", e)
            return null
        }
        return if (libraries.pinned().isEmpty()) null else OnDemandDriverFetcher(libraries)
    }

    // An event no one listens to isn't even made.
    private inline fun <E : Event> fire(type: EventType<E>, make: () -> E) {
        if (bus.hasListeners(type)) bus.fire(type, make())
    }

    private fun entityPresent(entity: Uuid): Boolean {
        val uuid = entity.toJavaUuid()
        if (MinecraftServer.getConnectionManager().getOnlinePlayerByUuid(uuid) != null) return true
        return MinecraftServer.getInstanceManager().instances.any { it.getEntityByUuid(uuid) != null }
    }

    public companion object {
        /**
         * The Minecraft version the server's Minestom speaks, such as `1.21.11`: read from the
         * server's own `MinecraftConstants.VERSION_NAME` as it runs, since the compiler would copy in
         * the constant of the build this was compiled against. `unknown` if it can't be read.
         */
        @JvmStatic
        public val minecraftVersion: String by lazy {
            // MinecraftConstants is package-private: its public field is read with access set.
            runCatching {
                Class.forName("net.minestom.server.MinecraftConstants").getField("VERSION_NAME").apply { isAccessible = true }.get(null) as String
            }.getOrDefault("unknown")
        }

        /** Where the Xena plugins the program started are listed, in the JVM's system properties: id to version. */
        public const val RUNNING: String = "xena:minestom-plugins"

        // One map for every Xena plugin, whatever package its core was relocated to: JDK types only.
        private fun running(): ConcurrentMap<String, String> {
            val made = ConcurrentHashMap<String, String>()
            @Suppress("UNCHECKED_CAST")
            return (System.getProperties().putIfAbsent(RUNNING, made) ?: made) as? ConcurrentMap<String, String> ?: made
        }
    }
}
