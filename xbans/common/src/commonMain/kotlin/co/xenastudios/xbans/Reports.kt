package co.xenastudios.xbans

import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.newPending
import co.xenastudios.core.api.onSettled
import co.xenastudios.core.api.pendingOf
import co.xenastudios.core.api.resolve
import co.xenastudios.core.common.Outcome
import co.xenastudios.core.common.command.CommandSource
import co.xenastudios.core.common.concurrentMap
import co.xenastudios.core.common.i18n.ChatPages
import co.xenastudios.core.common.i18n.CoreMessages
import co.xenastudios.core.common.i18n.MessageKey
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.text.Component
import co.xenastudios.xbans.api.Report
import co.xenastudios.xbans.api.event.ReportEvent
import co.xenastudios.xbans.config.XBansConfig
import co.xenastudios.xbans.store.Backend
import co.xenastudios.xbans.store.claimReport
import co.xenastudios.xbans.store.closeReport
import co.xenastudios.xbans.store.insertReport
import co.xenastudios.xbans.store.openOn
import co.xenastudios.xbans.store.report
import co.xenastudios.xbans.store.reportList
import co.xenastudios.xbans.store.reportsAbout
import kotlin.time.Instant

/**
 * `/report` and `/reports` (#395, decisions/2026-11-30-xbans-reports.md): made the first time a
 * report is made or read, never as the server starts. The commands and the menus come here alike,
 * as the viewer, so a menu has no rules of its own. Each call settles `null` once done (and has
 * told the sender), or with why not, which the command tells the sender and a menu shows.
 */
internal class Reports(private val plugin: XBansPlugin) {
    private val config get() = plugin.config
    private val texts get() = plugin.texts

    // When each player last reported someone here, for the cooldown.
    private val last = concurrentMap<PlayerRef, Long>()

    private fun refused(message: MessageKey, vararg placeholders: Pair<String, Any>): Pending<Done?> = pendingOf(Done.Refused(message, placeholders.toList()))

    // What every reports command checks first: reports on, and the command's on/off and permission
    // (which the dispatcher checks for a typed command, and a menu otherwise wouldn't).
    private fun check(source: CommandSource, section: co.xenastudios.xbans.config.Cmd): Done? {
        if (!config[XBansConfig.reports.enabled]) return Done.Refused(XBansMenuMessages.reportsOff)
        if (!config[section.enabled]) return Done.Refused(XBansMenuMessages.off, listOf("command" to "/" + section.command))
        val node = config[section.permission]
        if (node.isNotEmpty() && !source.hasPermission(node)) return Done.Refused(XBansMenuMessages.needs, listOf("permission" to node))
        return null
    }

    /** [source]'s player reports [targetArg] (a name or uuid) for [reason]: `/report` and its menu. */
    fun report(source: CommandSource, targetArg: String, reason: String): Pending<Done?> {
        check(source, XBansConfig.commands.report)?.let { return pendingOf(it) }
        val reporter = source.player ?: return refused(CoreMessages.commandPlayersOnly)
        val why = Reasons.clean(reason.trim(), source.hasPermission(plugin.permissions.reasonColor.node))
        if (why.isNullOrBlank()) return refused(CoreMessages.commandUsage, "usage" to "/" + XBansConfig.commands.report.command + " <player> <reason>")
        val wait = config[XBansConfig.reports.cooldown] * 1000L - (plugin.now() - (last[reporter] ?: Long.MIN_VALUE / 2))
        if (wait > 0) return refused(XBansMenuMessages.reportCooldown, "seconds" to ((wait + 999) / 1000).toInt())
        val backend = plugin.backend ?: return refused(XBansMessages.notReady)
        val (_, reporterName) = plugin.staffOf(source)
        val out = newPending<Done?>()
        plugin.actions().resolve(targetArg, ips = false, ids = false, refuse = { message, placeholders -> out.settle(Done.Refused(message, placeholders)) }) { target ->
            val id = target.id ?: return@resolve out.settle(Done.Refused(XBansMessages.neverJoined, listOf("player" to target.name)))
            if (id == reporter) return@resolve out.settle(Done.Refused(XBansMenuMessages.reportSelf))
            backend.openOn(id, reporter).onSettled { read, error ->
                val open = (read as? Outcome.Ok)?.value ?: return@onSettled failed(out, read, error, "read the open reports on ${target.name}")
                if (open.byReporter) return@onSettled out.settle(Done.Refused(XBansMenuMessages.reportAlready, listOf("player" to target.name)))
                if (open.count >= config[XBansConfig.reports.maxOpen]) return@onSettled out.settle(Done.Refused(XBansMenuMessages.reportTooMany, listOf("player" to target.name)))
                val draft = Report(0, reporter, reporterName, id, target.name, why, plugin.serverName, Instant.fromEpochMilliseconds(plugin.now()), null, null, null, null, null)
                // Off the server's threads: ReportEvent's listeners may call the API.
                plugin.platform.scheduler.run(Where.Async) { _ ->
                    if (plugin.hasListeners(ReportEvent.TYPE)) {
                        val event = ReportEvent(reporter, reporterName, id, target.name, why, plugin.serverName)
                        plugin.bus.fire(ReportEvent.TYPE, event)
                        if (event.isCancelled) return@run out.settle(Done.Cancelled)
                    }
                    backend.insertReport(draft).onSettled { stored, failure ->
                        val made = (stored as? Outcome.Ok)?.value ?: return@onSettled failed(out, stored, failure, "save a report on ${target.name}")
                        last[reporter] = plugin.now()
                        texts.reply(source, XBansMenuMessages.reportDone, "player" to made.targetName)
                        alert(made)
                        webhook(made)
                        out.settle(null)
                    }
                }
            }
        }
        return out
    }

