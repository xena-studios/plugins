package co.xenastudios.xlimbo.proxy

import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.event.Subscription
import co.xenastudios.core.api.onSettled
import co.xenastudios.core.common.admin.Debug
import co.xenastudios.core.common.admin.HealthChecks
import co.xenastudios.core.common.admin.PasteService
import co.xenastudios.core.common.admin.RecentErrors
import co.xenastudios.core.common.command.AdminCommands
import co.xenastudios.core.common.command.CommandContext
import co.xenastudios.core.common.command.CommandDispatcher
import co.xenastudios.core.common.command.CommandHandler
import co.xenastudios.core.common.command.CommandRegistrar
import co.xenastudios.core.common.command.CommandTree
import co.xenastudios.core.common.command.ModuleReloader
import co.xenastudios.core.common.command.commands
import co.xenastudios.core.common.concurrentMap
import co.xenastudios.core.common.config.Config
import co.xenastudios.core.common.i18n.LanguageSource
import co.xenastudios.core.common.module.Module
import co.xenastudios.core.common.module.ModuleContext
import co.xenastudios.core.common.module.ModuleSet
import co.xenastudios.core.common.permission.PermissionRegistrar
import co.xenastudios.core.common.platform.Platform
import co.xenastudios.core.common.proxy.Peer
import co.xenastudios.core.common.proxy.ProxyChannel
import co.xenastudios.core.common.proxy.ProxyListener
import co.xenastudios.core.common.proxy.ProxyMessage
import co.xenastudios.core.common.proxy.Sent
import co.xenastudios.core.common.scheduler.Task
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.scheduler.every
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.common.update.UpdateChecker
import co.xenastudios.xlimbo.Loaded
import co.xenastudios.xlimbo.MessageSink
import co.xenastudios.xlimbo.Texts
import co.xenastudios.xlimbo.XLimboMessages
import co.xenastudios.xlimbo.XLimboPlugin
import co.xenastudios.xlimbo.config.XLimboProxyConfig
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.seconds

/**
 * What xLimbo's companion needs from the proxy it runs on: written once per proxy (on Velocity,
 * `VelocityLimboNetwork`). Any thread.
 */
public interface LimboNetwork : MessageSink {
    /** Whether the proxy has a server called [name]. */
    public fun hasServer(name: String): Boolean

    /** Who's on [server] now. */
    public fun on(server: String): List<PlayerRef>

    /** Asks [server] for its status, as a server list does: `true` once it answers, `false` if it doesn't. */
    public fun ping(server: String): Pending<Boolean>
}

/**
 * xLimbo's Velocity companion, the logic any proxy would share (decisions/2026-11-29-xlimbo-velocity-companion.md):
 *
 * - **Catching.** A player a server drops ([kicked]: it crashed, stopped or restarted, as
 *   `catch.reasons` tells), or who can't reach theirs as they join the network (down or full),
 *   goes to `limbo-server` instead of off the network, and it's remembered where they were going.
 *   A player moving between servers stays where they are, as the proxy has it.
 * - **Where each player goes back to.** The server they came from, however they reached limbo
 *   (caught here, the proxy's own `try` list, `/server`): kept until they leave limbo. One who
 *   joined limbo with none goes to the limbo server's `main-server`, which it says ([Wire.HELLO]).
 * - **Up or down.** While anyone is in limbo, every `check-every` seconds, each server they wait
 *   for is asked for its status, and the limbo server told ([Wire.STATE]) with where each player
 *   goes. Its queue sends them back, paced, as each one's server answers.
 *
 * `/xlimboproxy` (`/xlp`) holds `status`, `reload` and `debug`, so a player's `/xlimbo` still
 * reaches the limbo server. Events arrive on the proxy's threads; the state here is safe from any.
 */
