package co.xenastudios.xbans.minestom

import co.xenastudios.core.api.event.EventPriority
import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.core.minestom.MinestomPermissions
import co.xenastudios.core.minestom.MinestomPlatform
import co.xenastudios.core.minestom.MinestomRenderer
import co.xenastudios.core.minestom.PlayerJoinEvent
import co.xenastudios.core.minestom.PlayerQuitEvent
import co.xenastudios.core.minestom.ServerStartedEvent
import co.xenastudios.core.minestom.ServerStoppingEvent
import co.xenastudios.core.minestom.ref
import co.xenastudios.xbans.FileImports
import co.xenastudios.xbans.JvmDatabase
import co.xenastudios.xbans.JvmFiles
import co.xenastudios.xbans.XBansPlugin
import co.xenastudios.xbans.ZChatMutes
import net.minestom.server.entity.Player
import net.minestom.server.event.player.AsyncPlayerPreLoginEvent
import net.minestom.server.event.player.PlayerCommandEvent
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.TimeUnit
import java.util.function.BiFunction
import kotlin.concurrent.Volatile

/**
 * xBans on Minestom: the shared plugin on platform-minestom, as a library the server's program
 * starts after `MinecraftServer.init()`, before `server.start(...)`:
 *
 *     XBansMinestom.start();
 *
 * As on Fabric and Sponge, `config.yml` (in `config/xbans/`) is read as it starts, so the commands
 * are there at once; the database is opened (its driver downloaded the first time, unless the
 * program has one) and the bans read off the server thread. A banned player is refused at
 * Minestom's pre-login, before they're in the game (it's off the server's threads, so a login just
 * after a start waits up to 10 seconds for the bans, as on Bukkit), and again at their first
 * spawn. Muted players' chat is stopped through the chat bridge, their blocked commands through
 * Minestom's command event, and zChat's `/msg` through its mute seam. It stops with the server.
 */
public object XBansMinestom {
    @Volatile
    private var platform: MinestomPlatform? = null

    /** Starts xBans, its files in [folder]`/xbans/` (`config/` unless given). Again does nothing until [stop]. */
    @JvmStatic
    @JvmOverloads
    public fun start(folder: Path = Paths.get("config")) {
        synchronized(this) {
            if (platform?.isStopped == false) return
            platform = start(MinestomPlatform(XBansPlugin.PLUGIN_ID, XBansPlugin.NAME, XBansPlugin.VERSION, XBansMinestom::class.java, folder))
        }
    }

    /** Stops xBans, if it's started: it does so by itself as the server stops. */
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
        val server = MinestomBansServer(platform)
        val config = files.config()
        val drivers = Drivers(XBansMinestom::class.java.classLoader, platform.drivers())
        // The program's working folder: a server moved to Minestom brings its old ban lists
        // (banned-players.json) there, and its old plugins' folders in plugins/.
        val home = Paths.get("").toAbsolutePath()
        val xbans = XBansPlugin(
            platform, server, files, family.players, platform.players, family.players,
            opener = JvmDatabase(family.family, folder, platform.configRoot.resolve("xena"), drivers, platform.log),
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            imports = FileImports(home, home.resolve("plugins"), drivers, platform.log),
            version = platform.version,
        )
        platform.commands.feedback = xbans.texts.feedback
        xbans.start(config)
        xbans.open()
        platform.scheduler.run(Where.Async) {
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { xbans.apply(loaded) }
        }
        listen(platform, xbans, server)
        // zChat's API, if the program started zChat too: every library is on one class path.
        platform.events.subscribe(ServerStartedEvent.TYPE) {
            xbans.ready.whenComplete { _, _ -> ZChatMutes.fabricApi()?.let { ZChatMutes.register(it, xbans, xbans.log) } }
        }
        // No update checker: a library's updates come through the program's build (Maven Central). No
        // bStats either: bStats has no Minestom platform.
        platform.events.subscribe(ServerStoppingEvent.TYPE) {
            try {
                xbans.stop().get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xBans' database didn't finish saving in time: $e")
            }
        }
        platform.log.info("xBans ${xbans.version} on ${platform.name}")
        return platform
    }

    private fun listen(platform: MinestomPlatform, xbans: XBansPlugin, server: MinestomBansServer) {
        // The door: Minestom's pre-login, once the profile is known and before the player is in
        // the game. It runs off the server's threads, so it may wait for the bans just after a start.
        platform.listen(AsyncPlayerPreLoginEvent::class.java) { event ->
            val connection = event.connection
            if (!connection.isOnline) return@listen
            val profile = event.gameProfile
            val player = profile.uuid().toPlayerRef()
            val name = profile.name()
            val screen = if (!waitForBans(xbans)) xbans.denied(player, name, null)
            else xbans.banOnJoin(player, MinestomBansServer.address(connection.remoteAddress))?.let { xbans.denied(player, name, it) }
            // A kicked connection's login goes no further.
            if (screen != null) connection.kick(MinestomRenderer.draw(screen))
        }
        platform.events.subscribe(PlayerJoinEvent.TYPE) { join ->
            val ban = xbans.joined(join.player, join.name, server.address(join.player))
            if (ban != null || xbans.backend == null) {
                xbans.sessions.quietQuit(join.player)
                server.kick(join.player, xbans.denied(join.player, join.name, ban), quiet = true)
            }
        }
        platform.events.subscribe(PlayerQuitEvent.TYPE) { xbans.quit(it.player) }
        // Chat, first among the plugins on the chat bridge, so zChat never formats a muted line.
        platform.chat(EventPriority.LOWEST).listen(EventPriority.LOWEST) { event ->
            val mute = xbans.muteOf(event.sender) ?: return@listen
            event.isCancelled = true
            xbans.mutedMessage(event.sender, mute)?.let { server.send(event.sender, it) }
        }
        // The configured commands (mutes.blocked-commands), by any of their names.
        platform.listen(PlayerCommandEvent::class.java) { event ->
            if (event.isCancelled) return@listen
            val player = event.player.ref
            val mute = xbans.muteOf(player) ?: return@listen
            if (!xbans.blocksCommand(event.command)) return@listen
            event.isCancelled = true
            xbans.mutedMessage(player, mute)?.let { server.send(player, it) }
        }
    }

    private fun waitForBans(xbans: XBansPlugin): Boolean {
        if (xbans.backend != null) return true
        return try {
            xbans.ready.get(XBansPlugin.WAIT_SECONDS, TimeUnit.SECONDS) == true && xbans.backend != null
        } catch (e: Exception) {
            false
        }
    }
}
