package co.xenastudios.xvote

import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.newPending
import co.xenastudios.core.api.onSettled
import co.xenastudios.core.api.pendingOf
import co.xenastudios.core.api.resolve
import co.xenastudios.core.common.Outcome
import co.xenastudios.core.common.concurrentMap
import co.xenastudios.core.common.locked
import co.xenastudios.core.common.module.Module
import co.xenastudios.core.common.module.ModuleContext
import co.xenastudios.core.common.scheduler.Task
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.xvote.api.Period
import co.xenastudios.xvote.api.TopVoter
import co.xenastudios.xvote.api.event.TopVoterRewardEvent
import co.xenastudios.xvote.api.event.TopVotersEvent
import co.xenastudios.xvote.config.XVoteConfig
import co.xenastudios.xvote.store.Tx
import co.xenastudios.xvote.store.Winners
import co.xenastudios.xvote.vote.Periods
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.minutes

/**
 * Rewards for the month's (and week's) top voters, `top-voters` in config.yml: a module, on only
 * while some place has rewards and never on a proxy, so nothing of it loads otherwise
 * (decisions/2026-11-25-a-lighter-core.md). decisions/2026-11-30-xvote-top-voter-rewards.md.
 *
 * Totals already know their period, so nothing resets: once a minute, off the server's threads, it
 * looks whether a month (or week) has ended since it last looked, and if so decides the one that
 * ended, once on the network ([Winners.decide]); then broadcasts the winners and pays those online
 * here. The other servers hear of it on the change feed and do the same for theirs. A winner who
 * isn't online anywhere is paid by the first server they join, as their held votes are: each place
 * is taken to pay with a claim, as a vote is, and given back if they leave before it reaches them.
 */
internal class TopVoters(private val plugin: XVotePlugin) : Module, (Task) -> Unit {
    private var task: Task? = null
    private val origin = kotlin.uuid.Uuid.random().toHexString().substring(0, 12)
    private var claims = 0L

    @Volatile
    // When this was turned on: periods that end after it are paid ([Winners.decide]'s `since`).
    private var on = 0L

    @Volatile
    private var made = false

    @Volatile
    private var busy = false

    @Volatile
    private var stopping = false

    // The period key each kind was last settled for (decided here or elsewhere, or not paid).
    @Volatile
    private var monthDone = Int.MIN_VALUE

    @Volatile
    private var weekDone = Int.MIN_VALUE

    // Places this run has taken to pay and not paid yet, by period and player, with their claim.
    private val unpaid = concurrentMap<String, String>()

    override fun enable(context: ModuleContext) {
        plugin.top = this
        on = plugin.now()
        task = plugin.platform.scheduler.run(Where.Async, period = 1.minutes, action = this)
    }

    /** Reads the config each minute, so a reload changes nothing here. */
    override fun reload(context: ModuleContext): Boolean = true

    override fun disable() {
        task?.cancel()
        task = null
        stopping = true
        if (plugin.top === this) plugin.top = null
        plugin.topGiveBack = giveBackAll()
    }

    // ---- once a minute ----

    override fun invoke(task: Task) {
        val backend = plugin.backend ?: return
        if (stopping || locked(this) { busy.also { busy = true } }) return
        val db = backend.database
        if (!made) {
            db.session { session -> session.execute(Winners.create(db.sql)) }.onSettled { created, error ->
                if (created is Outcome.Ok) {
                    made = true
                    // Players online already (a reload, or this was just turned on): anything kept for them.
                    claim(plugin.online.all().keys.toList())
                    check()
                } else {
                    busy = false
                    plugin.log.warn("Couldn't make the winners table for top-voter rewards: ${(created as? Outcome.Err)?.error?.detail ?: error}. Trying again in a minute.")
                }
            }
            return
        }
        check()
    }

    private class Job(val kind: String, val period: Period, val key: Int, val label: String, val start: Long, val end: Long, val places: Set<Int>)