    /**
     * Tells staff with `xbans.report.notify` of [report], each in their language, with the click
     * to teleport; and the console. For this server's reports and the network's. On a proxy whose
     * servers share the database, the servers tell their own staff, so the proxy tells the console.
     */
    fun alert(report: Report) {
        plugin.platform.scheduler.run(Where.Global) { _ ->
            val placeholders = listOf(
                "id" to report.id.toString(), "reporter" to report.reporterName, "player" to report.targetName,
                "server" to report.server, "reason" to Reasons.shown(report.reason),
            )
            texts.render(texts.language(null), XBansMenuMessages.reportAlert, placeholders)?.let(plugin.server::console)
            if (!plugin.tellsPlayers) return@run
            for (staff in plugin.server.online()) {
                if (staff == report.reporter || !plugin.server.hasPermission(staff, NOTIFY)) continue
                texts.render(texts.language(staff), XBansMenuMessages.reportAlert, placeholders)?.let { plugin.server.send(staff, it) }
            }
        }
    }

    /** Another server's report, heard from the network's change feed: its staff here are told. */
    fun heard(backend: Backend, payload: String) {
        val id = payload.toLongOrNull() ?: return
        backend.report(id).onSettled { read, _ -> (read as? Outcome.Ok)?.value?.let(::alert) }
    }

    // reports.discord-webhook: the report posted to Discord, off the server's threads, never
    // waited on. Its address is a secret: nothing logged names it.
    private fun webhook(report: Report) {
        val url = config[XBansConfig.reports.webhook].trim()
        if (url.isEmpty()) return
        val text = texts.render(texts.language(null), XBansMenuMessages.reportDiscord, listOf(
            "id" to report.id.toString(), "reporter" to report.reporterName, "player" to report.targetName,
            "server" to report.server, "reason" to Reasons.shown(report.reason),
        ))?.plain() ?: return
        val body = "{\"username\":\"xBans\",\"content\":" + json(text) + ",\"allowed_mentions\":{\"parse\":[]}}"
        plugin.platform.scheduler.run(Where.Async) { _ ->
            val sent = postJson(url, body)
            if (sent is Outcome.Err) plugin.log.warn("Couldn't post report #${report.id} to Discord: ${sent.error}")
        }
    }

    /** `/reports [list|closed] [page]` in chat: the open (or closed) reports, newest first, each with its clicks. */
    fun list(source: CommandSource, closed: Boolean, page: Int) {
        check(source, XBansConfig.commands.reports)?.let { return plugin.actions().tell(source, it) }
        val backend = plugin.backend ?: return texts.reply(source, XBansMessages.notReady)
        backend.reportList(closed, LIMIT).onSettled { read, _ ->
            val reports = (read as? Outcome.Ok)?.value ?: return@onSettled texts.reply(source, XBansMessages.failed)
            if (reports.isEmpty()) return@onSettled texts.reply(source, XBansMenuMessages.reportsNone)
            val shown = ChatPages.of(reports, page, config[XBansConfig.lists.perPage])
            texts.reply(source, if (closed) XBansMenuMessages.reportsClosedHeader else XBansMenuMessages.reportsHeader, "count" to reports.size)
            for (report in shown.items) line(source, report)
            footer(source, shown, "/" + XBansConfig.commands.reports.command + (if (closed) " closed" else " list") + " {page}")
        }
    }

    /** `/history <player> reports`: every report about them, newest first. */
    fun about(source: CommandSource, who: String, page: Int) {
        plugin.actions().resolve(source, who, ips = false, ids = false) { target ->
            val backend = plugin.backend ?: return@resolve texts.reply(source, XBansMessages.notReady)
            backend.reportsAbout(target.id!!).onSettled { read, _ ->
                val reports = (read as? Outcome.Ok)?.value ?: return@onSettled texts.reply(source, XBansMessages.failed)
                if (reports.isEmpty()) return@onSettled texts.reply(source, XBansMessages.historyEmpty)
                val shown = ChatPages.of(reports, page, config[XBansConfig.lists.perPage])
                texts.reply(source, XBansMenuMessages.reportsAboutHeader, "player" to target.name, "count" to reports.size)
                for (report in shown.items) line(source, report)
                footer(source, shown, "/" + XBansConfig.commands.history.command + " " + target.name + " reports {page}")
            }
        }
    }

