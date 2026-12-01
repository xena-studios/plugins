package co.xenastudios.core.hytale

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
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.jvm.db.DriverFetcher
import co.xenastudios.core.jvm.db.OnDemandDriverFetcher
import co.xenastudios.core.jvm.i18n.LangFolder
import co.xenastudios.core.jvm.platform.FolderStorage
import co.xenastudios.core.loader.LibraryCache
import co.xenastudios.core.loader.Manifest
import co.xenastudios.core.loader.OnDemandLibraries
import com.hypixel.hytale.server.core.HytaleServer
import com.hypixel.hytale.server.core.event.events.BootEvent
import com.hypixel.hytale.server.core.event.events.ShutdownEvent
import com.hypixel.hytale.server.core.event.events.player.PlayerConnectEvent
import com.hypixel.hytale.server.core.event.events.player.PlayerDisconnectEvent
import com.hypixel.hytale.server.core.plugin.PluginManager
import java.io.ByteArrayInputStream
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipFile

/**
 * The core's [Platform] on a Hytale server (experimental, M19), made by each plugin in its
 * `setup()` ([HytaleBootstrap]), on Hytale's Java 25 server API.
 *
 * - **Scheduler:** [HytaleScheduler]: Hytale has no main thread and runs each world on its own,
 *   so global work runs on a thread of the plugin's own, a place's and a player's on their
 *   world's ([Threading.REGIONS], as on Folia), async work on a small pool.
 * - **Events:** players joining and leaving, the server booting and stopping, on [events].
 * - **Commands and permissions:** [commands], our own bridge to Hytale's commands, and
 *   [permissions] through Hytale's permission providers.
 * - **Chat:** [chat], the chat bridge, through Hytale's `PlayerChatEvent` ([HytaleChat]).
 * - **Text:** Hytale's [com.hypixel.hytale.server.core.Message] ([HytaleRenderer]), sent to
 *   players and the console alike.
 * - **Files:** the plugin's data folder, `mods/<Group>_<Name>/` (`mods/XenaStudios_xSample/`),
 *   Hytale's place for it, as core-jvm's [FolderStorage]; the family's is `mods/xena/`.
 * - **Console:** the plugin's Hytale logger, which the console shows by the plugin's name.
 *
 * The Kotlin stdlib, the YAML parser and the core are inside each plugin's jar, relocated to its
 * own package and shrunk (xena.hytale-plugin), as on Sponge: Hytale has no library loader and
 * no Kotlin language provider.
 */
