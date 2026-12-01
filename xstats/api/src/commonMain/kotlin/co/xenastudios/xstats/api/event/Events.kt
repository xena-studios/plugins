package co.xenastudios.xstats.api.event

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.event.CancellableEvent
import co.xenastudios.core.api.event.Event
import co.xenastudios.core.api.event.EventType
import co.xenastudios.xstats.api.Period
import kotlin.jvm.JvmField

/**
 * A plugin is about to change one of its stats for a player ([co.xenastudios.xstats.api.CustomStat]).
 * Cancel it to drop the change; change [amount] to count something else. Fired on the thread that
 * made the change, only when something listens. On Bukkit it's also
 * `co.xenastudios.xstats.api.bukkit.BukkitStatChangeEvent`.
 *
 * @since 2.0.0
 */
public class StatChangeEvent(
    public val player: PlayerRef,
    /** The stat's full id, such as `xvote_votes`. */
    public val stat: String,
    /** How much is added, or with [set] the value set. */
    public var amount: Long,
    /** Whether the value is set outright rather than added to. */
    public val set: Boolean,
) : CancellableEvent() {
    public companion object {
        @JvmField
        public val TYPE: EventType<StatChangeEvent> = EventType.of("xstats:stat_change")
    }
}

/**
 * A player is about to hide their stats from the website with `/stats private`, or show them again.
 * Cancel it to leave them as they are. Fired on xStats' database thread, only when something
 * listens. On Bukkit it's also `co.xenastudios.xstats.api.bukkit.BukkitPrivacyChangeEvent`.
 *
 * @since 2.0.0
 */
public class PrivacyChangeEvent(
    public val player: PlayerRef,
    /** `true` when they're going private. */
    public val hidden: Boolean,
) : CancellableEvent() {
    public companion object {
        @JvmField
        public val TYPE: EventType<PrivacyChangeEvent> = EventType.of("xstats:privacy_change")
    }
}

/**
 * A save finished: what changed is in the database and every leaderboard was worked out again. Fired
 * off the server's threads, only when something listens. On Bukkit it's also
 * `co.xenastudios.xstats.api.bukkit.BukkitStatsSavedEvent`, which replaces 1.x's `StatsSavedEvent`.
 *
 * @since 1.0.0
 */
public class StatsSavedEvent(
    /** Players whose stats changed and were written. */
    public val players: Int,
    /** How long the save took, from its first reading to its last write. */
    public val millis: Long,
) : Event {
    public companion object {
        @JvmField
        public val TYPE: EventType<StatsSavedEvent> = EventType.of("xstats:saved")
    }
}

/**
 * A leaderboard has a new leader, worked out at a save. Not for a new day, week or month emptying a
 * board, nor the first boards after a start. Fired off the server's threads, only when something
 * listens. On Bukkit it's also `co.xenastudios.xstats.api.bukkit.BukkitLeaderboardChangeEvent`, which
 * replaces 1.x's `LeaderboardChangeEvent`.
 *
 * @since 1.0.0
 */
public class LeaderboardChangeEvent(
    /** The stat's id. */
    public val stat: String,
    public val period: Period,
    public val leader: PlayerRef,
    public val leaderName: String,
    /** The leader before, or `null` if the board was empty. */
    public val previous: PlayerRef?,
    /** The leader's value. */
    public val value: Long,
) : Event {
    public companion object {
        @JvmField
        public val TYPE: EventType<LeaderboardChangeEvent> = EventType.of("xstats:leaderboard_change")
    }
}

/**
 * A player reached a milestone (`milestones` in the config): their all-time total of [stat] got to
 * [milestone], and xStats is about to give its reward. Each milestone is given once per player, so
 * this fires once for each, on whichever server they're on. Cancel it to skip the reward; it isn't
 * offered again. Fired on xStats' database thread, only when something listens. On Bukkit it's also
 * `co.xenastudios.xstats.api.bukkit.BukkitMilestoneReachedEvent`.
 *
 * @since 2.0.0
 */
public class MilestoneReachedEvent(
    public val player: PlayerRef,
    /** The stat's id, such as `playtime`. */
    public val stat: String,
    /** The milestone, in the unit the stat is kept in: seconds for time, centimetres for distance. */
    public val milestone: Long,
    /** Their total now, in the same unit: the milestone or more. */
    public val value: Long,
) : CancellableEvent() {
    public companion object {
        @JvmField
        public val TYPE: EventType<MilestoneReachedEvent> = EventType.of("xstats:milestone_reached")
    }
}

/**
 * A player's login streak reached a length with a reward (`streaks.rewards` in the config), and
 * xStats is about to give it. Fires once per streak for each length: a streak that starts again
 * earns it again. Cancel it to skip the reward for this streak. Fired on xStats' database thread,
 * only when something listens. On Bukkit it's also
 * `co.xenastudios.xstats.api.bukkit.BukkitStreakRewardEvent`.
 *
 * @since 2.0.0
 */
public class StreakRewardEvent(
    public val player: PlayerRef,
    /** The reward's length, in days. */
    public val days: Int,
    /** Their streak now: [days] or more. */
    public val streak: Int,
) : CancellableEvent() {
    public companion object {
        @JvmField
        public val TYPE: EventType<StreakRewardEvent> = EventType.of("xstats:streak_reward")
    }
}

/**
 * A player went AFK or came back ([co.xenastudios.xstats.api.XStatsApi.isAfk]): they stopped turning
 * their camera for `players.afk-after-minutes`, turned it again, or used xUtilities' `/afk`. Not cancellable:
 * it says what already happened. Fired on the player's thread, within a few seconds of the change,
 * only when something listens. On Bukkit it's also `co.xenastudios.xstats.api.bukkit.BukkitAfkChangeEvent`.
 *
 * @since 2.0.0
 */
public class AfkChangeEvent(
    public val player: PlayerRef,
    /** `true` when they went AFK, `false` when they came back. */
    public val afk: Boolean,
    /** Whether `/afk` did it, rather than their camera. */
    public val manual: Boolean,
) : Event {
    public companion object {
        @JvmField
        public val TYPE: EventType<AfkChangeEvent> = EventType.of("xstats:afk_change")
    }
}
