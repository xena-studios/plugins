package co.xenastudios.core.common.family

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.platform.Threading
import co.xenastudios.core.testing.FakeClock
import co.xenastudios.core.testing.VirtualScheduler
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid

class AfkTest {
    private val steve = PlayerRef.of(Uuid.parse("00000000-0000-0000-0000-000000000001"))
    private val alex = PlayerRef.of(Uuid.parse("00000000-0000-0000-0000-000000000002"))
    private val ahead = Afk.look(10f, 5f)
    private val turned = Afk.look(11f, 5f)
    private val minute = 60_000L

    @Test
    fun notTurningForTheTimeMakesAPlayerAfkAndTurningBringsThemBack() {
        val afk = Afk(MemoryBoard())
        assertNull(afk.read(steve, ahead, 0, 5.minutes))
        assertNull(afk.read(steve, ahead, 4 * minute, 5.minutes))
        assertFalse(afk.isAfk(steve))
        val away = assertNotNull(afk.read(steve, ahead, 5 * minute, 5.minutes))
        assertTrue(away.afk)
        assertFalse(away.manual)
        assertEquals(0, away.lastActive)
        assertEquals(5 * minute, afk.since(steve))
        // Told once.
        assertNull(afk.read(steve, ahead, 6 * minute, 5.minutes))
        val back = assertNotNull(afk.read(steve, turned, 7 * minute, 5.minutes))
        assertFalse(back.afk)
        assertEquals(7 * minute, afk.lastActive(steve))
        assertFalse(afk.isAfk(steve))
    }

    @Test
    fun twoPluginsOnOneBoardAgreeAndEachHearsEachChangeOnce() {
        val board = MemoryBoard()
        val utilities = Afk(board)
        val stats = Afk(board)
        utilities.read(steve, ahead, 0, 5.minutes)
        // xStats reads a little later and with the same camera: the first reading's time stands.
        stats.read(steve, ahead, 30_000, 5.minutes)
        assertTrue(assertNotNull(utilities.read(steve, ahead, 5 * minute, 5.minutes)).afk)
        assertTrue(stats.isAfk(steve))
        // xStats hears of it at its own next reading, though xUtilities made it.
        assertTrue(assertNotNull(stats.read(steve, ahead, 5 * minute + 1000, 5.minutes)).afk)
        assertEquals(5 * minute, stats.since(steve))
    }

    @Test
    fun afkCommandHoldsUntilTheyTurnOrTypeItAgain() {
        val board = MemoryBoard()
        val utilities = Afk(board)
        val stats = Afk(board)
        utilities.read(steve, ahead, 0, 5.minutes)
        val away = assertNotNull(utilities.set(steve, true, ahead, minute))
        assertTrue(away.manual)
        assertTrue(stats.isAfk(steve))
        assertTrue(stats.manual(steve))
        assertNull(utilities.read(steve, ahead, 20 * minute, 5.minutes))
        assertTrue(utilities.isAfk(steve))
        assertFalse(assertNotNull(utilities.read(steve, turned, 21 * minute, 5.minutes)).afk)

        assertNotNull(utilities.set(steve, true, turned, 22 * minute))
        val back = assertNotNull(utilities.set(steve, false, turned, 23 * minute))
        assertFalse(back.afk)
        assertTrue(back.manual)
        // And the clock starts again from the command.
        assertNull(utilities.read(steve, turned, 27 * minute, 5.minutes))
        assertTrue(assertNotNull(utilities.read(steve, turned, 28 * minute, 5.minutes)).afk)
    }

    @Test
    fun theWatchReadsOnlinePlayersAndForgetsThoseWhoLeft() {
        val scheduler = VirtualScheduler(Threading.MAIN_THREAD)
        val clock = FakeClock(scheduler)
        val board = MemoryBoard()
        val afk = Afk(board)
        val online = linkedSetOf(steve, alex)
        val looks = mutableMapOf(steve to ahead, alex to ahead)
        val heard = mutableListOf<String>()
        val task = afk.watch(scheduler, clock, object : Afk.Watcher {
            override fun online() = online
            override fun look(player: PlayerRef) = looks[player] ?: Afk.NO_LOOK
            override fun after() = 1.minutes
            override fun heard(player: PlayerRef, change: Afk.Change?) {
                if (change != null) heard += "${if (player == steve) "steve" else "alex"} ${change.afk}"
            }
        })
        scheduler.advance(30.seconds)
        looks[alex] = turned
        scheduler.advance(40.seconds)
        assertEquals(listOf("steve true"), heard)
        scheduler.advance(60.seconds)
        assertEquals(listOf("steve true", "alex true"), heard)

        online.remove(steve)
        scheduler.advance(5.seconds)
        assertFalse(afk.isAfk(steve))
        assertNull(board.map(Afk.MAP)[steve.toString()])
        task.cancel()
        assertEquals(0, scheduler.pending)
    }
}
