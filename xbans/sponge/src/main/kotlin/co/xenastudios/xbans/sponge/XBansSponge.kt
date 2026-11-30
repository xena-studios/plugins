package co.xenastudios.xbans.sponge

import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.core.jvm.text.AdventureRenderer
import co.xenastudios.core.sponge.PlayerJoinEvent
import co.xenastudios.core.sponge.PlayerQuitEvent
import co.xenastudios.core.sponge.ServerStartedEvent
import co.xenastudios.core.sponge.ServerStoppingEvent
import co.xenastudios.core.sponge.SpongeBootstrap
import co.xenastudios.core.sponge.SpongePlatform
import co.xenastudios.xbans.FileImports
import co.xenastudios.xbans.JvmDatabase
import co.xenastudios.xbans.JvmFiles
import co.xenastudios.xbans.XBansPlugin
import co.xenastudios.xbans.ZChatMutes
import co.xenastudios.xbans.config.XBansConfig
import com.google.inject.Inject
import org.spongepowered.api.Sponge
import org.spongepowered.api.command.CommandResult
import org.spongepowered.api.entity.living.player.server.ServerPlayer
import org.spongepowered.api.event.Cancellable
import org.spongepowered.api.event.Event
import org.spongepowered.api.event.Order
import org.spongepowered.api.event.command.ExecuteCommandEvent
import org.spongepowered.api.event.message.PlayerChatEvent
import org.spongepowered.api.event.network.ServerSideConnectionEvent
import org.spongepowered.plugin.PluginContainer
import java.util.concurrent.TimeUnit

/**
 * xBans as a Sponge plugin: the shared plugin on platform-sponge, made by Sponge as it constructs
 * plugins. `config.yml` (in `config/xbans/`) is read here, so the commands are there when Sponge
 * asks for them; the database is opened (its driver downloaded the first time: Sponge ships none)
 * and the bans read off the server thread. A banned player is refused at Sponge's login, before
 * they're in the world, and again at join; muted players' chat, `/me` and `/say` are stopped, and
 * zChat's `/msg` through its mute seam, as on Fabric.
 *
 * Sponge's login is on the server thread, so a login in the moments after a start, before the bans
 * are read, isn't waited for there (Fabric's login waits up to 10 seconds off it): it's refused
 * with the starting screen, as when the database can't be reached.
 */
public class XBansSponge @Inject constructor(container: PluginContainer) : SpongeBootstrap(container) {
    init {
        val platform = SpongePlatform(this, XBansPlugin.NAME, XBansPlugin.VERSION)
        val family = platform.family
        val folder = platform.storage.root
        val files = JvmFiles(folder, family.family, platform.shipped(JvmFiles.LANGUAGES), platform.log)
        val server = SpongeBansServer(platform)
        val config = files.config()
        val drivers = Drivers(XBansSponge::class.java.classLoader, platform.drivers())
        val gameDir = Sponge.game().gameDirectory()
        val xbans = XBansPlugin(
            platform, server, files, family.players, platform.players, family.players,
            opener = JvmDatabase(family.family, folder, platform.configRoot.resolve("xena"), drivers, platform.log),
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            // The server's own ban lists; the other importers read Bukkit plugins' files.
            imports = FileImports(gameDir, gameDir.resolve("mods"), drivers, platform.log, listOf("vanilla")),
            version = platform.version,
        )
        platform.commands.feedback = xbans.texts.feedback
        xbans.start(config)
        xbans.open()
        platform.scheduler.run(Where.Async) { _ ->
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { _ -> xbans.apply(loaded) }
        }
        listen(platform, xbans, server)
        platform.events.subscribe(ServerStartedEvent.TYPE) {
            xbans.ready.whenComplete { _, _ -> ZChatMutes.fabricApi()?.let { ZChatMutes.register(it, xbans, xbans.log) } }
        }
        // The update checker.
        xbans.updates = platform.checkUpdates(XBansPlugin.PLUGIN_ID, xbans.admin.updates, XBansConfig.updates.settings(config.config)) {
            xbans.texts.translations
        }
        // bStats: bstats.org/plugin/sponge/xBans/35761.
        platform.metrics(35761)
        platform.events.subscribe(ServerStoppingEvent.TYPE) {
            try {
                xbans.stop().get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xBans' database didn't finish saving in time: $e")
            }
        }
        platform.log.info("xBans ${xbans.version} on ${platform.name}")
    }

    private fun listen(platform: SpongePlatform, xbans: XBansPlugin, server: SpongeBansServer) {
        // The door: Sponge's login, once the player's profile is known and before they're in the world.
        platform.listen(ServerSideConnectionEvent.Login::class.java, Order.EARLY) { event ->
            val user = event.user()
            val player = user.uniqueId().toPlayerRef()
            val address = event.connection().address()?.address?.hostAddress
            val screen = if (xbans.backend == null) xbans.denied(player, user.name(), null)
            else xbans.banOnJoin(player, address)?.let { xbans.denied(player, user.name(), it) }
            if (screen != null) {
                event.setMessage(AdventureRenderer.draw(screen))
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
        // Chat, through the event the chat bridge picks for the line (Submit from API 17).
        val chat = chatEvent()
        val muted = { event: Event ->
            val player = event.cause().first(ServerPlayer::class.java).orElse(null)
            if (player != null && !(event as Cancellable).isCancelled && !allowed(xbans, server, player)) event.isCancelled = true
        }
        if (chat == null) platform.listen(PlayerChatEvent::class.java, Order.EARLY) { muted(it) } else platform.listen(chat, Order.EARLY) { muted(it) }
        // /me and /say, as Minecraft's message commands, and their minecraft: names.
        platform.listen(ExecuteCommandEvent.Pre::class.java, Order.EARLY) { event ->
            if (event.command().removePrefix("minecraft:") !in MESSAGE_COMMANDS) return@listen
            val player = event.commandCause().subject() as? ServerPlayer ?: return@listen
            if (allowed(xbans, server, player)) return@listen
            // A result as well, so the client isn't told the command doesn't exist (API 17 says so for a bare cancel).
            event.setResult(CommandResult.success())
            event.isCancelled = true
        }
    }

    private fun allowed(xbans: XBansPlugin, server: SpongeBansServer, player: ServerPlayer): Boolean {
        val ref = player.uniqueId().toPlayerRef()
        val mute = xbans.muteOf(ref) ?: return true
        xbans.mutedMessage(ref, mute)?.let { server.send(ref, it) }
        return false
    }

    private companion object {
        val MESSAGE_COMMANDS = setOf("me", "say")

        @Suppress("UNCHECKED_CAST")
        fun chatEvent(): Class<out Event>? = try {
            Class.forName("org.spongepowered.api.event.message.PlayerChatEvent\$Submit", false, XBansSponge::class.java.classLoader) as Class<out Event>
        } catch (_: ClassNotFoundException) {
            null
        }
    }
}
