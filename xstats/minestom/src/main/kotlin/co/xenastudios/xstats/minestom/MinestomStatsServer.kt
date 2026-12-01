package co.xenastudios.xstats.minestom

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.minestom.MinestomPlatform
import co.xenastudios.core.minestom.MinestomRenderer
import co.xenastudios.core.minestom.onlinePlayer
import co.xenastudios.core.minestom.onlinePlayers
import co.xenastudios.core.minestom.ref
import co.xenastudios.xstats.BoardHost
import co.xenastudios.xstats.StatsServer
import co.xenastudios.xstats.data.Event
import co.xenastudios.xstats.stat.Catalog
import net.minestom.server.MinecraftServer

/**
 * xStats' [StatsServer] on Minestom. **Minestom keeps no statistics** (it runs none of vanilla's
 * mechanics, and has no stat counters to read), so there's no [vanilla] reader: a stat whose source
 * is one of Minecraft's (`player_kills`, `deaths`, `mined:*`, distances...) reads nothing at a save
 * and keeps what it had, such as the history `/xstats import` read from a world brought from another
 * server. Each reading still has where the player looks, which xStats' own playtime needs (time
 * standing still with the camera unmoved isn't counted); sessions are counted at each join, and the
 * family's stats come through their APIs. No placeholder plugin and no ban list of Minestom's own.
 * Boards are text displays ([MinestomBoards]).
 */
internal class MinestomStatsServer(private val platform: MinestomPlatform) : StatsServer {
    private val madeBoards = MinestomBoards(platform)

    override val boards: BoardHost get() = madeBoards

    /** The instances, by the name the program gave them (else their UUID), as a board stores them. */
    override fun worlds(): List<String> =
        if (MinecraftServer.process() == null) emptyList() else MinecraftServer.getInstanceManager().instances.map { it.ref.name }

    override fun about(): Map<String, String> = platform.about()

    override fun online(): List<PlayerRef> = onlinePlayers().map { it.ref }

    override fun isOnline(player: PlayerRef): Boolean = onlinePlayer(player) != null

    // A milestone's or streak's command, as the server's console.
    override fun dispatch(line: String) {
        platform.scheduler.run(co.xenastudios.core.common.scheduler.Where.Global) { _ ->
            try {
                MinecraftServer.getCommandManager().executeServerCommand(line)
            } catch (e: Exception) {
                platform.log.warn("A reward's command failed: $line ($e)")
            }
        }
    }

    override fun send(player: PlayerRef, message: Component) {
        platform.delivery.deliver(player, MinestomRenderer.draw(message))
    }

    override fun hasPermission(player: PlayerRef, node: String): Boolean = onlinePlayer(player)?.let { platform.permissions.has(it, node) } ?: false

    override fun look(player: PlayerRef): Long = onlinePlayer(player)?.position?.let { co.xenastudios.core.common.family.Afk.look(it.yaw(), it.pitch()) } ?: Long.MIN_VALUE

    override fun read(player: PlayerRef, stats: Catalog.Snapshot, quit: Boolean, placeholders: Boolean): Event.Sample? {
        val online = onlinePlayer(player) ?: return null
        // Nothing of Minecraft's to read: every stat's slot is left as it was.
        val raw = LongArray(stats.width) { Event.Sample.NOT_READ }
        val position = online.position
        return Event.Sample(player, online.username, System.currentTimeMillis(), raw, position.yaw(), position.pitch(),
            platform.permissions.has(online, "xstats.leaderboard.exclude"), quit)
    }

    /** The boards' displays taken away as the server stops: Minestom saves no entities. */
    fun closeBoards() {
        madeBoards.close()
    }
}
