package co.xenastudios.xbans.store

import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.Outcome
import co.xenastudios.core.common.db.DbError
import co.xenastudios.core.common.db.Migrations
import co.xenastudios.core.common.db.Row
import co.xenastudios.core.common.db.SqlSession
import co.xenastudios.xbans.api.Report
import co.xenastudios.xbans.store.Backend.Companion.long
import co.xenastudios.xbans.store.Backend.Companion.text
import kotlin.time.Instant

// Reports in the database (decisions/2026-11-30-xbans-reports.md): loaded with the first report
// made or read, never as the server starts. Each call first makes the table if it isn't there
// (schema 2), in the same session.

private val REPORT_TABLES = listOf(
        // closed: when it was closed, 0 while open. claimed_*: the staff member looking into it.
    "CREATE TABLE IF NOT EXISTS {p}reports (id {rowid}, reporter CHAR(36) NOT NULL, reporter_name VARCHAR(64) NOT NULL," +
        " target CHAR(36) NOT NULL, target_name VARCHAR(64) NOT NULL, reason VARCHAR(1024) NOT NULL, server VARCHAR(64) NOT NULL," +
        " created BIGINT NOT NULL, claimed_uuid CHAR(36), claimed_name VARCHAR(64), closed BIGINT NOT NULL," +
        " closed_name VARCHAR(64), note VARCHAR(1024)){table}",
    "CREATE INDEX {p}reports_open ON {p}reports (closed, id)",
    "CREATE INDEX {p}reports_target ON {p}reports (target, id)",
)


/** Schema 2's statements ([Tables.REPORTS]), made the first time reports are used. */
internal fun reportTables(sql: co.xenastudios.core.common.db.Sql): List<co.xenastudios.core.common.db.Statement> =
    REPORT_TABLES.map { sql.raw(Tables.fill(it, sql.dialect)) }

private const val SELECT = "SELECT id, reporter, reporter_name, target, target_name, reason, server, created, claimed_uuid," +
    " claimed_name, closed, closed_name, note FROM {p}reports"

// Schema 2's table, the first time it's wanted on this database.
private fun Backend.ensure(session: SqlSession): Outcome<Unit, DbError> {
    if (reports) return Outcome.Ok(Unit)
    return when (val made = Migrations.run(session, sql, Tables.REPORTS)) {
        is Outcome.Err -> made
        is Outcome.Ok -> Outcome.Ok(Unit).also { reports = true }
    }
}

/** Makes reports' table if it isn't there yet. */
public fun Backend.ensureReports(): Pending<Outcome<Unit, DbError>> = database.transaction { session -> ensure(session) }

/** What a new report is checked against, in one read: [target]'s open reports, and whether [reporter] has one of them. */
public class OpenOn(public val count: Int, public val byReporter: Boolean)

public fun Backend.openOn(target: PlayerRef, reporter: PlayerRef): Pending<Outcome<OpenOn, DbError>> = database.transaction { session ->
    ensure(session).let { if (it is Outcome.Err) return@transaction it }
    when (val rows = session.query(raw("SELECT reporter FROM {p}reports WHERE target = ? AND closed = 0", text(target.toString())))) {
        is Outcome.Err -> rows
        is Outcome.Ok -> Outcome.Ok(OpenOn(rows.value.size, rows.value.any { Rows.text(it, "reporter") == reporter.toString() }))
    }
}

/** Stores a new report and tells the network; the report with its id. */
public fun Backend.insertReport(report: Report): Pending<Outcome<Report, DbError>> = database.transaction { session ->
    ensure(session).let { if (it is Outcome.Err) return@transaction it }
    val id = when (val inserted = session.insertForId(raw(
        "INSERT INTO {p}reports (reporter, reporter_name, target, target_name, reason, server, created, closed) VALUES (?, ?, ?, ?, ?, ?, ?, 0)",
        text(report.reporter.toString()), text(Rows.clip(report.reporterName, 64)), text(report.target.toString()), text(Rows.clip(report.targetName, 64)),
        text(Rows.clip(report.reason, 1024)), text(Rows.clip(report.server, 64)), long(report.created.toEpochMilliseconds()),
    ))) {
        is Outcome.Ok -> inserted.value
        is Outcome.Err -> return@transaction inserted
    }
    publish(session, Backend.TOPIC_REPORT, id.toString()).let { if (it is Outcome.Err) return@transaction it }
    Outcome.Ok(Report(id, report.reporter, report.reporterName, report.target, report.targetName, report.reason, report.server, report.created, null, null, null, null, null))
}

