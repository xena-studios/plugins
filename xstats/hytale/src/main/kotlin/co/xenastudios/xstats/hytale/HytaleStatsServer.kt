package co.xenastudios.xstats.hytale

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.javaUuid
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.hytale.HytalePlatform
import co.xenastudios.core.hytale.HytaleRenderer
import co.xenastudios.core.hytale.location
import co.xenastudios.core.hytale.player
import co.xenastudios.core.hytale.ref
import co.xenastudios.xstats.stat.Catalog
import co.xenastudios.xstats.StatsServer
import co.xenastudios.xstats.data.Event
import com.hypixel.hytale.server.core.universe.Universe
import com.hypixel.hytale.server.core.universe.PlayerRef as HytalePlayer

/**
 * What xStats asks of a Hytale server (experimental, not yet tried in-game): who's online, text,
 * permissions, and each player's reading, which on Hytale is where they look (for AFK) and
 * nothing of Minecraft's: Hytale keeps no stat counters a plugin reads, so xStats' own (playtime,
 * sessions, AFK time) and the family's (xMoney, xBans, xTeleport, zChat) are the stats here.
 * No boards (Hytale has no text displays a plugin places) and no ban list of the server's own to
 * leave out of leaderboards (xBans' bans are, when it's there).
 */
internal class HytaleStatsServer(
    private val platform: HytalePlatform?,
    /** The players online: Hytale's universe, but in tests. */
    private val everyone: () -> Collection<HytalePlayer> = { Universe.get()?.players.orEmpty() },
    private val online: (PlayerRef) -> HytalePlayer? = { Universe.get()?.player(it) },
) : StatsServer {

    override fun about(): Map<String, String> = platform?.about().orEmpty()

    override fun online(): List<PlayerRef> = everyone().map { it.ref }

    override fun isOnline(player: PlayerRef): Boolean = online(player) != null

    // A milestone's or streak's command, as the console.
    override fun dispatch(line: String) {
        val platform = platform ?: return
        platform.scheduler.run(co.xenastudios.core.common.scheduler.Where.Global) { _ ->
            try {
                com.hypixel.hytale.server.core.command.system.CommandManager.get()
                    .handleCommand(com.hypixel.hytale.server.core.console.ConsoleSender.INSTANCE, line)
            } catch (e: Exception) {
                platform.log.warn("A reward's command failed: $line ($e)")
            }
        }
    }

    override fun send(player: PlayerRef, message: Component) {
        platform?.delivery?.deliver(player, HytaleRenderer.draw(message))
    }

    override fun hasPermission(player: PlayerRef, node: String): Boolean =
        online(player) != null && platform?.permissions?.has(player.javaUuid, node) == true

    override fun look(player: PlayerRef): Long = online(player)?.location?.let { co.xenastudios.core.common.family.Afk.look(it.yaw, it.pitch) } ?: Long.MIN_VALUE

    override fun read(player: PlayerRef, stats: Catalog.Snapshot, quit: Boolean, placeholders: Boolean): Event.Sample? {
        val p = online(player) ?: return null
        // Nothing of Minecraft's to read; a placeholder plugin neither.
        val raw = LongArray(stats.width) { Event.Sample.NOT_READ }
        val at = p.location
        return Event.Sample(player, p.username, System.currentTimeMillis(), raw, at?.yaw ?: 0f, at?.pitch ?: 0f, hasPermission(player, EXCLUDE), quit)
    }

    override fun worlds(): List<String> = Universe.get()?.worlds?.keys?.sorted().orEmpty()

    internal companion object {
        const val EXCLUDE: String = "xstats.leaderboard.exclude"
    }
}
