package co.xenastudios.xlimbo.proxy

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.proxy.ProxyChannel
import co.xenastudios.core.common.proxy.ProxyPayload

/**
 * What xLimbo's two sides say on `xena:xlimbo` (decisions/2026-11-29-xlimbo-velocity-companion.md),
 * signed with the network's secret like every Xena channel:
 *
 * - [HELLO], the limbo server to the proxy: its `main-server`, the server it sends players to
 *   when the proxy hasn't said where else. Sent as players arrive, at most every few seconds.
 * - [STATE], the proxy to the limbo server: how often it asks, which servers answered, and where
 *   each player waiting there goes back to. Sent every `check-every` seconds while anyone waits,
 *   and a moment after each arrival. A big limbo's players are split over several, each whole.
 */
public object Wire {
    public const val HELLO: String = "hello"
    public const val STATE: String = "state"

    /** The players one [STATE] carries at most: 16 bytes and a short each, well under the payload's limit. */
    public const val PLAYERS_PER_STATE: Int = 1000

    /** One [STATE]: [interval] seconds between asks, each server's answer, and each waiting player's server. */
    public class State(
        public val interval: Int,
        public val up: Map<String, Boolean>,
        public val targets: Map<PlayerRef, String>,
    )

    public fun hello(mainServer: String): ByteArray = ProxyPayload.write { text(mainServer) }

    public fun readHello(payload: ByteArray): String? = ProxyPayload.read(payload) { text() }

    /** [targets] as one or more [STATE] payloads, each with every server's answer. */
    public fun states(interval: Int, up: Map<String, Boolean>, targets: Map<PlayerRef, String>): List<ByteArray> {
        val servers = (up.keys + targets.values).distinct()
        val index = HashMap<String, Int>(servers.size * 2)
        servers.forEachIndexed { i, name -> index[name] = i }
        val chunks = if (targets.isEmpty()) listOf(emptyList()) else targets.entries.chunked(PLAYERS_PER_STATE)
        return chunks.map { chunk ->
            ProxyPayload.write {
                byte(VERSION)
                int(interval)
                int(servers.size)
                for (name in servers) {
                    text(name)
                    // Unknown counts as down: a server nobody has asked about isn't one to send players to.
                    boolean(up[name] == true)
                }
                int(chunk.size)
                for ((player, server) in chunk) {
                    player(player)
                    int(index.getValue(server))
                }
            }.also { require(it.size <= ProxyChannel.MAX_PAYLOAD) { "a state of ${it.size} bytes" } }
        }
    }

    /** A [STATE] payload read, or `null` if it isn't one this version reads. */
    public fun readState(payload: ByteArray): State? = try {
        ProxyPayload.read(payload) { state() }
    } catch (e: IllegalArgumentException) {
        null
    } catch (e: IndexOutOfBoundsException) {
        null
    }

    private fun ProxyPayload.Reader.state(): State {
        require(byte() == VERSION)
        val interval = int()
        val count = int()
        require(count in 0..10_000)
        val names = ArrayList<String>(count)
        val up = LinkedHashMap<String, Boolean>(count * 2)
        repeat(count) {
            val name = text()
            names += name
            up[name] = boolean()
        }
        val players = int()
        require(players in 0..PLAYERS_PER_STATE)
        val targets = HashMap<PlayerRef, String>(players * 2)
        repeat(players) {
            val player = player()
            targets[player] = names[int()]
        }
        return State(interval, up, targets)
    }

    // A STATE's first byte: a later version that sends more says so, and this one ignores it.
    private const val VERSION = 1
}
