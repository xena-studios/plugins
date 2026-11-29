package co.xenastudios.xstats.minestom

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.core.minestom.MinestomPermissions
import co.xenastudios.core.minestom.MinestomPlatform
import co.xenastudios.core.minestom.PlayerJoinEvent
import co.xenastudios.core.minestom.PlayerQuitEvent
import co.xenastudios.core.minestom.ServerStartedEvent
import co.xenastudios.core.minestom.ServerStoppingEvent
import co.xenastudios.core.minestom.onlinePlayer
import co.xenastudios.core.minestom.onlinePlayers
import co.xenastudios.core.minestom.ref
import co.xenastudios.xstats.FamilyHooks
import co.xenastudios.xstats.Integrations
import co.xenastudios.xstats.JvmDatabase
import co.xenastudios.xstats.JvmExtras
import co.xenastudios.xstats.JvmFiles
import co.xenastudios.xstats.JvmZones
import co.xenastudios.xstats.XStatsPlugin
import co.xenastudios.xstats.stat.StatDef
import net.minestom.server.entity.Player
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.TimeUnit
import java.util.function.BiFunction
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.seconds

/**
 * xStats on Minestom: the shared plugin on platform-minestom, as a library the server's program
 * starts after `MinecraftServer.init()`, before `server.start(...)`:
 *
 *     XStatsMinestom.start();
 *
 * As on Fabric and Sponge, `config.yml` (in `config/xstats/`) is read as it starts; the database
 * is opened (its driver fetched the first time unless the program has one) and every player read
 * off the server thread. **Minestom keeps no statistics**, so Minecraft's own stats (kills, deaths,
 * blocks mined, distance...) read nothing here ([MinestomStatsServer]); xStats' own playtime and
 * sessions, and the family's stats through their APIs (zChat, xTeleport, xBans, xMoney, xVote...),
 * are kept as everywhere. Boards in the world are text displays ([MinestomBoards]). No update
 * checker and no bStats: a library's updates come through the program's build.
 */
public object XStatsMinestom {
    @Volatile
    private var platform: MinestomPlatform? = null

    // Seconds the family's libraries not hooked yet are tried again for.
    private const val HOOK_TRIES = 30

    /** Starts xStats, its files in [folder]`/xstats/` (`config/` unless given). Again does nothing until [stop]. */
    @JvmStatic
    @JvmOverloads
    public fun start(folder: Path = Paths.get("config")) {
        synchronized(this) {
            if (platform?.isStopped == false) return
            platform = start(MinestomPlatform(XStatsPlugin.PLUGIN_ID, XStatsPlugin.NAME, XStatsPlugin.VERSION, XStatsMinestom::class.java, folder))
        }
    }

    /** Stops xStats, if it's started: it does so by itself as the server stops. */
    @JvmStatic
    public fun stop() {
        platform?.stop()
    }

    /**
     * Answers every Xena plugin's permission checks with [hook] ([MinestomPermissions.use]):
     * `true`, `false`, or `null` to leave a node to its default. `null` takes the hook away.
     */
    @JvmStatic
    public fun permissions(hook: BiFunction<Player, String, Boolean?>?) {
        MinestomPermissions.use(hook)
    }

    private fun start(platform: MinestomPlatform): MinestomPlatform {
        val family = platform.family
        val folder = platform.storage.root
        val files = object : JvmFiles(folder, family.family, null, platform.log) {
            override fun shipped() = platform.shipped(LANGUAGES)
        }
        val server = MinestomStatsServer(platform)
        val config = files.config()
        val drivers = Drivers(XStatsMinestom::class.java.classLoader, platform.drivers())
        val xstats = XStatsPlugin(
            platform, server, files, family.players, platform.players, family.players,
            opener = JvmDatabase(family.family, folder, platform.configRoot.resolve("xena"), drivers, platform.log),
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            // The import reads world/stats/ in the program's working folder: a server moved to
            // Minestom from another brings its world's stats files there, its history kept.
            makeExtras = { JvmExtras(folder, OldWorld, Paths.get(""), NoNames, XStatsMinestom::class.java.classLoader) },
            zones = JvmZones,
            version = platform.version,
        )
        platform.commands.feedback = xstats.texts.feedback
        xstats.start(config)
        xstats.open()
        platform.scheduler.run(Where.Async) {
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) {
                xstats.apply(loaded)
                val vanilla = xstats.catalog.snapshot.stats.filter { it.source is StatDef.Vanillas }
                if (vanilla.isNotEmpty()) {
                    xstats.log.info(
                        "Minestom keeps no statistics, so Minecraft's own stats read nothing here and keep what was imported: " +
                            "${vanilla.joinToString(", ") { it.id }}. xStats' playtime and sessions and the family's stats are kept.",
                    )
                }
            }
        }
        platform.events.subscribe(PlayerJoinEvent.TYPE) { event ->
            val position = onlinePlayer(event.player)?.position
            xstats.joined(event.player, event.name, 0, position?.yaw() ?: 0f, position?.pitch() ?: 0f)
        }
        platform.events.subscribe(PlayerQuitEvent.TYPE) { xstats.quit(it.player) }
        var hooks: FamilyHooks? = null
        platform.events.subscribe(ServerStartedEvent.TYPE) {
            // Every library is on the program's class path, so the family's APIs are found by name
            // once the server has ticked, and their stats registered once the database is open.
            // A library's API is there once its own database is open, which can be after xStats'
            // (xBans'), so the running libraries not hooked yet are tried again each second, a while.
            xstats.ready.thenAccept { open ->
                if (open != true) return@thenAccept
                val made = FamilyHooks(xstats, Shared)
                var tries = 0
                platform.scheduler.run(Where.Global, period = 1.seconds) { task ->
                    hooks = made
                    made.hookAll()
                    val waiting = Integrations.SPECS.any { Shared(it.plugin) != null && it.plugin !in made.names }
                    if (!waiting || ++tries >= HOOK_TRIES || platform.isStopped) task.cancel()
                }
            }
        }
        // No update checker and no bStats: a library's updates come through the program's build (Maven Central).
        platform.events.subscribe(ServerStoppingEvent.TYPE) {
            hooks?.close()
            server.closeBoards()
            // Players still online: one last reading each (their rotation, for playtime).
            val readings = onlinePlayers().mapNotNull { server.read(it.ref, xstats.catalog.snapshot, quit = true, placeholders = false) }
            try {
                xstats.stop(readings).get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xStats' last save didn't finish in time: $e")
            }
        }
        platform.log.info("xStats ${xstats.version} on ${platform.name}")
        return platform
    }

    /** A world brought from another server, `world/` in the program's working folder: where its stats files are. */
    private object OldWorld : () -> Path? {
        override fun invoke(): Path = Paths.get("world")
    }

    private object NoNames : (PlayerRef) -> String? {
        override fun invoke(player: PlayerRef): String? = null
    }

    /** Every library is on the program's class path: the family's APIs are in it, when the program started them. */
    private object Shared : (String) -> ClassLoader? {
        @Suppress("UNCHECKED_CAST")
        override fun invoke(name: String): ClassLoader? {
            val running = System.getProperties()[MinestomPlatform.RUNNING] as? Map<String, String> ?: return null
            return if (running.containsKey(name.lowercase())) XStatsMinestom::class.java.classLoader else null
        }
    }
}