public class XLimboProxy(
    public val platform: Platform,
    public val network: LimboNetwork,
    private val files: ProxyFiles,
    languages: LanguageSource,
    /** `xena:xlimbo`, to the limbo server. */
    private val channel: ProxyChannel,
    private val registrar: CommandRegistrar? = null,
    private val permissionRegistrar: PermissionRegistrar? = null,
    about: () -> Map<String, String> = { emptyMap() },
    paste: PasteService? = null,
    public val version: String = XLimboPlugin.VERSION,
) : ProxyListener {
    /** Where the companion's console lines go; the last 50 warnings and errors are kept for `/xlimboproxy debug`. */
    public val log: RecentErrors = RecentErrors(platform.log, platform.clock)

    public val texts: Texts = Texts(languages, network)

    private val modules = ModuleSet(platform)

    @Volatile
    public var config: Config = XLimboProxyConfig.defaults
        private set

    @Volatile
    private var problems: List<String> = emptyList()

    /** The server players wait on, as the config names it. */
    public val limbo: String get() = config[XLimboProxyConfig.limboServer]

    // Where players on their way to limbo, or in it, go back to.
    private val pending = concurrentMap<PlayerRef, String>()
    private val targets = concurrentMap<PlayerRef, String>()

    /** Each server's last answer to [ping]. */
    @Volatile
    public var up: Map<String, Boolean> = emptyMap()
        private set

    /** The limbo server's `main-server`, once it has said. */
    @Volatile
    public var mainServer: String? = null
        private set

    @Volatile
    private var pushing = false

    @Volatile
    private var warnedUnsigned = false

    private var hello: Subscription? = null

    public val admin: AdminCommands = AdminCommands(
        XLimboPlugin.PLUGIN_ID, XLimboPlugin.NAME, platform,
        ModuleReloader(modules, reloadFiles = { apply(files.load()) }, wanted = ::wanted),
        debug = object : () -> Debug {
            override fun invoke() = Debug(
                platform, "${XLimboPlugin.NAME} ${version} (Velocity companion)",
                listOf(HealthChecks.threading(platform), HealthChecks.modules(modules), HealthChecks.config { problems }),
                about = {
                    about() + mapOf(
                        "Limbo server" to "$limbo${if (network.hasServer(limbo)) "" else " (not one of the proxy's servers)"}",
                        "In limbo" to network.on(limbo).size.toString(),
                        "Main server" to (mainServer ?: "not said yet"),
                        "Servers" to up.entries.joinToString(", ") { "${it.key} ${if (it.value) "up" else "down"}" }.ifEmpty { "none asked" },
                        "Signed" to channel.ready.toString(),
                    )
                },
                errors = log, paste = paste,
            )
        },
        text = texts.admin,
    )

    /** What runs `/xlimboproxy`. */
    public val dispatcher: CommandDispatcher = CommandDispatcher(tree(), platform.clock, log)

    /** The platform's update checker, which the adapter starts. */
    @Volatile
    public var updates: UpdateChecker? = null

    private fun tree(): CommandTree = commands {
        root(ROOT, "Shows xLimbo's companion on the proxy, and holds its admin subcommands.", aliases = listOf("xlp")) {
            executes(Run(INFO))
            literal("info", "Shows the companion's version, and who's in limbo.") { executes(Run(INFO)) }
            literal("status", "The limbo server, and each server players wait for: up or down, and how many.", admin.admin) { executes(Run(STATUS)) }
            mount(admin)
        }
    }

    /** Starts the companion with what [ProxyFiles] read: the commands, the checks, the limbo server's hello. */
    public fun start(loaded: Loaded) {
        hello = channel.listen(Wire.HELLO, this)
        registrar?.sync(dispatcher)?.forEach(log::warn)
        permissionRegistrar?.sync(admin.permissions.permissions)
        apply(loaded)
    }

    /** Stops it: the checks, the commands. */
    public fun stop() {
        hello?.cancel()
        hello = null
        updates?.close()
        updates = null
        modules.clear()
        registrar?.clear()
        permissionRegistrar?.sync(emptyList())
    }

    /** Uses what [ProxyFiles] read; the problems found. */
    public fun apply(loaded: Loaded): List<String> {
        config = loaded.config
        texts.translations = loaded.translations
        problems = loaded.problems
        updates?.apply(XLimboProxyConfig.updates.settings(config))
        if (!network.hasServer(limbo)) texts.render(null, XLimboMessages.statusNoLimbo, "limbo" to limbo)?.let { log.warn(it.plain()) }
        modules.sync(wanted())
        return problems
    }

    // The checks, keyed by their interval, so a changed interval starts them again.
    private fun wanted(): Map<String, () -> Module> = mapOf("watch.${config[XLimboProxyConfig.checkEvery]}" to MakeWatching(this))

    // ---- what the proxy tells it ----

    /**
     * [player] was dropped by [from], or couldn't reach it as they joined the network, for
     * [reason] (the kick message's text and translation keys, or `null` for none: the server is
     * unreachable or crashed). The limbo server to send them to instead, or `null` to leave it to
     * the proxy. The adapter calls it only for a player with no other server to stay on.
     */
    public fun kicked(player: PlayerRef, from: String, reason: String?): String? {
        val config = config
        val limbo = config[XLimboProxyConfig.limboServer]
        if (from.equals(limbo, ignoreCase = true) || !network.hasServer(limbo)) return null
        val catch = config[XLimboProxyConfig.catching.servers]
        if (catch.isNotEmpty() && catch.none { it.equals(from, ignoreCase = true) }) return null
        if (config[XLimboProxyConfig.catching.ignore].any { it.equals(from, ignoreCase = true) }) return null
        if (reason != null) {
            val text = reason.lowercase()
            val reasons = config[XLimboProxyConfig.catching.reasons]
            if (reasons.none { it == "*" || (it.isNotBlank() && it.lowercase() in text) }) return null
        }
        pending[player] = from
        return limbo
    }

    /** What [kicked] players are told as they arrive in limbo, from [from], in their language; `null` for nothing. */
    public fun caughtMessage(player: PlayerRef, from: String): Component? = texts.render(player, XLimboMessages.caught, "server" to from)

    /** [player] is now on [to], from [from] (`null` as they join the network). */
    public fun switched(player: PlayerRef, from: String?, to: String) {
        val limbo = limbo
        if (!to.equals(limbo, ignoreCase = true)) {
            pending.remove(player)
            targets.remove(player)
            return
        }
        val target = pending.remove(player) ?: from?.takeIf { !it.equals(limbo, ignoreCase = true) }
        if (target != null) targets[player] = target
        // A moment later, so the limbo server knows them by then: where they go, and what's up.
        if (!pushing) {
            pushing = true
            platform.scheduler.run(Where.Global, ARRIVAL_DELAY) { _ ->
                pushing = false
                push()
            }
        }
    }

    /** [player] left the network. */
    public fun quit(player: PlayerRef) {
        pending.remove(player)
        targets.remove(player)
    }

    // The limbo server's hello: its main-server.
    override fun received(message: ProxyMessage) {
        val from = message.from as? Peer.Server ?: return
        if (!from.name.equals(limbo, ignoreCase = true)) return
        val main = Wire.readHello(message.payload) ?: return
        if (main != mainServer) mainServer = main
    }

    /** Where [player] goes back to: the server they came from, or the limbo server's main-server. */
    public fun target(player: PlayerRef): String? = targets[player] ?: mainServer

    // ---- asking, and telling the limbo server ----

    /** Asks each server someone in limbo waits for whether it's up, then tells the limbo server. Off the proxy's event threads. */
    internal fun check() {
        val waiting = network.on(limbo)
        if (waiting.isEmpty()) return
        val servers = waiting.mapNotNullTo(LinkedHashSet()) { target(it) }
        if (servers.isEmpty()) return push()
        val answers = concurrentMap<String, Boolean>()
        for (server in servers) {
            val asked = if (network.hasServer(server)) network.ping(server) else null
            if (asked == null) {
                answers[server] = false
                if (answers.size == servers.size) answered(answers)
                continue
            }
            asked.onSettled { ok, _ ->
                answers[server] = ok == true
                if (answers.size == servers.size) answered(answers)
            }
        }
    }

    private fun answered(answers: Map<String, Boolean>) {
        up = HashMap(answers)
        platform.scheduler.run(Where.Global) { _ -> push() }
    }

    /** Tells the limbo server where each player waiting there goes, and which of those servers are up. */
    internal fun push() {
        val waiting = network.on(limbo)
        if (waiting.isEmpty()) return
        val where = HashMap<PlayerRef, String>(waiting.size * 2)
        for (player in waiting) target(player)?.let { where[player] = it }
        for (payload in Wire.states(config[XLimboProxyConfig.checkEvery], up, where)) {
            val sent = channel.send(Peer.Server(limbo), Wire.STATE, payload)
            if (sent == Sent.NO_SECRET && !warnedUnsigned) {
                warnedUnsigned = true
                log.warn("xLimbo can't sign its messages to $limbo (no network secret), so the limbo server sends players to its main-server, as it would alone.")
            }
        }
    }

    // `/xlimboproxy` and its subcommands.
    private inner class Run(private val id: Int) : CommandHandler {
        override fun run(context: CommandContext) {
            val source = context.source
            val limbo = limbo
            val waiting = network.on(limbo)
            if (id == INFO) {
                texts.reply(source, XLimboMessages.proxyInfo, "version" to version, "platform" to platform.name, "limbo" to limbo, "count" to waiting.size)
                return
            }
            if (!network.hasServer(limbo)) return texts.reply(source, XLimboMessages.statusNoLimbo, "limbo" to limbo)
            texts.reply(source, XLimboMessages.statusLimbo, "limbo" to limbo, "count" to waiting.size)
            val counts = LinkedHashMap<String, Int>()
            for (player in waiting) target(player)?.let { counts[it] = (counts[it] ?: 0) + 1 }
            for ((server, count) in counts) {
                texts.reply(source, if (up[server] == true) XLimboMessages.statusUp else XLimboMessages.statusDown, "server" to server, "count" to count)
            }
            val main = mainServer
            if (main != null) texts.reply(source, XLimboMessages.statusMain, "server" to main) else texts.reply(source, XLimboMessages.statusNoMain)
        }
    }

    public companion object {
        /** `/xlimboproxy`, so a player's `/xlimbo` still reaches the limbo server. */
        public const val ROOT: String = "xlimboproxy"

        private val ARRIVAL_DELAY = 1.seconds
        private const val INFO = 0
        private const val STATUS = 1
    }
}

/** The companion's files: on the JVM, `JvmProxyFiles`. */
public fun interface ProxyFiles {
    public fun load(): Loaded
}

// Makes the checks' module: a class, not a lambda.
private class MakeWatching(private val proxy: XLimboProxy) : () -> Module {
    override fun invoke(): Module = Watching(proxy)
}

// The checks, every check-every seconds on the plugin's own thread; nothing while limbo is empty.
private class Watching(private val proxy: XLimboProxy) : Module {
    private var task: Task? = null

    override fun enable(context: ModuleContext) {
        val seconds = proxy.config[XLimboProxyConfig.checkEvery]
        task = context.scheduler.every(Where.Global, seconds.seconds) { _ -> proxy.check() }
    }

    override fun disable() {
        task?.cancel()
        task = null
    }

    // Keyed by its interval; the rest is read as it runs.
    override fun reload(context: ModuleContext): Boolean = true
}
