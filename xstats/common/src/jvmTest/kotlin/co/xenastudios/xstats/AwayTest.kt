package co.xenastudios.xstats

import co.xenastudios.core.api.event.EventListener
import co.xenastudios.core.common.family.Afk
import co.xenastudios.xstats.api.event.AfkChangeEvent
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** xStats' side of the family's AFK state: `isAfk`, `%xstats_afk%`, `AfkChangeEvent` and playtime. */
class AwayTest {
    private val harnesses = ArrayList<Harness>()

    private fun harness(config: String = "collecting:\n  save-every-minutes: 60\n"): Harness =
        Harness(config = config).start().also { harnesses += it }

    @AfterTest
    fun stop() {
        harnesses.forEach { it.stop() }
    }

    @Test
    fun nothingIsMadeUntilAPlayerJoinsOrSomeoneAsks() {
        val h = harness()
        assertNull(h.plugin.madeAway)
        h.join("Steve")
        assertTrue(h.plugin.madeAway != null)
    }

    @Test
    fun notTurningMakesAPlayerAfkWithTheEventAndThePlaceholder() {
        val h = harness()
        val heard = mutableListOf<String>()
        h.plugin.events.subscribe(AfkChangeEvent.TYPE, EventListener { heard += "${it.player == FakeStatsServer.ref("Steve")} ${it.afk} ${it.manual}" })
        val steve = h.join("Steve")
        val ref = FakeStatsServer.ref("Steve")
        h.platform.advance(4.minutes)
        assertFalse(h.plugin.isAfk(ref))
        assertEquals("false", Placeholders.resolve(h.plugin, ref, "afk"))
        h.platform.advance(2.minutes)
        assertTrue(h.plugin.isAfk(ref))
        assertTrue(h.plugin.afkSince(ref) > 0)
        assertEquals("true", Placeholders.resolve(h.plugin, ref, "afk"))
        assertEquals(listOf("true true false"), heard)
        steve.yaw = 45f
        h.platform.advance(6.seconds)
        assertFalse(h.plugin.isAfk(ref))
        assertEquals(0, h.plugin.afkSince(ref))
        assertEquals(listOf("true true false", "true false false"), heard)
    }

    @Test
    fun anotherPluginsAfkCommandIsXStatsAnswerToo() {
        val h = harness()
        h.join("Steve")
        val ref = FakeStatsServer.ref("Steve")
        // xUtilities' /afk, on the same board.
        val utilities = Afk(h.family.board)
        utilities.set(ref, true, Afk.look(0f, 0f), h.plugin.now())
        assertTrue(h.plugin.isAfk(ref))
        val heard = mutableListOf<Boolean>()
        h.plugin.events.subscribe(AfkChangeEvent.TYPE, EventListener { if (it.manual) heard += it.afk })
        h.platform.advance(6.seconds)
        assertEquals(listOf(true), heard)
    }

    @Test
    fun playtimeLeavesOutTimeAfk() {
        val h = harness()
        val sam = h.join("Sam")
        h.save()
        val ref = FakeStatsServer.ref("Sam")
        h.plugin.madeAway!!.afk.set(ref, true, Afk.look(sam.yaw, sam.pitch), h.plugin.now())
        h.platform.advance(2.minutes)
        // Turned, but /afk still stands at the save (turning ends it at the next reading).
        sam.yaw = 90f
        h.save()
        assertEquals(0, h.plugin.value(ref, "playtime", co.xenastudios.xstats.api.Period.ALL))
    }
}
