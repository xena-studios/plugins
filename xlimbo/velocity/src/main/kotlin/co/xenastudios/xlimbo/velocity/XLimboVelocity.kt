package co.xenastudios.xlimbo.velocity

import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.javaUuid
import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.core.common.family.PlayerCache
import co.xenastudios.core.common.family.PlayerStore
import co.xenastudios.core.common.scheduler.Task
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.i18n.LangFolder
import co.xenastudios.core.loader.PluginEntry
import co.xenastudios.core.loader.velocity.VelocityBootstrap
import co.xenastudios.core.velocity.VelocityPlatform
import co.xenastudios.xlimbo.JvmFiles
import co.xenastudios.xlimbo.XLimboPlugin
import co.xenastudios.xlimbo.config.XLimboProxyConfig
import co.xenastudios.xlimbo.proxy.JvmProxyFiles
import co.xenastudios.xlimbo.proxy.LimboNetwork
import co.xenastudios.xlimbo.proxy.XLimboProxy
import com.velocitypowered.api.event.EventHandler
import com.velocitypowered.api.event.connection.DisconnectEvent
import com.velocitypowered.api.event.player.KickedFromServerEvent
import com.velocitypowered.api.event.player.ServerConnectedEvent
import com.velocitypowered.api.proxy.server.PingOptions
import com.velocitypowered.api.proxy.server.ServerPing
import net.kyori.adventure.text.TextComponent
import net.kyori.adventure.text.TranslatableComponent
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import net.kyori.adventure.text.Component as Adventure

/**
 * xLimbo's companion on Velocity (decisions/2026-11-29-xlimbo-velocity-companion.md): a player a
 * server drops, or who can't reach theirs as they join, goes to the limbo server instead of the
 * menu ([KickedFromServerEvent]), and the limbo server is told where each player waiting there
 * goes back to and whether it's up, so its queue sends them home. The logic is common's
 * [XLimboProxy]; this is Velocity's events and pings. Its command is `/xlimboproxy` (`/xlp`),
 * so a player's `/xlimbo` still reaches the limbo server. Made on its own thread right after
 * enable, as xStats' proxy side is; a kick before then goes on as Velocity has it.
 */
public class XLimboVelocity(private val bootstrap: VelocityBootstrap) : PluginEntry {
    private var platform: VelocityPlatform? = null
    private val handlers = ArrayList<EventHandler<*>>()

    @Volatile
    private var xlimbo: XLimboProxy? = null

    override fun enable() {
        val started = System.nanoTime()
        val platform = VelocityPlatform.create(bootstrap, development = java.lang.Boolean.getBoolean("xena.development"))
        val family = platform.family
        val cache = PlayerCache(family.board, PlayerStore.InFile(family.folder), platform.scheduler, platform.clock, platform.log, XLimboPlugin.PLUGIN_ID)
        platform.record(cache)
        this.platform = platform
        register(platform, KickedFromServerEvent::class.java, Kicked(this))
        register(platform, ServerConnectedEvent::class.java, Switched(this))
        register(platform, DisconnectEvent::class.java, Quit(this))
        platform.scheduler.run(Where.Global, action = Make(platform, cache))
        val millis = (System.nanoTime() - started) / 1_000_000
        platform.log.info("xLimbo ${platform.container.description.version.orElse(XLimboPlugin.VERSION)} on ${platform.name}: catching players for limbo, enabled in $millis ms")
    }

    // A class, not a lambda (decisions/2026-11-25-a-lighter-core.md).
    private inner class Make(private val platform: VelocityPlatform, private val cache: PlayerCache) : (Task) -> Unit {
        override fun invoke(task: Task) {
            xlimbo = try {
                make(platform, cache)
            } catch (e: Throwable) {
                platform.log.error("xLimbo couldn't start.", e)
                return
            }
            // Players already in limbo, from before a restart of the plugin.
            val made = xlimbo ?: return
            for (player in platform.server.allPlayers) {
                player.currentServer.ifPresent { made.switched(player.uniqueId.toPlayerRef(), null, it.serverInfo.name) }
            }
        }
    }

    private fun make(platform: VelocityPlatform, cache: PlayerCache): XLimboProxy {
        val folder = bootstrap.dataFolder()
        val files = JvmProxyFiles(folder, platform.family, LangFolder.shipped(javaClass.classLoader, JvmFiles.LANGUAGES), platform.log)
        val config = files.config()
        val xlimbo = XLimboProxy(
            platform, VelocityLimboNetwork(platform), files, cache,
            channel = platform.proxyChannel(XLimboPlugin.PLUGIN_ID),
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            version = platform.container.description.version.orElse(XLimboPlugin.VERSION),
        )
        platform.commands.feedback = xlimbo.texts.feedback
        xlimbo.start(config)
        platform.scheduler.run(Where.Async) { _ ->
            cache.load()
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { _ -> xlimbo.apply(loaded) }
        }
        xlimbo.updates = platform.checkUpdates(XLimboPlugin.PLUGIN_ID, xlimbo.admin.updates, XLimboProxyConfig.updates.settings(config.config)) { xlimbo.texts.translations }
        // bStats: bstats.org/plugin/velocity/xLimbo/35784.
        platform.metrics(35784)
        return xlimbo
    }

