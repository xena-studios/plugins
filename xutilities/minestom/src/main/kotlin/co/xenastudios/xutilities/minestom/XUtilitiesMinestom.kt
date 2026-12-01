package co.xenastudios.xutilities.minestom

import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.scheduler.now
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.minestom.MinestomPermissions
import co.xenastudios.core.minestom.MinestomPlatform
import co.xenastudios.core.minestom.ServerStoppingEvent
import co.xenastudios.xutilities.JvmFiles
import co.xenastudios.xutilities.XUtilitiesPlugin
import net.minestom.server.entity.Player
import java.nio.file.Path
import java.nio.file.Paths
import java.util.function.BiFunction
import kotlin.concurrent.Volatile

/**
 * xUtilities on Minestom: the shared plugin on platform-minestom, as a library the server's
 * program starts after `MinecraftServer.init()`, before `server.start(...)`:
 *
 *     XUtilitiesMinestom.start();
 *
 * As on Fabric and Sponge, `config.yml` (in `config/xutilities/`) is read as it starts, so the
 * commands are there at once; the family's settings and `lang/` are read off the server thread
 * after, and apply once the server ticks. It stops with the server.
 */
public object XUtilitiesMinestom {
    @Volatile
    private var platform: MinestomPlatform? = null

    /** Starts xUtilities, its files in [folder]`/xutilities/` (`config/` unless given). Again does nothing until [stop]. */
    @JvmStatic
    @JvmOverloads
    public fun start(folder: Path = Paths.get("config")) {
        synchronized(this) {
            if (platform?.isStopped == false) return
            platform = start(MinestomPlatform(XUtilitiesPlugin.PLUGIN_ID, XUtilitiesPlugin.NAME, XUtilitiesPlugin.VERSION, XUtilitiesMinestom::class.java, folder))
        }
    }

    /** Stops xUtilities, if it's started: it does so by itself as the server stops. */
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
        val files = JvmFiles(platform.storage.root, family.family, platform.shipped(JvmFiles.LANGUAGES), platform.log)
        val xutilities = XUtilitiesPlugin(
            platform, MinestomXServer(platform), platform.players, files, family.players,
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            version = platform.version,
            family = family.family,
        )
        platform.commands.feedback = xutilities.texts.feedback
        val config = files.config()
        // No update checker: a library's updates come through the program's build (Maven Central).
        platform.scheduler.now(Where.Global) { xutilities.start(config) }
        platform.scheduler.run(Where.Async) {
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { xutilities.apply(loaded) }
        }
        platform.events.subscribe(ServerStoppingEvent.TYPE) { xutilities.stop() }
        platform.log.info("xUtilities ${xutilities.version} on ${platform.name}")
        return platform
    }
}