    private fun line(source: CommandSource, report: Report) {
        texts.render(source.player, if (report.isOpen) XBansMenuMessages.reportsLine else XBansMenuMessages.reportsClosedLine, *placeholders(report).toTypedArray())?.let(source::reply)
    }

    /** A report's placeholders, as its list lines and menus show it. */
    fun placeholders(report: Report): List<Pair<String, Any>> = listOf(
        "id" to report.id.toString(), "date" to texts.date(report.created.toEpochMilliseconds()), "player" to report.targetName,
        "reporter" to report.reporterName, "server" to report.server, "reason" to Reasons.shown(report.reason),
        "claimed" to (report.claimedByName?.let { Texts.Word(XBansMenuMessages.reportsClaimedBy, "staff" to it) } ?: ""),
        "staff" to (report.closedByName ?: report.claimedByName ?: ""), "note" to (report.note ?: ""),
    )

    private fun footer(source: CommandSource, page: ChatPages.Page<*>, command: String) {
        if (page.pages <= 1) return
        val language = texts.language(source.player)
        val placeholders = ChatPages.footer(page, command, language).map { it.key to (it.value as Any) }
        texts.render(language, XBansMessages.footer, placeholders)?.let(source::reply)
    }

    /** `/reports claim <id>` and the menu's Claim: [source]'s player looks into it. */
    fun claim(source: CommandSource, id: Long): Pending<Done?> {
        check(source, XBansConfig.commands.reports)?.let { return pendingOf(it) }
        val backend = plugin.backend ?: return refused(XBansMessages.notReady)
        val (staff, staffName) = plugin.staffOf(source)
        val out = newPending<Done?>()
        backend.claimReport(id, staff, staffName).onSettled { changed, error ->
            val done = (changed as? Outcome.Ok)?.value ?: return@onSettled failed(out, changed, error, "claim report #$id")
            if (!done) return@onSettled out.settle(Done.Refused(XBansMenuMessages.reportNotOpen, listOf("id" to id.toString())))
            texts.reply(source, XBansMenuMessages.reportClaimed, "id" to id.toString())
            out.settle(null)
        }
        return out
    }

    /** `/reports close <id> [note]` and the menu's Close. */
    fun close(source: CommandSource, id: Long, note: String?): Pending<Done?> {
        check(source, XBansConfig.commands.reports)?.let { return pendingOf(it) }
        val backend = plugin.backend ?: return refused(XBansMessages.notReady)
        val (_, staffName) = plugin.staffOf(source)
        val cleaned = note?.trim()?.takeIf { it.isNotEmpty() }?.let { Reasons.clean(it, source.player == null || source.hasPermission(plugin.permissions.reasonColor.node)) }
        val out = newPending<Done?>()
        backend.closeReport(id, staffName, cleaned, plugin.now()).onSettled { changed, error ->
            val done = (changed as? Outcome.Ok)?.value ?: return@onSettled failed(out, changed, error, "close report #$id")
            if (!done) return@onSettled out.settle(Done.Refused(XBansMenuMessages.reportNotOpen, listOf("id" to id.toString())))
            texts.reply(source, XBansMenuMessages.reportClosed, "id" to id.toString())
            out.settle(null)
        }
        return out
    }

    private fun failed(out: Pending<Done?>, outcome: Any?, error: Throwable?, what: String) {
        val why = (outcome as? Outcome.Err<*>)?.error?.toString() ?: error?.toString() ?: "the database failed"
        plugin.log.error("Couldn't $what: $why")
        out.settle(Done.Failed(why))
    }

    // Settles [this] with [done], as a statement.
    private fun Pending<Done?>.settle(done: Done?) {
        resolve(done)
    }

    companion object {
        /** Staff told of new reports. */
        const val NOTIFY = "xbans.report.notify"

        /** At most this many reports in a list, newest first. */
        const val LIMIT = 360

        // [text] as a JSON string.
        fun json(text: String): String {
            val out = StringBuilder("\"")
            for (c in text) {
                when {
                    c == '"' -> out.append("\\\"")
                    c == '\\' -> out.append("\\\\")
                    c == '\n' -> out.append("\\n")
                    c < ' ' -> out.append("\\u").append(c.code.toString(16).padStart(4, '0'))
                    else -> out.append(c)
                }
            }
            return out.append('"').toString()
        }
    }
}

/**
 * Posts [json] to [url] and says how it went: the status, or why it couldn't, never naming the
 * address (a webhook's is a secret). Blocking: only ever from an async task. Nothing on wasmWasi.
 */
internal expect fun postJson(url: String, json: String): Outcome<Int, String>
