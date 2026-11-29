package co.xenastudios.xbans.minestom

import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.pendingOf
import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.minestom.MinestomPlatform
import co.xenastudios.core.minestom.MinestomRenderer
import co.xenastudios.core.minestom.onlinePlayer
import co.xenastudios.core.minestom.onlinePlayers
import co.xenastudios.core.minestom.ref
import co.xenastudios.xbans.BansServer
import co.xenastudios.xbans.Power
import net.minestom.server.Auth
import net.minestom.server.MinecraftServer
import net.minestom.server.entity.Player
import java.net.InetSocketAddress
import java.net.SocketAddress
import java.nio.charset.StandardCharsets
import java.time.ZoneId

/**
 * xBans' [BansServer] on Minestom: its players ([onlinePlayers]), text drawn with
 * [MinestomRenderer], the console's commands through Minestom's command manager. Minestom queues a
 * player's packets from any thread, so messages go at once; kicks and commands run on the server's
 * thread.
 */
internal class MinestomBansServer(private val platform: MinestomPlatform) : BansServer {
    private val zone = ZoneId.systemDefault()

    override fun online(): List<PlayerRef> = onlinePlayers().map { it.ref }

    override fun isOnline(player: PlayerRef): Boolean = onlinePlayer(player) != null

    override fun name(player: PlayerRef): String? = onlinePlayer(player)?.username

    override fun address(player: PlayerRef): String? = onlinePlayer(player)?.let { address(it.playerConnection.remoteAddress) }

    override fun send(player: PlayerRef, message: Component) {
        platform.delivery.deliver(player, MinestomRenderer.draw(message))
    }

    override fun console(message: Component) {
        platform.log.info(message.plain())
    }

    override fun kick(player: PlayerRef, screen: Component, quiet: Boolean) {
        val text = MinestomRenderer.draw(screen)
        platform.scheduler.run(Where.Global) { onlinePlayer(player)?.kick(text) }
    }

    override fun hasPermission(player: PlayerRef, node: String): Boolean = onlinePlayer(player)?.let { platform.permissions.has(it, node) } ?: false

    // One node at a time, as on Fabric and Sponge: 1 to 100, then the round numbers to 1,000.
    override fun weight(player: PlayerRef): Int {
        val p: Player = onlinePlayer(player) ?: return 0
        for (n in WEIGHTS) if (platform.permissions.has(p, Power.WEIGHT_PREFIX + n)) return n
        return 0
    }

    override fun dispatch(line: String) {
        platform.scheduler.run(Where.Global) {
            try {
                val commands = MinecraftServer.getCommandManager()
                commands.execute(commands.consoleSender, line)
            } catch (e: Exception) {
                platform.log.warn("Couldn't run /$line: $e")
            }
        }
    }

    // Minestom tells plugins before a player's command runs (PlayerCommandEvent), so mutes block
    // commands by any of their names, as on Bukkit.
    override fun commandNames(label: String): List<String>? {
        val command = MinecraftServer.getCommandManager().getCommand(label) ?: return null
        return listOf(command.name) + command.aliases.orEmpty()
    }

    // An offline-mode server's uuid for a name; an online one's players have joined, which the family's cache knows.
    override fun lookup(name: String): Pending<Pair<PlayerRef, String>?> {
        val process = MinecraftServer.process() ?: return pendingOf(null)
        if (process.auth() !is Auth.Offline) return pendingOf(null)
        val id = java.util.UUID.nameUUIDFromBytes("OfflinePlayer:$name".toByteArray(StandardCharsets.UTF_8))
        return pendingOf(id.toPlayerRef() to name)
    }

    override fun utcOffsetSeconds(epochMillis: Long): Int = zone.rules.getOffset(java.time.Instant.ofEpochMilli(epochMillis)).totalSeconds

    companion object {
        val WEIGHTS: IntArray = ((1000 downTo 101 step 50) + (100 downTo 1)).toIntArray()

        /** A connection's IP, as text, or `null` for one that isn't a network address. */
        fun address(address: SocketAddress?): String? = (address as? InetSocketAddress)?.address?.hostAddress
    }
}