public class HytalePlatform(
    /** The plugin's main object, which Hytale made. */
    public val bootstrap: HytaleBootstrap,
    /** The plugin's name, for its thread names and `/<plugin> debug`: `xSample`. */
    public val displayName: String,
    /** The plugin's version, as its jar was built: `1.0.0`. */
    public val version: String,
) : Platform {

    /** The plugin's id, its name in lower case: `xsample`, as on every other platform. */
    public val id: String = bootstrap.manifest.name.lowercase()

    override val log: Log = HytaleLog(bootstrap.logger)

    override val name: String = "Hytale ${serverVersion()}"

    override val threading: Threading get() = Threading.REGIONS

    // A plugin's database through JDBC, and its API called directly by other plugins.
    override val capabilities: Set<Capability> = setOf(Capability.SQL, Capability.SHARED_API)

    override val clock: Clock get() = SystemClock

    /** Hytale's `mods/` folder, which holds every plugin's jar and folder, and the family's. */
    public val modsFolder: Path = bootstrap.dataDirectory.toAbsolutePath().parent

    override val storage: FolderStorage = FolderStorage(bootstrap.dataDirectory.toAbsolutePath())

    // Only with -Dxena.development=true: Hytale has no development flag of its own.
    override val development: Boolean = java.lang.Boolean.getBoolean("xena.development")

    override val scheduler: HytaleScheduler = HytaleScheduler(displayName, log, UniverseWorlds)

    private val bus = SimpleEventBus(log)

    /** The server's events, for the plugin to listen to: see [PlayerJoinEvent] and the others beside it. */
    public val events: EventBus get() = bus

    /** The plugin's permissions: its [co.xenastudios.core.common.permission.PermissionRegistrar], and every check. */
    public val permissions: HytalePermissions = HytalePermissions()

    @kotlin.concurrent.Volatile
    private var madeMeta: co.xenastudios.core.common.permission.PlayerMeta? = null

    /**
     * Players' meta values ([co.xenastudios.core.common.permission.PlayerMeta]): LuckPerms' meta, through its API, where LuckPerms runs on the server and the plugin's class loader sees it; none otherwise (Hytale's own permissions have no values). Looked
     * for the first time a value is read, never at startup.
     */
    public val meta: co.xenastudios.core.common.permission.PlayerMeta
        get() = madeMeta ?: synchronized(this) { madeMeta ?: findMeta().also { madeMeta = it } }

    private fun findMeta(): co.xenastudios.core.common.permission.PlayerMeta =
        co.xenastudios.core.jvm.permission.LuckPermsMeta.find(javaClass.classLoader) ?: co.xenastudios.core.common.permission.PlayerMeta.NONE

    /** The plugin's commands: its [co.xenastudios.core.common.command.CommandRegistrar]. */
    public val commands: HytaleCommands = HytaleCommands(bootstrap, permissions, scheduler, log)

    /** The players online, for player arguments. */
    public val players: HytaleOnlinePlayers = HytaleOnlinePlayers()

    /** Sends drawn messages to players by reference, and to the console. */
    public val delivery: HytaleDelivery = HytaleDelivery()

    /**
     * The family: `mods/xena/`, the board the Xena plugins share and the player cache, which
     * records joins, quits and languages. Made on first use, which is as the plugin sets up.
     */
    public val family: HytaleFamily by lazy { HytaleFamily(this) }

    /** The family's board, for what the core does for every Xena plugin here (`/xena reload`). */
    override val familyBoard: FamilyBoard get() = family.family.board

    private val stopping = AtomicBoolean()

    init {
        val events = bootstrap.eventRegistry
        events.register(BootEvent::class.java) { fire(ServerStartedEvent.TYPE) { ServerStartedEvent() } }
        // Before Hytale disconnects its players (ShutdownEvent.DISCONNECT_PLAYERS), so a plugin's
        // last work can still reach them.
        events.register(STOPPING, ShutdownEvent::class.java) { stop() }
        // Hytale hands the player to their first world after this: their join fires there.
        events.registerAsync(PlayerConnectEvent::class.java) { future ->
            future.thenApply { event ->
                val player = event.playerRef
                val ref = player.ref
                val name = player.username
                scheduler.run(Where.on(ref)) { fire(PlayerJoinEvent.TYPE) { PlayerJoinEvent(ref, name) } }
                event
            }
        }
        events.register(PlayerDisconnectEvent::class.java) { event ->
            val player = event.playerRef
            fire(PlayerQuitEvent.TYPE) { PlayerQuitEvent(player.ref, player.username) }
        }
        // Also when the plugin alone is unloaded (Hytale's `/plugin unload`), with no ShutdownEvent.
        bootstrap.onShutdown {
            stop()
            bStats?.close()
            bStats = null
            commands.clear()
            scheduler.close()
        }
    }

    @Volatile
    private var bStats: AutoCloseable? = null

    /**
     * Turns bStats on under the plugin's bStats [serviceId] (bstats.org/plugin/hytale/<name>/<id>),
     * with bstats-hytale, which the plugin's jar carries relocated (xena.hytale-plugin). bStats
     * reads `bstats.txt` in the server's folder, made on the first start, whose `enabled=false`
     * is the owner's switch for every plugin. It starts a second later, on an async task, and
     * stops as the plugin shuts down. Never with `-Dxena.offline=true`.
     */
    public fun metrics(serviceId: Int) {
        bStats?.close()
        bStats = null
        if (java.lang.Boolean.getBoolean("xena.offline")) return
        // A second later, off the plugin's setup (LaterMetrics).
        bStats = co.xenastudios.core.jvm.update.LaterMetrics {
            try {
                HytaleBStats(bootstrap, serviceId)
            } catch (e: LinkageError) {
                log.warn("bStats isn't in this plugin's jar, so it doesn't report: shade org.bstats:bstats-hytale and relocate it", e)
                null
            } catch (e: IllegalStateException) {
                // Its own check that it was relocated.
                log.warn("bStats didn't start: ${e.message}", e)
                null
            }
        }.schedule(scheduler)
    }

    private fun stop() {
        if (stopping.compareAndSet(false, true)) fire(ServerStoppingEvent.TYPE) { ServerStoppingEvent() }
    }

    /**
     * Starts hearing chat for the plugin at [priority] among other plugins ([HytaleChat]);
     * nothing listens until this is called. [co.xenastudios.core.common.chat.ChatBridge.close]
     * stops it.
     */
    @JvmOverloads
    public fun chat(priority: EventPriority = EventPriority.NORMAL): ChatBridge = HytaleChat(this, priority, log)

    /**
     * The client locale a command source reads in, for the admin subcommands' replies
     * ([co.xenastudios.core.common.admin.AdminText.of]): the player's, as the family's cache has
     * it, or `null` for the console.
     */
    public fun locale(source: CommandSource): String? = source.player?.let { family.players.clientLocale(it) }

    /**
     * A file in this plugin's own jar, such as `lang/en.yml`, read from the jar itself, so it can
     * never be another plugin's. `null` when the jar hasn't it.
     */
    public fun resource(path: String): ByteArray? = try {
        val file = bootstrap.file ?: return null
        ZipFile(file.toFile()).use { jar -> jar.getEntry(path)?.let { entry -> jar.getInputStream(entry).use { it.readBytes() } } }
    } catch (e: IOException) {
        log.warn("Couldn't read $path from the plugin's jar", e)
        null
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
     * What `/<plugin> debug`'s report says about the server: Java, Hytale, and the plugins
     * installed (not Hytale's own).
     */
    public fun about(): Map<String, String> {
        val plugins = PluginManager.get().plugins
            .map { it.manifest }
            .filter { it.group != HYTALE_GROUP }
            .map { "${it.group}:${it.name} ${it.version}" }
            .sorted()
        return linkedMapOf(
            "Java" to "${System.getProperty("java.version")} (${System.getProperty("java.vendor")})",
            "Server" to name,
            "Plugins" to "${plugins.size}: ${plugins.joinToString(", ")}",
        )
    }

    /**
     * Fetches a JDBC driver the server doesn't have, for [co.xenastudios.core.jvm.db.Drivers]:
     * the drivers this plugin's build pinned (`META-INF/xena/on-demand-libraries.txt` in its own
     * jar), downloaded into `mods/xena/libraries/` and checked against the pin each time, as on
     * Sponge. `null` when the jar pins none.
     */
    public fun drivers(): DriverFetcher? {
        val mirror = System.getProperty("xena.libraries.mirror")?.takeIf { it.isNotBlank() }
        val cache = LibraryCache(
            modsFolder.resolve(HytaleFamily.FOLDER).resolve("libraries"),
            mirror?.split(',')?.map { it.trim() } ?: LibraryCache.DEFAULT_MIRRORS,
            "Set a Maven mirror with -Dxena.libraries.mirror=<url>, or put the jar in mods/xena/libraries/ by hand.",
        )
        val libraries = try {
            OnDemandLibraries(resource(OnDemandLibraries.RESOURCE)?.let { Manifest.parse(ByteArrayInputStream(it)) }.orEmpty(), cache)
        } catch (e: IOException) {
            log.warn("Couldn't read ${OnDemandLibraries.RESOURCE} from the plugin's jar, so no database driver can be downloaded", e)
            return null
        }
        return if (libraries.pinned().isEmpty()) null else OnDemandDriverFetcher(libraries)
    }

    // An event no one listens to isn't even made.
    private inline fun <E : Event> fire(type: EventType<E>, make: () -> E) {
        if (bus.hasListeners(type)) bus.fire(type, make())
    }

    private companion object {
        /** Hytale's own plugins' group, left out of the debug report's plugin list. */
        const val HYTALE_GROUP = "Hytale"

        /** Before [ShutdownEvent.TELEMETRY], Hytale's first step: players are still connected. */
        val STOPPING: Short = (ShutdownEvent.TELEMETRY - 8).toShort()

        // The server's version, from its jar's manifest: `0.7.7`.
        fun serverVersion(): String = HytaleServer::class.java.`package`?.implementationVersion ?: "unknown"
    }
}

