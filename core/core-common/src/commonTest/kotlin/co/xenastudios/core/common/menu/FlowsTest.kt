package co.xenastudios.core.common.menu

import co.xenastudios.core.api.Location
import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.WorldRef
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.newPending
import co.xenastudios.core.api.pendingOf
import co.xenastudios.core.api.resolve
import co.xenastudios.core.common.i18n.CoreMessages
import co.xenastudios.core.common.i18n.MessageCatalog
import co.xenastudios.core.common.i18n.MessageKey
import co.xenastudios.core.common.i18n.Translations
import co.xenastudios.core.common.platform.Threading
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.common.text.Placeholder
import co.xenastudios.core.testing.FakeForms
import co.xenastudios.core.testing.FakeMenus
import co.xenastudios.core.testing.VirtualScheduler
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.uuid.Uuid

/** Flows on the fake platform: the screens, Back and Cancel, chat questions, Bedrock forms, and the confirm. */
class FlowsTest {
    private fun ref(n: Int) = PlayerRef.of(Uuid.parse("00000000-0000-0000-0000-0000000000" + n.toString().padStart(2, '0')))

    private val staff = ref(1)
    private val steve = PickedPlayer(ref(2), "Steve")
    private val alex = PickedPlayer(ref(3), "Alex")
    private val ghost = PickedPlayer(ref(4), "Ghost")

    private val menus = FakeMenus()
    private val scheduler = VirtualScheduler(Threading.MAIN_THREAD)
    private val sent = ArrayList<String>()
    private val translations = Translations.of(MessageCatalog.of(CoreMessages, MenuMessages), emptyMap())

    private val text = object : MenuText {
        override fun line(viewer: PlayerRef, message: MessageKey, placeholders: Map<String, Placeholder>): Component =
            translations.render(message, translations.languageFor(null), placeholders) ?: Component.EMPTY

        override fun send(viewer: PlayerRef, message: MessageKey, placeholders: Map<String, Placeholder>) {
            sent += line(viewer, message, placeholders).plain().removePrefix("» ")
        }
    }

    private var vanished = setOf(ghost.player)
    private val directory = object : PlayerDirectory {
        override fun visible(viewer: PlayerRef): List<PickedPlayer> = listOf(steve, alex, ghost).filter { it.player !in vanished }

        override fun find(name: String): Pending<PickedPlayer?> =
            pendingOf(listOf(steve, alex, ghost, PickedPlayer(ref(9), "Notch")).firstOrNull { it.name.equals(name, ignoreCase = true) })
    }

    private val kit = FlowKit(menus, scheduler, text)

    init {
        // The viewer's thread exists once they're in the world.
        scheduler.spawn(staff.uuid, Location(WorldRef.of("world"), 0.0, 64.0, 0.0))
    }
    private val flows = Flows(kit)

    private val target = FlowKey<PickedPlayer>("player")
    private val template = FlowKey<String>("template")
    private val length = FlowKey<Duration>("duration")
    private val reason = FlowKey<String>("reason")
    private val applied = ArrayList<Picks>()
    private var refuseConfirm: Component? = null

    private fun named(name: String): (FlowContext) -> Component = { Component.text(name) }

    // /punish, as xBans will build it: a player, a template (hacking needs a permission), a
    // duration within a limit of 7 days (skipped for a warning), and a reason.
    private val punish = Flow.build("/punish <player>", { Component.text("Punish " + (it.picks[target]?.name ?: "…")) }) {
        step(Steps.player(target, named("Player"), directory, refuse = { _, p -> if (p == alex) Component.text("Alex outranks you") else null }))
        choose(template, named("Template")) {
            listOf(
                Choice("spam", Icon("minecraft:paper", name = Component.text("Spam")), Component.text("Spam")),
                Choice("hacking", Icon("minecraft:iron_sword", name = Component.text("Hacking")), Component.text("Hacking")).refusing(Component.text("needs xbans.template.hacking")),
                Choice("warn", Icon("minecraft:book", name = Component.text("Warn")), Component.text("Warn")),
            )
        }
        step(Steps.duration(length, named("Duration"), { listOf(1.hours, 1.days, 30.days, Duration.INFINITE) }, { 7.days }, skip = { it[template] == "warn" }))
        step(Steps.reason(reason, named("Reason"), { listOf("Spamming chat") }))
        confirm { context ->
            val refusal = refuseConfirm
            if (refusal == null) applied += context.picks
            pendingOf(refusal)
        }
    }

    private fun title() = menus.title(staff)

    private fun names() = menus.icons(staff).drop(9).take(36).mapNotNull { it?.name?.plain() }

