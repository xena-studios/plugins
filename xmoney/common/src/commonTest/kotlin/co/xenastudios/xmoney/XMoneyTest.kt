package co.xenastudios.xmoney

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.isSettled
import co.xenastudios.core.common.Outcome
import co.xenastudios.core.common.command.CommandResult
import co.xenastudios.core.common.db.Database
import co.xenastudios.core.common.i18n.Translations
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.testing.FakeCommandSource
import co.xenastudios.core.testing.FakeDatabase
import co.xenastudios.core.testing.FakePlatform
import co.xenastudios.core.testing.settled
import co.xenastudios.xmoney.api.Amount
import co.xenastudios.xmoney.api.TransactionHook
import co.xenastudios.xmoney.api.TransactionResult
import co.xenastudios.xmoney.api.XMoney
import co.xenastudios.xmoney.api.event.BalanceChangedEvent
import co.xenastudios.xmoney.api.event.PreTransactionEvent
import co.xenastudios.xmoney.config.XMoneyConfig
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

/** xMoney's commands and API on the fake platform, with a database that keeps nothing: memory is the truth on one server. */
class XMoneyTest {
    private val platform = FakePlatform()
    private val server = FakeMoneyServer()
    private val loaded = Loaded(XMoneyConfig.defaults, Translations.of(XMoneyMessages.catalog, emptyMap()))
    private val plugin = XMoneyPlugin(platform, server, { loaded }, server)
    private val steve = FakeCommandSource.player("Steve")
    private val alex = FakeCommandSource.player("Alex")
    private val console = FakeCommandSource.console()

    init {
        platform.scheduler.runAs(Where.Global) { plugin.start(loaded) }
        plugin.open(Outcome.Ok<Database>(FakeDatabase(prefix = "xmoney_")), network = false)
        platform.scheduler.runPending()
        for (player in listOf(steve, alex)) {
            server.join(player.player!!, player.name)
            plugin.joined(player.player!!, player.name)
        }
    }

    @AfterTest
    fun stop() {
        platform.scheduler.runAs(Where.Global) { plugin.stop() }
    }

    private fun run(source: FakeCommandSource, line: String): CommandResult {
        source.clear()
        val result = platform.scheduler.runAs(Where.Global) { plugin.dispatcher.dispatch(source, line) }
        // What the platform's registrar tells the sender of a command that didn't run.
        plugin.texts.feedback.message(result, source)?.let(source::reply)
        platform.scheduler.runPending()
        return result
    }

    private fun units(text: String) = Amount.parse(text)!!.units

    @Test
    fun theDatabaseOpensAndTheApiIsThere() {
        assertTrue(plugin.ready.settled())
        assertTrue(XMoney.isEnabled())
        assertEquals("2.0.0", XMoney.api().version)
    }

    @Test
    fun theApiIsThereBeforeTheDatabaseAndItsChangesWaitForIt() {
        platform.scheduler.runAs(Where.Global) { plugin.stop() }
        val later = XMoneyPlugin(platform, server, { loaded }, server)
        platform.scheduler.runAs(Where.Global) { later.start(loaded) }
        // Another plugin looking for xMoney as the server starts finds it, its database still opening.
        assertTrue(XMoney.isEnabled())
        val paid = XMoney.api().deposit("xVote", steve.player!!, Amount.parse("5")!!, "vote reward")
        assertFalse(paid.isSettled)
        later.open(Outcome.Ok<Database>(FakeDatabase(prefix = "xmoney_")), network = false)
        platform.scheduler.runPending()
        assertEquals(TransactionResult.Status.SUCCESS, paid.settled().status)
        assertEquals(units("5"), later.balanceOf(steve.player!!))
        platform.scheduler.runAs(Where.Global) { later.stop() }

        // A database that can't be opened: what waited is unavailable, and xMoney is gone for other plugins.
        val failing = XMoneyPlugin(platform, server, { loaded }, server)
        platform.scheduler.runAs(Where.Global) { failing.start(loaded) }
        val waiting = XMoney.api().withdraw("xMarket", steve.player!!, Amount.parse("1")!!, "a sale")
        failing.open(Outcome.Err("no such server"), network = false)
        platform.scheduler.runPending()
        assertEquals(TransactionResult.Status.UNAVAILABLE, waiting.settled().status)
        assertFalse(XMoney.isEnabled())
    }

