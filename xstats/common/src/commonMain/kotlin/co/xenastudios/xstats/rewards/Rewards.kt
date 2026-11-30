package co.xenastudios.xstats.rewards

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.Outcome
import co.xenastudios.core.common.concurrentMap
import co.xenastudios.core.common.config.Config
import co.xenastudios.core.common.config.YamlNode
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.common.text.Markup
import co.xenastudios.core.common.db.Migrations
import co.xenastudios.core.common.text.Placeholder
import co.xenastudios.xstats.XStatsPlugin
import co.xenastudios.xstats.api.StatUnit
import co.xenastudios.xstats.api.event.MilestoneReachedEvent
import co.xenastudios.xstats.api.event.StreakRewardEvent
import co.xenastudios.xstats.config.XStatsConfig
import co.xenastudios.xstats.data.PlayerRecord
import co.xenastudios.xstats.stat.Format
import co.xenastudios.xstats.stat.Numbers
import co.xenastudios.xstats.stat.StatDef
import co.xenastudios.xstats.store.DbFailed
import co.xenastudios.xstats.store.Q
import co.xenastudios.xstats.store.Tables
import co.xenastudios.xstats.store.num
import co.xenastudios.xstats.store.str
import kotlin.concurrent.Volatile

/**
 * Milestones and login streaks (2.0): made the first time the config turns either on, never on the
 * proxy, so a server without them loads none of this (decisions/2026-11-30-xstats-rewards.md).
 *
 * Everything that changes runs on xStats' database thread: after each save ([invoke]), as a player
 * joins ([join]) and after an import ([imported]). Who was given what is in the `rewards` table, one
 * row per player and reward, claimed with an insert that only one server can win, so a reward is
 * given once even on a network; the row is claimed before the reward is given, so a crash between
 * the two loses a reward rather than giving it twice. Streaks are in the `streaks` table, one row per
 * player, so a network counts joins on every server.
 */
internal class Rewards(private val plugin: XStatsPlugin) : (Q) -> Unit {
    /** A reward as written: console [commands], a [message] to the player and a [broadcast] to everyone, xVote's shape without items or money. */
    class Reward(val commands: List<String>, val message: String, val broadcast: String)

    /** One milestone: [stat]'s all-time total reaching [at], in the unit xStats keeps it in. */
    class Milestone(val stat: String, val at: Long, val reward: Reward) {
        /** Its row in `rewards`: the same for `1h` and `60m`. */
        val key: String = "m:$stat:$at"
    }

    /** What the config asks for, read on each load. */
    class Plan(
        val milestones: List<Milestone>,
        val skipPast: Boolean,
        val streaks: Boolean,
        val lower: Boolean,
        /** By length, shortest first. */
        val streakRewards: List<Pair<Int, Reward>>,
    ) {
        val isEmpty: Boolean get() = milestones.isEmpty() && !streaks
    }

    /** A player's streak as last read: [length] days up to [last], started on [started]. */
    class Streak(val length: Int, val best: Int, val last: Int, val started: Int)

    @Volatile
    var plan: Plan = Plan(emptyList(), false, false, false, emptyList())
        private set

    // The database thread's own.
    private var tables = false
    private var tablesWarned = false
    private val paid = HashMap<PlayerRef, HashSet<String>>()
    private val seen = HashSet<String>()
    private val waiting = LinkedHashMap<PlayerRef, Long>()
    private var streaksLoaded = false

    /** Streaks as last read or changed here, for placeholders. Any thread reads. */
    private val streaks = concurrentMap<PlayerRef, Streak>()

    // ---- the config ----

    /** Reads the milestones and streaks from [config], against the stats as they are now. On the global thread. */
    fun configure(config: Config, warnings: MutableList<String>) {
        val stats = plugin.catalog.snapshot
        val milestones = ArrayList<Milestone>()
        for (byStat in sections(config[XStatsConfig.milestones.stats!!])) {
            val id = byStat.key
            val stat = stats[id]
            val entries = byStat.value as? YamlNode.Mapping ?: continue
            if (stat == null) {
                if (entries.entries.isNotEmpty()) warnings += "config.yml: milestones.stats.$id: there's no stat called $id, so its milestones are skipped."
                continue
            }
            for (entry in entries.entries) {
                val written = entry.key
                val reward = reward(entry.value as? YamlNode.Mapping ?: continue)
                val at = amount(written, stat)
                if (at == null || at <= 0) {
                    warnings += "config.yml: milestones.stats.$id.$written: " + when (stat.unit) {
                        StatUnit.TIME -> "write a time such as 1h, 30m or 2d"
                        StatUnit.DISTANCE -> "write a distance such as 10km or 500m"
                        else -> "write a number above 0, such as 100 or 2.5k"
                    } + ", so it's skipped."
                    continue
                }
                milestones += Milestone(id, at, reward)
            }
        }
        val streakRewards = ArrayList<Pair<Int, Reward>>()
        for (entry in sections(config[XStatsConfig.streaks.rewards!!])) {
            val written = entry.key
            val reward = reward(entry.value as? YamlNode.Mapping ?: continue)
            val days = written.trim().toIntOrNull()
            if (days == null || days < 1) {
                warnings += "config.yml: streaks.rewards.$written should be a number of days above 0, so it's skipped."
                continue
            }
            streakRewards += days to reward
        }
        streakRewards.sortBy { it.first }
        val past = config[XStatsConfig.milestones.past!!].trim().lowercase()
        if (past != "give" && past != "skip") warnings += "config.yml: milestones.past should be give or skip, not \"$past\". Using give."
        val missed = config[XStatsConfig.streaks.missedDay!!].trim().lowercase()
        if (missed != "reset" && missed != "lower") warnings += "config.yml: streaks.missed-day should be reset or lower, not \"$missed\". Using reset."
        plan = Plan(milestones, past == "skip", config[XStatsConfig.streaks.enabled!!], missed == "lower", streakRewards)
    }

