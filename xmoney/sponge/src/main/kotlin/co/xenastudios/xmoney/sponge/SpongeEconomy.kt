package co.xenastudios.xmoney.sponge

import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.core.sponge.SpongePlatform
import co.xenastudios.xmoney.XMoneyPlugin
import co.xenastudios.xmoney.api.Amounts
import co.xenastudios.xmoney.api.Rounding
import co.xenastudios.xmoney.api.TransactionKind
import co.xenastudios.xmoney.api.TransactionResult.Status
import co.xenastudios.xmoney.ledger.Cause
import co.xenastudios.xmoney.ledger.Ledger
import co.xenastudios.xmoney.ledger.Outcome
import io.leangen.geantyref.TypeFactory
import io.leangen.geantyref.TypeToken
import net.kyori.adventure.text.Component
import org.spongepowered.api.Server
import org.spongepowered.api.event.lifecycle.ProvideServiceEvent
import org.spongepowered.api.service.context.Context
import org.spongepowered.api.service.economy.Currency
import org.spongepowered.api.service.economy.EconomyService
import org.spongepowered.api.service.economy.account.Account
import org.spongepowered.api.service.economy.account.AccountDeletionResultType
import org.spongepowered.api.service.economy.account.AccountDeletionResultTypes
import org.spongepowered.api.service.economy.account.UniqueAccount
import org.spongepowered.api.service.economy.account.VirtualAccount
import org.spongepowered.api.service.economy.transaction.ResultType
import org.spongepowered.api.service.economy.transaction.TransactionType
import org.spongepowered.api.service.economy.transaction.TransactionTypes
import org.spongepowered.api.service.economy.transaction.TransferResult
import java.math.BigDecimal
import java.util.Optional
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.stream.Stream
import org.spongepowered.api.event.Cause as SpongeCause
import org.spongepowered.api.service.economy.transaction.TransactionResult as SpongeResult
import co.xenastudios.xmoney.ledger.Account as Ledgered

/**
 * xMoney as Sponge's economy service, the one every Sponge plugin finds through
 * `Sponge.server().serviceProvider().economyService()` (ROADMAP.md, "Other plugins and mods"): one
 * currency, xMoney's, and an account per player (unique accounts) or per name (virtual ones, such
 * as a town's bank), whose balances are xMoney's. Every change goes through xMoney's ledger, as from
 * the economy service, so `/eco history` shows it; on a network a withdrawal waits for the shared
 * database (five seconds at most, refused if it doesn't answer), as on Fabric. Contexts are
 * ignored: xMoney has one balance an account. Accounts can't be deleted through the service
 * (`/xmoney forget` does it).
 *
 * Offered to Sponge in its `ProvideServiceEvent` for the server, whose type took a second
 * parameter, the engine, in API 17: the event's type token is made for whichever the server has.
 */
internal class SpongeEconomy(private val xmoney: XMoneyPlugin) : EconomyService {

    private val currency = XCurrency()

    private val ledger: Ledger?
        get() {
            xmoney.ledger?.let { return it }
            if (xmoney.failure != null) return null
            return try {
                xmoney.ready.get(READY_WAIT_S, TimeUnit.SECONDS)
                xmoney.ledger
            } catch (_: Exception) {
                null
            }
        }

    override fun defaultCurrency(): Currency = currency

    override fun hasAccount(uuid: UUID): Boolean = ledger?.accounts?.get(uuid.toPlayerRef()) != null

    override fun hasAccount(identifier: String): Boolean = ledger?.accounts?.named(identifier) != null

    override fun findOrCreateAccount(uuid: UUID): Optional<UniqueAccount> {
        val ledger = ledger ?: return Optional.empty()
        return Optional.of(PlayerAccount(xmoney.payee(ledger, uuid.toPlayerRef())))
    }

    override fun findOrCreateAccount(identifier: String): Optional<Account> {
        val ledger = ledger ?: return Optional.empty()
        if (identifier.isBlank() || ledger.accounts.ambiguous(identifier)) return Optional.empty()
        val account = ledger.accounts.named(identifier) ?: ledger.named(identifier) ?: return Optional.empty()
        return Optional.of(if (account.player) PlayerAccount(account) else NamedAccount(account))
    }

    override fun streamUniqueAccounts(): Stream<UniqueAccount> = uniqueAccounts().stream()

    override fun uniqueAccounts(): Collection<UniqueAccount> = ledger?.accounts?.all()?.filter { it.player }?.map { PlayerAccount(it) }.orEmpty()

    override fun streamVirtualAccounts(): Stream<VirtualAccount> = virtualAccounts().stream()

    override fun virtualAccounts(): Collection<VirtualAccount> = ledger?.accounts?.all()?.filter { !it.player }?.map { NamedAccount(it) }.orEmpty()

