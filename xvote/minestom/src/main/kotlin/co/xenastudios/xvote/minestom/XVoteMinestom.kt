package co.xenastudios.xvote.minestom

import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.core.minestom.MinestomPermissions
import co.xenastudios.core.minestom.MinestomPlatform
import co.xenastudios.core.minestom.PlayerJoinEvent
import co.xenastudios.core.minestom.PlayerQuitEvent
import co.xenastudios.core.minestom.ServerStartedEvent
import co.xenastudios.core.minestom.ServerStoppingEvent
import co.xenastudios.xvote.DeferredImports
import co.xenastudios.xvote.JvmDatabase
import co.xenastudios.xvote.JvmFiles
import co.xenastudios.xvote.JvmZones
import co.xenastudios.xvote.XMoneyEconomy
import co.xenastudios.xvote.XVotePlugin
import co.xenastudios.xvote.receiver.ReceiverHost
import net.minestom.server.entity.Player
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.TimeUnit
import java.util.function.BiFunction
import kotlin.concurrent.Volatile

/**
 * xVote on Minestom: the shared plugin on platform-minestom, as a library the server's program
 * starts after `MinecraftServer.init()`, before `server.start(...)`:
 *
 *     XVoteMinestom.start();
 *
 * As on Fabric and Sponge, it runs its own Votifier receiver (v1 and v2), and `config.yml` (in
 * `config/xvote/`) is read as it starts, so the commands are there at once; the database is opened
 * (its driver downloaded the first time, unless the program has one) and every voter read off the
 * server thread, then the receiver listens. Items go straight into the player's inventory, sounds
 * through Adventure, reward commands through the program's own command manager, and money through
 * xMoney's library when the program starts it too. Behind a proxy, votes the proxy receives reach
 * the server through the database's change feed, as on Fabric and Sponge. It stops with the server.
 */
public object XVoteMinestom {
    @Volatile
    private var platform: MinestomPlatform? = null

    /** Starts xVote, its files in [folder]`/xvote/` (`config/` unless given). Again does nothing until [stop]. */
    @JvmStatic
    @JvmOverloads
    public fun start(folder: Path = Paths.get("config")) {
        synchronized(this) {
            if (platform?.isStopped == false) return
            platform = start(MinestomPlatform(XVotePlugin.PLUGIN_ID, XVotePlugin.NAME, XVotePlugin.VERSION, XVoteMinestom::class.java, folder))
        }
    }

    /** Stops xVote, if it's started: it does so by itself as the server stops. */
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
        val server = MinestomVoteServer(platform, family.players)
        val config = files.config()
        val drivers = Drivers(XVoteMinestom::class.java.classLoader, platform.drivers())
        // Where the owner finds the key, as their program's working folder has it.
        val keyFile = relative(folder.resolve("rsa").resolve("public.key"))
        val receiver = ReceiverHost(folder, platform.log, keyFile, null, files)
        val xvote = XVotePlugin(
            platform, server, files, family.players, platform.players, family.players,
            opener = JvmDatabase(family.family, folder, platform.configRoot.resolve("xena"), drivers, platform.log),
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            receiver = receiver,
            // A Bukkit server's folders, should their old plugins' files be copied beside the program.
            imports = DeferredImports(Paths.get("plugins").toAbsolutePath(), folder, drivers, platform.log, files),
            zones = JvmZones,
            version = platform.version,
        )
        receiver.plugin = xvote
        platform.commands.feedback = xvote.texts.feedback
        xvote.start(config)
        xvote.open()
        platform.scheduler.run(Where.Async) { _ ->
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { _ -> xvote.apply(loaded) }
        }
        platform.events.subscribe(PlayerJoinEvent.TYPE) { xvote.joined(it.player, it.name) }
        platform.events.subscribe(PlayerQuitEvent.TYPE) { xvote.quit(it.player, it.name) }
        // xMoney's API, found by name (every library is on the program's one class path) once every
        // library has started: xMoney's is there from its start, and waits for its database itself.
        platform.events.subscribe(ServerStartedEvent.TYPE) { findXMoney(xvote) }
        // No update checker: a library's updates come through the program's build (Maven Central). No
        // bStats either: bStats has no Minestom platform.
        platform.events.subscribe(ServerStoppingEvent.TYPE) {
            try {
                xvote.stop().get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xVote's database didn't finish in time: $e")
            }
        }
        platform.log.info("xVote ${xvote.version} on ${platform.name}")
        return platform
    }

    private fun findXMoney(xvote: XVotePlugin) {
        val api = XMoneyEconomy.shared() ?: return
        val (economy, why) = XMoneyEconomy.of(api)
        if (economy != null) {
            xvote.economy = economy
            xvote.log.info("Money rewards are paid through xMoney.")
        } else {
            xvote.log.warn("Couldn't pay money rewards through xMoney: $why")
        }
    }

    private fun relative(path: Path): String {
        val here = Paths.get("").toAbsolutePath()
        val absolute = path.toAbsolutePath().normalize()
        return (if (absolute.startsWith(here)) here.relativize(absolute) else absolute).toString().replace('\\', '/')
    }
}