    // ---- what runs them ----

    /** After each save that reached the database: milestones for everyone online. On the database thread. */
    override fun invoke(q: Q) {
        val plan = plan
        if (plan.isEmpty || !ensure(q)) return
        guarded {
            if (waiting.isNotEmpty()) {
                val joins = waiting.entries.iterator()
                while (joins.hasNext()) {
                    val (id, at) = joins.next()
                    val record = plugin.engine.player(id)
                    if (record == null || record.dbId == 0) continue
                    joins.remove()
                    joined(q, record, at, plan)
                }
            }
            see(q, plan)
            for (record in plugin.engine.all) {
                if (record.online && record.dbId > 0) milestones(q, record, plan)
            }
        }
    }

    /** [player] joined at [at]: their streak, then any milestone they're due. Any thread. */
    fun join(player: PlayerRef, at: Long) {
        if (plan.isEmpty) return
        plugin.onDatabase { q ->
            val plan = plan
            if (!plan.isEmpty && ensure(q)) {
                val record = plugin.engine.player(player)
                // Not saved yet (their first join): after the save that stores them.
                if (record == null || record.dbId == 0) waiting[player] = at else guarded { joined(q, record, at, plan) }
            }
        }
    }

    /** After an import: with `past: skip`, history it brought past a milestone isn't given. On the database thread. */
    fun imported(q: Q) {
        val plan = plan
        if (!plan.skipPast || plan.milestones.isEmpty() || !ensure(q)) return
        guarded { for (milestone in plan.milestones) skipPast(q, milestone) }
    }

    private fun joined(q: Q, record: PlayerRecord, at: Long, plan: Plan) {
        if (plan.streaks) streak(q, record, at, plan)
        see(q, plan)
        milestones(q, record, plan)
    }

    private inline fun guarded(work: () -> Unit) {
        try {
            work()
        } catch (e: DbFailed) {
            plugin.log.warn("Couldn't check milestones and streaks: ${e.error.detail}. They're checked again at the next save.")
        } catch (e: Exception) {
            plugin.log.error("Something went wrong checking milestones and streaks", e)
        }
    }

    /** Makes schema 3's tables the first time they're wanted. On the database thread. */
    private fun ensure(q: Q): Boolean {
        if (tables) return true
        if (plugin.schema < 3) {
            when (val made = Migrations.run(q.session, q.sql, Tables.REWARDS)) {
                is Outcome.Ok -> plugin.schema = made.value
                is Outcome.Err -> {
                    if (!tablesWarned) {
                        tablesWarned = true
                        plugin.log.warn("Couldn't make the tables milestones and streaks need: ${made.error.detail}. They're off until that's fixed.")
                    }
                    return false
                }
            }
        }
        tables = true
        return true
    }

    // ---- milestones ----

    /**
     * Notes milestones this database hasn't had before. With `past: skip`, the server that notes one
     * first marks everyone already past it as skipped.
     */
    private fun see(q: Q, plan: Plan) {
        for (milestone in plan.milestones) {
            if (milestone.key in seen) continue
            val first = q.exec(q.insertIgnore + " INTO {p}meta (name, value) VALUES (?, ?)", "seen:" + milestone.key, plugin.now().toString()) > 0
            seen += milestone.key
            if (first && plan.skipPast) skipPast(q, milestone)
        }
    }

    private fun skipPast(q: Q, milestone: Milestone) {
        val stat = plugin.catalog.snapshot[milestone.stat] ?: return
        for (record in plugin.engine.all) {
            if (record.dbId == 0 || record.value(stat.index) < milestone.at) continue
            if (claim(q, record, milestone.key, true)) paid[record.id]?.add(milestone.key)
        }
    }

