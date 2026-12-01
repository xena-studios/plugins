package co.xenastudios.xbans.store

import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.Outcome
import co.xenastudios.core.common.db.DbError
import co.xenastudios.xbans.api.PunishmentType
import co.xenastudios.xbans.model.Entry
import co.xenastudios.xbans.store.Backend.Companion.REPLACED_REASON
import co.xenastudios.xbans.store.Backend.Companion.long
import co.xenastudios.xbans.store.Backend.Companion.text

// What xBans' menus read, apart from the commands' lookups: loaded with the first menu opened.

/**
 * A player's short record, for `/punish`'s first screen: when they were last seen (`null` if
 * never), their active warnings, their punishments made since [recentSince], how many
 * punishments under each of [templates] (name to the time its ladder counts from) count toward
 * its ladder, and the newest punishment id there is, so the confirm can tell what was made after.
 */
public class Record(
    public val lastSeen: Long?,
    public val warnings: Int,
    public val recent: Int,
    public val ladder: Map<String, Int>,
    public val newest: Long,
)

/** [target]'s [Record], read in one go off the server's threads. */
public fun Backend.record(target: PlayerRef, templates: Map<String, Long>, recentSince: Long, now: Long): Pending<Outcome<Record, DbError>> = database.read { session ->
    val id = text(target.toString())
    fun count(sql: String, vararg args: co.xenastudios.core.common.db.SqlValue): Outcome<Long, DbError> = when (val rows = session.query(raw(sql, *args))) {
        is Outcome.Err -> rows
        is Outcome.Ok -> Outcome.Ok(rows.value.firstOrNull()?.long(0) ?: 0)
    }
    val seen = when (val rows = session.query(raw("SELECT last_seen FROM {p}players WHERE uuid = ?", id))) {
        is Outcome.Err -> return@read rows
        is Outcome.Ok -> rows.value.firstOrNull()?.long(0)
    }
    val warnings = when (val read = activeWarnings(session, target, now)) {
        is Outcome.Err -> return@read read
        is Outcome.Ok -> read.value.size
    }
    val recent = when (val read = count("SELECT COUNT(*) FROM {p}punishments WHERE uuid = ? AND created >= ?", id, long(recentSince))) {
        is Outcome.Err -> return@read read
        is Outcome.Ok -> read.value.toInt()
    }
    val ladder = LinkedHashMap<String, Int>()
    for ((name, since) in templates) {
        // As the punish service counts a template's step (ladderStep).
        val read = count(
            "SELECT COUNT(*) FROM {p}punishments p LEFT JOIN {p}removals r ON r.punishment = p.id" +
                " WHERE p.uuid = ? AND p.template = ? AND p.created >= ? AND (r.punishment IS NULL OR r.reason = ?)",
            id, text(name), long(since), text(REPLACED_REASON),
        )
        ladder[name] = when (read) {
            is Outcome.Err -> return@read read
            is Outcome.Ok -> read.value.toInt()
        }
    }
    val newest = when (val read = count("SELECT MAX(id) FROM {p}punishments")) {
        is Outcome.Err -> return@read read
        is Outcome.Ok -> read.value
    }
    Outcome.Ok(Record(seen, warnings, recent, ladder, newest))
}

/** [target]'s punishments, newest first, up to [limit], of [type] only unless `null`: `/history`'s menu. */
public fun Backend.newest(target: PlayerRef, type: PunishmentType?, limit: Int): Pending<Outcome<List<Entry>, DbError>> = database.read { session ->
    val filter = Backend.Filter.target(target, type)
    page(session, filter, Long.MAX_VALUE, limit)
}