    override fun deleteAccount(uuid: UUID): AccountDeletionResultType = AccountDeletionResultTypes.UNDELETABLE.get()

    override fun deleteAccount(identifier: String): AccountDeletionResultType = AccountDeletionResultTypes.UNDELETABLE.get()

    private fun cause(): Cause = Cause(TransactionKind.PLUGIN, "Sponge economy service", "")

    // A ledger change's answer now, as the economy service needs it: at once on one server,
    // waited for (five seconds at most) on a network, and refused if it isn't taken up by then.
    private fun now(result: Pending<Outcome>, account: Ledgered): Outcome = try {
        result.get(Ledger.WAIT_MS, TimeUnit.MILLISECONDS)
    } catch (_: Exception) {
        val refused = Outcome(Status.UNAVAILABLE, 0, account.balance)
        if (ledger?.abandon(result, refused) == true) refused else result.join()
    }

    private fun decimal(units: Long): BigDecimal = Amounts.toBigDecimal(co.xenastudios.xmoney.api.Amount.ofUnits(units), xmoney.compiled.format.decimals)

    private fun units(amount: BigDecimal, rounding: Rounding): Long = Amounts.of(amount, rounding)?.units?.takeIf { it >= 0 } ?: -1

    private open inner class XAccount(val account: Ledgered) : Account {
        override fun displayName(): Component = Component.text(account.name)

        override fun identifier(): String = account.name

        override fun defaultBalance(currency: Currency): BigDecimal = decimal(xmoney.compiled.start)

        override fun hasBalance(currency: Currency, contexts: Set<Context>): Boolean = currency === this@SpongeEconomy.currency

        override fun hasBalance(currency: Currency, cause: SpongeCause): Boolean = currency === this@SpongeEconomy.currency

        override fun balance(currency: Currency, contexts: Set<Context>): BigDecimal = decimal(account.balance)

        override fun balance(currency: Currency, cause: SpongeCause): BigDecimal = decimal(account.balance)

        override fun balances(contexts: Set<Context>): Map<Currency, BigDecimal> = mapOf(currency to decimal(account.balance))

        override fun balances(cause: SpongeCause): Map<Currency, BigDecimal> = balances(emptySet())

        override fun setBalance(currency: Currency, amount: BigDecimal, contexts: Set<Context>): SpongeResult = change(currency, amount)

        override fun setBalance(currency: Currency, amount: BigDecimal, cause: SpongeCause): SpongeResult = change(currency, amount)

        override fun resetBalances(contexts: Set<Context>): Map<Currency, SpongeResult> = mapOf(currency to resetBalance(currency, contexts))

        override fun resetBalances(cause: SpongeCause): Map<Currency, SpongeResult> = resetBalances(emptySet())

        override fun resetBalance(currency: Currency, contexts: Set<Context>): SpongeResult = change(currency, defaultBalance(currency))

        override fun resetBalance(currency: Currency, cause: SpongeCause): SpongeResult = resetBalance(currency, emptySet())

        override fun deposit(currency: Currency, amount: BigDecimal, contexts: Set<Context>): SpongeResult = pay(currency, amount)

        override fun deposit(currency: Currency, amount: BigDecimal, cause: SpongeCause): SpongeResult = pay(currency, amount)

        override fun withdraw(currency: Currency, amount: BigDecimal, contexts: Set<Context>): SpongeResult = take(currency, amount)

        override fun withdraw(currency: Currency, amount: BigDecimal, cause: SpongeCause): SpongeResult = take(currency, amount)

        override fun transfer(to: Account, currency: Currency, amount: BigDecimal, contexts: Set<Context>): TransferResult = move(to, currency, amount)

        override fun transfer(to: Account, currency: Currency, amount: BigDecimal, cause: SpongeCause): TransferResult = move(to, currency, amount)

        private fun refused(currency: Currency, amount: BigDecimal, type: TransactionType, why: ResultType): SpongeResult = Result(this, currency, amount, why, type)

        private fun change(currency: Currency, amount: BigDecimal): SpongeResult {
            val type = TransactionTypes.DEPOSIT.get()
            if (currency !== this@SpongeEconomy.currency) return refused(currency, amount, type, ResultType.FAILED)
            val units = units(amount, Rounding.DOWN)
            if (units < 0) return refused(currency, amount, type, ResultType.FAILED)
            val ledger = ledger ?: return refused(currency, amount, type, ResultType.FAILED)
            return Result(this, currency, amount, result(now(ledger.set(account, units, cause()), account)), type)
        }

        private fun pay(currency: Currency, amount: BigDecimal): SpongeResult {
            val type = TransactionTypes.DEPOSIT.get()
            if (currency !== this@SpongeEconomy.currency) return refused(currency, amount, type, ResultType.FAILED)
            val units = units(amount, Rounding.DOWN)
            if (units <= 0) return refused(currency, amount, type, ResultType.FAILED)
            val ledger = ledger ?: return refused(currency, amount, type, ResultType.FAILED)
            return Result(this, currency, amount, result(now(ledger.deposit(account, units, cause()), account)), type)
        }

        private fun take(currency: Currency, amount: BigDecimal): SpongeResult {
            val type = TransactionTypes.WITHDRAW.get()
            if (currency !== this@SpongeEconomy.currency) return refused(currency, amount, type, ResultType.FAILED)
            val units = units(amount, Rounding.UP)
            if (units <= 0) return refused(currency, amount, type, ResultType.FAILED)
            val ledger = ledger ?: return refused(currency, amount, type, ResultType.FAILED)
            return Result(this, currency, amount, result(now(ledger.withdraw(account, units, cause()), account)), type)
        }

        private fun move(to: Account, currency: Currency, amount: BigDecimal): TransferResult {
            val type = TransactionTypes.TRANSFER.get()
            val target = (to as? XAccount)?.account
            fun no(why: ResultType) = Transfer(this, to, currency, amount, why, type)
            if (currency !== this@SpongeEconomy.currency || target == null) return no(ResultType.FAILED)
            val units = units(amount, Rounding.UP)
            if (units <= 0) return no(ResultType.FAILED)
            val ledger = ledger ?: return no(ResultType.FAILED)
            return Transfer(this, to, currency, amount, result(now(ledger.transfer(account, target, units, cause()), account)), type)
        }
    }