    private fun <E : Any> register(platform: VelocityPlatform, type: Class<E>, handler: EventHandler<E>) {
        platform.server.eventManager.register(platform.bootstrap, type, NORMAL, handler)
        handlers += handler
    }

    // A server dropped a player, or they couldn't reach it. Only when they have no server to stay
    // on: Velocity says kickedDuringServerConnect for a player moving from one server to another.
    private class Kicked(private val entry: XLimboVelocity) : EventHandler<KickedFromServerEvent> {
        override fun execute(event: KickedFromServerEvent) {
            val xlimbo = entry.xlimbo ?: return
            if (event.kickedDuringServerConnect()) return
            val player = event.player.uniqueId.toPlayerRef()
            val from = event.server.serverInfo.name
            val reason = event.serverKickReason.orElse(null)?.let(::flatten)
            val limbo = xlimbo.kicked(player, from, reason) ?: return
            val target = entry.platform?.server?.getServer(limbo)?.orElse(null) ?: return
            val message = xlimbo.caughtMessage(player, from)?.let { entry.platform?.text?.renderer?.draw(it) } ?: Adventure.empty()
            event.result = KickedFromServerEvent.RedirectPlayer.create(target, message)
        }
    }

    private class Switched(private val entry: XLimboVelocity) : EventHandler<ServerConnectedEvent> {
        override fun execute(event: ServerConnectedEvent) {
            entry.xlimbo?.switched(event.player.uniqueId.toPlayerRef(), event.previousServer.orElse(null)?.serverInfo?.name, event.server.serverInfo.name)
        }
    }

    private class Quit(private val entry: XLimboVelocity) : EventHandler<DisconnectEvent> {
        override fun execute(event: DisconnectEvent) {
            entry.xlimbo?.quit(event.player.uniqueId.toPlayerRef())
        }
    }

    override fun disable() {
        val platform = platform ?: return
        for (handler in handlers) platform.server.eventManager.unregister(platform.bootstrap, handler)
        handlers.clear()
        val done = CountDownLatch(1)
        // On the plugin's thread, so after Make: whatever it made is stopped.
        platform.scheduler.run(Where.Global) { _ ->
            try {
                xlimbo?.stop()
            } finally {
                done.countDown()
            }
        }
        done.await(15, TimeUnit.SECONDS)
        platform.close()
        this.platform = null
        xlimbo = null
    }

    internal companion object {
        // Velocity's numeric priority for PostOrder.NORMAL.
        const val NORMAL: Short = 0

        /** A kick message's text and translation keys, lower case, for `catch.reasons`. */
        fun flatten(component: Adventure): String {
            val out = StringBuilder()
            fun walk(c: Adventure) {
                when (c) {
                    is TextComponent -> out.append(c.content())
                    is TranslatableComponent -> {
                        out.append(' ').append(c.key()).append(' ')
                        c.fallback()?.let { out.append(it).append(' ') }
                        for (argument in c.arguments()) walk(argument.asComponent())
                    }
                }
                for (child in c.children()) walk(child)
            }
            walk(component)
            return out.toString().lowercase()
        }
    }
}

/** The companion's [LimboNetwork] on Velocity: its servers, who's on them, and their status pings. */
internal class VelocityLimboNetwork(private val platform: VelocityPlatform) : LimboNetwork {
    private val proxy = platform.server

    override fun hasServer(name: String): Boolean = proxy.getServer(name).isPresent

    override fun on(server: String): List<PlayerRef> =
        proxy.getServer(server).map { registered -> registered.playersConnected.map { it.uniqueId.toPlayerRef() } }.orElse(emptyList())

    override fun ping(server: String): Pending<Boolean> {
        val registered = proxy.getServer(server).orElse(null) ?: return CompletableFuture.completedFuture(false)
        // A server only answers once it's started; one that hangs is down for this round.
        return registered.ping(OPTIONS).handle { ping: ServerPing?, error: Throwable? -> error == null && ping != null }
    }

    override fun send(player: PlayerRef, message: Component) {
        proxy.getPlayer(player.javaUuid).ifPresent { it.sendMessage(platform.text.renderer.draw(message)) }
    }

    private companion object {
        val OPTIONS: PingOptions = PingOptions.builder().timeout(java.time.Duration.ofSeconds(5)).build()
    }
}
