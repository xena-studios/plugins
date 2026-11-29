package co.xenastudios.core.hytale

import co.xenastudios.core.api.Location
import co.xenastudios.core.api.WorldRef
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.testing.RecordingLog
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.uuid.Uuid

/** Worlds on threads of their own, as Hytale runs them, and players placed in them by the test. */
private class FakeWorlds : HytaleWorlds {
    inner class World(name: String) : HytaleWorlds.WorldThread {
        val executor = Executors.newSingleThreadExecutor { Thread(it, "world $name").apply { isDaemon = true } }
        @Volatile
        var thread: Thread? = null

        init {
            executor.submit { thread = Thread.currentThread() }.get()
        }

        override fun execute(work: Runnable) {
            executor.execute(work)
        }

        override val isCurrent: Boolean get() = Thread.currentThread() === thread
    }

    val worlds = ConcurrentHashMap<String, World>()
    val players = ConcurrentHashMap<Uuid, String>()

    fun world(name: String): World = worlds.getOrPut(name) { World(name) }

    override fun named(name: String): HytaleWorlds.WorldThread? = worlds[name]

    override fun of(entity: Uuid): HytaleWorlds.WorldThread? = players[entity]?.let { worlds[it] }

    override fun inAnyWorld(): Boolean = worlds.values.any { it.isCurrent }

    fun close() = worlds.values.forEach { it.executor.shutdownNow() }
}

class HytaleSchedulerTest {
    private val log = RecordingLog()
    private val worlds = FakeWorlds()
    private val scheduler = HytaleScheduler("xTest", log, worlds)

    @AfterTest
    fun close() {
        scheduler.close()
        worlds.close()
    }

    @Test
    fun `global work runs on the plugin's own thread, which owns global work and nothing else`() {
        val owns = AtomicReference<List<Boolean>>()
        val done = CountDownLatch(1)
        scheduler.run(Where.Global) {
            owns.set(listOf(scheduler.owns(Where.Global), scheduler.owns(Where.Async)))
            done.countDown()
        }
        assertTrue(done.await(5, TimeUnit.SECONDS))
        assertEquals(listOf(true, false), owns.get())
        assertFalse(scheduler.owns(Where.Global))
    }

    @Test
    fun `work for a player runs on their world's thread, and follows them to another world`() {
        val player = Uuid.random()
        worlds.world("default")
        worlds.world("nether")
        worlds.players[player] = "default"
        val seen = ConcurrentHashMap.newKeySet<String>()
        val runs = CountDownLatch(2)
        val task = scheduler.run(Where.On(player), period = 20.milliseconds) {
            if (scheduler.owns(Where.On(player))) seen += Thread.currentThread().name
            worlds.players[player] = "nether"
            runs.countDown()
        }
        assertTrue(runs.await(5, TimeUnit.SECONDS))
        task.cancel()
        assertEquals(setOf("world default", "world nether"), seen)
    }

    @Test
    fun `work for a player who left is retired once, and never runs`() {
        val player = Uuid.random()
        worlds.world("default")
        worlds.players[player] = "default"
        val ran = AtomicInteger()
        val retired = CountDownLatch(1)
        worlds.players.remove(player)
        val task = scheduler.run(Where.On(player), delay = 10.milliseconds, retired = { retired.countDown() }) { ran.incrementAndGet() }
        assertTrue(retired.await(5, TimeUnit.SECONDS))
        assertTrue(task.isCancelled)
        assertEquals(0, ran.get())
    }

    @Test
    fun `work at a place runs on its world's thread, and is dropped with a warning when that world isn't loaded`() {
        worlds.world("default")
        val here = CountDownLatch(1)
        val location = Location(WorldRef.of("default"), 0.0, 64.0, 0.0)
        scheduler.run(Where.At(location)) { if (scheduler.owns(Where.At(location))) here.countDown() }
        assertTrue(here.await(5, TimeUnit.SECONDS))

        val gone = scheduler.run(Where.At(Location(WorldRef.of("unloaded"), 0.0, 0.0, 0.0))) { error("never runs") }
        for (i in 0 until 100) if (!gone.isCancelled) Thread.sleep(20)
        assertTrue(gone.isCancelled)
        assertTrue(log.warnings.any { "unloaded" in it }, log.warnings.toString())
    }

    @Test
    fun `a failing repeating task is logged and keeps going`() {
        val runs = CountDownLatch(3)
        val task = scheduler.run(Where.Global, period = 10.milliseconds) {
            runs.countDown()
            error("boom")
        }
        assertTrue(runs.await(5, TimeUnit.SECONDS))
        task.cancel()
        assertTrue(log.errors.isNotEmpty())
    }
}
