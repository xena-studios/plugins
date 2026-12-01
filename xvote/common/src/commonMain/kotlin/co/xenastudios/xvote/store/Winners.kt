package co.xenastudios.xvote.store

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.db.ChangeFeed
import co.xenastudios.core.common.db.Sql
import co.xenastudios.core.common.db.Statement

/**
 * The SQL behind the month's and week's top voters (`top-voters` in config.yml): the `winners`
 * table, and the `state` rows that say a period was decided.
 *
 * `winners` isn't one of [Tables.MIGRATIONS]' steps: it's made with `CREATE TABLE IF NOT EXISTS`
 * the first time top-voter rewards are on, so the schema stays at 2 and 1.0.1 still opens a
 * database 2.0 has used (it refuses a newer schema, and ignores a table it doesn't know).
 * decisions/2026-11-30-xvote-top-voter-rewards.md.
 *
 * - `state` row `top_<period>` (`top_month:2026-11`): the period was decided, at `value`. Written in
 *   the transaction that decides it, after the `top_<kind>_since` row is locked, so on a network one
 *   server decides each period and the others find it decided.
 * - `state` row `top_<kind>_since`: when rewards for months (or weeks) were first on (the module's
 *   start, not its first look's). A period that ended before it isn't paid, so turning the feature
 *   on doesn't pay last month.
 * - `winners`: one row per winner and period, with their place and votes. `claim` is empty until a
 *   server takes the row to pay it, as a vote's is: one `UPDATE ... WHERE claim IS NULL`.
 */
internal object Winners {
    private const val TABLE = "CREATE TABLE IF NOT EXISTS {p}winners (period VARCHAR(24) NOT NULL, place INT NOT NULL, uuid VARCHAR(36) NOT NULL," +
        " name VARCHAR(64) NOT NULL, votes INT NOT NULL, decided BIGINT NOT NULL, claim VARCHAR(40), paid_at BIGINT, PRIMARY KEY (period, uuid)){table}"

    /** Makes the table if it isn't there: outside a transaction, which a table change on MySQL would commit. */
    fun create(sql: Sql): Statement = sql.raw(Tables.fill(TABLE, sql.dialect))

    /** One place: [period] is `month:2026-11` or `week:2026-11-23`. */
    class Winner(val period: String, val place: Int, val player: PlayerRef, val name: String, val votes: Int)

    /** What [decide] did. */
    class Decision(val outcome: Int, val winners: List<Winner>) {
        companion object {
            const val DECIDED = 0
            const val ALREADY = 1
            const val TOO_EARLY = 2
        }
    }

    /**
     * Decides [period] (`month:2026-11`), which ran from [start] to [end], if no server has: its
     * players ranked by their counted votes in it, and those whose place is in [places] kept as
     * winners. With [share], equal votes share a place (1, 1, 3); without, whoever reached that
     * many first (their last vote in it earlier) is higher, then by name. [on] is when top-voter
     * rewards were turned on here, kept as `top_<kind>_since` by the first look on the database.
     */
    fun decide(tx: Tx, feed: ChangeFeed?, kind: String, period: String, start: Long, end: Long, places: Set<Int>, share: Boolean, now: Long, on: Long): Decision {
        val sinceKey = "top_${kind}_since"
        // Locked first, so on MySQL two servers deciding at once take turns, and the second reads
        // the first's marker below (a locking read sees what's committed).
        var since = tx.rows("SELECT value FROM {p}state WHERE name = ?${tx.forUpdate}", sinceKey).firstOrNull()?.longAt(0)
        if (since == null) {
            // When it was turned on, not when this first look got to run: one that ran late (a slow
            // database at start, or a server paused) still pays a period that ended in between.
            tx.exec("INSERT INTO {p}state (name, value) VALUES (?, ?)", sinceKey, on)
            since = on
        }
        val marker = "top_$period"
        if (tx.count("SELECT COUNT(*) FROM {p}state WHERE name = ?${tx.forUpdate}", marker) > 0) return Decision(Decision.ALREADY, emptyList())
        if (end <= since) return Decision(Decision.TOO_EARLY, emptyList())
        val ranked = ArrayList<Entry>()
        for (row in tx.rows(
            "SELECT v.uuid, COUNT(*), MAX(v.at), MAX(r.name), MAX(v.name) FROM {p}votes v LEFT JOIN {p}voters r ON r.uuid = v.uuid" +
                " WHERE v.at >= ? AND v.at < ? AND v.uuid IS NOT NULL AND v.number IS NOT NULL GROUP BY v.uuid",
            start, end,
        )) {
            val player = row.text(0)?.let(PlayerRef::parseOrNull) ?: continue
            ranked += Entry(player, row.text(3) ?: row.text(4) ?: "", row.int(1), row.longAt(2))
        }
        ranked.sortWith(Ranking)
        val winners = ArrayList<Winner>()
        val last = places.maxOrNull() ?: 0
        var place = 0
        for ((i, entry) in ranked.withIndex()) {
            place = if (share && i > 0 && ranked[i - 1].votes == entry.votes) place else i + 1
            if (place > last) break
            if (place in places) winners += Winner(period, place, entry.player, entry.name, entry.votes)
        }
        tx.exec("INSERT INTO {p}state (name, value) VALUES (?, ?)", marker, now)
        for (w in winners) {
            tx.exec(
                "INSERT INTO {p}winners (period, place, uuid, name, votes, decided) VALUES (?, ?, ?, ?, ?, ?)",
                w.period, w.place, w.player.toString(), w.name, w.votes, now,
            )
        }
        tx.publish(feed, TOPIC, period)
        return Decision(Decision.DECIDED, winners)
    }

