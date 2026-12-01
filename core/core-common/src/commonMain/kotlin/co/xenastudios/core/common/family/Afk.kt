package co.xenastudios.core.common.family

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.concurrentMap
import co.xenastudios.core.common.platform.Clock
import co.xenastudios.core.common.scheduler.Scheduler
import co.xenastudios.core.common.scheduler.Task
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.scheduler.every
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Who's away from the keyboard: one answer for every Xena plugin on the server, kept on the
 * family's [board][FamilyBoard] (`xena.afk.v1`), so xUtilities' `/afk` and xStats' `isAfk` never
 * disagree, and neither needs the other (decisions/2026-11-30-one-afk-state.md).
 *
 * A player is AFK once they haven't turned their camera for `players.afk-after-minutes` (the family's
 * config, the same for every plugin), or from `/afk` ([set]) until they turn it or `/afk` again.
 * The camera, not their position: water and pistons move a player who isn't there, and only a
 * player turns their own view. Each plugin that needs the state makes one of these on first use
 * and [watch]es its players while it's needed; with two watching, both read the same record and
 * change it only by compare-and-set, so they agree on every change, and each tells its own
 * listeners once.
 *
 * The record on the board, per player (their UUID as text), is an `Object[]` of JDK values
 * ([FamilyBoard]): the packed camera reading ([look]), when they last turned it, when they went
 * AFK (0 while they're not), and whether it was `/afk`. A record is never changed, only replaced.
 */
public class Afk(board: FamilyBoard) {
    private val records = board.map(MAP)

    // What this plugin last told its listeners, per player: AFK or not.
    private val told = concurrentMap<PlayerRef, Boolean>()

    /** A change in [player]'s state, as this plugin first heard of it. */
    public class Change(
        public val player: PlayerRef,
        /** Whether they're AFK now; `false` is back. */
        public val afk: Boolean,
        /** Whether `/afk` made it, rather than not moving (or, back, `/afk` again). */
        public val manual: Boolean,
        /** When they last turned their camera, in epoch milliseconds. */
        public val lastActive: Long,
    )

    /** Whether [player] is AFK now. Any thread. */
    public fun isAfk(player: PlayerRef): Boolean = since(player) > 0

    /** When [player] went AFK, in epoch milliseconds, or 0 if they aren't. Any thread. */
    public fun since(player: PlayerRef): Long = (records[player.toString()] as? Array<*>)?.long(SINCE) ?: 0

    /** When [player] last turned their camera, in epoch milliseconds, or 0 if no plugin has read them yet. Any thread. */
    public fun lastActive(player: PlayerRef): Long = (records[player.toString()] as? Array<*>)?.long(ACTIVE) ?: 0

    /** Whether [player] went AFK with `/afk`. Any thread. */
    public fun manual(player: PlayerRef): Boolean = (records[player.toString()] as? Array<*>)?.getOrNull(MANUAL) == true

    /**
     * A reading of where [player] looks ([look] of their yaw and pitch) at [now]: turned since the
     * last, they're active; not, for [after], they're AFK. Returns the change if this plugin hadn't
     * heard of it yet. On the player's thread.
     */
    public fun read(player: PlayerRef, look: Long, now: Long, after: Duration): Change? {
        val key = player.toString()
        val limit = after.inWholeMilliseconds
        for (attempt in 0 until RETRIES) {
            val old = records[key] as? Array<*>
            val next: Array<Any?> = when {
                old == null || old.size != SIZE -> record(look, now, 0, false)
                old.long(LOOK) != look -> record(look, now, 0, false)
                old.long(SINCE) == 0L && now - old.long(ACTIVE) >= limit -> record(look, old.long(ACTIVE), now, false)
                else -> break
            }
            if (if (old == null) records.putIfAbsent(key, next) == null else records.replace(key, old, next)) break
        }
        return heard(player)
    }

    /**
     * `/afk`: [player] is AFK, or back, from [now], looking at [look] (turning from it ends it).
     * Returns the change if it is one.
     */
    public fun set(player: PlayerRef, afk: Boolean, look: Long, now: Long): Change? {
        records.put(player.toString(), if (afk) record(look, now, now, true) else record(look, now, 0, true))
        return heard(player)
    }

    /** [player] left: their record goes, and this plugin forgets them. */
    public fun left(player: PlayerRef) {
        told.remove(player)
        records.remove(player.toString())
    }

    /**
     * What [watch] reads players with: a plugin's own adapter. One interface rather than lambdas,
     * so a plugin's watcher is one class (decisions/2026-11-25-a-lighter-core.md).
     */
    public interface Watcher {
        /** Every online player. On the global thread. */
        public fun online(): Collection<PlayerRef>

        /** Where [player] looks ([Afk.look] of their yaw and pitch), or [NO_LOOK] if they're gone. On their thread. */
        public fun look(player: PlayerRef): Long

        /** How long without turning makes a player AFK: `players.afk-after-minutes`, read at each reading so a reload applies at once. */
        public fun after(): Duration

        /** After each reading of [player], with the change if there was one. On their thread. */
        public fun heard(player: PlayerRef, change: Change?)
    }

    /**
     * Reads every online player's camera every [period] through [watcher], until the returned task
     * is cancelled. Players no longer online are forgotten.
     */
    public fun watch(scheduler: Scheduler, clock: Clock, watcher: Watcher, period: Duration = PERIOD): Task =
        scheduler.every(Where.Global, period) {
            val players = watcher.online()
            for (player in told.keys.toList()) if (player !in players) left(player)
            for (player in players) {
                val where = Where.on(player)
                if (scheduler.owns(where)) reading(player, clock, watcher) else scheduler.run(where) { reading(player, clock, watcher) }
            }
        }

    private fun reading(player: PlayerRef, clock: Clock, watcher: Watcher) {
        val seen = watcher.look(player)
        if (seen != NO_LOOK) watcher.heard(player, read(player, seen, clock.now().toEpochMilliseconds(), watcher.after()))
    }

    private fun heard(player: PlayerRef): Change? {
        val record = records[player.toString()] as? Array<*> ?: return null
        val afk = record.long(SINCE) > 0
        val before = told.put(player, afk) ?: false
        if (before == afk) return null
        return Change(player, afk, record.getOrNull(MANUAL) == true, record.long(ACTIVE))
    }

    public companion object {
        /** The board's map: one record per player, by UUID. */
        public const val MAP: String = "xena.afk.v1"

        /** How often [watch] reads players' cameras. */
        public val PERIOD: Duration = 5.seconds

        /** A reading for a player who isn't there. */
        public const val NO_LOOK: Long = Long.MIN_VALUE

        private const val LOOK = 0
        private const val ACTIVE = 1
        private const val SINCE = 2
        private const val MANUAL = 3
        private const val SIZE = 4
        private const val RETRIES = 4

        /**
         * How long a player can go without turning their camera before they're AFK, as [family]
         * last loaded it: `players.afk-after-minutes`. Here rather than on [Family], which every
         * plugin loads at startup.
         */
        public fun after(family: Family): Duration = family.config[FamilyConfig.players.afkAfterMinutes].minutes

        /** A camera reading: [yaw] and [pitch] in one number, equal only when both are. */
        public fun look(yaw: Float, pitch: Float): Long =
            (yaw.toRawBits().toLong() shl 32) or (pitch.toRawBits().toLong() and 0xFFFFFFFFL)

        private fun record(look: Long, active: Long, since: Long, manual: Boolean): Array<Any?> = arrayOf(look, active, since, manual)

        private fun Array<*>.long(index: Int): Long = getOrNull(index) as? Long ?: 0
    }
}
