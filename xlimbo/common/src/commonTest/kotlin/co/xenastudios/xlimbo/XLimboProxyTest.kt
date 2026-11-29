package co.xenastudios.xlimbo

import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.pendingOf
import co.xenastudios.core.common.Outcome
import co.xenastudios.core.common.config.Config
import co.xenastudios.core.common.config.Configs
import co.xenastudios.core.common.i18n.LanguageSource
import co.xenastudios.core.common.i18n.Translations
import co.xenastudios.core.common.platform.Threading
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.testing.FakeCommandSource
import co.xenastudios.core.testing.FakeNetwork
import co.xenastudios.core.testing.FakePlatform
import co.xenastudios.core.testing.TestYaml
import co.xenastudios.xlimbo.config.XLimboConfig
import co.xenastudios.xlimbo.config.XLimboProxyConfig
import co.xenastudios.xlimbo.proxy.LimboNetwork
import co.xenastudios.xlimbo.proxy.Wire
import co.xenastudios.xlimbo.proxy.XLimboProxy
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * xLimbo's Velocity companion and the limbo server it talks to, on the fake network: who's caught,
 * where each goes back to, and the limbo server's queue sending them there on the proxy's word.
 */
class XLimboProxyTest {
    private val network = FakeNetwork()
    private val proxyPlatform = FakePlatform(Threading.PROXY)
    private val limboPlatform = FakePlatform(Threading.MAIN_THREAD)
    private val servers = FakeProxyServers()
    private var proxyConfig: Config = XLimboProxyConfig.defaults
    private val proxy = XLimboProxy(
        proxyPlatform, servers, { Loaded(proxyConfig, english()) }, servers,
        channel = network.proxyChannel(proxyPlatform, "xlimbo"),
    )

    private val server = FakeLimboServer(limboPlatform.scheduler)
    private var limboConfig: Config = load(XLimboConfig, "main-server: lobby\nqueue:\n  per-second: 0\n")
    private val plugin = XLimboPlugin(
        limboPlatform, server, { Loaded(limboConfig, english()) }, server, server, { _, _ -> false },
        channel = network.serverChannel("limbo", limboPlatform, "xlimbo"),
    )
    private val alex = FakeCommandSource.player("Alex", "xlimbo.join")
    private val steve = FakeCommandSource.player("Steve", "xlimbo.join")

    private fun english() = Translations.of(XLimboMessages.catalog, emptyMap())

    private fun load(schema: co.xenastudios.core.common.config.ConfigSchema, text: String): Config =
        (Configs.load(schema, text, TestYaml) as Outcome.Ok).value.config

    init {
        server.plugin = plugin
        limboPlatform.scheduler.runAs(Where.Global) { plugin.start(Loaded(limboConfig, english())) }
        proxyPlatform.scheduler.runAs(Where.Global) { proxy.start(Loaded(proxyConfig, english())) }
        settle()
    }

    @AfterTest
    fun stop() {
        limboPlatform.scheduler.runAs(Where.Global) { plugin.stop() }
        proxyPlatform.scheduler.runAs(Where.Global) { proxy.stop() }
        settle()
    }

    // Both sides' clocks move together, as two machines' do, and what each sent arrives.
    private fun pass(time: Duration) {
        var left = time
        while (left > Duration.ZERO) {
            val step = if (left > 500.milliseconds) 500.milliseconds else left
            proxyPlatform.scheduler.advance(step)
            limboPlatform.scheduler.advance(step)
            settle()
            left -= step
        }
    }

    private fun settle() {
        repeat(3) {
            proxyPlatform.scheduler.runPending()
            limboPlatform.scheduler.runPending()
        }
    }

    /** [who] is dropped by [from] with [reason], caught, and arrives on the limbo server. */
    private fun caught(who: FakeCommandSource, from: String, reason: String? = null) {
        val player = who.player!!
        assertEquals("limbo", proxy.kicked(player, from, reason), "$from's kick is caught")
        arrive(who, from)
    }

    private fun arrive(who: FakeCommandSource, from: String?) {
        val player = who.player!!
        servers.move(player, "limbo")
        network.join("limbo", player)
        server.join(who)
        proxy.switched(player, from, "limbo")
        settle()
    }

    @Test
    fun aServerGoingAwayIsCaughtAndABanIsNot() {
        val player = alex.player!!
        assertEquals("limbo", proxy.kicked(player, "survival", null), "a crash or an unreachable server: no message")
        assertEquals("limbo", proxy.kicked(player, "survival", " multiplayer.disconnect.server_shutdown "))
        assertEquals("limbo", proxy.kicked(player, "survival", "server closed"))
        assertEquals("limbo", proxy.kicked(player, "survival", "server is restarting"))
        assertNull(proxy.kicked(player, "survival", "you are banned from this server"), "a ban goes on as the proxy has it")
        assertNull(proxy.kicked(player, "limbo", null), "the limbo itself going down isn't caught")
        proxyConfig = load(XLimboProxyConfig, "catch:\n  servers: [survival]\n  ignore: [skyblock]\n")
        proxyPlatform.scheduler.runAs(Where.Global) { proxy.apply(Loaded(proxyConfig, english())) }
        assertNull(proxy.kicked(player, "creative", null), "only catch.servers")
        proxyConfig = load(XLimboProxyConfig, "catch:\n  ignore: [skyblock]\n  reasons: ['*']\n")
        proxyPlatform.scheduler.runAs(Where.Global) { proxy.apply(Loaded(proxyConfig, english())) }
        assertNull(proxy.kicked(player, "skyblock", null), "never catch.ignore")
        assertEquals("limbo", proxy.kicked(player, "creative", "you are banned"), "\"*\" catches every kick")
        servers.servers.remove("limbo")
        assertNull(proxy.kicked(player, "creative", null), "no limbo server, nobody caught")
        val told = proxy.caughtMessage(player, "survival")!!.plain()
        assertTrue("survival went down, so you're waiting in limbo" in told, told)
    }