    @Test
    fun balanceAndPayAndBaltop() {
        run(console, "eco give Steve 100")
        assertEquals(listOf("» Gave Steve $100.00. They have $100.00."), console.replies)
        run(steve, "balance")
        assertEquals(listOf("» Balance: $100.00"), steve.replies)
        run(steve, "pay Alex 12.5")
        assertEquals(listOf("» Sent $12.50 to Alex. You have $87.50 left."), steve.replies)
        assertEquals(listOf("» Received $12.50 from Steve."), server.sent[alex.player!!]?.toList())
        run(steve, "pay Alex 1000")
        assertEquals(listOf("» You don't have $1,000.00. You have $87.50."), steve.replies)
        run(steve, "pay Steve 1")
        assertEquals(listOf("» You can't pay yourself."), steve.replies)
        run(steve, "pay Alex 0.001")
        assertEquals(listOf("» Amounts have at most 2 decimals."), steve.replies)
        run(steve, "pay Nobody 1")
        assertEquals(listOf("» Nobody has never played here."), steve.replies)
        run(steve, "baltop")
        assertEquals(listOf("» Richest players. All 2: $100.00", "#1 Steve $87.50", "#2 Alex $12.50"), steve.replies)
        // Someone else's balance needs xmoney.balance.others.
        run(steve, "balance Alex")
        assertEquals(listOf("» You don't have permission to do that."), steve.replies)
        run(console, "bal Alex")
        assertEquals(listOf("» Alex's balance: $12.50"), console.replies)
    }

    @Test
    fun ecoTakesSetsAndResets() {
        run(console, "eco give Alex 50")
        run(console, "eco take Alex 1000")
        assertEquals(listOf("» Alex only has $50.00."), console.replies)
        run(console, "eco take Alex 20")
        assertEquals(listOf("» Took $20.00 from Alex. They have $30.00."), console.replies)
        run(console, "eco set Alex 10.5")
        assertEquals(listOf("» Set Alex's balance to $10.50."), console.replies)
        run(console, "eco reset Alex")
        assertEquals(listOf("» Reset Alex's balance to $0.00."), console.replies)
        run(console, "eco give Alex 1.5k")
        assertEquals(units("1500"), plugin.balanceOf(alex.player!!))
    }

    @Test
    fun aPaymentOverConfirmAboveAsksFirst() {
        val config = co.xenastudios.core.common.config.Configs.load(
            XMoneyConfig, "commands:\n  pay:\n    confirm-above: 10\n", co.xenastudios.core.testing.TestYaml,
        ).let { (it as Outcome.Ok).value.config }
        platform.scheduler.runAs(Where.Global) { plugin.apply(Loaded(config, loaded.translations)) }
        run(console, "eco give Steve 100")
        run(steve, "pay Alex 20")
        assertEquals(listOf("» Send $20.00 to Alex? [Confirm]"), steve.replies)
        assertEquals(units("100"), plugin.balanceOf(steve.player!!))
        run(steve, "pay Alex 20 confirm")
        assertEquals(units("80"), plugin.balanceOf(steve.player!!))
    }

    @Test
    fun theApiPaysWithCausesAndHooksAndEventsHaveTheirSay() {
        val api = XMoney.api()
        val stranger = PlayerRef.of(Uuid.random())
        val changed = ArrayList<BalanceChangedEvent>()
        api.events.subscribe(BalanceChangedEvent.TYPE) { changed += it }
        assertEquals(TransactionResult.Status.SUCCESS, api.deposit("xVote", stranger, Amount.of(5), "vote reward").settled().status)
        assertTrue(api.hasAccount(stranger))
        assertFalse(api.has(stranger, Amount.of(6)))
        api.events.subscribe(PreTransactionEvent.TYPE) { if (it.source == "Blocked") it.isCancelled = true }
        assertEquals(TransactionResult.Status.CANCELLED, api.deposit("Blocked", stranger, Amount.of(1), "").settled().status)
        val hook = TransactionHook { if (it.change.isNegative && it.source == "xMarket") "<error>Trades are locked." else null }
        api.registerHook("xPlots", hook)
        assertEquals(TransactionResult.Status.CANCELLED, api.withdraw("xMarket", stranger, Amount.of(1), "trade").settled().status)
        api.unregisterHook(hook)
        assertEquals(TransactionResult.Status.INSUFFICIENT_FUNDS, api.withdraw("xMarket", stranger, Amount.of(6), "trade").settled().status)
        assertEquals(TransactionResult.Status.SUCCESS, api.transfer("xPlots", stranger, steve.player!!, Amount.of(2), "rent").settled().status)
        platform.scheduler.runPending()
        assertEquals(listOf("vote reward", "rent", "rent"), changed.map { it.reason })
        assertEquals(Amount.of(-2), changed[1].change)
        assertEquals("$3.00", api.format(api.balance(stranger)))
        assertEquals(listOf(stranger, steve.player), api.top(1, 2).map { it.player })
    }

    private fun reconfigure(yaml: String) {
        val config = co.xenastudios.core.common.config.Configs.load(XMoneyConfig, yaml, co.xenastudios.core.testing.TestYaml)
            .let { (it as Outcome.Ok).value.config }
        platform.scheduler.runAs(Where.Global) { plugin.apply(Loaded(config, loaded.translations)) }
    }

    private fun rejoin(source: FakeCommandSource) {
        server.online.remove(source.player!!)
        server.join(source.player!!, source.name)
        plugin.joined(source.player!!, source.name)
        platform.scheduler.runPending()
    }

