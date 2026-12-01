package co.xenastudios.xbans.neoforge

import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.pendingOf
import co.xenastudios.core.common.i18n.LanguageTag
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.scheduler.later
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.neoforge.NeoForgePlatform
import co.xenastudios.core.neoforge.MinecraftRenderer
import co.xenastudios.core.neoforge.player
import co.xenastudios.core.neoforge.ref
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.core.jvm.i18n.LangFolder
import co.xenastudios.xbans.BansServer
import co.xenastudios.xbans.FileImports
import co.xenastudios.xbans.JvmDatabase
import co.xenastudios.xbans.JvmFiles
import co.xenastudios.xbans.Power
import co.xenastudios.xbans.XBansPlugin
import co.xenastudios.xbans.ZChatMutes
import co.xenastudios.xbans.config.XBansConfig
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import java.nio.charset.StandardCharsets
import java.time.ZoneId
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.toKotlinUuid
import net.neoforged.bus.api.EventPriority
import net.neoforged.fml.ModList
import net.neoforged.fml.common.Mod
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.fml.loading.FMLPaths
import net.neoforged.neoforge.event.server.ServerStartedEvent
import net.neoforged.neoforge.event.CommandEvent
import net.neoforged.neoforge.event.ServerChatEvent
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.event.server.ServerStoppingEvent

/**
 * xBans as a server-side NeoForge mod: the shared plugin on platform-neoforge. `config.yml` (in
 * `config/xbans/`) is read as the mod starts, so its commands are registered when Minecraft builds
 * its command tree; the database is opened (its driver downloaded the first time: NeoForge servers
 * have none) and the bans read off the server thread. A banned player is refused as they log in,
 * before they're in the world (a task of the connection's configuration stage on NeoForge, Forge
 * 1.20.1's login negotiation, which wait up to 10 seconds for the bans just after a start), and
 * again at join; muted players' chat, `/me`, `/say` and `/teammsg` are stopped through the loader's
 * chat and command events, and zChat's `/msg` through its mute seam. Mutes for other commands,
 * signs, books and anvils are Bukkit's, as on Fabric.
 */
@Mod(XBansPlugin.PLUGIN_ID)
public class XBansMod {
    // NeoForge makes every mod at once, on several threads, before Minecraft is set up: the
    // plugin starts at common setup instead, on the main thread (NeoForgePlatform.whenSetUp).
    init {
        NeoForgePlatform.whenSetUp(XBansPlugin.PLUGIN_ID) { start() }
    }