    // Decides each kind's last period, if it ended since this last looked.
    private fun check() {
        val backend = plugin.backend
        if (backend == null || stopping) {
            busy = false
            return
        }
        val now = plugin.now()
        val periods = plugin.voters.periods
        val rewards = plugin.rewards
        val jobs = ArrayList<Job>(2)
        if (rewards.topMonthly.isNotEmpty() && periods.monthKey(now) != monthDone) {
            val end = periods.monthStart(now)
            val start = periods.monthStart(end - 1)
            jobs += Job(MONTH, Period.MONTH, periods.monthKey(now), label(periods, start, false), start, end, rewards.topMonthly.keys)
        }
        if (rewards.topWeekly.isNotEmpty() && periods.weekKey(now) != weekDone) {
            val end = periods.weekStart(now)
            val start = periods.weekStart(end - 1)
            jobs += Job(WEEK, Period.WEEK, periods.weekKey(now), label(periods, start, true), start, end, rewards.topWeekly.keys)
        }
        if (jobs.isEmpty()) {
            busy = false
            return
        }
        val share = plugin.config[XVoteConfig.topVoters.ties] == XVoteConfig.Ties.SHARE
        val db = backend.database
        db.transaction { session ->
            Tx.run(session, db.sql) { tx ->
                jobs.map { Winners.decide(tx, backend.feed, it.kind, "${it.kind}:${it.label}", it.start, it.end, it.places, share, now, on) }
            }
        }.onSettled { decided, error ->
            busy = false
            if (decided !is Outcome.Ok) {
                plugin.log.warn("Couldn't decide the top voters: ${(decided as? Outcome.Err)?.error?.detail ?: error}. Trying again in a minute.")
                return@onSettled
            }
            for ((i, job) in jobs.withIndex()) {
                if (job.kind == MONTH) monthDone = job.key else weekDone = job.key
                val decision = decided.value[i]
                if (decision.outcome == Winners.Decision.DECIDED) decidedHere(job, decision.winners)
            }
        }
    }

    private fun decidedHere(job: Job, winners: List<Winners.Winner>) {
        plugin.log.info(
            "Top voters of ${job.kind} ${job.label}: " +
                (if (winners.isEmpty()) "nobody, as nobody voted." else winners.joinToString { "#${it.place} ${it.name} (${it.votes})" }),
        )
        if (plugin.hasListeners(TopVotersEvent.TYPE)) {
            plugin.bus.fire(TopVotersEvent.TYPE, TopVotersEvent(job.period, job.label, job.start, job.end, winners.map { TopVoter(it.place, it.player, it.name, it.votes) }))
        }
        announce("${job.kind}:${job.label}", winners)
        claim(plugin.online.all().keys.toList())
    }

    // ---- what the other servers say ----

    /** The change feed's news: a period another server decided (`month:2026-11`), or a place given back (`pay:<uuid>`). */
    fun news(payload: String) {
        if (stopping) return
        val backend = plugin.backend ?: return
        if (payload.startsWith("pay:")) {
            PlayerRef.parseOrNull(payload.substring(4))?.let { if (plugin.online.has(it)) claim(listOf(it)) }
            return
        }
        // This server needn't decide it too.
        val now = plugin.now()
        val periods = plugin.voters.periods
        if (payload.startsWith("$MONTH:")) monthDone = periods.monthKey(now) else if (payload.startsWith("$WEEK:")) weekDone = periods.weekKey(now)
        val db = backend.database
        db.read { session -> Tx.read(session, db.sql) { tx -> Winners.read(tx, payload) } }.onSettled { read, _ ->
            (read as? Outcome.Ok)?.value?.let { announce(payload, it) }
            claim(plugin.online.all().keys.toList())
        }
    }

    // The winners, to everyone on this server.
    private fun announce(period: String, winners: List<Winners.Winner>) {
        if (winners.isEmpty()) return
        plugin.platform.scheduler.run(Where.Global) { _ ->
            val texts = plugin.texts
            texts.broadcast(if (period.startsWith("$WEEK:")) XVoteMessages.winnersWeek else XVoteMessages.winnersMonth, "period" to period.substringAfter(':'))
            for (w in winners) texts.broadcast(XVoteMessages.winnersLine, "place" to w.place, "player" to w.name, "votes" to w.votes)
        }
    }

    // ---- paying ----

    /** [players] joined, or are online as a period is decided: their unpaid places are taken and paid here. */
    fun claim(players: List<PlayerRef>) {
        val backend = plugin.backend
        if (players.isEmpty() || stopping || !made || backend == null) return
        val db = backend.database
        val now = plugin.now()
        db.transaction { session ->
            Tx.run(session, db.sql) { tx ->
                val taken = ArrayList<Pair<String, List<Winners.Winner>>>()
                for (player in players) {
                    // Not if they've left already: left now, it's there untaken for the next server's join.
                    if (!plugin.online.has(player)) continue
                    val claim = newClaim()
                    val won = Winners.claim(tx, player, claim, now)
                    if (won.isNotEmpty()) taken += claim to won
                }
                taken
            }
        }.onSettled { taken, error ->
            if (taken !is Outcome.Ok) {
                plugin.log.warn("Couldn't check for top-voter rewards waiting: ${(taken as? Outcome.Err)?.error?.detail ?: error}")
                return@onSettled
            }
            for ((claim, won) in taken.value) pay(won.first().player, won, claim)
        }
    }

    private fun newClaim(): String = "top-" + origin + "-" + locked(this) { ++claims }.toString(36)

    private fun key(w: Winners.Winner) = w.period + "\n" + w.player

    private fun pay(player: PlayerRef, won: List<Winners.Winner>, claim: String) {
        for (w in won) unpaid[key(w)] = claim
        if (stopping) return // Given back by disable().
        val payment = Payment(player, won, claim)
        plugin.platform.scheduler.run(Where.On(player.uuid), retired = payment, action = payment)
    }

