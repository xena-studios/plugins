package co.xenastudios.xbans

import co.xenastudios.core.api.event.EventListener
import co.xenastudios.core.api.onSettled
import co.xenastudios.xbans.store.forget
import co.xenastudios.core.common.Outcome
import co.xenastudios.core.common.command.CommandSource
import co.xenastudios.core.common.menu.MenuStyle
import co.xenastudios.core.testing.FakeMenus
import co.xenastudios.xbans.api.Report
import co.xenastudios.xbans.api.event.ReportEvent
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * `/report` and `/reports` (#395): the checks, the staff alert, the menus going through the same
 * service as the commands, the schema made only when reports are used, the network's alert and
 * the Discord webhook. On the fake platform with a real SQLite database.
 */
class ReportsTest {
    private val folder = Files.createTempDirectory("xbans-reports")
    private var h = Harness(folder, config = "reports:\n  max-open-per-player: 2\n").start()
    private val server get() = h.server
    private val menus = FakeMenus()
    private val staff = server.join("Staff", "198.51.100.1", "xbans.reports", "xbans.report.notify", "xbans.history", "xbans.punish", "xbans.ban", "xbans.template.hacking")
    private val alex = server.join("Alex", "198.51.100.2", "xbans.report")
    private val bob = server.join("Bob", "198.51.100.3", "xbans.report")
    private val steve = server.join("Steve", "203.0.113.5", "xbans.report")
    private val asAlex: CommandSource get() = server.source("Alex")
    private val asBob: CommandSource get() = server.source("Bob")
    private val asStaff: CommandSource get() = server.source("Staff")

    init {
        h.platform.spawn(staff.ref)
        h.platform.spawn(alex.ref)
    }

    @AfterTest
    fun stop() {
        h.stop()
        folder.toFile().deleteRecursively()
    }

    private fun open(): List<Report> = h.platform.await(future(h.plugin.openReports(100)))

    private fun schema(): Long? {
        val read = h.platform.await(future(h.backend.database.read { session -> session.query(h.backend.raw("SELECT value FROM {p}meta WHERE name = 'schema'")) }))
        return ((read as Outcome.Ok).value.firstOrNull()?.value("value")?.let { (it as? co.xenastudios.core.common.db.SqlValue.Text)?.value ?: (it as? co.xenastudios.core.common.db.SqlValue.Integer)?.value?.toString() })?.toLong()
    }

    private fun said(player: FakeBansServer.Player, text: String) = h.platform.until("${player.name} to hear \"$text\" (heard ${player.received})") { player.received.any { text in it } }

    @Test
    fun aReportTellsStaffAndIsKeptUntilClosed() {
        assertEquals(1L, schema(), "nobody has reported anyone: still 1.x's schema")
        h.run("report Steve flying around", asAlex) { alex.received.any { "Thanks" in it } }
        said(staff, "Alex reported Steve on server: flying around")
        assertTrue(steve.received.none { "reported" in it }, "only staff with xbans.report.notify hear it")
        assertEquals(2L, schema(), "the first report makes its table: schema 2")
        val report = open().single()
        assertEquals(listOf("Alex", "Steve", "flying around", "server"), listOf(report.reporterName, report.targetName, report.reason, report.server))
        // Chat: the list, claim, close with a note; then it's history.
        h.run("reports list", asStaff) { staff.received.any { "Open reports (1)" in it } }
        h.run("reports claim ${report.id}", asStaff) { staff.received.any { "You claimed report #${report.id}" in it } }
        assertEquals("Staff", open().single().claimedByName)
        h.run("reports close ${report.id} warned them", asStaff) { staff.received.any { "Report #${report.id} closed" in it } }
        assertTrue(open().isEmpty())
        h.run("reports close ${report.id}", asStaff) { staff.received.any { "Report #${report.id} isn't open" in it } }
        h.run("history Steve reports", asStaff) { staff.received.any { "Reports about Steve (1)" in it } }
        assertTrue(staff.received.any { "closed by Staff" in it && "warned them" in it }, staff.received.toString())
        val about = h.platform.await(future(h.plugin.reportsAbout(steve.ref)))
        assertEquals("warned them", about.single().note)
    }

    @Test
    fun theChecksBeforeAReport() {
        h.run("report Alex me", asAlex) { alex.received.isNotEmpty() }
        assertTrue(alex.received.last().contains("can't report yourself"), alex.received.last())
        h.run("report Steve one", asAlex) { alex.received.any { "Thanks" in it } }
        // The cooldown, then one open report a reporter has on a player at a time.
        h.run("report Bob two", asAlex) { alex.received.any { "before reporting again" in it } }
        h.platform.advance(61.seconds)
        h.run("report Steve again", asAlex) { alex.received.any { "reported Steve already" in it } }
        // reports.max-open-per-player: 2.
        h.run("report Steve three", asBob) { bob.received.any { "Thanks" in it } }
        staff.permissions += "xbans.report"
        h.run("report Steve four", asStaff) { staff.received.any { "enough open reports" in it } }
        assertEquals(2, open().size)
        // A cancelling listener stops it.
        h.plugin.events.subscribe(ReportEvent.TYPE, EventListener { it.isCancelled = true })
        h.run("report Bob five", asAlex) { alex.received.any { "Another plugin" in it } }
        assertEquals(2, open().size)
        // Off: refused.
        h.reload("reports:\n  enabled: false\n")
        h.platform.advance(61.seconds)
        h.run("report Bob six", asBob) { bob.received.any { "Reports are off" in it } }
    }

    @Test
    fun theReportMenuIsTheCommand() {
        server.fakeMenus = menus
        h.run("report Steve Hacking", asBob) { bob.received.any { "Thanks" in it } }
        h.run("report Steve", asAlex) { menus.title(alex.ref) == "Reason" }
        menus.click(alex.ref, menus.icons(alex.ref).indexOfFirst { it?.name?.plain() == "Hacking" })
        h.platform.until("the confirm") { menus.title(alex.ref) == "Report Steve" }
        menus.click(alex.ref, MenuStyle.DEFAULT.confirm.slot)
        said(alex, "Thanks")
        val (byAlex, byBob) = open().partition { it.reporterName == "Alex" }
        assertEquals(listOf(byBob.single().targetName, byBob.single().reason), listOf(byAlex.single().targetName, byAlex.single().reason))
        assertEquals(2, staff.received.count { "reported Steve" in it })
    }

    @Test
    fun theReportsMenuClaimsClosesAndPunishesThroughTheSamePaths() {
        server.fakeMenus = menus
        h.run("report Steve griefing", asAlex) { alex.received.any { "Thanks" in it } }
        val viewer = staff.ref
        fun click(name: String) {
            h.platform.until("$name in ${menus.title(viewer)}") { menus.icons(viewer).any { it?.name?.plain() == name } }
            menus.click(viewer, menus.icons(viewer).indexOfFirst { it?.name?.plain() == name })
            h.platform.pump()
        }
        val id = open().single().id
        h.run("reports", asStaff) { menus.title(viewer) == "Reports" }
        click("Steve #$id")
        click("Claim it")
        h.platform.until("the claim") { open().single().claimedByName == "Staff" }
        click("Steve #$id")
        click("Punish Steve")
        h.platform.until("/punish for Steve") { menus.title(viewer) == "What for" }
        menus.close(viewer)
        h.run("reports", asStaff) { menus.title(viewer) == "Reports" }
        click("Steve #$id")
        click("Close it")
        h.platform.until("the note") { menus.title(viewer) == "Note" }
        menus.click(viewer, MenuStyle.DEFAULT.typed.slot)
        menus.say(viewer, "dealt with")
        h.platform.until("the confirm") { menus.title(viewer) == "Close #$id" }
        menus.click(viewer, MenuStyle.DEFAULT.confirm.slot)
        h.platform.until("closed") { open().isEmpty() }
        assertEquals("dealt with", h.platform.await(future(h.plugin.reportsAbout(steve.ref))).single().note)
    }

    @Test
    fun aDatabaseWithReportsOpensAgain() {
        h.run("report Steve one", asAlex) { alex.received.any { "Thanks" in it } }
        h.stop()
        // A restart on a database at schema 2: opened with reports' table.
        h = Harness(folder, config = "reports:\n  max-open-per-player: 2\n").start()
        assertTrue(h.backend.reports)
        assertEquals(1, open().size)
        // /xbans forget's part deletes the reports a player made.
        h.platform.await(future(h.backend.forget(alex.ref)))
        assertTrue(open().isEmpty())
    }

    @Test
    fun theWebhookPostsEachReportAndNeverLogsItsAddress() {
        val bodies = java.util.concurrent.CopyOnWriteArrayList<String>()
        val http = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        http.createContext("/api/webhooks/1/secret-token") { exchange ->
            bodies += exchange.requestBody.readBytes().toString(Charsets.UTF_8)
            exchange.sendResponseHeaders(204, -1)
            exchange.close()
        }
        http.start()
        try {
            val url = "http://127.0.0.1:${http.address.port}/api/webhooks/1/secret-token"
            h.reload("reports:\n  discord-webhook: \"$url\"\n")
            h.run("report Steve \"quoted\" hacking", asAlex) { alex.received.any { "Thanks" in it } }
            h.platform.until("the webhook's post") { bodies.isNotEmpty() }
            val body = bodies.single()
            assertTrue(body.contains("\"content\":\"Report #") && body.contains("**Alex** reported **Steve** on server: \\\"quoted\\\" hacking"), body)
            assertTrue(body.contains("\"allowed_mentions\":{\"parse\":[]}"), body)
            // One that fails is logged without its address.
            h.reload("reports:\n  discord-webhook: \"http://127.0.0.1:${http.address.port}/missing/secret-token\"\n")
            h.platform.advance(61.seconds)
            h.run("report Bob spam", asAlex) { alex.received.count { "Thanks" in it } == 2 }
            h.platform.until("the failure logged") { h.platform.log.lines.any { "Discord" in it.message } }
            val logged = h.platform.log.lines.first { "Discord" in it.message }.message
            assertFalse("secret-token" in logged, logged)
        } finally {
            http.stop(0)
        }
    }

    @Test
    fun aReportOnOneServerAlertsStaffOnTheOthers() {
        h.stop()
        val config = { name: String -> "network:\n  enabled: true\n  check-every: 1\nscopes:\n  server-name: $name\n" }
        val a = Harness(folder, FakeBansServer(), config("a"), network = true).start()
        val b = Harness(folder, FakeBansServer(), config("b"), network = true).start()
        try {
            val reporter = a.server.join("Alex", "198.51.100.2", "xbans.report")
            val onB = b.server.join("Staff", "198.51.100.1", "xbans.report.notify")
            a.server.known["steve"] = FakeBansServer.ref("Steve")
            a.run("report Steve hacking on a", a.server.source("Alex")) { reporter.received.any { "Thanks" in it } }
            val deadline = System.nanoTime() + 15_000_000_000L
            while (onB.received.none { "reported Steve on a" in it }) {
                a.platform.advance(1.seconds)
                b.platform.advance(1.seconds)
                check(System.nanoTime() < deadline) { "staff on b never heard: ${onB.received}" }
                Thread.sleep(5)
            }
        } finally {
            a.stop()
            b.stop()
            h = Harness(folder).start()
        }
    }

    private fun <T> future(pending: co.xenastudios.core.api.Pending<T>): java.util.concurrent.CompletableFuture<T> {
        val out = java.util.concurrent.CompletableFuture<T>()
        pending.onSettled { value, error -> if (error != null) out.completeExceptionally(error) else out.complete(value) }
        return out
    }
}