    private fun start() {
        val platform = NeoForgePlatform(XBansPlugin.PLUGIN_ID, XBansPlugin.NAME)
        val family = platform.family
        val folder = platform.storage.root
        val files = JvmFiles(folder, family.family, shipped(), platform.log)
        val version = ModList.get().getModContainerById(XBansPlugin.PLUGIN_ID).map { it.modInfo.version.toString() }
            .orElse(XBansPlugin.VERSION).substringBefore('+')
        val server = NeoForgeBansServer(platform)
        val config = files.config()
        val drivers = Drivers(XBansMod::class.java.classLoader, platform.drivers(XBansMod::class.java.classLoader))
        val gameDir = FMLPaths.GAMEDIR.get()
        val xbans = XBansPlugin(
            platform, server, files, family.players, platform.players, family.players,
            opener = JvmDatabase(family.family, folder, FMLPaths.CONFIGDIR.get().resolve("xena"), drivers, platform.log),
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            // The server's own ban lists; the other importers read Bukkit plugins' files.
            imports = FileImports(gameDir, gameDir.resolve("mods"), drivers, platform.log, listOf("vanilla")),
            version = version,
        )
        platform.commands.feedback = xbans.texts.feedback
        xbans.start(config)
        xbans.open()
        platform.scheduler.run(Where.Async) { _ ->
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { _ -> xbans.apply(loaded) }
        }
        listen(platform, xbans, server)
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ServerStartedEvent::class.java) { _ ->
            xbans.ready.whenComplete { _, _ -> ZChatMutes.fabricApi()?.let { ZChatMutes.register(it, xbans, xbans.log) } }
        }
        // The update checker; bStats has no NeoForge platform, so there's no metrics here.
        xbans.updates = platform.checkUpdates(XBansPlugin.PLUGIN_ID, xbans.admin.updates, XBansConfig.updates.settings(config.config)) {
            xbans.texts.translations
        }
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ServerStoppingEvent::class.java) { _ ->
            try {
                xbans.stop().get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xBans' database didn't finish saving in time: $e")
            }
        }
        platform.log.info("xBans ${xbans.version} on ${platform.name}")
    }

    private fun listen(platform: NeoForgePlatform, xbans: XBansPlugin, server: NeoForgeBansServer) {
        val game = NeoForge.EVENT_BUS
        //? if !forge {
        // The door: once the player's profile is known, before they're in the world. NeoForge
        // asks for a connection's configuration tasks on the mod's own bus.
        ModList.get().getModContainerById(XBansPlugin.PLUGIN_ID).orElse(null)?.eventBus?.addListener(
            EventPriority.NORMAL, false, net.neoforged.neoforge.network.event.RegisterConfigurationTasksEvent::class.java,
        ) { event ->
            val listener = event.listener as? net.minecraft.server.network.ServerConfigurationPacketListenerImpl ?: return@addListener
            event.register(BanDoor(platform, xbans, listener))
        }
        //?} else {
        /*// Forge 1.20.1's door: its login negotiation, once the profile is known. A refused login is
        // held (a wait that never ends) until its connection closes, as on Fabric 1.20.1.
        game.addListener(EventPriority.NORMAL, false, net.minecraftforge.event.entity.player.PlayerNegotiationEvent::class.java) { event ->
            val profile = event.profile
            val name = profile.name
            // An offline-mode server's profile has no uuid yet here: it's the name's (as Minecraft makes it after).
            val id = profile.id ?: java.util.UUID.nameUUIDFromBytes("OfflinePlayer:$name".toByteArray(StandardCharsets.UTF_8))
            val player = PlayerRef.of(id.toKotlinUuid())
            val address = (event.connection.remoteAddress as? java.net.InetSocketAddress)?.address?.hostAddress
            val refused = {
                val screen = if (xbans.backend == null) xbans.denied(player, name, null)
                else xbans.banOnJoin(player, address)?.let { xbans.denied(player, name, it) }
                screen?.let {
                    // The ban screen, as vanilla's login listener sends it, then the connection closed.
                    val text = MinecraftRenderer.draw(it)
                    event.connection.send(net.minecraft.network.protocol.login.ClientboundLoginDisconnectPacket(text))
                    event.connection.disconnect(text)
                }
                screen != null
            }
            if (xbans.backend != null) {
                if (refused()) event.enqueueWork(CompletableFuture<Void>())
            } else {
                // Just after a start: the login waits for the bans, at most 10 seconds, without the server thread.
                val waited = CompletableFuture<Unit>()
                xbans.ready.whenComplete { _, _ -> waited.complete(Unit) }
                platform.scheduler.later(Where.Async, XBansPlugin.WAIT_SECONDS.seconds) { _ -> waited.complete(Unit) }
                val decided = CompletableFuture<Void>()
                val decide = Runnable { if (!refused()) decided.complete(null) }
                waited.thenRun { platform.server?.execute(decide) ?: decide.run() }
                event.enqueueWork(decided)
            }
        }
        *///?}
        game.addListener(EventPriority.NORMAL, false, PlayerEvent.PlayerLoggedInEvent::class.java) { event ->
            val player = event.entity as? ServerPlayer ?: return@addListener
            val ban = xbans.joined(player.ref, player.scoreboardName, player.ipAddress)
            if (ban != null || xbans.backend == null) {
                xbans.sessions.quietQuit(player.ref)
                player.connection.disconnect(MinecraftRenderer.draw(xbans.denied(player.ref, player.scoreboardName, ban)))
            }
        }
        game.addListener(EventPriority.NORMAL, false, PlayerEvent.PlayerLoggedOutEvent::class.java) { event ->
            (event.entity as? ServerPlayer)?.let { xbans.quit(it.ref) }
        }
        // Before the chat bridge's listeners (zChat's), which run at NORMAL and after.
        game.addListener(EventPriority.HIGH, false, ServerChatEvent::class.java) { event ->
            if (!allowed(xbans, server, event.player)) event.isCanceled = true
        }
        // The commands that broadcast a player's message, as Fabric's ALLOW_COMMAND_MESSAGE hears.
        game.addListener(EventPriority.HIGH, false, CommandEvent::class.java) { event ->
            val parsed = event.parseResults
            val player = parsed.context.source.player ?: return@addListener
            val root = parsed.context.nodes.firstOrNull()?.node?.name ?: return@addListener
            if (root in MESSAGE_COMMANDS && !allowed(xbans, server, player)) event.isCanceled = true
        }
    }

    private val MESSAGE_COMMANDS = setOf("me", "say", "teammsg", "tm")

    private fun allowed(xbans: XBansPlugin, server: NeoForgeBansServer, player: ServerPlayer): Boolean {
        val mute = xbans.muteOf(player.ref) ?: return true
        xbans.mutedMessage(player.ref, mute)?.let { server.send(player.ref, it) }
        return false
    }

    // The jar's translations, from this mod's own module: NeoForge's game loader looks a
    // resource outside a package up in every mod, so lang/ could be another mod's.
    private fun shipped(): Map<LanguageTag, String> {
        val module = XBansMod::class.java.module
        fun read(path: String): String? = module.getResourceAsStream(path)?.use { String(it.readBytes(), StandardCharsets.UTF_8) }
        val out = LinkedHashMap<LanguageTag, String>()
        // The shrunk jar has them in one entry (LangFolder.BUNDLE); a dev build, one file each.
        val bundle = read(LangFolder.BUNDLE)?.let { LangFolder.bundle(it) }.orEmpty()
        for (tag in JvmFiles.LANGUAGES) {
            val text = read("lang/$tag.yml") ?: bundle[tag.toString()] ?: continue
            out[tag] = text
        }
        return out
    }
}

