package co.xenastudios.xbans.hytale

import co.xenastudios.core.api.event.EventPriority
import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.hytale.HytaleBootstrap
import co.xenastudios.core.hytale.HytaleFamily
import co.xenastudios.core.hytale.HytalePlatform
import co.xenastudios.core.hytale.HytaleRenderer
import co.xenastudios.core.hytale.PlayerJoinEvent
import co.xenastudios.core.hytale.PlayerQuitEvent
import co.xenastudios.core.hytale.ServerStartedEvent
import co.xenastudios.core.hytale.ServerStoppingEvent
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.xbans.FileImports
import co.xenastudios.xbans.JvmDatabase
import co.xenastudios.xbans.JvmFiles
import co.xenastudios.xbans.XBansPlugin
import co.xenastudios.xbans.ZChatMutes
import com.hypixel.hytale.server.core.event.events.player.PlayerSetupConnectEvent
import com.hypixel.hytale.server.core.plugin.JavaPluginInit
import java.util.concurrent.TimeUnit

/**
 * xBans as a Hytale plugin (experimental, not yet tried in-game): the shared plugin on
 * platform-hytale, which Hytale makes from `manifest.json`'s `Main` and sets up. `config.yml` (in
 * `mods/XenaStudios_xBans/`) is read here, so the commands are there once Hytale starts; the
 * database is opened (its driver downloaded the first time: Hytale ships none) and the bans read
 * off the setup thread.
 *
 * A banned player is refused at Hytale's connection setup (`PlayerSetupConnectEvent`), before
 * they're in a world, and again as they join; muted players' chat is stopped through the chat
 * bridge, first among plugins, and zChat's `/msg` through its mute seam. Hytale tells plugins
 * nothing before a player's command runs, so `mutes.blocked-commands` has nothing to stop there.
 */
public class XBansHytale(init: JavaPluginInit) : HytaleBootstrap(init) {
    override fun setup() {
        val platform = HytalePlatform(this, XBansPlugin.NAME, XBansPlugin.VERSION)
        val family = platform.family
        val folder = platform.storage.root
        val files = JvmFiles(folder, family.family, platform.shipped(JvmFiles.LANGUAGES), platform.log)
        val server = HytaleBansServer(platform)
        val config = files.config()
        val drivers = Drivers(XBansHytale::class.java.classLoader, platform.drivers())
        // The server's folder: a network moving a Bukkit server's bans brings its plugins' folders
        // to mods/. Minecraft's own ban lists don't apply here.
        val home = platform.modsFolder.parent
        val xbans = XBansPlugin(
            platform, server, files, family.players, platform.players, family.players,
            opener = JvmDatabase(family.family, folder, platform.modsFolder.resolve(HytaleFamily.FOLDER), drivers, platform.log),
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            imports = FileImports(home, platform.modsFolder, drivers, platform.log, listOf("essentials", "litebans", "advancedban")),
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
        // zChat's API, if zChat is on this server (an optional dependency, so its classes are in reach).
        platform.events.subscribe(ServerStartedEvent.TYPE) {
            xbans.ready.whenComplete { _, _ -> ZChatMutes.fabricApi()?.let { ZChatMutes.register(it, xbans, xbans.log) } }
        }
        // No update checker on Hytale yet (platform-hytale).
        platform.events.subscribe(ServerStoppingEvent.TYPE) {
            try {
                xbans.stop().get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xBans' database didn't finish saving in time: $e")
            }
        }
        // bStats: bstats.org/plugin/hytale/xBans/35778.
        platform.metrics(35778)
        platform.log.info("xBans ${xbans.version} on ${platform.name}")
    }

    private fun listen(platform: HytalePlatform, xbans: XBansPlugin, server: HytaleBansServer) {
        // The door: Hytale's connection setup, once the player's uuid and name are known and before
        // they're in a world. It's off the worlds' threads, so it may wait for the bans just after a start.
        eventRegistry.register(PlayerSetupConnectEvent::class.java) { event ->
            if (event.isCancelled) return@register
            val player = event.uuid.toPlayerRef()
            val name = event.username
            val address = HytaleBansServer.address(event.packetHandler.channel.remoteAddress())
            val screen = if (!waitForBans(xbans)) xbans.denied(player, name, null)
            else xbans.banOnJoin(player, address)?.let { xbans.denied(player, name, it) }
            if (screen != null) {
                event.reason = HytaleRenderer.draw(screen)
                event.isCancelled = true
            }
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