    private inner class PlayerAccount(account: Ledgered) : XAccount(account), UniqueAccount {
        override fun uniqueId(): UUID = UUID.fromString(account.id.toString())

        override fun identifier(): String = account.id.toString()
    }

    private inner class NamedAccount(account: Ledgered) : XAccount(account), VirtualAccount

    private inner class XCurrency : Currency {
        private val settings get() = xmoney.compiled.format.settings

        override fun displayName(): Component = Component.text(settings.singular)

        override fun pluralDisplayName(): Component = Component.text(settings.plural)

        override fun symbol(): Component = Component.text(settings.symbol)

        override fun format(amount: BigDecimal, numFractionDigits: Int): Component =
            Component.text(xmoney.format(units(amount.abs(), Rounding.HALF_UP).coerceAtLeast(0)).let { if (amount.signum() < 0) "-$it" else it })

        override fun defaultFractionDigits(): Int = xmoney.compiled.format.decimals

        override fun isDefault(): Boolean = true
    }

    private open class Result(
        private val account: Account,
        private val currency: Currency,
        private val amount: BigDecimal,
        private val result: ResultType,
        private val type: TransactionType,
    ) : SpongeResult {
        override fun account(): Account = account
        override fun currency(): Currency = currency
        override fun amount(): BigDecimal = amount
        override fun contexts(): Set<Context> = emptySet()
        override fun result(): ResultType = result
        override fun type(): TransactionType = type
    }

    private class Transfer(account: Account, private val to: Account, currency: Currency, amount: BigDecimal, result: ResultType, type: TransactionType) :
        Result(account, currency, amount, result, type), TransferResult {
        override fun accountTo(): Account = to
    }

    companion object {
        // As Vault's bridge does: a call while the balances are still being read waits for them, briefly.
        private const val READY_WAIT_S = 5L

        private fun result(outcome: Outcome): ResultType = when (outcome.status) {
            Status.SUCCESS -> ResultType.SUCCESS
            Status.INSUFFICIENT_FUNDS -> ResultType.ACCOUNT_NO_FUNDS
            Status.BALANCE_LIMIT -> ResultType.ACCOUNT_NO_SPACE
            else -> ResultType.FAILED
        }

        /** Offers xMoney as the server's economy service, in Sponge's `ProvideServiceEvent`. */
        fun provide(platform: SpongePlatform, xmoney: XMoneyPlugin) {
            val service by lazy { SpongeEconomy(xmoney) }
            val scoped = ProvideServiceEvent.EngineScoped::class.java
            // API 8: EngineScoped<T>; from API 17: EngineScoped<T, E extends Engine>.
            val type = if (scoped.typeParameters.size == 2) {
                TypeFactory.parameterizedClass(scoped, EconomyService::class.java, Server::class.java)
            } else {
                TypeFactory.parameterizedClass(scoped, EconomyService::class.java)
            }
            @Suppress("UNCHECKED_CAST")
            val token = TypeToken.get(type) as TypeToken<ProvideServiceEvent.EngineScoped<EconomyService>>
            platform.listen(token) { event -> event.suggest { service } }
        }
    }
}