//? if !forge {
/**
 * xBans' door on NeoForge: a task of the connection's configuration stage (1.20.2 on), when the
 * player's profile is known and they aren't in the world yet. A banned player is turned away with
 * the ban screen; anyone else goes on to the next task. Just after a start it waits for the bans,
 * at most 10 seconds, without the server thread, as on Fabric. An address ban is checked at join,
 * where the address is the player's: the configuration listener keeps its connection to itself.
 */
internal class BanDoor(
    private val platform: NeoForgePlatform,
    private val xbans: XBansPlugin,
    private val listener: net.minecraft.server.network.ServerConfigurationPacketListenerImpl,
) : net.minecraft.server.network.ConfigurationTask {
    override fun type(): net.minecraft.server.network.ConfigurationTask.Type = TYPE

    override fun start(sender: java.util.function.Consumer<net.minecraft.network.protocol.Packet<*>>) {
        if (xbans.backend != null) {
            decide()
            return
        }
        val waited = CompletableFuture<Unit>()
        xbans.ready.whenComplete { _, _ -> waited.complete(Unit) }
        platform.scheduler.later(Where.Async, XBansPlugin.WAIT_SECONDS.seconds) { _ -> waited.complete(Unit) }
        waited.thenRun { platform.server?.execute(::decide) ?: decide() }
    }

    private fun decide() {
        val profile = listener.owner
        val player = PlayerRef.of(profile.id.toKotlinUuid())
        val name = profile.name
        val screen = if (xbans.backend == null) xbans.denied(player, name, null)
        else xbans.banOnJoin(player, null)?.let { xbans.denied(player, name, it) }
        if (screen != null) listener.disconnect(MinecraftRenderer.draw(screen)) else listener.finishCurrentTask(TYPE)
    }

    private companion object {
        val TYPE = net.minecraft.server.network.ConfigurationTask.Type("xbans:ban_check")
    }
}
//?}

