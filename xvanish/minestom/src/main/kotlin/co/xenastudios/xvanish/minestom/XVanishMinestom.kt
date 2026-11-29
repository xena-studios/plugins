package co.xenastudios.xvanish.minestom

import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.core.minestom.MinestomPermissions
import co.xenastudios.core.minestom.MinestomPlatform
import co.xenastudios.core.minestom.ServerStartedEvent
import co.xenastudios.core.minestom.ServerStoppingEvent
import co.xenastudios.xvanish.JvmFiles
import co.xenastudios.xvanish.JvmNetwork
import co.xenastudios.xvanish.XVanishPlugin
import co.xenastudios.xvanish.ZChatHidden
import net.minestom.server.entity.Player
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.TimeUnit
import java.util.function.BiFunction
import kotlin.concurrent.Volatile

/**
 * xVanish on Minestom: the shared plugin on platform-minestom, as a library the server's program
 * starts after `MinecraftServer.init()`, before `server.start(...)`:
 *
 *     XVanishMinestom.start();
 *
 * As on Fabric and Sponge, `config.yml` (in `config/xvanish/`) and `vanished.txt` are read as it
 * starts, long before anyone can join; the lang files, and network mode's database if it's on, off
 * the server thread. A vanished player is
 * hidden per viewer ([MinestomVanishServer]: Minestom's viewable rule and the tab list's
 * packets), so staff who may see vanished players (`xvanish.see`) still do. zChat is told who's
 * hidden once the server has ticked, if the program started zChat too; xTeleport and xStats read it
 * from the family's player cache. Network mode is the database every server shares, as elsewhere:
 * xVanish has no proxy side.
 */
public object XVanishMinestom {
    @Volatile
    private var platform: MinestomPlatform? = null

    /** Starts xVanish, its files in [folder]`/xvanish/` (`config/` unless given). Again does nothing until [stop]. */
    @JvmStatic
    @JvmOverloads
    public fun start(folder: Path = Paths.get("config")) {
        synchronized(this) {
            if (platform?.isStopped == false) return
            platform = start(MinestomPlatform(XVanishPlugin.PLUGIN_ID, XVanishPlugin.NAME, XVanishPlugin.VERSION, XVanishMinestom::class.java, folder))
        }
    }

    /** Stops xVanish, if it's started: it does so by itself as the server stops. */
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
        val files = JvmFiles(folder, family.family, platform.shipped(JvmFiles.LANGUAGES), platform.log)
        val server = MinestomVanishServer(platform)
        val xvanish = XVanishPlugin(
            platform, server, files, family.players, platform.players, family.players,
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            version = platform.version,
        )
        platform.commands.feedback = xvanish.texts.feedback

        val config = files.config()
        xvanish.start(config)
        // Network mode is a database every server shares, no proxy channel: it works here as on
        // Fabric and Sponge, its driver fetched on demand unless the program has one.
        platform.scheduler.run(Where.Async) {
            if (JvmNetwork.wanted(config.config)) {
                val drivers = Drivers(XVanishMinestom::class.java.classLoader, platform.drivers())
                xvanish.openNetwork(JvmNetwork.open(config.config, family.family, folder, platform.configRoot.resolve("xena"), drivers, xvanish.log))
            }
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { xvanish.apply(loaded) }
        }
        // zChat's API, if the program started zChat too: every library is on one class path.
        platform.events.subscribe(ServerStartedEvent.TYPE) {
            ZChatHidden.fabricApi()?.let { ZChatHidden.register(it, xvanish, xvanish.log) }
        }
        // No update checker: a library's updates come through the program's build (Maven Central). No
        // bStats either: bStats has no Minestom platform.
        platform.events.subscribe(ServerStoppingEvent.TYPE) {
            try {
                xvanish.stop().get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xVanish didn't finish saving in time: $e")
            }
        }
        platform.log.info("xVanish ${xvanish.version} on ${platform.name}")
        return platform
    }
}