    private fun milestones(q: Q, record: PlayerRecord, plan: Plan) {
        if (plan.milestones.isEmpty()) return
        val stats = plugin.catalog.snapshot
        var known = paid[record.id]
        var due: ArrayList<Milestone>? = null
        for (milestone in plan.milestones) {
            val stat = stats[milestone.stat] ?: continue
            if (record.value(stat.index) < milestone.at || known != null && milestone.key in known) continue
            (due ?: ArrayList<Milestone>().also { due = it }).add(milestone)
        }
        val list = due ?: return
        if (known == null) {
            known = HashSet()
            for (row in q.rows("SELECT reward FROM {p}rewards WHERE player = ?", record.dbId)) {
                row.str(0)?.let { known.add(it) }
            }
            paid[record.id] = known
        }
        for (milestone in list) {
            if (!known.add(milestone.key)) continue
            // Another server may have given it a moment ago: only the one whose row went in gives it.
            if (!claim(q, record, milestone.key, false)) continue
            val stat = stats[milestone.stat] ?: continue
            val value = record.value(stat.index)
            if (plugin.hasListeners(MilestoneReachedEvent.TYPE) &&
                plugin.bus.fire(MilestoneReachedEvent.TYPE, MilestoneReachedEvent(record.id, stat.id, milestone.at, value)).isCancelled
            ) {
                continue
            }
            give(
                record, milestone.reward,
                listOf("stat" to stat.name, "milestone" to Format.value(stat, milestone.at), "value" to Format.value(stat, value)),
                listOf("stat" to stat.id, "milestone" to Format.value(stat, milestone.at), "value" to Format.value(stat, value)),
            )
        }
    }

    /** Whether this server's row for [key] went in: `false` if [record] already had it. */
    private fun claim(q: Q, record: PlayerRecord, key: String, skipped: Boolean): Boolean =
        q.exec(q.insertIgnore + " INTO {p}rewards (player, reward, given, skipped) VALUES (?, ?, ?, ?)", record.dbId, key, plugin.now(), if (skipped) 1 else 0) > 0

    // ---- streaks ----

    private fun streak(q: Q, record: PlayerRecord, at: Long, plan: Plan) {
        loadStreaks(q)
        val day = plugin.engine.settings.calendar.today(at)
        val row = q.rows("SELECT length, best, last_day, started FROM {p}streaks WHERE player = ?", record.dbId).firstOrNull()
        val streak: Streak
        if (row == null) {
            streak = Streak(1, 1, day, day)
            q.exec(q.insertIgnore + " INTO {p}streaks (player, length, best, last_day, started) VALUES (?, ?, ?, ?, ?)", record.dbId, 1, 1, day, day)
        } else {
            val old = Streak(row.num(0).toInt(), row.num(1).toInt(), row.num(2).toInt(), row.num(3).toInt())
            streak = next(old, day, plan.lower)
            if (streak !== old) {
                q.exec(
                    "UPDATE {p}streaks SET length = ?, best = ?, last_day = ?, started = ? WHERE player = ?",
                    streak.length, streak.best, streak.last, streak.started, record.dbId,
                )
            }
        }
        streaks[record.id] = streak
        for ((days, reward) in plan.streakRewards) {
            if (streak.length < days) break
            // Once per streak: a streak that starts again (a new started day) earns it again.
            if (!claim(q, record, "s:$days:${streak.started}", false)) continue
            if (plugin.hasListeners(StreakRewardEvent.TYPE) && plugin.bus.fire(StreakRewardEvent.TYPE, StreakRewardEvent(record.id, days, streak.length)).isCancelled) continue
            give(record, reward, listOf("streak" to streak.length.toString()), listOf("streak" to streak.length.toString()))
        }
    }

    // Every streak, once, so placeholders have offline players' too.
    private fun loadStreaks(q: Q) {
        if (streaksLoaded) return
        val byId = HashMap<Int, PlayerRef>()
        for (record in plugin.engine.all) if (record.dbId > 0) byId[record.dbId] = record.id
        for (row in q.rows("SELECT player, length, best, last_day, started FROM {p}streaks")) {
            val id = byId[row.num(0).toInt()] ?: continue
            streaks[id] = Streak(row.num(1).toInt(), row.num(2).toInt(), row.num(3).toInt(), row.num(4).toInt())
        }
        streaksLoaded = true
    }

    /** [player]'s streak today, or their longest: 0 if they have none. Any thread. */
    fun streak(player: PlayerRef, best: Boolean): Int {
        val streak = streaks[player] ?: return 0
        if (best) return streak.best
        val missed = plugin.engine.today() - streak.last - 1
        if (missed <= 0) return streak.length
        return if (plan.lower) maxOf(0, streak.length - missed) else 0
    }

    // ---- giving ----