/** xBans' [BansServer] on NeoForge, as on Fabric: Minecraft's players, on the server thread. */
internal class NeoForgeBansServer(private val platform: NeoForgePlatform) : BansServer {
    private val zone = ZoneId.systemDefault()

    private fun server(): MinecraftServer? = platform.server

    private fun player(ref: PlayerRef): ServerPlayer? = server()?.player(ref)

    private fun onServer(work: () -> Unit) {
        val server = server() ?: return
        if (server.isSameThread) work() else server.execute(work)
    }

    override fun online(): List<PlayerRef> = server()?.playerList?.players?.map { it.ref }.orEmpty()

    override fun isOnline(player: PlayerRef): Boolean = player(player) != null

    override fun name(player: PlayerRef): String? = player(player)?.scoreboardName

    override fun address(player: PlayerRef): String? = player(player)?.ipAddress

    override fun send(player: PlayerRef, message: Component) {
        val text = MinecraftRenderer.draw(message)
        onServer { player(player)?.sendSystemMessage(text) }
    }

    override fun console(message: Component) {
        platform.log.info(message.plain())
    }

    override fun kick(player: PlayerRef, screen: Component, quiet: Boolean) {
        val text = MinecraftRenderer.draw(screen)
        onServer { player(player)?.connection?.disconnect(text) }
    }

    override fun hasPermission(player: PlayerRef, node: String): Boolean = player(player)?.let { platform.permissions.has(it, node) } ?: false

    // The permission API answers one node at a time: 1 to 100, then the round numbers to 1,000.
    override fun weight(player: PlayerRef): Int {
        val p = player(player) ?: return 0
        for (n in WEIGHTS) if (platform.permissions.has(p, Power.WEIGHT_PREFIX + n)) return n
        return 0
    }

    override fun dispatch(line: String) {
        onServer {
            val server = server() ?: return@onServer
            server.commands.performPrefixedCommand(server.createCommandSourceStack(), line)
        }
    }

    // As on Fabric, mutes don't look other commands up here.
    override fun commandNames(label: String): List<String>? = null

    // An offline-mode server's uuid for a name; an online one's players have joined, which the family's cache knows.
    override fun lookup(name: String): Pending<Pair<PlayerRef, String>?> {
        val server = server() ?: return pendingOf(null)
        if (server.usesAuthentication()) return pendingOf(null)
        val id = java.util.UUID.nameUUIDFromBytes("OfflinePlayer:$name".toByteArray(StandardCharsets.UTF_8))
        return pendingOf(PlayerRef.of(id.toKotlinUuid()) to name)
    }

    override fun utcOffsetSeconds(epochMillis: Long): Int = zone.rules.getOffset(java.time.Instant.ofEpochMilli(epochMillis)).totalSeconds

    // The player's own command, with their permission level: a menu's "teleport to them".
    override fun runAs(player: PlayerRef, line: String): Boolean {
        val server = server() ?: return false
        val p = player(player) ?: return false
        server.commands.performPrefixedCommand(p.createCommandSourceStack(), line)
        return true
    }

    // Through an object of its own, so the platform's menus class isn't loaded to check this one as the server starts.
    override fun menus(): co.xenastudios.core.common.menu.Menus? = NeoForgeBansMenus.of(platform)

    companion object {
        val WEIGHTS: IntArray = ((1000 downTo 101 step 50) + (100 downTo 1)).toIntArray()
    }
}

/** The platform's chest menus, the first time xBans opens one. */
internal object NeoForgeBansMenus {
    fun of(platform: NeoForgePlatform): co.xenastudios.core.common.menu.Menus = platform.menus
}
