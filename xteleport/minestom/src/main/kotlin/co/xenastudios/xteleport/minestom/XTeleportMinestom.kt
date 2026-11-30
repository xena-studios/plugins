package co.xenastudios.xteleport.minestom

import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.core.minestom.MinestomPermissions
import co.xenastudios.core.minestom.MinestomPlatform
import co.xenastudios.core.minestom.ServerStoppingEvent
import co.xenastudios.xteleport.JvmDatabase
import co.xenastudios.xteleport.JvmFiles
import co.xenastudios.xteleport.XTeleportPlugin
import net.minestom.server.entity.Player
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.TimeUnit
import java.util.function.BiFunction
import kotlin.concurrent.Volatile

/**
 * xTeleport on Minestom: the shared plugin on platform-minestom, as a library the server's program
 * starts after `MinecraftServer.init()`, before `server.start(...)`:
 *
 *     XTeleportMinestom.start();
 *
 * As on Fabric and Sponge, `config.yml` (in `config/xteleport/`) is read as it starts, so the
 * commands are there at once; the database is opened (its driver downloaded the first time,
 * unless the program has one) and the warps read off the server thread. Worlds are the program's
 * instances, by the name it gives them (`MinestomWorlds.name`), else their UUID, so homes and
 * warps in an unnamed instance last only until the server stops. Costs go through xMoney when the
 * program starts its library too. It stops with the server.
 */
public object XTeleportMinestom {
    @Volatile
    private var platform: MinestomPlatform? = null

    /** Starts xTeleport, its files in [folder]`/xteleport/` (`config/` unless given). Again does nothing until [stop]. */
    @JvmStatic
    @JvmOverloads
    public fun start(folder: Path = Paths.get("config")) {
        synchronized(this) {
            if (platform?.isStopped == false) return
            platform = start(MinestomPlatform(XTeleportPlugin.PLUGIN_ID, XTeleportPlugin.NAME, XTeleportPlugin.VERSION, XTeleportMinestom::class.java, folder))
        }
    }

    /** Stops xTeleport, if it's started: it does so by itself as the server stops. */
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
        val server = MinestomTeleportServer(platform)
        val xteleport = XTeleportPlugin(
            platform, server, files, family.players, platform.players, family.players,
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            version = platform.version,
        )
        platform.commands.feedback = xteleport.texts.feedback

        val config = files.config()
        xteleport.start(config)
        val where = JvmDatabase.where(config.config, family.family, folder, platform.configRoot.resolve("xena"))
        val drivers = Drivers(XTeleportMinestom::class.java.classLoader, platform.drivers())
        platform.scheduler.run(Where.Async) {
            xteleport.open(JvmDatabase.open(where, drivers, xteleport.log))
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { xteleport.apply(loaded) }
        }
        // No update checker: a library's updates come through the program's build (Maven Central). No
        // bStats either: bStats has no Minestom platform.
        platform.events.subscribe(ServerStoppingEvent.TYPE) {
            try {
                xteleport.stop().get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xTeleport's database didn't finish saving in time: $e")
            }
        }
        platform.log.info("xTeleport ${xteleport.version} on ${platform.name}")
        return platform
    }
}