    private class Entry(val player: PlayerRef, val name: String, val votes: Int, val reached: Long)

    // Most votes, then whoever reached that many first, then by name.
    private object Ranking : Comparator<Entry> {
        override fun compare(a: Entry, b: Entry): Int {
            if (a.votes != b.votes) return b.votes.compareTo(a.votes)
            if (a.reached != b.reached) return a.reached.compareTo(b.reached)
            return a.name.compareTo(b.name, ignoreCase = true)
        }
    }

    /** Takes every unpaid place of [player]'s for this server to pay. */
    fun claim(tx: Tx, player: PlayerRef, claim: String, now: Long): List<Winner> {
        if (tx.exec("UPDATE {p}winners SET claim = ?, paid_at = ? WHERE uuid = ? AND claim IS NULL", claim, now, player.toString()) == 0) return emptyList()
        return tx.rows("SELECT period, place, name, votes FROM {p}winners WHERE uuid = ? AND claim = ? ORDER BY period", player.toString(), claim).map {
            Winner(it.text(0) ?: "", it.int(1), player, it.text(2) ?: "", it.int(3))
        }
    }

    /** Gives a taken place back, unpaid, for a player who left before it could be paid. */
    fun unclaim(tx: Tx, period: String, player: PlayerRef, claim: String) {
        tx.exec("UPDATE {p}winners SET claim = NULL, paid_at = NULL WHERE period = ? AND uuid = ? AND claim = ?", period, player.toString(), claim)
    }

    /** [period]'s winners, best place first. */
    fun read(tx: Tx, period: String): List<Winner> =
        tx.rows("SELECT place, uuid, name, votes FROM {p}winners WHERE period = ? ORDER BY place, name", period).mapNotNull {
            val player = it.text(1)?.let(PlayerRef::parseOrNull) ?: return@mapNotNull null
            Winner(period, it.int(0), player, it.text(2) ?: "", it.int(3))
        }

    /** The last [kind] (`month` or `week`) decided, as its period, or `null` if none was. */
    fun latest(tx: Tx, kind: String): String? =
        tx.rows("SELECT name FROM {p}state WHERE name LIKE ? ORDER BY name DESC LIMIT 1", "top_$kind:%").firstOrNull()?.text(0)?.removePrefix("top_")

    /** How many places [player] has, for `/xvote forget`; 0 where the table was never made. */
    fun about(tx: Tx, player: PlayerRef): Long = optional { tx.count("SELECT COUNT(*) FROM {p}winners WHERE uuid = ?", player.toString()) }

    /** Deletes [player]'s places; 0 where the table was never made. */
    fun forget(tx: Tx, player: PlayerRef): Int = optional { tx.exec("DELETE FROM {p}winners WHERE uuid = ?", player.toString()).toLong() }.toInt()

    // Neither SQLite nor MySQL ends a transaction over a statement that failed, so a missing
    // table is only no rows.
    private inline fun optional(work: () -> Long): Long = try {
        work()
    } catch (_: TxFailed) {
        0L
    }

    /** The change feed's topic: a period was decided (`month:2026-11`), or a place was given back (`pay:<uuid>`). */
    const val TOPIC = "top"
}