    private fun slotOf(name: String): Int = menus.icons(staff).indexOfFirst { it?.name?.plain() == name }.also { check(it >= 0) { "no $name in ${menus.icons(staff).map { i -> i?.name?.plain() }}" } }

    @Test
    fun aFlowRunsThroughItsStepsToTheConfirm() {
        assertTrue(flows.start(staff, punish))
        assertEquals("Player", title())
        // Ghost is vanished, so not listed; Alex is greyed out with why.
        assertEquals(listOf("Alex", "Steve"), names())
        assertEquals(MenuStyle.DEFAULT.refused, menus.icon(staff, 9)?.item)
        assertNull(menus.icon(staff, MenuStyle.DEFAULT.back.slot)?.name?.plain()?.takeIf { it.contains("Back") }, "no Back on the first screen")
        menus.click(staff, 9)
        assertEquals("Alex outranks you", sent.last())
        assertEquals("Player", title())
        // Steve's head, with his skin.
        assertEquals(steve.player, menus.icon(staff, 10)?.head?.player)
        menus.click(staff, 10)
        assertEquals("Template", title())
        assertEquals(listOf("Player: Steve"), menus.icon(staff, MenuStyle.DEFAULT.summary.slot)?.lore?.map { it.plain() })
        assertEquals("Punish Steve", menus.icon(staff, MenuStyle.DEFAULT.summary.slot)?.name?.plain())
        menus.click(staff, slotOf("Hacking"))
        assertEquals("needs xbans.template.hacking", sent.last())
        menus.click(staff, slotOf("Spam"))
        assertEquals("Duration", title())
        // Over the 7-day limit: greyed out, with why.
        assertEquals("minecraft:gray_dye", menus.icon(staff, 11)?.item)
        assertEquals("Longer than your limit of 1w", menus.icon(staff, 11)?.lore?.last()?.plain())
        menus.click(staff, 11)
        assertEquals("Longer than your limit of 1w", sent.last())
        // Typed instead: the menu closes while they type, and the question is asked.
        menus.click(staff, MenuStyle.DEFAULT.typed.slot)
        assertNull(menus.viewing(staff))
        assertTrue(menus.isAsking(staff))
        assertTrue(sent.any { it.contains("Type how long") })
        assertTrue(menus.say(staff, "2w"))
        assertEquals("Longer than your limit of 1w", sent.last())
        assertEquals("Duration", title())
        menus.click(staff, MenuStyle.DEFAULT.typed.slot)
        menus.say(staff, "nonsense")
        assertEquals("nonsense isn't a length of time, such as 30m, 7d or 1w 2d", sent.last())
        menus.click(staff, MenuStyle.DEFAULT.typed.slot)
        menus.say(staff, "3d")
        assertEquals("Reason", title())
        menus.click(staff, slotOf("Spamming chat"))
        assertEquals("Punish Steve", title())
        assertEquals(listOf("Player", "Template", "Duration", "Reason"), names())
        assertEquals(listOf("Player: Steve", "Template: Spam", "Duration: 3d", "Reason: Spamming chat"), menus.icon(staff, 4)?.lore?.map { it.plain() })
        menus.click(staff, MenuStyle.DEFAULT.confirm.slot)
        val picks = applied.single()
        assertEquals(steve, picks[target])
        assertEquals("spam", picks[template])
        assertEquals(3.days, picks[length])
        assertEquals("Spamming chat", picks[reason])
        assertNull(menus.viewing(staff), "the flow closes once applied")
        assertFalse(flows.isOpen(staff))
    }

    @Test
    fun backDropsWhatWasPickedFromThereOnAndSkippedStepsStaySkipped() {
        flows.start(staff, punish, target.picked(steve, Component.text("Steve")))
        // The player is preset: the flow starts at the template, with no Back.
        assertEquals("Template", title())
        assertNull(menus.icon(staff, 0)?.name?.plain()?.takeIf { it.contains("Back") })
        menus.click(staff, slotOf("Warn"))
        // A warning has no duration.
        assertEquals("Reason", title())
        menus.click(staff, 0)
        assertEquals("Template", title())
        assertEquals(listOf("Player: Steve"), menus.icon(staff, 4)?.lore?.map { it.plain() })
        menus.click(staff, slotOf("Spam"))
        assertEquals("Duration", title())
        menus.click(staff, slotOf("1h"))
        menus.click(staff, MenuStyle.DEFAULT.typed.slot)
        menus.say(staff, "Flooding")
        assertEquals("Punish Steve", title())
        // Back from the confirm goes to the reason, and the reason is picked again.
        menus.click(staff, 0)
        assertEquals("Reason", title())
        menus.click(staff, MenuStyle.DEFAULT.typed.slot)
        // cancel goes back to the screen, in English in any language.
        menus.say(staff, "CANCEL")
        assertEquals("Reason", title())
        menus.click(staff, slotOf("Spamming chat"))
        menus.click(staff, MenuStyle.DEFAULT.confirm.slot)
        assertEquals("Spamming chat", applied.single()[reason])
        assertEquals(1.hours, applied.single()[length])
    }

