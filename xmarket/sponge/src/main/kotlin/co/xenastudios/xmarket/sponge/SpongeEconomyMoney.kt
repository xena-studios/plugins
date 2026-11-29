package co.xenastudios.xmarket.sponge

import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.pendingOf
import co.xenastudios.core.sponge.SpongeText
import co.xenastudios.xmarket.Economy
import co.xenastudios.xmarket.api.Money
import org.spongepowered.api.Sponge
import org.spongepowered.api.service.economy.EconomyService
import org.spongepowered.api.service.economy.account.UniqueAccount
import org.spongepowered.api.service.economy.transaction.ResultType
import java.math.BigDecimal
import kotlin.uuid.toJavaUuid

/**
 * Money through Sponge's economy service, for a server whose economy is another plugin's (xMoney's
 * own is found first, through its API): the player's unique account in the default currency, an
 * amount crossing as a `BigDecimal` of its decimal text, so nothing is rounded through a double.
 */
internal class SpongeEconomyMoney private constructor(private val service: EconomyService) : Economy {
    override val name: String get() = "Sponge's economy service"

    private fun account(player: PlayerRef): UniqueAccount? =
        try {
            service.findOrCreateAccount(player.uuid.toJavaUuid()).orElse(null)
        } catch (e: Exception) {
            null
        }

    private fun decimal(amount: Money): BigDecimal = BigDecimal(amount.toString())

    override fun has(player: PlayerRef, amount: Money): Boolean {
        val account = account(player) ?: return false
        return try {
            account.balance(service.defaultCurrency()) >= decimal(amount)
        } catch (e: Exception) {
            false
        }
    }

    override fun withdraw(player: PlayerRef, amount: Money, reason: String): Pending<Boolean> {
        val account = account(player) ?: return pendingOf(false)
        return pendingOf(try { account.withdraw(service.defaultCurrency(), decimal(amount)).result() == ResultType.SUCCESS } catch (e: Exception) { false })
    }

    override fun deposit(player: PlayerRef, amount: Money, reason: String): Pending<Boolean> {
        val account = account(player) ?: return pendingOf(false)
        return pendingOf(try { account.deposit(service.defaultCurrency(), decimal(amount)).result() == ResultType.SUCCESS } catch (e: Exception) { false })
    }

    override fun format(amount: Money): String? =
        try {
            SpongeText.plain(service.defaultCurrency().format(decimal(amount)))
        } catch (e: Exception) {
            null
        }

    companion object {
        /** The server's economy service, if a plugin provides one; `null` otherwise. */
        fun find(): Economy? {
            if (!Sponge.isServerAvailable()) return null
            val service = Sponge.server().serviceProvider().economyService().orElse(null) ?: return null
            return SpongeEconomyMoney(service)
        }
    }
}
