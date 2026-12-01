package co.xenastudios.xbans.sponge

import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.pendingOf
import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.jvm.text.AdventureRenderer
import co.xenastudios.core.sponge.SpongePlatform
import co.xenastudios.core.sponge.player
import co.xenastudios.xbans.BansServer
import co.xenastudios.xbans.Power
import org.spongepowered.api.Sponge
import org.spongepowered.api.entity.living.player.server.ServerPlayer
import org.spongepowered.api.network.RemoteConnection
import java.lang.reflect.Method
import java.nio.charset.StandardCharsets
import java.time.ZoneId

/**
 * xBans' [BansServer] on Sponge: Sponge's players, on the server thread. A player's connection
 * changed type after API 8 (`ServerPlayerConnection`, then `ServerSideConnection`), so it's asked
 * for by name, once, and read as the `RemoteConnection` both are, for the address.
 */
internal class SpongeBansServer(private val platform: SpongePlatform) : BansServer {
    private val zone = ZoneId.systemDefault()

    private fun player(ref: PlayerRef): ServerPlayer? = if (Sponge.isServerAvailable()) Sponge.server().player(ref) else null

    override fun online(): List<PlayerRef> = if (Sponge.isServerAvailable()) Sponge.server().onlinePlayers().map { it.uniqueId().toPlayerRef() } else emptyList()

    override fun isOnline(player: PlayerRef): Boolean = player(player) != null

    override fun name(player: PlayerRef): String? = player(player)?.name()

    override fun address(player: PlayerRef): String? {
        val p = player(player) ?: return null
        return (CONNECTION.invoke(p) as RemoteConnection).address()?.address?.hostAddress
    }

    override fun send(player: PlayerRef, message: Component) {
        platform.delivery.deliver(player, AdventureRenderer.draw(message))
    }

    override fun console(message: Component) {
        platform.log.info(message.plain())
    }

    override fun kick(player: PlayerRef, screen: Component, quiet: Boolean) {
        val text = AdventureRenderer.draw(screen)
        platform.scheduler.run(Where.Global) { player(player)?.kick(text) }
    }

    override fun hasPermission(player: PlayerRef, node: String): Boolean = player(player)?.let { platform.permissions.has(it, node) } ?: false

    // One node at a time, as on Fabric: 1 to 100, then the round numbers to 1,000.
    override fun weight(player: PlayerRef): Int {
        val p = player(player) ?: return 0
        for (n in WEIGHTS) if (platform.permissions.has(p, Power.WEIGHT_PREFIX + n)) return n
        return 0
    }

    override fun dispatch(line: String) {
        platform.scheduler.run(Where.Global) {
            try {
                Sponge.server().commandManager().process(line)
            } catch (e: Exception) {
                platform.log.warn("Couldn't run /$line: $e")
            }
        }
    }

    // Other commands aren't looked up for mutes here, as on Fabric: /me and /say are stopped by name.
    override fun commandNames(label: String): List<String>? = null

    // An offline-mode server's uuid for a name; an online one's players have joined, which the family's cache knows.
    override fun lookup(name: String): Pending<Pair<PlayerRef, String>?> {
        if (!Sponge.isServerAvailable() || Sponge.server().isOnlineModeEnabled) return pendingOf(null)
        val id = java.util.UUID.nameUUIDFromBytes("OfflinePlayer:$name".toByteArray(StandardCharsets.UTF_8))
        return pendingOf(id.toPlayerRef() to name)
    }

    override fun utcOffsetSeconds(epochMillis: Long): Int = zone.rules.getOffset(java.time.Instant.ofEpochMilli(epochMillis)).totalSeconds

    // The player's own command, with their permissions: a menu's "teleport to them".
    override fun runAs(player: PlayerRef, line: String): Boolean {
        val p = player(player) ?: return false
        return try {
            Sponge.server().commandManager().process(p, line)
            true
        } catch (e: Exception) {
            false
        }
    }

    // Through an object of its own, so the platform's menus class isn't loaded to check this one as the server starts.
    override fun menus(): co.xenastudios.core.common.menu.Menus? = SpongeBansMenus.of(platform)

    companion object {
        val WEIGHTS: IntArray = ((1000 downTo 101 step 50) + (100 downTo 1)).toIntArray()

        /** `ServerPlayer.connection()`, whichever type it returns on this API line. */
        private val CONNECTION: Method = ServerPlayer::class.java.getMethod("connection")
    }
}

/** The platform's chest menus, the first time xBans opens one. */
internal object SpongeBansMenus {
    fun of(platform: SpongePlatform): co.xenastudios.core.common.menu.Menus = platform.menus
}
