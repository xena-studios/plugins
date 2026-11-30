package co.xenastudios.core.jvm.update

import co.xenastudios.core.common.scheduler.Scheduler
import co.xenastudios.core.common.scheduler.Task
import co.xenastudios.core.common.scheduler.Where
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.seconds

/**
 * bStats, made by [start] on an async task a second after it's [scheduled][schedule], not as the
 * plugin starts: making bStats' `Metrics` reads its config and loads its classes, which cost a
 * proxy plugin's startup 30 to 90 ms on CI's runners, and bStats first sends after minutes
 * anyway. Closed before then, it never starts. The task itself, not a lambda, so it's one class.
 */
public class LaterMetrics(private val start: () -> AutoCloseable?) : AutoCloseable, (Task) -> Unit {
    @Volatile
    private var task: Task? = null
    private var closed = false
    private var started: AutoCloseable? = null

    /** Schedules the start on [scheduler]; returns this. */
    public fun schedule(scheduler: Scheduler): LaterMetrics {
        task = scheduler.run(Where.Async, delay = 1.seconds, action = this)
        return this
    }

    @Synchronized
    override fun invoke(task: Task) {
        if (!closed) started = start()
    }

    @Synchronized
    override fun close() {
        closed = true
        task?.cancel()
        started?.close()
        started = null
    }
}
