package co.xenastudios.core.sample

import co.xenastudios.core.api.Location
import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.WorldRef
import co.xenastudios.core.api.pendingOf
import co.xenastudios.core.common.command.CommandFeedback
import co.xenastudios.core.common.command.CommandResult
import co.xenastudios.core.common.command.CommandSource
import co.xenastudios.core.common.command.OnlinePlayers
import co.xenastudios.core.common.i18n.MessageKey
import co.xenastudios.core.common.i18n.Translations
import co.xenastudios.core.common.menu.FlowKit
import co.xenastudios.core.common.menu.FormAnswer
import co.xenastudios.core.common.menu.MenuStyle
import co.xenastudios.core.common.menu.MenuText
import co.xenastudios.core.common.menu.ModalForm
import co.xenastudios.core.common.menu.PickedPlayer
import co.xenastudios.core.common.menu.PlayerDirectory
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.common.text.Placeholder
import co.xenastudios.core.testing.FakeCommandSource
import co.xenastudios.core.testing.FakeForms
import co.xenastudios.core.testing.FakeMenus
import co.xenastudios.core.testing.FakePlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * xSample's gift menu, the core's menu flows in a plugin: each path through it ends exactly as
 * the matching `/xsample give` does, the permission is checked again at the confirm, and a reload
 * closes it.
 */
class XSampleMenusTest {
    private val platform = FakePlatform()
    private val staff = FakeCommandSource.player("Staff", SamplePermissions.give.node)
    private val steve = FakeCommandSource.player("Steve")
    private val alex = FakeCommandSource.player("Alex")
    private val online = listOf(staff, steve, alex)
    private val players = object : OnlinePlayers {
        override fun find(name: String, viewer: CommandSource): PlayerRef? = online.firstOrNull { it.name.equals(name, ignoreCase = true) }?.player
        override fun names(viewer: CommandSource): List<String> = online.map { it.name }
    }
    private val menus = FakeMenus()
    private val granted = HashSet(listOf(staff.player!! to SamplePermissions.give.node))
    private val sent = ArrayList<String>()
    private val translations = Translations.of(SampleMessages.catalog, emptyMap())
    private val text = object : MenuText {
        override fun line(viewer: PlayerRef, message: MessageKey, placeholders: Map<String, Placeholder>): Component =
            translations.render(message, translations.languageFor(null), placeholders) ?: Component.EMPTY

        override fun send(viewer: PlayerRef, message: MessageKey, placeholders: Map<String, Placeholder>) {
            sent += line(viewer, message, placeholders).plain()
        }
    }
    private val directory = object : PlayerDirectory {
        override fun visible(viewer: PlayerRef): List<PickedPlayer> = online.map { PickedPlayer(it.player!!, it.name) }
        override fun find(name: String): Pending<PickedPlayer?> = pendingOf(online.firstOrNull { it.name.equals(name, true) }?.let { PickedPlayer(it.player!!, it.name) })
    }
    private val plugin = XSample(
        platform, players,
        menus = { SampleMenus(FlowKit(menus, platform.scheduler, text), directory) },
        allowed = { player, node -> player to node in granted },
    ).apply { enable() }

    init {
        platform.scheduler.spawn(staff.player!!.uuid, Location(WorldRef.of("world"), 0.0, 64.0, 0.0))
    }

    private fun run(source: FakeCommandSource, line: String): CommandResult =
        plugin.dispatcher.dispatch(source, line).also { result -> CommandFeedback.ENGLISH.message(result)?.let(source::reply) }

    private fun slot(name: String): Int = menus.icons(staff.player!!).indexOfFirst { it?.name?.plain() == name }.also { check(it >= 0) { "no $name" } }

    @Test
    fun theMenuGivesExactlyAsTheCommandDoes() {
        // The command…
        assertEquals(CommandResult.Ran, run(staff, "xsample give Steve 50"))
        // …and the menu, to Alex: the same amount, the same way.
        assertEquals(CommandResult.Ran, run(staff, "xsample gift"))
        val viewer = staff.player!!
        assertEquals("Who gets them", menus.title(viewer))
        assertEquals(alex.player, menus.icon(viewer, slot("Alex"))?.head?.player)
        menus.click(viewer, slot("Alex"))
        assertEquals("How many", menus.title(viewer))
        menus.click(viewer, slot("50 coins"))
        assertEquals("Gift for Alex", menus.title(viewer))
        menus.click(viewer, MenuStyle.DEFAULT.confirm.slot)
        assertEquals(plugin.balance(steve.player!!), plugin.balance(alex.player!!))
        assertEquals(150, plugin.balance(alex.player!!))
        assertEquals("» Gave Alex 50 coins.", sent.last())
        assertNull(menus.viewing(viewer))

        // A typed amount the command would refuse, the menu refuses the same way.
        run(staff, "xsample gift")
        menus.click(viewer, slot("Steve"))
        menus.click(viewer, MenuStyle.DEFAULT.typed.slot)
        menus.say(viewer, "2000000")
        menus.click(viewer, MenuStyle.DEFAULT.confirm.slot)
        assertEquals("» Between 1 and 1000000 coins.", sent.last())
        assertEquals(150, plugin.balance(steve.player!!))
    }

    @Test
    fun theConfirmChecksThePermissionAgain() {
        val viewer = staff.player!!
        run(staff, "xsample gift")
        menus.click(viewer, slot("Steve"))
        menus.click(viewer, slot("1000 coins"))
        granted.clear()
        menus.click(viewer, MenuStyle.DEFAULT.confirm.slot)
        assertEquals("» You can't give coins.", sent.last())
        assertEquals(100, plugin.balance(steve.player!!))
        assertEquals("Gift for Steve", menus.title(viewer), "the confirm stays, saying why")
    }

    @Test
    fun aReloadClosesTheMenu() {
        val viewer = staff.player!!
        run(staff, "xsample gift")
        menus.click(viewer, slot("Steve"))
        run(FakeCommandSource.console(), "xsample reload")
        platform.scheduler.tick()
        assertNull(menus.viewing(viewer))
        assertEquals(100, plugin.balance(steve.player!!))
    }

    @Test
    fun aBedrockPlayerGivesThroughForms() {
        val forms = FakeForms().also { it.bedrock += staff.player!! }
        menus.forms = forms
        val viewer = staff.player!!
        run(staff, "xsample gift")
        forms.answer(viewer, FormAnswer.Values(listOf(1, "")))
        platform.scheduler.tick()
        forms.answer(viewer, FormAnswer.Values(listOf(null, 0, "", false).let { values -> (forms.sent.last().second as co.xenastudios.core.common.menu.CustomForm).elements.mapIndexed { i, _ -> if (i == 0) null else values.getOrNull(i) } }))
        platform.scheduler.tick()
        assertIs<ModalForm>(forms.showing(viewer))
        forms.answer(viewer, FormAnswer.Modal(true))
        platform.scheduler.tick()
        assertTrue(sent.last().startsWith("» Gave "))
    }

    @Test
    fun withoutMenusTheGiftSaysToUseTheCommand() {
        val bare = XSample(platform, players).apply { enable() }
        bare.dispatcher.dispatch(staff, "xsample gift").also { CommandFeedback.ENGLISH.message(it)?.let(staff::reply) }
        assertEquals("There are no menus here: use /xsample give <player> <amount>.", staff.replies.last())
    }
}
