package co.xenastudios.core.hytale

import co.xenastudios.core.common.platform.Log
import co.xenastudios.core.common.scheduler.Scheduler
import co.xenastudios.core.common.scheduler.Task
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.jvm.scheduler.AsyncExecutor
import java.util.concurrent.Future
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.ThreadFactory
import java.util.concurrent.TimeUnit
import kotlin.concurrent.Volatile
import kotlin.time.Duration
import kotlin.uuid.Uuid

/**
 * The worlds a [HytaleScheduler] hands work to: Hytale runs each world on a thread of its own,
 * and has no main thread.
 */
public interface HytaleWorlds {
    /** The thread of the loaded world called [name], or `null`. */
    public fun named(name: String): WorldThread?

    /** The thread of the world the player with this [entity] UUID is in, or `null` if they're not online. */
    public fun of(entity: Uuid): WorldThread?

    /** Whether the current thread is any world's. */
    public fun inAnyWorld(): Boolean

    /** One world's thread. */
    public interface WorldThread {
        /** Runs [work] on the world's thread, at its next tick. */
        public fun execute(work: Runnable)

        /** Whether this is the world's thread. */
        public val isCurrent: Boolean
    }
}

/**
 * The core's [Scheduler] on Hytale ([co.xenastudios.core.common.platform.Threading.REGIONS]):
 * Hytale has no main thread, and runs each world on its own, as Folia runs each region. So:
 *
 * - **Global work** runs on a thread of the plugin's own, its "global" thread (made when there's
 *   work, gone after a minute without any), as on a proxy: the plugin's global state stays on
 *   one thread, and none of its work waits behind a world's tick.
 * - **Work at a place** ([Where.At]) runs on the thread of the world it names, by name; if that
 *   world isn't loaded, the task is dropped with a warning.
 * - **Work for a player** ([Where.On]) runs on the thread of the world the player is in when it
 *   runs, found again each time, so it follows them between worlds; once they've left the
 *   server it's retired, its `retired` callback run, as on Folia.
 * - **Async work** goes to an [AsyncExecutor].
 *
 * Delays are counted on the global thread's clock and are exact (not rounded to ticks: Hytale's
 * worlds tick at their own rates). A delay of zero is the world's next tick, or for global work
 * as soon as the thread is free. A repeating task's next period starts once its run has ended,
 * so a slow one never runs twice at once. A task that throws is logged; a repeating one keeps going.
 */
public class HytaleScheduler(
    name: String,
    private val log: Log,
    private val worlds: HytaleWorlds,
) : Scheduler {

    @Volatile
    private var thread: Thread? = null

    private val timer = ScheduledThreadPoolExecutor(1, ThreadFactory { runnable ->
        Thread({
            thread = Thread.currentThread()
            runnable.run()
        }, "$name global").apply { isDaemon = true }
    }).apply {
        removeOnCancelPolicy = true
        setKeepAliveTime(60, TimeUnit.SECONDS)
        allowCoreThreadTimeOut(true)
    }

    private val async = AsyncExecutor(name, log)

    override fun run(where: Where, delay: Duration, period: Duration?, retired: (() -> Unit)?, action: (Task) -> Unit): Task {
        require(!delay.isNegative()) { "A delay can't be negative: $delay" }
        require(period == null || period.isPositive()) { "A period must be positive: $period" }
        if (where == Where.Async) return async.run(delay, period, action)
        val task = HytaleTask(where, period, retired, action)
        if (where is Where.On && worlds.of(where.entity) == null) {
            task.cancelled = true
            retired?.invoke()
            return task
        }
        task.schedule(delay)
        return task
    }

    override fun owns(where: Where): Boolean = when (where) {
        Where.Global -> Thread.currentThread() === thread
        Where.Async -> Thread.currentThread() !== thread && !worlds.inAnyWorld()
        is Where.At -> worlds.named(where.location.world.name)?.isCurrent == true
        is Where.On -> worlds.of(where.entity)?.isCurrent == true
    }

    /**
     * Stops taking work and cancels what's waiting, then gives running tasks up to five seconds
     * to finish, as the plugin shuts down. Work already handed to a world may still run there.
     */
    public fun close() {
        timer.shutdownNow()
        if (!timer.awaitTermination(5, TimeUnit.SECONDS)) log.warn("The plugin's global thread was still running five seconds after it stopped")
        async.close()
    }

    private inner class HytaleTask(
        private val where: Where,
        private val period: Duration?,
        private val retired: (() -> Unit)?,
        private val action: (Task) -> Unit,
    ) : Task, Runnable {
        @Volatile
        var cancelled = false

        @Volatile
        private var waiting: Future<*>? = null

        override val isCancelled: Boolean get() = cancelled

        fun schedule(delay: Duration) {
            try {
                waiting = timer.schedule(this, delay.inWholeNanoseconds, TimeUnit.NANOSECONDS)
                if (cancelled) waiting?.cancel(false)
            } catch (e: RejectedExecutionException) {
                // The plugin is stopping: nothing new runs.
                cancelled = true
            }
        }

        // On the global thread, once the delay is over: global work runs here, the rest goes to its world.
        override fun run() {
            if (cancelled) return
            when (where) {
                is Where.On -> {
                    val world = worlds.of(where.entity)
                    if (world == null) retire() else world.execute { runOnce() }
                }
                is Where.At -> {
                    val world = worlds.named(where.location.world.name)
                    if (world == null) {
                        // Warned before it's marked cancelled, so whoever sees it cancelled sees the warning.
                        log.warn("The world ${where.location.world.name} isn't loaded, so a task for a place in it was dropped")
                        cancelled = true
                    } else {
                        world.execute { runOnce() }
                    }
                }
                else -> runOnce()
            }
        }

        private fun runOnce() {
            if (cancelled) return
            // The player may have left between the timer and the world's tick.
            if (where is Where.On && worlds.of(where.entity) == null) {
                retire()
                return
            }
            try {
                action(this)
            } catch (e: Throwable) {
                if (e is VirtualMachineError) throw e
                log.error("A task ${if (where == Where.Global) "on the plugin's global thread" else "in a world"} failed", e)
            }
            if (period != null && !cancelled) schedule(period)
        }

        private fun retire() {
            if (cancelled) return
            cancelled = true
            retired?.invoke()
        }

        override fun cancel() {
            cancelled = true
            waiting?.cancel(false)
        }
    }
}