/** Report [id], or `null` if there's none. */
public fun Backend.report(id: Long): Pending<Outcome<Report?, DbError>> = database.transaction { session ->
    ensure(session).let { if (it is Outcome.Err) return@transaction it }
    reports(session, "$SELECT WHERE id = ?", text(id.toString())).let { if (it is Outcome.Ok) Outcome.Ok(it.value.firstOrNull()) else it as Outcome.Err }
}

/** The open reports (or, with [closed], the closed ones), newest first, [limit] at most. */
public fun Backend.reportList(closed: Boolean, limit: Int): Pending<Outcome<List<Report>, DbError>> = database.transaction { session ->
    ensure(session).let { if (it is Outcome.Err) return@transaction it }
    reports(session, "$SELECT WHERE closed ${if (closed) ">" else "="} 0 ORDER BY id DESC LIMIT $limit")
}

/** Every report about [target], newest first. */
public fun Backend.reportsAbout(target: PlayerRef): Pending<Outcome<List<Report>, DbError>> = database.transaction { session ->
    ensure(session).let { if (it is Outcome.Err) return@transaction it }
    reports(session, "$SELECT WHERE target = ? ORDER BY id DESC LIMIT 500", text(target.toString()))
}

/** [staff] claims open report [id]; `false` if it's closed or there's none. */
public fun Backend.claimReport(id: Long, staff: PlayerRef?, staffName: String): Pending<Outcome<Boolean, DbError>> = database.transaction { session ->
    ensure(session).let { if (it is Outcome.Err) return@transaction it }
    when (val changed = session.execute(raw(
        "UPDATE {p}reports SET claimed_uuid = ?, claimed_name = ? WHERE id = ? AND closed = 0",
        Rows.uuidValue(staff), text(Rows.clip(staffName, 64)), long(id),
    ))) {
        is Outcome.Ok -> Outcome.Ok(changed.value > 0)
        is Outcome.Err -> changed
    }
}

/** Closes open report [id] with [note]; `false` if it was closed already or there's none. */
public fun Backend.closeReport(id: Long, staffName: String, note: String?, now: Long): Pending<Outcome<Boolean, DbError>> = database.transaction { session ->
    ensure(session).let { if (it is Outcome.Err) return@transaction it }
    when (val changed = session.execute(raw(
        "UPDATE {p}reports SET closed = ?, closed_name = ?, note = ? WHERE id = ? AND closed = 0",
        long(now), text(Rows.clip(staffName, 64)), if (note == null) co.xenastudios.core.common.db.SqlValue.Null else text(Rows.clip(note, 1024)), long(id),
    ))) {
        is Outcome.Ok -> Outcome.Ok(changed.value > 0)
        is Outcome.Err -> changed
    }
}

private fun Backend.reports(session: SqlSession, sql: String, vararg args: co.xenastudios.core.common.db.SqlValue): Outcome<List<Report>, DbError> =
    when (val rows = session.query(raw(sql, *args))) {
        is Outcome.Err -> rows
        is Outcome.Ok -> Outcome.Ok(rows.value.mapNotNull(::read))
    }

private fun read(row: Row): Report? {
    val reporter = Rows.uuid(Rows.text(row, "reporter")) ?: return null
    val target = Rows.uuid(Rows.text(row, "target")) ?: return null
    val closed = Rows.long(row, "closed") ?: 0
    return Report(
        Rows.long(row, "id") ?: return null, reporter, Rows.text(row, "reporter_name") ?: "?", target, Rows.text(row, "target_name") ?: "?",
        Rows.text(row, "reason") ?: "", Rows.text(row, "server") ?: "?", Instant.fromEpochMilliseconds(Rows.long(row, "created") ?: 0),
        Rows.uuid(Rows.text(row, "claimed_uuid")), Rows.text(row, "claimed_name"),
        if (closed > 0) Instant.fromEpochMilliseconds(closed) else null, Rows.text(row, "closed_name"), Rows.text(row, "note"),
    )
}
