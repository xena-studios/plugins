package co.xenastudios.xstats

import co.xenastudios.xstats.stat.Format
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Each stat's colour and format on leaderboards, and what empty places show (#401). */
class LeaderboardLookTest {
    private val running = ArrayList<Harness>()

    @AfterTest
    fun stop() {
        running.forEach { runCatching { it.stop() } }
    }

    private val config = """
        stats:
          kills:
            name: Kills
            source: player_kills
            colour: gold
            format: "{compact} kills"
          walked:
            name: Walked
            source: walk_one_cm
            colour: "#12ab34"
            format: km
          playtime:
            name: Playtime
            source: xstats:playtime
            format: hours
          deaths:
            name: Deaths
            source: deaths
            format: sideways
        leaderboards:
          empty-name: "---"
          empty-value: "-"
    """.trimIndent()

    @Test
    fun aStatsColourAndFormatAreUsedOnLeaderboardsAndPlaceholders() {
        val h = Harness(config = config).start().also { running += it }
        val steve = h.join("Steve")
        steve.counters["player_kills"] = 1234
        steve.counters["walk_one_cm"] = 1_250_000
        h.save()
        val stats = h.plugin.catalog.snapshot
        assertEquals("1.2k kills", Format.value(stats["kills"]!!, 1234))
        assertEquals("12.5 km", Format.value(stats["walked"]!!, 1_250_000))
        assertEquals("1.5h", Format.value(stats["playtime"]!!, 5400))
        // A format that isn't one is said, and the stat is written the usual way.
        assertTrue(h.plugin.problems.any { "stats.deaths.format" in it }, h.plugin.problems.toString())
        assertEquals("1,234", Format.value(stats["deaths"]!!, 1234))
        // Placeholders: the value as the format says, _value in the stat's colour as § codes.
        assertEquals("1.2k kills", Placeholders.resolve(h.plugin, steve.ref, "kills"))
        assertEquals("§61.2k kills", Placeholders.resolve(h.plugin, null, "top_kills_1_value"))
        assertEquals("§x§1§2§a§b§3§412.5 km", Placeholders.resolve(h.plugin, null, "top_walked_1_value"))
        assertEquals("1234", Placeholders.resolve(h.plugin, null, "top_kills_1_raw"))
        // Places nobody has: the config's words, and _raw blank.
        assertEquals("---", Placeholders.resolve(h.plugin, null, "top_kills_2_name"))
        assertEquals("-", Placeholders.resolve(h.plugin, null, "top_kills_2_value"))
        assertEquals("", Placeholders.resolve(h.plugin, null, "top_kills_2_raw"))
        // /leaderboard draws the value in the stat's colour.
        val line = h.plugin.texts.render(null, XStatsMessages.topLine, "rank" to "1", "player" to "Steve", "value" to Format.shown(stats["kills"]!!, 1234))!!
        assertTrue(line.toString().contains("text=1.2k kills, style=Style(color=gold"), line.toString())
        h.run("leaderboard kills")
        assertTrue(h.console.replies.any { "Steve - 1.2k kills" in it }, h.console.replies.toString())
    }

    @Test
    fun withoutSettingsNothingChanges() {
        val h = Harness().start().also { running += it }
        h.join("Steve").counters["player_kills"] = 1234
        h.save()
        assertEquals("1,234", Placeholders.resolve(h.plugin, null, "top_kills_1_value"))
        assertEquals("", Placeholders.resolve(h.plugin, null, "top_kills_2_name"))
        assertEquals("", Placeholders.resolve(h.plugin, null, "top_kills_2_value"))
        assertEquals("", Placeholders.resolve(h.plugin, null, "streak"))
    }

    @Test
    fun formatsAreChecked() {
        assertEquals(null, Format.check("compact"))
        assertEquals(null, Format.check("{number} pts"))
        assertTrue(Format.check("{nope}")!!.contains("{nope}"))
        assertTrue(Format.check("words only {")!!.contains("no style"))
        assertEquals("999", Format.compact(999, 0))
        assertEquals("1.5M", Format.compact(1_500_000, 0))
        assertEquals("12.3k", Format.compact(1_234_567, 2))
    }
}