    /**
     * Gives [reward] to [record]: its commands run by the console (on the global thread, as the
     * adapter does it), its message to them and its broadcast to everyone. [shown] fills messages,
     * [plain] commands.
     */
    private fun give(record: PlayerRecord, reward: Reward, shown: List<Pair<String, String>>, plain: List<Pair<String, String>>) {
        val name = record.name ?: record.id.toString()
        val server = plugin.server
        for (command in reward.commands) {
            var line = command.trim().removePrefix("/").replace("<player>", name).replace("%player%", name).replace("<uuid>", record.id.toString())
            for ((key, value) in plain) line = line.replace("<$key>", value)
            if (line.isEmpty()) continue
            try {
                server.dispatch(line)
            } catch (e: Exception) {
                plugin.log.warn("A reward's command failed: $line ($e)")
            }
        }
        if (reward.message.isBlank() && reward.broadcast.isBlank()) return
        val placeholders = HashMap<String, Placeholder>()
        placeholders["player"] = Placeholder.text(name)
        placeholders["uuid"] = Placeholder.text(record.id.toString())
        for ((key, value) in shown) placeholders[key] = Placeholder.text(value)
        owners(reward.message, placeholders)?.let { server.send(record.id, it) }
        owners(reward.broadcast, placeholders)?.let { line ->
            for (each in server.online()) server.send(each, line)
            plugin.log.info(line.plain())
        }
    }

    // Owner-written markup with the theme's tags and [placeholders]; `null` if it's blank.
    private fun owners(markup: String, placeholders: Map<String, Placeholder>): Component? {
        if (markup.isBlank()) return null
        val theme = plugin.texts.translations.theme
        return theme.chat(Markup.parse(markup, theme.tags).render(placeholders))
    }

    companion object {
        private fun sections(node: YamlNode): List<YamlNode.Mapping.Entry> = (node as? YamlNode.Mapping)?.entries.orEmpty()

        /** A reward's section as written: `commands` (a list, or one), `message`, `broadcast`. */
        fun reward(section: YamlNode.Mapping): Reward {
            val commands = when (val node = section["commands"]) {
                is YamlNode.Sequence -> node.items.mapNotNull { (it as? YamlNode.Scalar)?.content }
                is YamlNode.Scalar -> listOf(node.content)
                else -> emptyList()
            }
            return Reward(commands, (section["message"] as? YamlNode.Scalar)?.content ?: "", (section["broadcast"] as? YamlNode.Scalar)?.content ?: "")
        }

        /** The streak after a join on [day]: the same one if they already joined that day. */
        fun next(old: Streak, day: Int, lower: Boolean): Streak {
            if (old.last >= day) return old
            val missed = day - old.last - 1
            var length = old.length
            var started = old.started
            when {
                missed <= 0 -> length++
                !lower -> {
                    length = 1
                    started = day
                }
                else -> {
                    length = maxOf(0, length - missed)
                    if (length == 0) started = day
                    length++
                }
            }
            return Streak(length, maxOf(old.best, length), day, started)
        }

        private val TIME = Regex("(\\d+(?:\\.\\d+)?)\\s*([wdhms])", RegexOption.IGNORE_CASE)
        private val NUMBER = Regex("\\d[\\d,]*(?:\\.\\d+)?[kmbt]?", RegexOption.IGNORE_CASE)
        private val DISTANCE = Regex("(\\d[\\d,]*(?:\\.\\d+)?)\\s*(km|m)?", RegexOption.IGNORE_CASE)

        /** A milestone's total as written (`1h30m`, `10km`, `2.5k`) in [stat]'s unit as kept, or `null`. */
        fun amount(written: String, stat: StatDef): Long? {
            val text = written.trim()
            return when (stat.unit) {
                StatUnit.TIME -> {
                    var seconds = 0.0
                    var at = 0
                    for (match in TIME.findAll(text)) {
                        if (text.substring(at, match.range.first).isNotBlank()) return null
                        val n = match.groupValues[1].toDouble()
                        seconds += n * when (match.groupValues[2].lowercase()) {
                            "w" -> 604_800
                            "d" -> 86_400
                            "h" -> 3_600
                            "m" -> 60
                            else -> 1
                        }
                        at = match.range.last + 1
                    }
                    if (at == 0 || text.substring(at).isNotBlank()) null else seconds.toLong()
                }
                StatUnit.DISTANCE -> {
                    val match = DISTANCE.matchEntire(text) ?: return null
                    val metres = match.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
                    (metres * (if (match.groupValues[2].lowercase() == "km") 100_000 else 100)).toLong()
                }
                StatUnit.DAMAGE -> if (NUMBER.matches(text)) Numbers.parse(text, 0)?.let { it * 20 } else null
                StatUnit.COUNT -> if (NUMBER.matches(text)) Numbers.parse(text, stat.decimals) else null
            }
        }
    }
}
