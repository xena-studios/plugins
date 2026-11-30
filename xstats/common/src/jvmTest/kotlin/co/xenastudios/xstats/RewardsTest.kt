package co.xenastudios.xstats

import co.xenastudios.core.api.event.EventListener
import co.xenastudios.xstats.api.event.MilestoneReachedEvent
import co.xenastudios.xstats.rewards.Rewards
import java.nio.file.Files
import java.sql.DriverManager
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Milestones and login streaks (#398, #399): given once, in the database, on a network too; schema 3 only once they're on. */
class RewardsTest {
    private val running = ArrayList<Harness>()

    private fun harness(config: String, folder: java.nio.file.Path = Files.createTempDirectory("xstats-rewards"), network: Boolean = false): Harness =
        Harness(folder, config = config, network = network).start().also { running += it }

    @AfterTest
    fun stop() {
        running.forEach { runCatching { it.stop() } }
    }

    private fun schema(folder: java.nio.file.Path): Int = DriverManager.getConnection("jdbc:sqlite:" + folder.resolve("stats.db")).use { c ->
        c.createStatement().executeQuery("SELECT value FROM xstats_meta WHERE name = 'schema'").use { if (it.next()) it.getString(1).toInt() else 0 }
    }

    private val kills = """
        milestones:
          stats:
            kills:
              10:
                commands: ["give <player> diamond 1", "/say <player> reached <milestone> <stat>"]
                message: "<prefix>You reached <milestone> kills (<value>)!"
              1k:
                message: "a thousand"
    """.trimIndent()

    @Test
    fun aMilestoneIsGivenOnceAndARestartDoesNotGiveItAgain() {
        val folder = Files.createTempDirectory("xstats-rewards")
        val h = harness(kills, folder)
        val steve = h.join("Steve")
        steve.counters["player_kills"] = 4
        h.save()
        assertEquals(emptyList(), h.server.dispatched)
        steve.counters["player_kills"] = 12
        h.save()
        assertEquals(listOf("give Steve diamond 1", "say Steve reached 10 kills"), h.server.dispatched)
        assertTrue(steve.received.any { "You reached 10 kills (12)!" in it }, steve.received.toString())
        h.save()
        h.stop()
        running.clear()
        val again = harness(kills, folder)
        again.join("Steve").counters["player_kills"] = 13
        again.save()
        again.save()
        assertEquals(emptyList(), again.server.dispatched)
        assertEquals(3, schema(folder))
    }

    @Test
    fun withoutMilestonesOrStreaksTheDatabaseStaysAtOnePointXsSchema() {
        val folder = Files.createTempDirectory("xstats-rewards")
        val h = harness("", folder)
        h.join("Steve").counters["player_kills"] = 3
        h.save()
        assertEquals(2, schema(folder))
        // Turned on by a reload: schema 3 at the next use. Then off, and a restart still opens it.
        h.reload("streaks:\n  enabled: true\n")
        h.join("Alex")
        h.save()
        assertEquals(3, schema(folder))
        h.stop()
        running.clear()
        val again = harness("", folder)
        again.join("Steve").counters["player_kills"] = 5
        assertTrue(again.save())
        assertEquals(3, schema(folder))
        assertEquals(null, again.plugin.rewards)
    }

    @Test
    fun aPlayerAlreadyPastANewMilestoneGetsItOrNotAsPastSays() {
        for (past in listOf("give", "skip")) {
            val h = harness("")
            val steve = h.join("Steve")
            steve.counters["player_kills"] = 50
            h.save()
            h.reload("$kills\n  past: $past\n")
            h.save()
            h.leave("Steve")
            h.join("Steve")
            h.settle()
            h.save()
            assertEquals(if (past == "give") listOf("give Steve diamond 1", "say Steve reached 10 kills") else emptyList(), h.server.dispatched, past)
            // Reached after it was added: given either way.
            h.server.player("Steve").counters["player_kills"] = 1000
            h.save()
            assertTrue(h.server.player("Steve").received.any { "a thousand" in it }, past)
        }
    }

    @Test
    fun aCancelledMilestoneIsNotGivenNorOfferedAgain() {
        val h = harness(kills)
        h.plugin.events.subscribe(MilestoneReachedEvent.TYPE, EventListener { it.isCancelled = true })
        val steve = h.join("Steve")
        steve.counters["player_kills"] = 11
        h.save()
        h.save()
        assertEquals(emptyList(), h.server.dispatched)
    }

    @Test
    fun aNetworkGivesAMilestoneOnce() {
        val folder = Files.createTempDirectory("xstats-rewards-network")
        val net = "\nnetwork:\n  enabled: true\n  check-every: 1\n"
        val lobby = harness("server-name: lobby$net$kills", folder, network = true)
        val game = harness("server-name: game$net$kills", folder, network = true)
        val steve = lobby.join("Steve")
        steve.counters["player_kills"] = 11
        lobby.save()
        assertEquals(1, lobby.server.dispatched.count { it.startsWith("give") })
        lobby.leave("Steve")
        game.platform.until("game to hear of lobby's save") {
            game.platform.advance(1.seconds)
            Thread.sleep(20)
            game.plugin.engine.dirty
        }
        game.join("Steve").counters["player_kills"] = 1
        game.save()
        game.save()
        assertEquals(12, game.plugin.value(FakeStatsServer.ref("Steve"), "kills", co.xenastudios.xstats.api.Period.ALL))
        assertEquals(emptyList(), game.server.dispatched)
    }

    @Test
    fun playtimeMilestonesCountTimeOnline() {
        val h = harness("collecting:\n  afk-aware: false\n  save-every-minutes: 60\nmilestones:\n  stats:\n    playtime:\n      5m:\n        commands: [\"say <player> played <milestone>\"]\n")
        h.join("Steve")
        h.save()
        h.platform.advance(4.minutes)
        h.save()
        assertEquals(emptyList(), h.server.dispatched)
        h.platform.advance(2.minutes)
        h.save()
        assertEquals(listOf("say Steve played 5m"), h.server.dispatched)
    }

    @Test
    fun aLoginStreakCountsDaysInARow() {
        val h = harness(
            "collecting:\n  save-every-minutes: 60\nstreaks:\n  enabled: true\n  rewards:\n    2:\n      commands: [\"say <player> <streak> days\"]\n",
        )
        h.join("Steve")
        h.save()
        assertEquals("1", Placeholders.resolve(h.plugin, FakeStatsServer.ref("Steve"), "streak"))
        // The same day again: still 1.
        h.leave("Steve")
        h.join("Steve")
        h.settle()
        assertEquals("1", Placeholders.resolve(h.plugin, FakeStatsServer.ref("Steve"), "streak"))
        h.leave("Steve")
        h.platform.advance(24.hours)
        h.join("Steve")
        h.settle()
        assertEquals("2", Placeholders.resolve(h.plugin, FakeStatsServer.ref("Steve"), "streak"))
        assertEquals(listOf("say Steve 2 days"), h.server.dispatched)
        // A day missed: reset.
        h.leave("Steve")
        h.platform.advance(48.hours)
        assertEquals("0", Placeholders.resolve(h.plugin, FakeStatsServer.ref("Steve"), "streak"))
        h.join("Steve")
        h.settle()
        assertEquals("1", Placeholders.resolve(h.plugin, FakeStatsServer.ref("Steve"), "streak"))
        assertEquals("2", Placeholders.resolve(h.plugin, FakeStatsServer.ref("Steve"), "streak_best"))
        // A new streak earns its rewards again.
        h.leave("Steve")
        h.platform.advance(24.hours)
        h.join("Steve")
        h.settle()
        assertEquals(listOf("say Steve 2 days", "say Steve 2 days"), h.server.dispatched)
    }

    @Test
    fun aStreakResetsOrLowers() {
        val ten = Rewards.Streak(10, 12, 100, 91)
        assertEquals(11, Rewards.next(ten, 101, false).length)
        assertEquals(ten, Rewards.next(ten, 100, false).let { if (it === ten) ten else it })
        Rewards.next(ten, 103, false).let {
            assertEquals(1, it.length)
            assertEquals(103, it.started)
            assertEquals(12, it.best)
        }
        // Two days missed: two off, then today's.
        Rewards.next(ten, 103, true).let {
            assertEquals(9, it.length)
            assertEquals(91, it.started)
        }
        // Lowered to nothing: a new streak.
        Rewards.next(Rewards.Streak(2, 2, 100, 99), 110, true).let {
            assertEquals(1, it.length)
            assertEquals(110, it.started)
        }
    }

    @Test
    fun milestonesAreWrittenInTheStatsUnit() {
        val h = harness("")
        val stats = h.plugin.catalog.snapshot
        assertEquals(5400, Rewards.amount("1h30m", stats["playtime"]!!))
        assertEquals(172_800, Rewards.amount("2d", stats["playtime"]!!))
        assertEquals(null, Rewards.amount("100", stats["playtime"]!!))
        assertEquals(1_000_000, Rewards.amount("10km", stats["distance"]!!))
        assertEquals(50_000, Rewards.amount("500", stats["distance"]!!))
        assertEquals(2500, Rewards.amount("2.5k", stats["kills"]!!))
        assertEquals(null, Rewards.amount("1h", stats["kills"]!!))
        h.reload("milestones:\n  stats:\n    kills:\n      lots: {}\n    nothing:\n      5: {}\n")
        assertTrue(h.plugin.problems.any { "milestones.stats.kills.lots" in it }, h.plugin.problems.toString())
        assertTrue(h.plugin.problems.any { "milestones.stats.nothing" in it }, h.plugin.problems.toString())
    }
}
