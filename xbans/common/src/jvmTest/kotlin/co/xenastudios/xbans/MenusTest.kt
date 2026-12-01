package co.xenastudios.xbans

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.event.EventListener
import co.xenastudios.core.common.command.CommandSource
import co.xenastudios.core.common.menu.MenuStyle
import co.xenastudios.core.testing.FakeMenus
import co.xenastudios.xbans.api.Punishment
import co.xenastudios.xbans.api.event.PunishEvent
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * `/punish`, `/history` and `/alts` as menus (#413): every path through them ends exactly as the
 * matching command does (what's stored and what's announced), the confirm checks everything
 * again, and a reload or stop closes them. On the fake platform with a real SQLite database.
 */
class MenusTest {
    private val h = Harness()
    private val server = h.server
    private val menus = FakeMenus().also { server.fakeMenus = it }
    private val staff = server.join(
        "Staff", "198.51.100.1",
        "xbans.punish", "xbans.ban", "xbans.tempban", "xbans.mute", "xbans.tempmute", "xbans.warn", "xbans.kick", "xbans.unban", "xbans.unmute",
        "xbans.history", "xbans.alts", "xbans.template.hacking", "xbans.template.spam", "xbans.template.language",
    )
    private val watcher = server.join("Watcher", "198.51.100.2", "xbans.notify.broadcast", "xbans.notify.silent")
    private val viewer = staff.ref
    private val steve = FakeBansServer.ref("Steve")
    private val alex = FakeBansServer.ref("Alex")
    private val source: CommandSource = server.source("Staff")

    init {
        h.start()
        h.platform.spawn(viewer)
        join("Steve", "203.0.113.5")
        join("Alex", "203.0.113.6")
        server.known["steve"] = steve
        server.known["alex"] = alex
    }

    // Joined as the adapter tells xBans: the visit recorded, for the record and /alts.
    private fun join(name: String, address: String) {
        val player = server.join(name, address)
        h.plugin.joined(player.ref, name, address)
    }

    @AfterTest
    fun stop() {
        h.stop()
        h.folder.toFile().deleteRecursively()
    }

    private fun slot(name: String): Int = menus.icons(viewer).indexOfFirst { it?.name?.plain() == name }.also { check(it >= 0) { "no $name in ${menus.title(viewer)}: ${menus.icons(viewer).mapNotNull { i -> i?.name?.plain() }}" } }

    private fun waitFor(title: String) = h.platform.until("the menu \"$title\" (showing ${menus.title(viewer)})") { menus.title(viewer) == title }

    private fun click(name: String) {
        menus.click(viewer, slot(name))
        h.platform.pump()
    }

    private fun confirm() {
        menus.click(viewer, MenuStyle.DEFAULT.confirm.slot)
    }

    private fun latest(player: PlayerRef): Punishment? = h.platform.await(h.plugin.history(player, 1, 10)).punishments.firstOrNull()

    /** What a punishment is, apart from who and when: what the menu and the command must agree on. */
    private fun same(p: Punishment): List<Any?> = listOf(
        p.type, p.reason, p.expires?.let { it - p.created }, p.template, p.scope, p.silent, p.ipBased, p.staffName, p.staff,
    )

    private fun announced(name: String): String = watcher.received.last { name in it }.replace(name, "<player>")

    private fun punishMenu(target: String) {
        h.run("punish $target", source) { menus.title(viewer) != null }
        waitFor("What for")
    }

    @Test
    fun aTemplateFromTheMenuIsTheCommandsTemplate() {
        h.run("ban Alex hacking", source) { latest(alex) != null }
        val byCommand = latest(alex)!!
        punishMenu("Steve")
        // What it gives Steve now, the first step of its ladder.
        val hacking = menus.icon(viewer, slot("hacking"))!!
        assertTrue(hacking.lore.any { it.plain() == "Gives: Ban 1w" }, hacking.lore.map { it.plain() }.toString())
        click("hacking")
        waitFor("Who's told")
        click("Public")
        waitFor("Punish Steve")
        confirm()
        h.platform.until("Steve's ban") { latest(steve) != null }
        assertEquals(same(byCommand), same(latest(steve)!!))
        assertEquals(announced("Alex"), announced("Steve"))
        assertNull(menus.viewing(viewer), "the menu closes once it's applied")
        // The ladder counted the menu's ban as it counts the command's: the next is the second step.
        punishMenu("Steve")
        assertTrue(menus.icon(viewer, slot("hacking"))!!.lore.any { it.plain() == "Gives: Ban 1mo" })
    }

    @Test
    fun aCustomTempMuteIsTheCommandsTempMute() {
        h.run("tempmute Alex 2h -s Spamming", source) { latest(alex) != null }
        punishMenu("Steve")
        click("Custom")
        waitFor("Type")
        click("Temporary mute")
        waitFor("How long")
        menus.click(viewer, MenuStyle.DEFAULT.typed.slot)
        assertTrue(menus.say(viewer, "2h"))
        waitFor("Reason")
        click("Spamming")
        waitFor("Who's told")
        click("Silent")
        waitFor("Punish Steve")
        confirm()
        h.platform.until("Steve's mute") { latest(steve) != null }
        assertEquals(same(latest(alex)!!), same(latest(steve)!!))
        assertEquals(announced("Alex"), announced("Steve"))
    }

    @Test
    fun aCustomWarningAndKickAreTheCommands() {
        h.run("warn Alex Be nice", source) { latest(alex) != null }
        punishMenu("Steve")
        click("Custom")
        waitFor("Type")
        click("Warning")
        waitFor("Reason")
        menus.click(viewer, MenuStyle.DEFAULT.typed.slot)
        menus.say(viewer, "Be nice")
        waitFor("Who's told")
        click("Public")
        waitFor("Punish Steve")
        confirm()
        h.platform.until("Steve's warning") { latest(steve) != null }
        assertEquals(same(latest(alex)!!), same(latest(steve)!!))
        assertEquals(announced("Alex"), announced("Steve"))

        h.run("kick Alex Go", source) { server.kicked.any { it.first == "Alex" } }
        punishMenu("Steve")
        click("Custom")
        waitFor("Type")
        click("Kick")
        waitFor("Reason")
        menus.click(viewer, MenuStyle.DEFAULT.typed.slot)
        menus.say(viewer, "Go")
        waitFor("Who's told")
        click("Public")
        waitFor("Punish Steve")
        confirm()
        h.platform.until("Steve's kick") { server.kicked.any { it.first == "Steve" } }
        assertEquals(server.kicked.first { it.first == "Alex" }.second, server.kicked.first { it.first == "Steve" }.second.replace("Steve", "Alex"))
        assertEquals(same(latest(alex)!!), same(latest(steve)!!))
    }

    @Test
    fun theStaffLimitsHoldInTheMenuAsInTheCommand() {
        staff.permissions += "xbans.limit.helper"
        h.run("tempban Alex 7d griefing", source)
        assertTrue(h.replies(source).last().contains("1d"), h.replies(source).last())
        punishMenu("Steve")
        // hacking's first step is a week: past a helper's day, so greyed out with why.
        val hacking = menus.icon(viewer, slot("hacking"))!!
        assertEquals("minecraft:gray_dye", hacking.item)
        click("Custom")
        waitFor("Type")
        click("Temporary ban")
        waitFor("How long")
        assertEquals("minecraft:gray_dye", menus.icon(viewer, slot("1w"))!!.item)
        menus.click(viewer, MenuStyle.DEFAULT.typed.slot)
        menus.say(viewer, "7d")
        h.platform.pump()
        assertTrue(server.players[viewer]!!.received.last().contains("limit"), server.players[viewer]!!.received.last())
        assertNull(latest(steve))
        assertNull(latest(alex))
    }

    @Test
    fun theConfirmChecksEverythingAgain() {
        punishMenu("Steve")
        click("Custom")
        waitFor("Type")
        click("Temporary ban")
        waitFor("How long")
        click("1d")
        waitFor("Reason")
        click("Griefing")
        waitFor("Who's told")
        click("Public")
        waitFor("Punish Steve")
        // The permission taken away before the confirm: the confirm says so and nothing is made.
        staff.permissions -= "xbans.tempban"
        confirm()
        h.platform.until("the refusal") { server.players[viewer]!!.received.any { "xbans.tempban" in it } }
        assertNull(latest(steve))
        assertEquals("Punish Steve", menus.title(viewer), "the confirm stays, saying why")
        // Given back, and Steve banned by someone else meanwhile: the confirm says that instead.
        staff.permissions += "xbans.tempban"
        h.run("ban Steve -s cheating") { latest(steve) != null }
        // A refused confirm is applied again only after going back to a step.
        menus.click(viewer, MenuStyle.DEFAULT.back.slot)
        waitFor("Who's told")
        click("Public")
        waitFor("Punish Steve")
        confirm()
        h.platform.until("the refusal") { server.players[viewer]!!.received.any { "punished meanwhile" in it } }
        assertEquals("cheating", latest(steve)!!.reason)
        assertEquals(1L, h.platform.await(h.plugin.history(steve, 1, 10)).total)
    }

    @Test
    fun anApiListenerCancelsTheMenuAsTheCommand() {
        h.plugin.events.subscribe(PunishEvent.TYPE, EventListener { it.isCancelled = true })
        punishMenu("Steve")
        click("hacking")
        waitFor("Who's told")
        click("Public")
        waitFor("Punish Steve")
        confirm()
        h.platform.until("the refusal") { server.players[viewer]!!.received.any { "Another plugin" in it } }
        assertNull(latest(steve))
    }

    @Test
    fun aHigherWeightIsRefusedAtTheConfirm() {
        server.players[steve]!!.weight = 50
        staff.weight = 10
        punishMenu("Steve")
        click("hacking")
        waitFor("Who's told")
        click("Public")
        waitFor("Punish Steve")
        confirm()
        h.platform.until("the refusal") { server.players[viewer]!!.received.any { "Steve outranks you" in it } }
        assertEquals("Punish Steve", menus.title(viewer))
        assertNull(latest(steve))
        // As the command is refused.
        h.run("ban Steve hacking", source)
        assertEquals(2, server.players[viewer]!!.received.count { "Steve outranks you" in it })
    }

    @Test
    fun aTemplateWithoutItsPermissionIsGreyedAndRefused() {
        staff.permissions -= "xbans.template.spam"
        punishMenu("Steve")
        val spam = menus.icon(viewer, slot("spam"))!!
        assertEquals("minecraft:gray_dye", spam.item)
        assertTrue(spam.lore.any { "xbans.template.spam" in it.plain() })
        click("spam")
        assertEquals("What for", menus.title(viewer))
    }

    @Test
    fun aReloadOrAStopClosesTheMenus() {
        punishMenu("Steve")
        click("hacking")
        waitFor("Who's told")
        h.reload("")
        assertNull(menus.viewing(viewer))
        punishMenu("Steve")
        h.stop()
        assertNull(menus.viewing(viewer))
        assertTrue(menus.closedAll)
    }

    @Test
    fun thePlayerPickerListsThoseOnline() {
        h.run("punish", source) { menus.title(viewer) == "Who" }
        assertEquals(steve, menus.icon(viewer, slot("Steve"))!!.head?.player)
        click("Steve")
        waitFor("What for")
        val record = menus.icons(viewer).first { it?.head?.player == steve }!!
        assertTrue(record.lore.any { it.plain() == "Online" })
    }

    @Test
    fun historyListsAndLiftsAsTheCommandDoes() {
        h.run("ban Alex -s 7d one", source) { latest(alex) != null }
        h.run("ban Steve -s 7d one", source) { latest(steve) != null }
        h.run("unban Alex appealed", source) { h.backend.active.ban(alex, null, h.plugin.serverName, h.plugin.now()) == null }
        h.run("history Steve", source) { menus.title(viewer) == "History of Steve" }
        h.platform.until("the entries") { menus.icons(viewer).any { it?.name?.plain()?.startsWith("Ban #") == true } }
        val id = latest(steve)!!.id
        click("Ban #$id")
        waitFor("Reason")
        click("Appealed")
        waitFor("Lift #$id")
        confirm()
        h.platform.until("Steve's ban lifted") { h.backend.active.ban(steve, null, h.plugin.serverName, h.plugin.now()) == null }
        assertEquals(announced("Alex"), announced("Steve"))
        // With a filter or a page, or from the console, the chat list as before.
        h.run("history Steve bans", source)
        assertTrue(h.replies(source).any { it.contains("Steve's history") }, h.replies(source).toString())
    }

    @Test
    fun altsListsSharedAccountsAndPunishesThem() {
        join("Twin", "203.0.113.5")
        h.platform.until("the visits recorded") {
            h.platform.await(h.plugin.alts(steve)).isNotEmpty()
        }
        h.run("alts Steve", source) { menus.title(viewer) == "Alts of Steve" }
        h.platform.until("Twin") { menus.icons(viewer).any { it?.name?.plain() == "Twin" } }
        click("Twin")
        waitFor("What for")
        assertNotNull(menus.icons(viewer).first { it?.head?.player == FakeBansServer.ref("Twin") })
    }

    @Test
    fun withoutMenusPunishSaysToUseTheCommand() {
        server.fakeMenus = null
        h.run("punish Steve", source)
        assertTrue(h.replies(source).last().contains("/ban"), h.replies(source).last())
    }

    @Test
    fun menusYmlIsTheDocsCopy() {
        // menus.yml as a server writes it on the first menu opened; the docs show this copy.
        val dir = java.nio.file.Files.createTempDirectory("menus")
        val file = dir.resolve("menus.yml")
        co.xenastudios.core.jvm.config.ConfigFile(co.xenastudios.xbans.config.XBansMenusConfig, file, co.xenastudios.core.jvm.config.RememberingYaml()).load()
        val written = file.toFile().readText()
        dir.toFile().deleteRecursively()
        val docs = java.io.File("../../docs/src/generated/xbans/menus.yml")
        if (!docs.exists()) docs.writeText(written)
        assertEquals(docs.readText(), written, "docs/src/generated/xbans/menus.yml is stale: delete it and run this test again")
    }

    @Test
    fun xBansCopiesOfTheCoreMenuWordsAreTheCores() {
        // xBans declares core.menu.* in its own table (nothing of the menus loads at startup):
        // the same keys, English, comments and placeholders as the core's MenuMessages.
        for (core in co.xenastudios.core.common.menu.MenuMessages.messages) {
            val own = assertNotNull(XBansMessages.catalog[core.key], core.key)
            assertEquals(listOf(core.english, core.comment.joinToString(" "), core.placeholders), listOf(own.english, own.comment.joinToString(" "), own.placeholders), core.key)
        }
        assertEquals(co.xenastudios.core.common.menu.MenuMessages.messages.size, XBansMessages.catalog.messages.count { it.key.startsWith("core.menu.") })
    }

    @Test
    fun aBedrockPlayerPunishesThroughFormsAsTheCommandDoes() {
        val forms = co.xenastudios.core.testing.FakeForms().also { it.bedrock += viewer }
        menus.forms = forms
        h.run("ban Alex hacking", source) { latest(alex) != null }
        fun buttons() = (forms.showing(viewer) as? co.xenastudios.core.common.menu.SimpleForm)?.buttons.orEmpty()
        fun press(text: String) = forms.answer(viewer, co.xenastudios.core.common.menu.FormAnswer.Button(buttons().indexOf(text)))
        h.run("punish Steve", source) { "hacking" in buttons() }
        press("hacking")
        h.platform.until("who's told") { "Public" in buttons() }
        press("Public")
        h.platform.until("the confirm") { forms.showing(viewer) is co.xenastudios.core.common.menu.ModalForm }
        forms.answer(viewer, co.xenastudios.core.common.menu.FormAnswer.Modal(true))
        h.platform.until("Steve's ban") { latest(steve) != null }
        assertEquals(same(latest(alex)!!), same(latest(steve)!!))
        assertEquals(announced("Alex"), announced("Steve"))
    }
}
