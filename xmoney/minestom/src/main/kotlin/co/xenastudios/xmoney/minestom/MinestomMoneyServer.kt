package co.xenastudios.xmoney.minestom

import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.pendingOf
import co.xenastudios.core.common.family.PlayerCache
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.minestom.MinestomPlatform
import co.xenastudios.core.minestom.MinestomRenderer
import co.xenastudios.core.minestom.onlinePlayer
import co.xenastudios.core.minestom.onlinePlayers
import co.xenastudios.core.minestom.ref
import co.xenastudios.xmoney.KnownPlayer
import co.xenastudios.xmoney.MoneyServer

/**
 * What xMoney's shared code asks of a Minestom server. Names come from who's online and the
 * family's player cache (every player who has joined since a Xena plugin was installed), as on
 * Fabric and Sponge: Minestom keeps no list of players who've left.
 */
internal class MinestomMoneyServer(private val platform: MinestomPlatform, private val cache: PlayerCache) : MoneyServer {
    override fun send(player: PlayerRef, message: Component) {
        platform.delivery.deliver(player, MinestomRenderer.draw(message))
    }

    override fun isOnline(player: PlayerRef): Boolean = onlinePlayer(player) != null

    override fun onlineNames(): List<String> = onlinePlayers().map { it.username }

    override fun known(name: String): Pending<KnownPlayer?> {
        onlinePlayers().firstOrNull { it.username.equals(name, ignoreCase = true) }?.let { return pendingOf(KnownPlayer(it.ref, it.username)) }
        return pendingOf(cache.find(name)?.let { KnownPlayer(it.player, it.name) })
    }

    override fun cachedName(player: PlayerRef): String? = onlinePlayer(player)?.username ?: cache[player]?.name

    override fun hasPermission(player: PlayerRef, node: String): Boolean = onlinePlayer(player)?.let { platform.permissions.has(it, node) } == true
}