    @Test
    fun eachPlayerGoesBackToTheirOwnServerAsSoonAsItsUp() {
        caught(alex, "survival")
        caught(steve, "creative")
        // The proxy asks every check-every seconds; neither answers yet.
        pass(6.seconds)
        assertTrue(plugin.link!!.active, "the limbo server heard the proxy")
        assertEquals("survival", plugin.link.target(alex.player!!))
        assertEquals("creative", plugin.link.target(steve.player!!))
        assertTrue(server.connected.isEmpty(), "nobody goes while their server is down: ${server.connected}")
        assertTrue("returns.companion.proxy" in plugin.modules.active, plugin.modules.active.toString())
        // survival comes back: Alex goes there, told so; Steve waits for creative.
        servers.up += "survival"
        pass(6.seconds)
        assertEquals(listOf(alex.player!! to "survival"), server.connected)
        assertTrue(server.messages(alex).any { "back up" in it }, server.messages(alex).toString())
        assertTrue(server.messages(steve).none { "back up" in it }, server.messages(steve).toString())
        servers.up += "creative"
        pass(6.seconds)
        assertEquals(steve.player!! to "creative", server.connected.last())
    }

    @Test
    fun aPlayerWithNoServerOfTheirOwnGoesToMainServerAndJoinTakesThemHome() {
        // Joined the limbo itself (the proxy's try list, a forced host): the limbo's main-server, from its hello.
        arrive(alex, null)
        pass(1.seconds)
        assertEquals("lobby", proxy.mainServer)
        caught(steve, "survival")
        servers.up += "lobby"
        pass(12.seconds)
        assertEquals(listOf(alex.player!! to "lobby"), server.connected, "Alex to main-server; Steve's survival is down")
        // /join goes to Steve's own server even while it's down: their choice.
        limboPlatform.scheduler.runAs(Where.Global) { plugin.join(steve.player!!) { } }
        assertEquals(steve.player!! to "survival", server.connected.last())
    }

    @Test
    fun whenTheProxyGoesQuietServerCheckAndAutoJoinAreBack() {
        limboConfig = load(XLimboConfig, "main-server: lobby\nauto-join:\n  enabled: true\n  delay-seconds: 60\n")
        limboPlatform.scheduler.runAs(Where.Global) { plugin.apply(Loaded(limboConfig, english())) }
        caught(alex, "survival")
        pass(6.seconds)
        assertTrue("returns.companion.proxy" in plugin.modules.active, plugin.modules.active.toString())
        // The proxy stops speaking (it was restarted without the companion).
        proxyPlatform.scheduler.runAs(Where.Global) { proxy.stop() }
        pass(20.seconds)
        assertTrue("returns.auto.proxy" in plugin.modules.active, plugin.modules.active.toString())
        pass(45.seconds)
        assertEquals(alex.player!! to "survival", server.connected.last(), "auto-join, to where the proxy last said")
    }

    @Test
    fun theStateSplitsABigLimboAndReadsBack() {
        val players = (1..2500).associate { PlayerRef.of(kotlin.uuid.Uuid.random()) to if (it % 2 == 0) "survival" else "creative" }
        val payloads = Wire.states(5, mapOf("survival" to true), players)
        assertEquals(3, payloads.size)
        val read = payloads.map { Wire.readState(it)!! }
        assertEquals(players, read.flatMap { it.targets.entries }.associate { it.key to it.value })
        assertTrue(read.all { it.up == mapOf("survival" to true, "creative" to false) }, read.first().up.toString())
        assertNull(Wire.readState(byteArrayOf(9, 9, 9)), "not a state")
        assertNull(Wire.readState(Wire.hello("lobby")), "a hello isn't a state")
    }

    @Test
    fun statusSaysWhoWaitsForWhat() {
        caught(alex, "survival")
        servers.up += "survival"
        proxyPlatform.scheduler.runAs(Where.Global) { proxy.check() }
        settle()
        val console = FakeCommandSource.console()
        proxyPlatform.scheduler.runAs(Where.Global) { proxy.dispatcher.dispatch(console, "xlimboproxy status") }
        settle()
        val said = console.replies.joinToString("\n")
        assertTrue("Limbo server limbo: 1 waiting" in said && "survival up, 1 waiting" in said, said)
    }
}

/** The proxy's servers for the companion's tests: who's on each, and which answer a ping. */
class FakeProxyServers : LimboNetwork, LanguageSource {
    val servers = linkedMapOf("lobby" to mutableSetOf<PlayerRef>(), "survival" to mutableSetOf(), "creative" to mutableSetOf(), "skyblock" to mutableSetOf(), "limbo" to mutableSetOf())
    val up = HashSet<String>()
    val sent = HashMap<PlayerRef, MutableList<String>>()

    fun move(player: PlayerRef, to: String) {
        for (on in servers.values) on -= player
        servers[to]?.add(player)
    }

    override fun hasServer(name: String): Boolean = name in servers

    override fun on(server: String): List<PlayerRef> = servers[server]?.toList().orEmpty()

    override fun ping(server: String): Pending<Boolean> = pendingOf(server in up)

    override fun send(player: PlayerRef, message: Component) {
        sent.getOrPut(player) { ArrayList() } += message.plain()
    }

    override fun clientLocale(player: PlayerRef): String? = null
}
