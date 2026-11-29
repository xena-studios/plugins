package co.xenastudios.xbans.hytale

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.javaUuid
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.hytale.HytalePlatform
import co.xenastudios.core.hytale.HytaleRenderer
import co.xenastudios.core.hytale.player
import co.xenastudios.core.hytale.ref
import co.xenastudios.xbans.BansServer
import co.xenastudios.xbans.Power
import com.hypixel.hytale.server.core.command.system.CommandManager
import com.hypixel.hytale.server.core.console.ConsoleSender
import com.hypixel.hytale.server.core.universe.Universe
import java.net.InetSocketAddress
import java.net.SocketAddress
import java.time.ZoneId
import com.hypixel.hytale.server.core.universe.PlayerRef as HytalePlayer

/**
 * xBans' [BansServer] on Hytale (experimental, not yet tried in-game): its universe's players,
 * text drawn with [HytaleRenderer], kicks through the player's connection, and the console's
 * commands through Hytale's command manager. Hytale sends a message as a packet from any thread.
 */
internal class HytaleBansServer(
    private val platform: HytalePlatform?,
    /** The players online: Hytale's universe, but in tests. */
    private val players: () -> Collection<HytalePlayer> = { Universe.get()?.players.orEmpty() },
    /** The player online by reference. */
    private val online: (PlayerRef) -> HytalePlayer? = { Universe.get()?.player(it) },
) : BansServer {
    private val zone = ZoneId.systemDefault()

    override fun online(): List<PlayerRef> = players().map { it.ref }

    override fun isOnline(player: PlayerRef): Boolean = online(player) != null

    override fun name(player: PlayerRef): String? = online(player)?.username

    override fun address(player: PlayerRef): String? = online(player)?.packetHandler?.channel?.remoteAddress()?.let(::address)

    override fun send(player: PlayerRef, message: Component) {
        platform?.delivery?.deliver(player, HytaleRenderer.draw(message))
    }

    override fun console(message: Component) {
        platform?.delivery?.deliver(null, HytaleRenderer.draw(message))
    }

    // Through the connection, which Hytale closes with the screen as its reason. From the plugin's
    // thread, so a kick from a chat or world thread never waits on the connection.
    override fun kick(player: PlayerRef, screen: Component, quiet: Boolean) {
        val text = HytaleRenderer.draw(screen)
        val scheduler = platform?.scheduler ?: return
        scheduler.run(Where.Global) { online(player)?.packetHandler?.disconnect(text) }
    }

    override fun hasPermission(player: PlayerRef, node: String): Boolean =
        online(player) != null && platform?.permissions?.has(player.javaUuid, node) == true

    // One node at a time, as on Fabric and Sponge: 1 to 100, then the round numbers to 1,000.
    override fun weight(player: PlayerRef): Int {
        if (online(player) == null) return 0
        val permissions = platform?.permissions ?: return 0
        for (n in WEIGHTS) if (permissions.has(player.javaUuid, Power.WEIGHT_PREFIX + n)) return n
        return 0
    }

    override fun dispatch(line: String) {
        val platform = platform ?: return
        platform.scheduler.run(Where.Global) {
            try {
                CommandManager.get().handleCommand(ConsoleSender.INSTANCE, line)
            } catch (e: Exception) {
                platform.log.warn("Couldn't run /$line: $e")
            }
        }
    }

    // Hytale tells plugins nothing before a player's command, so no command can be blocked by name.
    override fun commandNames(label: String): List<String>? = null

    override fun utcOffsetSeconds(epochMillis: Long): Int = zone.rules.getOffset(java.time.Instant.ofEpochMilli(epochMillis)).totalSeconds

    companion object {
        val WEIGHTS: IntArray = ((1000 downTo 101 step 50) + (100 downTo 1)).toIntArray()

        /** A connection's IP, as text, or `null` for one that isn't a network address. */
        fun address(address: SocketAddress?): String? = (address as? InetSocketAddress)?.address?.hostAddress
    }
}