    @Test
    fun theConfirmCanBeRefusedAndSaysWhy() {
        flows.start(staff, punish, target.picked(steve, Component.text("Steve")), template.picked("warn", Component.text("Warn")), reason.picked("x", Component.text("x")))
        assertEquals("Punish Steve", title())
        refuseConfirm = Component.text("Steve is already banned")
        menus.click(staff, MenuStyle.DEFAULT.confirm.slot)
        assertEquals("Steve is already banned", sent.last())
        assertEquals("Punish Steve", title(), "the confirm stays, saying so")
        assertEquals("Steve is already banned", menus.icon(staff, MenuStyle.DEFAULT.confirm.slot)?.lore?.single()?.plain())
        menus.click(staff, MenuStyle.DEFAULT.confirm.slot)
        assertTrue(applied.isEmpty())
    }

    @Test
    fun cancelAClosedMenuAnUnansweredQuestionAndAReloadEndTheFlow() {
        flows.start(staff, punish)
        menus.click(staff, 8)
        assertNull(menus.viewing(staff))
        assertFalse(flows.isOpen(staff))

        flows.start(staff, punish)
        menus.close(staff)
        assertFalse(flows.isOpen(staff))

        flows.start(staff, punish)
        menus.click(staff, MenuStyle.DEFAULT.typed.slot)
        menus.timeOut(staff)
        assertEquals("No answer in time, so the menu was closed.", sent.last())
        assertFalse(flows.isOpen(staff))

        flows.start(staff, punish)
        menus.click(staff, MenuStyle.DEFAULT.typed.slot)
        flows.closeAll()
        assertFalse(menus.isAsking(staff))
        assertFalse(flows.isOpen(staff))
        assertTrue(applied.isEmpty())
    }

    @Test
    fun aTypedNameFindsAnOfflinePlayer() {
        flows.start(staff, punish)
        menus.click(staff, MenuStyle.DEFAULT.typed.slot)
        menus.say(staff, "nobody")
        assertEquals("No player called nobody has played here", sent.last())
        menus.click(staff, MenuStyle.DEFAULT.typed.slot)
        menus.say(staff, "notch")
        assertEquals("Template", title())
        assertEquals(listOf("Player: Notch"), menus.icon(staff, 4)?.lore?.map { it.plain() })
    }

    @Test
    fun aLongListHasPagesAndASearch() {
        val many = (1..40).map { PickedPlayer(ref(10 + it), "Player" + it.toString().padStart(2, '0')) }
        val big = object : PlayerDirectory {
            override fun visible(viewer: PlayerRef) = many
            override fun find(name: String): Pending<PickedPlayer?> = pendingOf(null)
        }
        val flow = Flow.build("/x", named("X")) {
            step(Steps.player(target, named("Player"), big))
            confirm { pendingOf(null) }
        }
        flows.start(staff, flow)
        assertEquals(36, names().size)
        assertNull(menus.icon(staff, 45)?.name?.plain()?.takeIf { it.contains("Page") })
        assertEquals("Page 2 »", menus.icon(staff, 53)?.name?.plain())
        menus.click(staff, 53)
        assertEquals(listOf("Player37", "Player38", "Player39", "Player40"), names())
        assertEquals("« Page 1", menus.icon(staff, 45)?.name?.plain())
        menus.click(staff, 47)
        assertTrue(sent.any { it.contains("Type what to look for") })
        menus.say(staff, "r1")
        assertEquals((10..19).map { "Player$it" }, names())
        assertEquals("Search: r1", menus.icon(staff, 47)?.name?.plain())
        menus.click(staff, 47)
        assertEquals(36, names().size)
        menus.click(staff, 47)
        menus.say(staff, "zzz")
        assertEquals("Nothing matches zzz.", menus.icon(staff, 22)?.name?.plain())
    }