    @Test
    fun aPlayerWithTheExemptPermissionIsLeftOffTheTopAndRemembered() {
        run(console, "eco give Steve 500")
        run(console, "eco give Alex 20")
        server.permissions[steve.player!!] = mutableSetOf("xmoney.baltop.exempt")
        rejoin(steve)
        run(alex, "baltop")
        // The total still counts Steve's money; the list and its count don't.
        assertEquals(listOf("» Richest players. All 1: $520.00", "#1 Alex $20.00"), alex.replies)
        assertEquals("Alex", plugin.placeholders.resolve("top_1_name", null))
        assertEquals("", plugin.placeholders.resolve("top_2_name", null))
        assertEquals(listOf(alex.player), XMoney.api().top(1, 10).map { it.player })
        // Their balance and payments are untouched.
        assertEquals(units("500"), plugin.balanceOf(steve.player!!))
        run(console, "eco give Steve 1")
        run(alex, "baltop")
        assertEquals(listOf("» Richest players. All 1: $521.00", "#1 Alex $20.00"), alex.replies)
        // Remembered while offline, for the next start.
        val file = platform.storage.read(co.xenastudios.core.common.platform.StoragePath.of("baltop-exempt.txt"))
        assertTrue((file as Outcome.Ok).value!!.decodeToString().contains("${steve.player} Steve"))
        // Out of the total too, if the config says so.
        reconfigure("commands:\n  baltop:\n    exempt-in-total: false\n")
        run(alex, "baltop")
        assertEquals(listOf("» Richest players. All 1: $20.00", "#1 Alex $20.00"), alex.replies)
        // Without the permission at the next join, back on the list.
        server.permissions.remove(steve.player!!)
        rejoin(steve)
        run(alex, "baltop")
        assertEquals(listOf("» Richest players. All 2: $521.00", "#1 Steve $501.00", "#2 Alex $20.00"), alex.replies)
        assertEquals(emptyMap(), plugin.exemptionsOrNull()!!.remembered())
    }

    @Test
    fun aRememberedExemptionHoldsAfterARestartBeforeTheyJoin() {
        run(console, "eco give Steve 500")
        platform.storage.write(
            co.xenastudios.core.common.platform.StoragePath.of("baltop-exempt.txt"),
            "# a comment\n${steve.player} Steve\n".encodeToByteArray(),
        )
        // A fresh plugin, as after a restart: nobody has joined, and Steve isn't online.
        platform.scheduler.runAs(Where.Global) { plugin.stop() }
        val db = FakeDatabase(prefix = "xmoney_")
        val later = XMoneyPlugin(platform, server, { loaded }, server)
        platform.scheduler.runAs(Where.Global) { later.start(loaded) }
        later.open(Outcome.Ok<Database>(db), network = false)
        platform.scheduler.runPending()
        platform.scheduler.runAs(Where.Global) { later.dispatcher.dispatch(console, "eco give Steve 500") }
        platform.scheduler.runPending()
        assertEquals(units("500"), later.balanceOf(steve.player!!))
        // Alex's join is the first use: the file is read, and Steve, offline, is left off.
        later.joined(alex.player!!, "Alex")
        assertEquals(listOf(alex.player!!), later.ranked()!!.top(1, 10).map { it.account.id })
        assertEquals(units("500"), later.ranked()!!.total())
        platform.scheduler.runAs(Where.Global) { later.stop() }
    }

    @Test
    fun theConfigsListLeavesPlayersOffByNameOrUuid() {
        run(console, "eco give Steve 500")
        run(console, "eco give Alex 20")
        reconfigure("commands:\n  baltop:\n    exempt: [steve]\n")
        run(alex, "baltop")
        assertEquals(listOf("» Richest players. All 1: $520.00", "#1 Alex $20.00"), alex.replies)
        reconfigure("commands:\n  baltop:\n    exempt: [\"${alex.player}\"]\n")
        run(alex, "baltop")
        assertEquals(listOf("» Richest players. All 1: $520.00", "#1 Steve $500.00"), alex.replies)
        reconfigure("commands:\n  baltop:\n    exempt: []\n")
        run(alex, "baltop")
        assertEquals(listOf("» Richest players. All 2: $520.00", "#1 Steve $500.00", "#2 Alex $20.00"), alex.replies)
    }

    @Test
    fun placeholdersReadMemory() {
        run(console, "eco give Steve 1234.5")
        assertEquals("$1,234.50", plugin.placeholders.resolve("balance", steve.player))
        assertEquals("1234.50", plugin.placeholders.resolve("balance_raw", steve.player))
        assertEquals("1.2k", plugin.placeholders.resolve("balance_short", steve.player))
        assertEquals("Steve", plugin.placeholders.resolve("top_1_name", null))
        assertEquals("$1,234.50", plugin.placeholders.resolve("top_1_balance", null))
        assertEquals("", plugin.placeholders.resolve("top_3_name", null))
        assertEquals(null, plugin.placeholders.resolve("top_101_name", null))
    }
}
