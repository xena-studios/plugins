package co.xenastudios.xlimbo

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.event.Subscription
import co.xenastudios.core.common.concurrentMap
import co.xenastudios.core.common.proxy.Peer
import co.xenastudios.core.common.proxy.ProxyChannel
import co.xenastudios.core.common.proxy.ProxyMessage
import co.xenastudios.core.common.proxy.ProxyListener
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.scheduler.now
import co.xenastudios.xlimbo.config.XLimboConfig
import co.xenastudios.xlimbo.proxy.Wire
import kotlin.concurrent.Volatile

/**
 * The limbo server's end of xLimbo's Velocity companion (decisions/2026-11-29-xlimbo-velocity-companion.md),
 * with `send-back.via: proxy`: what the proxy says about the network, on `xena:xlimbo`. While it
 * speaks ([active]), its word replaces server-check: each player goes back to the server they came
 * from ([target]) as soon as the proxy saw it answer ([isUp]), paced by the queue, and the limbo
 * server pings nothing itself. When it stops speaking for three of its intervals, server-check and
 * auto-join are as the config says again.
 *
 * Messages arrive off the server thread; what they change is read from anywhere, and the plugin
 * hears of a change of [active] on the server thread.
 */
public class ProxyLink(private val plugin: XLimboPlugin, private val channel: ProxyChannel) : ProxyListener {
    // When the proxy last spoke, in the plugin's elapsed milliseconds; never, until it does.
    @Volatile
    private var heardAt = NEVER

    @Volatile
    private var interval = 5

    @Volatile
    private var helloAt = NEVER

    /** Each server's last answer, as the proxy saw it. */
    @Volatile
    public var up: Map<String, Boolean> = emptyMap()
        private set

    private val targets = concurrentMap<PlayerRef, String>()

    private var subscription: Subscription? = null

    /** Starts hearing the proxy. */
    public fun start() {
        subscription = channel.listen(Wire.STATE, this)
    }

    /** Stops hearing it: the plugin is stopping. */
    public fun close() {
        subscription?.cancel()
        subscription = null
        heardAt = NEVER
    }

    /** Whether the proxy spoke within its last three intervals (at least 15 seconds). Any thread. */
    public val active: Boolean
        get() {
            val heard = heardAt
            return heard != NEVER && plugin.now() - heard <= maxOf(interval * 3_000L, 15_000L)
        }

    /** The server the proxy says [player] goes back to, or `null` if it hasn't said. Any thread. */
    public fun target(player: PlayerRef): String? = targets[player]

    /** Whether the proxy saw [server] answer last time it asked. Any thread. */
    public fun isUp(server: String): Boolean = up[server] == true

    /** [player] left limbo: their way back is the proxy's to say again if they return. */
    internal fun forget(player: PlayerRef) {
        targets.remove(player)
    }

    /**
     * Tells the proxy this server's `main-server`, for the players it has no other server for: as
     * players arrive, at most every five seconds. Server thread.
     */
    internal fun hello() {
        val now = plugin.now()
        if (helloAt != NEVER && now - helloAt < 5_000) return
        helloAt = now
        channel.send(Peer.Proxy, Wire.HELLO, Wire.hello(plugin.config[XLimboConfig.mainServer]))
    }

    override fun received(message: ProxyMessage) {
        val state = Wire.readState(message.payload) ?: return
        val was = active
        val before = up
        interval = state.interval.coerceIn(1, 300)
        up = state.up
        targets.putAll(state.targets)
        heardAt = plugin.now()
        plugin.platform.scheduler.now(Where.Global) { plugin.heard(this, before, was) }
    }

    private companion object {
        const val NEVER = Long.MIN_VALUE
    }
}
