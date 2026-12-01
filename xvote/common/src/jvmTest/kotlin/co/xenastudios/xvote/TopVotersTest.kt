package co.xenastudios.xvote

import co.xenastudios.xvote.api.Period
import co.xenastudios.xvote.api.VoteResult
import co.xenastudios.xvote.api.event.TopVoterRewardEvent
import co.xenastudios.xvote.api.event.TopVotersEvent
import java.nio.file.Files
import java.sql.DriverManager
import java.util.Collections
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * The month's and week's top voters (`top-voters`, #406): decided once when the period ends, broadcast,
 * kept for `/vote winners`, paid at once to winners online and on their next join to the rest, never
 * twice, not for a period that ended before it was turned on, ties either way, and once on a network.
 * The test clock starts on Monday 2026-01-05 at noon UTC.
 */
class TopVotersTest {
    private val started = ArrayList<Harness>()

    @AfterTest
    fun stop() {
        for (h in started) runCatching { h.stop() }
        for (h in started) h.folder.toFile().deleteRecursively()
    }

    private fun config(ties: String = "first", weekly: Boolean = false, network: Boolean = false): String = buildString {
        append("triggers:\n  every-vote: []\n  streak: {}\n")
        append("rewards:\n")
        append("  top-1:\n    money: 100\n    message: \"You were #<place> of <period> with <votes> votes\"\n    commands: [\"say <player> <place> <period>\"]\n")
        append("  top-2:\n    money: 50\n")
        append("top-voters:\n  ties: $ties\n")
        append(if (weekly) "  weekly:\n" else "  monthly:\n")
        append("    \"1\":\n      rewards: [top-1]\n    \"2\":\n      rewards: [top-2]\n")
        if (network) append("network:\n  enabled: true\n  check-every: 1\n")
    }

    private fun harness(config: String, folder: java.nio.file.Path = Files.createTempDirectory("xvote-top"), network: Boolean = false): Harness =
        Harness(folder, config = config, network = network).start().also { h ->
            started += h
            h.platform.until("the top voters' module") { h.plugin.top != null }
            // Its first look: the table made, and December (which ended before it was on) not paid.
            h.platform.advance(2.minutes)
            // Settled before a test jumps the clock: a look still under way skips each minute's look
            // in the jump, the period's end among them, and nothing moves the clock after it
            // (weeksWorkTheSameWay failed so on CI's slower machines).
            h.platform.until("its first look") { h.plugin.top?.idle == true }
        }

    /** [name] has joined once, so votes for the name are theirs, and isn't online. */
    private fun known(h: Harness, name: String) {
        h.join(name)
        h.leave(name)
    }

    private fun votes(h: Harness, name: String, count: Int) {
        val before = written(h, name)
        repeat(count) { assertEquals(VoteResult.COUNTED, h.vote(name, site = "site$it.example")) }
        // The votes are written on the database's own thread; the period's end is decided from what's
        // written, so wait for it before a test moves the clock past the end (weeksWorkTheSameWay
        // once decided an empty week on a busy CI machine).
        h.platform.until("$name's $count votes written") { written(h, name) >= before + count }
    }

    private fun written(h: Harness, name: String): Int =
        DriverManager.getConnection("jdbc:sqlite:" + h.folder.resolve("votes.db")).use { c ->
            c.prepareStatement("SELECT COUNT(*) FROM xvote_votes WHERE name = ?").use { s ->
                s.setString(1, name)
                s.executeQuery().use { r -> if (r.next()) r.getInt(1) else 0 }
            }
        }

    private fun paid(h: Harness, name: String): List<Double> = h.economy.paid.filter { it.first == FakeVoteServer.ref(name) }.map { it.second }

    // From noon on Monday 2026-01-05 to just after midnight on 2026-02-01, a minute at a time as the module looks.
    private fun toFebruary(vararg all: Harness) {
        val step = 6.hours
        var left = 26.days + 12.hours + 2.minutes
        while (left > 0.seconds) {
            val now = if (left < step) left else step
            for (h in all) h.platform.advance(now)
            left -= now
        }
    }

    @Test
    fun lastMonthsTopVotersArePaidOnceOnlineNowOfflineOnJoin() {
        val h = harness(config())
        val decided = Collections.synchronizedList(ArrayList<TopVotersEvent>())
        h.plugin.events.subscribe(TopVotersEvent.TYPE) { decided += it }
        val alex = h.join("Alex")
        known(h, "Bo")
        known(h, "Cy")
        votes(h, "Alex", 3)
        votes(h, "Bo", 2)
        votes(h, "Cy", 1)
        assertTrue(alex.received.none { "Top voters" in it }, "nothing before the month ends")

        toFebruary(h)
        h.platform.until("Alex paid for first place") { paid(h, "Alex") == listOf(100.0) }
        h.platform.until("the broadcast") { alex.received.any { it.contains("#2") && it.contains("Bo") } }
        assertTrue(alex.received.any { it.contains("Top voters of 2026-01") })
        assertTrue("You were #1 of 2026-01 with 3 votes" in alex.received)
        assertTrue("say Alex 1 2026-01" in h.server.dispatched)
        assertEquals(1, decided.size)
        assertEquals(listOf(1 to "Alex", 2 to "Bo"), decided[0].winners.map { it.rank to it.name })
        assertEquals(Period.MONTH, decided[0].period)
        assertEquals("2026-01", decided[0].label)
        assertTrue(paid(h, "Bo").isEmpty(), "Bo is offline")
        assertTrue(paid(h, "Cy").isEmpty(), "third isn't a place with rewards")

        // Bo is paid on joining, once.
        h.join("Bo")
        h.platform.until("Bo paid for second place") { paid(h, "Bo") == listOf(50.0) }
        h.leave("Bo")
        h.join("Bo")
        h.platform.advance(5.minutes)
        assertEquals(listOf(50.0), paid(h, "Bo"))

        // Kept for /vote winners and the API.
        h.run("vote winners", h.server.source("Alex")) { alex.received.count { "Top voters of 2026-01" in it } >= 2 }
        val kept = h.platform.await(h.plugin.winners(Period.MONTH))
        assertEquals(listOf("Alex", "Bo"), kept.map { it.name })
        assertEquals(listOf(3, 2), kept.map { it.votes })
        assertEquals(emptyList(), h.platform.await(h.plugin.winners(Period.WEEK)))

        // A restart decides nothing again and pays nothing again.
        h.stop()
        started.remove(h)
        val again = harness(config(), h.folder)
        again.join("Alex")
        again.join("Bo")
        again.platform.advance(5.minutes)
        assertTrue(again.economy.paid.isEmpty(), "nothing paid twice: ${again.economy.paid}")
        assertTrue(again.platform.log.lines.none { it.message.startsWith("Top voters of") })
    }

    @Test
    fun tiedVotersGoByWhoGotThereFirstOrShareThePlace() {
        val first = harness(config())
        known(first, "Bo")
        known(first, "Alex")
        votes(first, "Bo", 2)
        first.platform.advance(1.minutes)
        votes(first, "Alex", 2)
        toFebruary(first)
        first.join("Alex")
        first.join("Bo")
        first.platform.until("both paid") { paid(first, "Alex").isNotEmpty() && paid(first, "Bo").isNotEmpty() }
        assertEquals(listOf(100.0), paid(first, "Bo"), "Bo reached 2 first")
        assertEquals(listOf(50.0), paid(first, "Alex"))

        val share = harness(config(ties = "share"))
        known(share, "Alex")
        known(share, "Bo")
        known(share, "Cy")
        votes(share, "Alex", 2)
        votes(share, "Bo", 2)
        votes(share, "Cy", 1)
        toFebruary(share)
        share.join("Alex")
        share.join("Bo")
        share.join("Cy")
        share.platform.until("both firsts paid") { paid(share, "Alex").isNotEmpty() && paid(share, "Bo").isNotEmpty() }
        share.platform.advance(5.minutes)
        assertEquals(listOf(100.0), paid(share, "Alex"))
        assertEquals(listOf(100.0), paid(share, "Bo"))
        assertTrue(paid(share, "Cy").isEmpty(), "two firsts, then third: no second place")
    }

    @Test
    fun aMonthThatEndedBeforeItWasOnIsntPaid() {
        // The clock starts on 2026-01-05: December ended before top-voters was on, so it's only marked.
        val h = harness(config())
        h.join("Alex")
        h.platform.advance(1.hours)
        assertTrue(h.economy.paid.isEmpty())
        assertTrue(h.platform.log.lines.none { it.message.startsWith("Top voters of") })
    }

    @Test
    fun weeksWorkTheSameWay() {
        val h = harness(config(weekly = true))
        val alex = h.join("Alex")
        votes(h, "Alex", 1)
        h.platform.advance(6.days + 12.hours + 2.minutes)
        h.platform.until("Alex paid for the week") { paid(h, "Alex") == listOf(100.0) }
        h.platform.until("the broadcast") { alex.received.any { "Top voters of the week from 2026-01-05" in it } }
    }

    @Test
    fun aWeekThatEndsBeforeTheFirstLookIsStillPaid() {
        // Turned on 30 seconds before the week ends: its first look, a minute on, is after the end.
        // The week ended after it was on, so it's paid (it once counted from the first look, so a
        // look that ran late, as on a busy CI machine, skipped the week).
        val h = Harness(config = "top-voters:\n  weekly: {}\n").start()
        started += h
        val alex = h.join("Alex")
        h.platform.advance(6.days + 11.hours + 59.minutes + 30.seconds)
        votes(h, "Alex", 1)
        // As /xvote reload does: the files, then the modules they turn on.
        h.reload(config(weekly = true))
        h.plugin.modules.sync(h.plugin.wantedModules())
        h.platform.until("the top voters' module") { h.plugin.top != null }
        h.platform.advance(2.minutes)
        h.platform.until("Alex paid for the week") { paid(h, "Alex") == listOf(100.0) }
        h.platform.until("the broadcast") { alex.received.any { "Top voters of the week from 2026-01-05" in it } }
    }

    @Test
    fun aRewardEventCanChangeOrStopThePayment() {
        val h = harness(config())
        h.plugin.events.subscribe(TopVoterRewardEvent.TYPE) { event ->
            if (event.place == 2) event.isCancelled = true else event.rewards.clear()
        }
        h.join("Alex")
        h.join("Bo")
        votes(h, "Alex", 2)
        votes(h, "Bo", 1)
        toFebruary(h)
        h.platform.until("both handled") { h.platform.log.lines.any { "Giving Alex the rewards for #1" in it.message } }
        h.platform.advance(5.minutes)
        assertTrue(h.economy.paid.isEmpty(), "first's rewards were cleared, second's cancelled")
    }

    @Test
    fun onANetworkOneServerDecidesAndTheWinnerIsPaidOnceWhereTheyAre() {
        val folder = Files.createTempDirectory("xvote-top-network")
        val a = harness(config(network = true), folder, network = true)
        val b = harness(config(network = true), folder, network = true)
        known(a, "Alex")
        val onB = b.join("Alex")
        val watching = a.join("Steve")
        votes(a, "Alex", 2)
        toFebruary(a, b)
        val deadline = System.nanoTime() + 15_000_000_000L
        while (paid(b, "Alex").isEmpty() || watching.received.none { "Top voters of 2026-01" in it } || onB.received.none { "Top voters of 2026-01" in it }) {
            for (h in listOf(a, b)) h.platform.advance(1.seconds)
            check(System.nanoTime() < deadline) { "Alex wasn't paid on b: ${a.platform.log.lines} ${b.platform.log.lines}" }
            Thread.sleep(5)
        }
        for (h in listOf(a, b)) h.platform.advance(10.seconds)
        assertEquals(listOf(100.0), paid(b, "Alex"))
        assertTrue(paid(a, "Alex").isEmpty())
        assertEquals(1, (a.platform.log.lines + b.platform.log.lines).count { it.message.startsWith("Top voters of month 2026-01") }, "decided once")
        assertEquals(1, watching.received.count { "Top voters of 2026-01" in it }, "broadcast once on each server")
    }

    @Test
    fun offWithoutRewardsAndNoTableIsMade() {
        val h = Harness(config = "top-voters:\n  monthly: {}\nreminders:\n  every-minutes: 1\n  on-join: false\n").start()
        started += h
        val alex = h.join("Alex")
        // The repeating reminder starts with the database now, not only after a reload.
        h.platform.until("a reminder") {
            h.platform.advance(30.seconds)
            alex.received.any { "You can vote" in it }
        }
        assertNull(h.plugin.top)
        DriverManager.getConnection("jdbc:sqlite:" + h.folder.resolve("votes.db")).use { c ->
            c.createStatement().executeQuery("SELECT COUNT(*) FROM sqlite_master WHERE name LIKE '%winners'").use { r ->
                r.next()
                assertEquals(0, r.getInt(1))
            }
        }
    }
}