    // Paying on the player's thread, or giving the places back if they left first.
    private inner class Payment(private val player: PlayerRef, private val won: List<Winners.Winner>, private val claim: String) : (Task) -> Unit, () -> Unit {
        override fun invoke(task: Task) {
            if (plugin.server.name(player) == null) return invoke()
            for (w in won) if (unpaid.remove(key(w)) != null) give(player, w)
        }

        override fun invoke() {
            val back = won.filter { unpaid.remove(key(it)) != null }
            if (back.isNotEmpty()) giveBack(back.map { it to claim }, publish = true)
        }
    }

    private fun give(player: PlayerRef, w: Winners.Winner) {
        val rewards = plugin.rewards
        val week = w.period.startsWith("$WEEK:")
        val label = w.period.substringAfter(':')
        var names = (if (week) rewards.topWeekly else rewards.topMonthly)[w.place].orEmpty().toMutableList()
        if (plugin.hasListeners(TopVoterRewardEvent.TYPE)) {
            val event = TopVoterRewardEvent(player, if (week) Period.WEEK else Period.MONTH, label, w.place, w.votes, names)
            plugin.bus.fire(TopVoterRewardEvent.TYPE, event)
            if (event.isCancelled) return
            names = event.rewards
        }
        plugin.log.info("Giving ${plugin.server.name(player) ?: w.name} the rewards for #${w.place} of ${if (week) "the week from $label" else label}.")
        val voter = plugin.voters[player]
        val site = if (week) "top-week" else "top-month"
        val context = Payout.Context(site, site, voter?.total ?: 0, voter?.streakNow(plugin.voters.periods, plugin.now()) ?: 0, w.place, w.votes, label)
        plugin.payout().give(player, rewards, names, context)
    }

    // Taken places go back unpaid; with [publish], the other servers are told, so the one the
    // player is on now (they switched) takes them.
    private fun giveBack(places: List<Pair<Winners.Winner, String>>, publish: Boolean): Pending<Unit> {
        val backend = plugin.backend ?: return pendingOf(Unit)
        val db = backend.database
        val done = newPending<Unit>()
        db.transaction { session ->
            Tx.run(session, db.sql) { tx ->
                for ((w, claim) in places) Winners.unclaim(tx, w.period, w.player, claim)
                if (publish) for (player in places.map { it.first.player }.distinct()) tx.publish(backend.feed, Winners.TOPIC, "pay:$player")
            }
        }.onSettled { _, _ -> done.resolve(Unit) }
        return done
    }

    // xVote is stopping (or this was turned off): every place taken and not paid yet goes back.
    private fun giveBackAll(): Pending<Unit> {
        val back = ArrayList<Pair<Winners.Winner, String>>()
        for (key in unpaid.keys.toList()) {
            val claim = unpaid.remove(key) ?: continue
            val period = key.substringBefore('\n')
            val player = PlayerRef.parseOrNull(key.substringAfter('\n')) ?: continue
            back += Winners.Winner(period, 0, player, "", 0) to claim
        }
        if (back.isEmpty()) return pendingOf(Unit)
        plugin.log.info("Gave back ${back.size} top-voter rewards that weren't paid yet; they're paid when their player is next online.")
        return giveBack(back, publish = false)
    }

    /** Whether its first look is done and no look is under way, for tests: one under way skips the minute's look. */
    internal val idle: Boolean get() = made && !busy

    /** Places taken to pay and not paid yet, for tests. */
    internal val unpaidCount: Int get() = unpaid.size

    companion object {
        const val MONTH = "month"
        const val WEEK = "week"

        /** A period as players see it: `2026-11` for a month, its first day for a week. */
        fun label(periods: Periods, start: Long, day: Boolean): String {
            val date = Periods.civil(periods.day(start).toLong())
            val month = date[0].toString().padStart(4, '0') + "-" + date[1].toString().padStart(2, '0')
            return if (day) month + "-" + date[2].toString().padStart(2, '0') else month
        }

        /** The last [period] (month or week) decided, best place first: for `/vote winners` and the API. Empty where none is kept. */
        fun latest(plugin: XVotePlugin, period: Period): Pending<Pair<String, List<Winners.Winner>>?> {
            val kind = when (period) {
                Period.MONTH -> MONTH
                Period.WEEK -> WEEK
                else -> return pendingOf(null)
            }
            val db = plugin.backend?.database ?: return pendingOf(null)
            val done = newPending<Pair<String, List<Winners.Winner>>?>()
            db.read { session ->
                Tx.read(session, db.sql) { tx ->
                    val last = Winners.latest(tx, kind)
                    last?.let { it to Winners.read(tx, it) }
                }
            }.onSettled { read, _ ->
                // No table yet (never on) reads as nothing kept.
                done.resolve((read as? Outcome.Ok)?.value)
            }
            return done
        }
    }
}
