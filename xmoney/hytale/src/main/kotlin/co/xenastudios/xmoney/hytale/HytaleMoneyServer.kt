package co.xenastudios.xmoney.hytale

import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.javaUuid
import co.xenastudios.core.api.pendingOf
import co.xenastudios.core.common.family.PlayerCache
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.hytale.HytalePlatform
import co.xenastudios.core.hytale.HytaleRenderer
import co.xenastudios.core.hytale.player
import co.xenastudios.core.hytale.ref
import co.xenastudios.xmoney.KnownPlayer
import co.xenastudios.xmoney.MoneyServer
import com.hypixel.hytale.server.core.universe.Universe
import com.hypixel.hytale.server.core.universe.PlayerRef as HytalePlayer

/**
 * What xMoney's shared code asks of a Hytale server (experimental, not yet tried in-game). Names
 * come from who's online and the family's player cache (every player who has joined since a Xena
 * plugin was installed), as on Fabric, Sponge and Minestom: Hytale keeps no list of players who've
 * left that a plugin can read.
 */
internal class HytaleMoneyServer(
    private val platform: HytalePlatform?,
    private val cache: PlayerCache,
    /** The players online: Hytale's universe, but in tests. */
    private val players: () -> Collection<HytalePlayer> = { Universe.get()?.players.orEmpty() },
    private val online: (PlayerRef) -> HytalePlayer? = { Universe.get()?.player(it) },
) : MoneyServer {
    override fun send(player: PlayerRef, message: Component) {
        platform?.delivery?.deliver(player, HytaleRenderer.draw(message))
    }

    override fun isOnline(player: PlayerRef): Boolean = online(player) != null

    override fun onlineNames(): List<String> = players().map { it.username }

    override fun known(name: String): Pending<KnownPlayer?> {
        players().firstOrNull { it.username.equals(name, ignoreCase = true) }?.let { return pendingOf(KnownPlayer(it.ref, it.username)) }
        return pendingOf(cache.find(name)?.let { KnownPlayer(it.player, it.name) })
    }

    override fun cachedName(player: PlayerRef): String? = online(player)?.username ?: cache[player]?.name

    override fun hasPermission(player: PlayerRef, node: String): Boolean =
        online(player) != null && platform?.permissions?.has(player.javaUuid, node) == true
}
