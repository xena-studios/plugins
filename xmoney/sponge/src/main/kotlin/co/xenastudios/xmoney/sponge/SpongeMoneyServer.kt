package co.xenastudios.xmoney.sponge

import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.pendingOf
import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.core.common.family.PlayerCache
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.jvm.text.AdventureRenderer
import co.xenastudios.core.sponge.SpongePlatform
import co.xenastudios.core.sponge.player
import co.xenastudios.xmoney.KnownPlayer
import co.xenastudios.xmoney.MoneyServer
import org.spongepowered.api.Sponge

/**
 * What xMoney's shared code asks of a Sponge server. Names come from who's online and the family's
 * player cache (every player who has joined since a Xena plugin was installed), as on Fabric.
 */
internal class SpongeMoneyServer(private val platform: SpongePlatform, private val cache: PlayerCache) : MoneyServer {
    override fun send(player: PlayerRef, message: Component) {
        platform.delivery.deliver(player, AdventureRenderer.draw(message))
    }

    override fun isOnline(player: PlayerRef): Boolean = Sponge.isServerAvailable() && Sponge.server().player(player) != null

    override fun onlineNames(): List<String> = if (Sponge.isServerAvailable()) Sponge.server().onlinePlayers().map { it.name() } else emptyList()

    override fun known(name: String): Pending<KnownPlayer?> {
        if (Sponge.isServerAvailable()) {
            Sponge.server().player(name).orElse(null)?.let { return pendingOf(KnownPlayer(it.uniqueId().toPlayerRef(), it.name())) }
        }
        return pendingOf(cache.find(name)?.let { KnownPlayer(it.player, it.name) })
    }

    override fun cachedName(player: PlayerRef): String? =
        (if (Sponge.isServerAvailable()) Sponge.server().player(player)?.name() else null) ?: cache[player]?.name

    override fun hasPermission(player: PlayerRef, node: String): Boolean =
        Sponge.isServerAvailable() && Sponge.server().player(player)?.let { platform.permissions.has(it, node) } == true

    fun isServerThread(): Boolean = Sponge.isServerAvailable() && Sponge.server().onMainThread()
}