    @Test
    fun optionsFromTheDatabaseShowOnceTheyAreReadOnTheViewersThread() {
        val later = newPending<List<Choice<String>>>()
        val flow = Flow.build("/x", named("X")) {
            pick(template, named("Template")) { later }
            confirm { pendingOf(null) }
        }
        flows.start(staff, flow)
        assertNull(menus.viewing(staff))
        later.resolve(listOf(Choice("a", Icon("minecraft:stone", name = Component.text("A")))))
        assertNull(menus.viewing(staff), "not on the thread that read them")
        scheduler.tick()
        assertEquals(listOf("A"), names())
    }

    @Test
    fun withoutMenusThePlayerIsToldTheCommand() {
        val none = Flows(FlowKit(null, scheduler, text))
        assertFalse(none.start(staff, punish))
        assertEquals("There are no menus here: use /punish <player>.", sent.last())
    }

    @Test
    fun aBedrockPlayerGetsTheSameFlowAsForms() {
        val forms = FakeForms().also { it.bedrock += staff }
        menus.forms = forms
        flows.start(staff, punish)
        assertNull(menus.viewing(staff), "no chest for a Bedrock player")
        // The player: a list and a text field (a name typed wins).
        val pick = assertIs<CustomForm>(forms.showing(staff))
        val dropdown = assertIs<FormElement.Dropdown>(pick.elements.first { it is FormElement.Dropdown })
        assertEquals(listOf("Alex", "Steve"), dropdown.options.map { strip(it).substringBefore(" (") })
        forms.answer(staff, FormAnswer.Values(listOf(1, "")))
        scheduler.tick()
        // The template: a simple form, its refused button saying why.
        val templates = assertIs<SimpleForm>(forms.showing(staff))
        assertEquals("Player: Steve", strip(templates.content))
        assertEquals(listOf("Spam", "Hacking (needs xbans.template.hacking)", "Warn", "« Back"), templates.buttons.map(::strip))
        forms.answer(staff, FormAnswer.Button(1))
        scheduler.tick()
        assertEquals("needs xbans.template.hacking", sent.last())
        forms.answer(staff, FormAnswer.Button(0))
        scheduler.tick()
        // The duration: a slider over the presets, a text field, and Back.
        val duration = assertIs<CustomForm>(forms.showing(staff))
        assertIs<FormElement.Label>(duration.elements[0])
        val slider = assertIs<FormElement.StepSlider>(duration.elements[1])
        assertEquals(listOf("1h", "1d", "4w 2d (Longer than your limit of 1w)", "Permanent (Longer than your limit of 1w)"), slider.steps.map(::strip))
        assertIs<FormElement.Input>(duration.elements[2])
        assertIs<FormElement.Toggle>(duration.elements[3])
        forms.answer(staff, FormAnswer.Values(listOf(null, 0, "5d", false)))
        scheduler.tick()
        val why = assertIs<CustomForm>(forms.showing(staff))
        forms.answer(staff, FormAnswer.Values(why.elements.map { if (it is FormElement.Input) "" else if (it is FormElement.Toggle) false else if (it is FormElement.Dropdown) 0 else null }))
        scheduler.tick()
        val confirm = assertIs<ModalForm>(forms.showing(staff))
        assertEquals("Player: Steve\nTemplate: Spam\nDuration: 5d\nReason: Spamming chat", strip(confirm.content))
        forms.answer(staff, FormAnswer.Modal(true))
        scheduler.tick()
        assertEquals(5.days, applied.single()[length])
        assertNull(forms.showing(staff))

        // Closing a form closes the flow.
        flows.start(staff, punish)
        forms.answer(staff, null)
        scheduler.tick()
        assertFalse(flows.isOpen(staff))
    }

    @Test
    fun aListScreenPagesAndRunsItsControls() {
        val clicked = ArrayList<String>()
        var backs = 0
        val screen = ListScreen(
            Component.text("History"),
            choices = { pendingOf(listOf(Choice("ban1", Icon("minecraft:paper", name = Component.text("Ban #1"))), Choice.shown(Icon("minecraft:book", name = Component.text("Note"))))) },
            controls = listOf(ListControl(51, Icon("minecraft:hopper", name = Component.text("Only active"))) { clicked += "filter" }),
            back = { backs++ },
        ) { _, choice, click -> clicked += choice.value + ":" + click }
        flows.list(staff, screen, "/history <player>")
        assertEquals("History", title())
        menus.click(staff, 9, Click.RIGHT)
        menus.click(staff, 10)
        menus.click(staff, 51)
        menus.click(staff, 0)
        assertEquals(listOf("ban1:RIGHT", "filter"), clicked)
        assertEquals(1, backs)
    }

    private fun strip(text: String): String = text.replace(Regex("§."), "")
}
