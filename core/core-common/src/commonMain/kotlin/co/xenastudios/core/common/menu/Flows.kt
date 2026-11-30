package co.xenastudios.core.common.menu

import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.isSettled
import co.xenastudios.core.api.onSettled
import co.xenastudios.core.common.concurrentMap
import co.xenastudios.core.common.i18n.MessageKey
import co.xenastudios.core.common.platform.Log
import co.xenastudios.core.common.scheduler.Scheduler
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.common.text.LegacyRenderer
import co.xenastudios.core.common.text.Placeholder
import co.xenastudios.core.common.text.Style
import co.xenastudios.core.common.text.TextColor
import kotlin.concurrent.Volatile
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** How flows word things for a player: the plugin's own translations, in the player's language. */
public interface MenuText {
    /** [message] in [viewer]'s language, with [placeholders], as a menu shows it (no prefix added). */
    public fun line(viewer: PlayerRef, message: MessageKey, placeholders: Map<String, Placeholder> = emptyMap()): Component

    /** Sends [message] to [viewer] in chat, in their language; nothing if it's blank there. */
    public fun send(viewer: PlayerRef, message: MessageKey, placeholders: Map<String, Placeholder> = emptyMap())
}

/**
 * What [Flows] need from the plugin: the platform's [menus] (`null` where it has none: a proxy,
 * Minestom, Hytale for now), its [scheduler], the plugin's words ([text]) and the look its
 * `menus.yml` sets ([style], read again whenever a screen is drawn, so a reload shows). A chat
 * question waits [answerWithin] for its answer.
 */
public class FlowKit(
    public val menus: Menus?,
    public val scheduler: Scheduler,
    public val text: MenuText,
    private val styles: () -> MenuStyle = { MenuStyle.DEFAULT },
    public val answerWithin: Duration = 60.seconds,
    public val log: Log? = null,
    private val findForms: () -> Forms? = { menus?.forms },
) {
    /** The look screens are drawn with now. */
    public val style: MenuStyle get() = styles()

    /** Bedrock forms, where Floodgate or Geyser is installed. */
    public val forms: Forms? get() = findForms()
}

/**
 * A list on its own, not a step of a flow: a player's history, the open reports. [choices] are
 * worked out when it opens; clicking one calls [pick] (unless it's refused, or has its own
 * action). [controls] are extra buttons in the bottom row (filters), and [back] adds the Back
 * control (to the menu it came from).
 */
public class ListScreen<T : Any>(
    public val title: Component,
    public val choices: (FlowContext) -> Pending<List<Choice<T>>>,
    public val searchable: Boolean = true,
    public val controls: List<ListControl> = emptyList(),
    public val back: ((FlowContext) -> Unit)? = null,
    public val pick: (FlowContext, Choice<T>, Click) -> Unit,
)

/** An extra button of a [ListScreen]: [icon] in [slot] of the bottom row (45 to 53), which runs [action]. */
public class ListControl(public val slot: Int, public val icon: Icon, public val action: (FlowContext) -> Unit) {
    init {
        require(slot in MenuStyle.BOTTOM) { "a list's own control goes in the bottom row (45-53), not $slot" }
    }
}

/**
 * Runs flows ([Flow]) and list screens ([ListScreen]) for players: as chest menus, as Bedrock
 * forms for a Bedrock player where Floodgate or Geyser is installed, and where the platform has
 * no menus, as a line telling the player which command does the same. One per plugin, made the
 * first time a menu is opened (never at startup); [closeAll] as the plugin reloads or stops.
 *
 * Everything runs on the viewer's thread: call [start] and [list] there (a command's executor
 * for a player is).
 */
public class Flows(private val kit: FlowKit) {
    private val sessions = concurrentMap<PlayerRef, Session>()

    /**
     * Starts [flow] for [viewer], with [presets] already picked (`/punish Steve` presets the
     * player): their steps aren't shown. Replaces any flow or list they had open. `false` if
     * there are no menus here (they're told the flow's command instead) or they aren't online.
     */
    public fun start(viewer: PlayerRef, flow: Flow, vararg presets: Picked<*>): Boolean {
        val session = FlowSession(viewer, flow, Picks(*presets))
        return begin(session, flow.command)
    }

    /** Opens [screen] for [viewer]; `false` as for [start], with [command] the one to tell them. */
    public fun <T : Any> list(viewer: PlayerRef, screen: ListScreen<T>, command: String): Boolean = begin(ListSession(viewer, screen), command)

    /** Whether [viewer] has a flow or list of these open. */
    public fun isOpen(viewer: PlayerRef): Boolean = sessions[viewer]?.ended == false

    /**
     * Closes every flow and list, and stops waiting for their chat answers or forms: as the
     * plugin reloads or stops. On the platform's main or global thread, before [Menus.closeAll].
     */
    public fun closeAll() {
        for (session in sessions.values.toList()) session.end(close = true)
        sessions.clear()
    }

    private fun begin(session: Session, command: String): Boolean {
        val viewer = session.viewer
        if (kit.menus == null && !session.bedrock) {
            kit.text.send(viewer, MenuMessages.unavailable, mapOf("command" to Placeholder.text(command)))
            return false
        }
        sessions.put(viewer, session)?.end(close = false)
        session.first()
        return !session.ended
    }

    // ---- what every session has: screens, chat questions and forms, each shown once ----

    private abstract inner class Session(val viewer: PlayerRef) {
        @Volatile
        var ended = false

        // Which screen, question or form is the current one: an answer, click or close for
        // an older one is ignored.
        @Volatile
        var shown = 0
        var view: MenuView? = null
        val bedrock: Boolean = try {
            kit.forms?.isBedrock(viewer) == true
        } catch (e: Exception) {
            false
        }
        val style: MenuStyle = kit.style
        val context: FlowContext get() = FlowContext(viewer, picks(), kit)

        abstract fun picks(): Picks

        abstract fun first()

        fun next(): Int = ++shown

        fun end(close: Boolean) {
            if (ended) return
            ended = true
            shown++
            if (sessions[viewer] === this) sessions.remove(viewer)
            kit.menus?.stopAsking(viewer)
            val open = view
            view = null
            if (close && open != null && open.open) {
                try {
                    open.close()
                } catch (e: Exception) {
                    kit.log?.warn("Couldn't close a menu: $e")
                }
            }
        }

        fun line(message: MessageKey, vararg placeholders: Pair<String, Placeholder>): Component = kit.text.line(viewer, message, placeholders.toMap())

        fun send(message: MessageKey, vararg placeholders: Pair<String, Placeholder>) = kit.text.send(viewer, message, placeholders.toMap())

        fun refused(reason: Component) = send(MenuMessages.refused, "reason" to Placeholder.component(reason))

        // Runs [then] with what [pending] settles to, on the viewer's thread: at once if it's
        // settled, else once it is, if [token] is still the current screen.
        fun <T> settle(pending: Pending<T>, token: Int, then: (T?) -> Unit) {
            if (pending.isSettled) {
                pending.onSettled { value, error -> handle(token, value, error, then) }
                return
            }
            pending.onSettled { value, error ->
                kit.scheduler.run(Where.on(viewer)) { handle(token, value, error, then) }
            }
        }

        private fun <T> handle(token: Int, value: T?, error: Throwable?, then: (T?) -> Unit) {
            if (ended || token != shown) return
            if (error != null) {
                kit.log?.warn("A menu's step failed: $error", error)
                end(close = true)
                return
            }
            then(value)
        }

        /** Opens [slots] as a chest titled [title], for screen [token]. */
        fun open(title: Component, slots: Slots, token: Int) {
            val menus = kit.menus ?: return end(close = false)
            val menu = Menu(title, 6, slots.icons.toList(), Clicks(this, token, slots))
            val opened = menus.open(viewer, menu)
            if (opened == null) end(close = false) else view = opened
        }

        /**
         * Asks [question] in chat (closing the menu while they type), then [answered] with the
         * line, or [back] if they typed the cancel word. No answer in time closes everything.
         */
        fun ask(question: MessageKey, back: () -> Unit, answered: (String) -> Unit) {
            val menus = kit.menus ?: return end(close = false)
            val token = next()
            view?.let { if (it.open) it.close() }
            view = null
            send(question)
            val word = line(MenuMessages.cancelWord).plain().trim()
            send(MenuMessages.askHint, "cancel" to Placeholder.text(word), "seconds" to Placeholder.text(kit.answerWithin.inWholeSeconds))
            val asked = menus.ask(viewer, kit.answerWithin) { said ->
                if (ended || token != shown) return@ask
                when {
                    said == null -> {
                        send(MenuMessages.timedOut)
                        end(close = false)
                    }
                    said.trim().equals(CANCEL, ignoreCase = true) || said.trim().equals(word, ignoreCase = true) -> back()
                    else -> answered(said.trim())
                }
            }
            if (!asked) end(close = false)
        }

        /** Sends [form], then [answered] with the answer on the viewer's thread; closing it ends everything. */
        fun form(form: Form, answered: (FormAnswer) -> Unit) {
            val forms = kit.forms ?: return end(close = false)
            val token = next()
            val sent = forms.send(viewer, form) { answer ->
                kit.scheduler.run(Where.on(viewer)) {
                    if (ended || token != shown) return@run
                    if (answer == null) end(close = false) else answered(answer)
                }
            }
            if (!sent) end(close = false)
        }

        /** The top row: filler, then Back (when [back] isn't null), the summary and Cancel. */
        fun header(slots: Slots, summary: Icon?, back: (() -> Unit)?) {
            slots.fill(MenuStyle.TOP, style.filler)
            slots.fill(MenuStyle.BOTTOM, style.filler)
            if (back != null) slots.put(style.back.slot, control(style.back, line(MenuMessages.back))) { back() }
            if (summary != null) slots.put(style.summary.slot, summary, null)
            slots.put(style.cancel.slot, control(style.cancel, line(MenuMessages.cancel))) { end(close = true) }
        }

        /**
         * The choices of one page between the top and bottom rows, with the page controls and
         * search: [choices] filtered by [query], page [page] (from 0) of them. [repaint] draws the
         * screen again on another page or search; [picked] hears a click on a choice.
         */
        fun <T : Any> page(
            slots: Slots,
            choices: List<Choice<T>>,
            page: Int,
            query: String?,
            searchable: Boolean,
            repaint: (page: Int, query: String?) -> Unit,
            picked: (Choice<T>, Click) -> Unit,
        ) {
            val shownChoices = if (query == null) choices else choices.filter { it.words.contains(query, ignoreCase = true) }
            val size = MenuStyle.CONTENT.count()
            val pages = maxOf(1, (shownChoices.size + size - 1) / size)
            val at = page.coerceIn(0, pages - 1)
            val first = MenuStyle.CONTENT.first
            for ((i, choice) in shownChoices.drop(at * size).take(size).withIndex()) {
                slots.put(first + i, draw(choice)) { how -> clicked(choice, how, picked) }
            }
            if (shownChoices.isEmpty()) {
                val empty = if (query == null) line(MenuMessages.nothing) else line(MenuMessages.noMatch, "query" to Placeholder.text(query))
                slots.put(first + 13, Icon(style.refused, name = empty), null)
            }
            val pageOf = { n: Int -> line(MenuMessages.pageOf, "page" to Placeholder.text(n + 1), "pages" to Placeholder.text(pages)) }
            if (at > 0) {
                slots.put(style.previous.slot, control(style.previous, line(MenuMessages.previous, "page" to Placeholder.text(at)), pageOf(at - 1))) { repaint(at - 1, query) }
            }
            if (at < pages - 1) {
                slots.put(style.next.slot, control(style.next, line(MenuMessages.next, "page" to Placeholder.text(at + 2)), pageOf(at + 1))) { repaint(at + 1, query) }
            }
            if (searchable) {
                if (query == null) {
                    slots.put(style.search.slot, control(style.search, line(MenuMessages.search), line(MenuMessages.searchHint))) {
                        ask(MenuMessages.searchAsk, back = { repaint(at, null) }) { repaint(0, it) }
                    }
                } else {
                    slots.put(style.search.slot, control(style.search, line(MenuMessages.searching, "query" to Placeholder.text(query)), line(MenuMessages.searchClear)).glowing(true)) {
                        repaint(0, null)
                    }
                }
            }
        }

        private fun <T : Any> clicked(choice: Choice<T>, click: Click, picked: (Choice<T>, Click) -> Unit) {
            val reason = choice.refused
            when {
                reason != null -> refused(reason)
                choice.action != null -> choice.action.invoke(context)
                choice.value != null -> picked(choice, click)
            }
        }

        // A choice as it shows: greyed out, with why under it, when it can't be picked.
        fun draw(choice: Choice<*>): Icon {
            val reason = choice.refused ?: return choice.icon
            val name = Component(style = GREYED, children = listOf(choice.icon.name ?: choice.label))
            val lore = choice.icon.lore + Component(style = Style(color = RED), children = listOf(reason))
            return Icon(style.refused, 1, name, lore)
        }

        fun control(control: Control, name: Component, vararg lore: Component): Icon = Icon(control.item, name = name, lore = lore.toList())

        /** [component] as a Bedrock form shows text: `§` codes. */
        fun form(component: Component): String = LEGACY.draw(component)
    }

    // ---- a flow ----

    private inner class FlowSession(viewer: PlayerRef, val flow: Flow, val picks: Picks) : Session(viewer) {
        val presets: Set<FlowKey<*>> = picks.keys.toSet()

        // The steps shown, in order, for Back.
        val trail = ArrayList<Int>()

        // The step on screen, or [CONFIRM].
        var current = -1

        // The last confirm's refusal, shown on the confirm screen.
        var refusal: Component? = null

        override fun picks(): Picks = picks

        override fun first() = forward(-1)

        // The first step after [from] that isn't preset or skipped; the confirm after the last.
        fun forward(from: Int) {
            var i = from + 1
            while (i < flow.steps.size && (flow.steps[i].key in presets || flow.steps[i].skip(picks))) i++
            if (i >= flow.steps.size) {
                current = CONFIRM
                refusal = null
                confirmScreen()
            } else {
                current = i
                if (trail.lastOrNull() != i) trail += i
                stepScreen(i, 0, null)
            }
        }

        fun canGoBack(): Boolean = if (current == CONFIRM) trail.isNotEmpty() else trail.size > 1

        fun back() {
            if (current != CONFIRM && trail.isNotEmpty()) trail.removeAt(trail.size - 1)
            val to = trail.lastOrNull() ?: return
            for (j in to until flow.steps.size) {
                val key = flow.steps[j].key
                if (key !in presets) picks.remove(key)
            }
            current = to
            stepScreen(to, 0, null)
        }

        fun <T : Any> pick(step: Step<T>, value: T, label: Component) {
            picks.put(Picked(step.key, value, label))
            forward(flow.steps.indexOf(step))
        }

        fun summary(): Icon {
            val lore = summaryLines()
            return Icon(style.summary.item, name = flow.title(context), lore = lore.ifEmpty { listOf(line(MenuMessages.summaryNone)) })
        }

        fun summaryLines(): List<Component> = flow.steps.mapNotNull { step ->
            picks.label(step.key)?.let { label -> line(MenuMessages.summaryLine, "step" to Placeholder.component(step.name(context)), "choice" to Placeholder.component(label)) }
        }

        fun stepScreen(index: Int, page: Int, query: String?) {
            when (val step = flow.steps[index]) {
                is PickStep<*> -> pickScreen(step, page, query)
                is AskStep<*> -> askScreen(step)
            }
        }

        fun <T : Any> pickScreen(step: PickStep<T>, page: Int, query: String?) {
            val token = next()
            settle(step.options(context), token) { options ->
                val choices = options.orEmpty()
                if (bedrock) pickForm(step, choices) else pickChest(step, choices, page, query)
            }
        }

        fun <T : Any> pickChest(step: PickStep<T>, choices: List<Choice<T>>, page: Int, query: String?) {
            val token = next()
            val slots = Slots()
            header(slots, summary(), if (canGoBack()) ({ back() }) else null)
            page(slots, choices, page, query, step.searchable, repaint = { p, q -> pickChest(step, choices, p, q) }) { choice, _ ->
                pick(step, choice.value!!, choice.label)
            }
            val typed = step.typed
            if (typed != null) {
                slots.put(style.typed.slot, control(style.typed, line(MenuMessages.typed), line(MenuMessages.typedHint))) {
                    ask(typed.question, back = { pickChest(step, choices, page, query) }) { said -> parse(step, typed, said) { pickChest(step, choices, page, query) } }
                }
            }
            open(step.name(context), slots, token)
        }

        // A typed answer read, then picked; refused, the player is told why and [again] shows the step again.
        fun <T : Any> parse(step: Step<T>, typed: Typed<T>, said: String, again: () -> Unit) {
            settle(typed.parse(context, said), next()) { parsed ->
                when (parsed) {
                    is Parsed.Ok -> pick(step, parsed.value, parsed.label)
                    is Parsed.Refused -> {
                        refused(parsed.reason)
                        again()
                    }
                    null -> again()
                }
            }
        }

        fun <T : Any> askScreen(step: AskStep<T>) {
            if (bedrock) return askForm(step)
            ask(step.typed.question, back = { if (canGoBack()) back() else end(close = false) }) { said ->
                parse(step, step.typed, said) { askScreen(step) }
            }
        }

        fun confirmScreen() {
            if (bedrock) return confirmForm()
            val token = next()
            val slots = Slots()
            header(slots, summary(), if (canGoBack()) ({ back() }) else null)
            var at = MenuStyle.CONTENT.first
            for (step in flow.steps) {
                val label = picks.label(step.key) ?: continue
                if (at > MenuStyle.CONTENT.last) break
                slots.put(at++, Icon(style.chosen, name = step.name(context), lore = listOf(label)), null)
            }
            val refusal = refusal
            if (refusal == null) {
                slots.put(style.confirm.slot, control(style.confirm, line(MenuMessages.confirm), line(MenuMessages.confirmHint)).glowing(true)) { confirmed() }
            } else {
                slots.put(style.confirm.slot, Icon(style.refused, name = line(MenuMessages.confirmRefused), lore = listOf(Component(style = Style(color = RED), children = listOf(refusal)))), null)
            }
            open(flow.title(context), slots, token)
        }

        // Applies the picks through the plugin's change path, which checks everything again.
        fun confirmed() {
            settle(flow.confirm(context), next()) { refused ->
                if (refused == null) {
                    end(close = true)
                } else {
                    refusal = refused
                    refused(refused)
                    confirmScreen()
                }
            }
        }

        // ---- the same, as Bedrock forms ----

        fun summaryText(): String = summaryLines().joinToString("\n") { form(it) }

        fun <T : Any> pickForm(step: PickStep<T>, choices: List<Choice<T>>) {
            val title = form(step.name(context))
            val clickable = choices.filter { it.clickable }
            val shownOnly = choices.filter { !it.clickable }.joinToString("\n") { form(it.label) }
            val content = listOf(summaryText(), shownOnly).filter { it.isNotEmpty() }.joinToString("\n\n")
            val typed = step.typed
            val back = canGoBack()
            if (typed == null) {
                val buttons = clickable.map { buttonText(it) } + if (back) listOf(form(line(MenuMessages.back))) else emptyList()
                form(SimpleForm(title, content, buttons)) { answer ->
                    val index = (answer as? FormAnswer.Button)?.index ?: return@form end(close = false)
                    val choice = clickable.getOrNull(index)
                    when {
                        choice == null -> if (back) back() else end(close = false)
                        choice.refused != null -> {
                            refused(choice.refused)
                            pickForm(step, choices)
                        }
                        choice.action != null -> choice.action.invoke(context)
                        else -> pick(step, choice.value!!, choice.label)
                    }
                }
                return
            }
            // A list and a text field: the text wins when it isn't empty.
            val elements = ArrayList<FormElement>()
            if (content.isNotEmpty()) elements += FormElement.Label(content)
            val listed = clickable.filter { it.value != null }
            val list = if (listed.isEmpty()) -1 else elements.size
            if (listed.isNotEmpty()) {
                val labels = listed.map { buttonText(it) }
                elements += if (step.slider) FormElement.StepSlider(title, labels) else FormElement.Dropdown(title, labels)
            }
            val input = elements.size
            elements += FormElement.Input(form(line(if (listed.isEmpty()) typed.question else MenuMessages.orType)), typed.placeholder)
            val toggle = if (back) elements.size else -1
            if (back) elements += FormElement.Toggle(form(line(MenuMessages.goBack)))
            form(CustomForm(title, elements)) { answer ->
                val values = (answer as? FormAnswer.Values)?.values ?: return@form end(close = false)
                if (toggle >= 0 && values.getOrNull(toggle) == true) return@form back()
                val text = (values.getOrNull(input) as? String)?.trim().orEmpty()
                if (text.isNotEmpty()) return@form parse(step, typed, text) { pickForm(step, choices) }
                val choice = (values.getOrNull(list) as? Int)?.let { listed.getOrNull(it) }
                when {
                    choice == null -> pickForm(step, choices)
                    choice.refused != null -> {
                        refused(choice.refused)
                        pickForm(step, choices)
                    }
                    else -> pick(step, choice.value!!, choice.label)
                }
            }
        }

        fun buttonText(choice: Choice<*>): String {
            val reason = choice.refused ?: return form(choice.label)
            return form(Component(style = GREYED, children = listOf(choice.label))) + " §7(" + form(reason) + "§7)"
        }

        fun <T : Any> askForm(step: AskStep<T>) {
            val title = form(step.name(context))
            val elements = ArrayList<FormElement>()
            val summary = summaryText()
            if (summary.isNotEmpty()) elements += FormElement.Label(summary)
            val input = elements.size
            elements += FormElement.Input(form(line(step.typed.question)), step.typed.placeholder)
            val back = canGoBack()
            val toggle = if (back) elements.size else -1
            if (back) elements += FormElement.Toggle(form(line(MenuMessages.goBack)))
            form(CustomForm(title, elements)) { answer ->
                val values = (answer as? FormAnswer.Values)?.values ?: return@form end(close = false)
                if (toggle >= 0 && values.getOrNull(toggle) == true) return@form back()
                val text = (values.getOrNull(input) as? String)?.trim().orEmpty()
                if (text.isEmpty()) askForm(step) else parse(step, step.typed, text) { askForm(step) }
            }
        }

        fun confirmForm() {
            val refusal = refusal?.let { "\n\n§c" + form(it) } ?: ""
            val no = if (canGoBack()) MenuMessages.back else MenuMessages.cancel
            form(ModalForm(form(flow.title(context)), summaryText() + refusal, form(line(MenuMessages.confirm)), form(line(no)))) { answer ->
                val yes = (answer as? FormAnswer.Modal)?.yes ?: return@form end(close = false)
                when {
                    yes -> confirmed()
                    canGoBack() -> back()
                    else -> end(close = false)
                }
            }
        }
    }

    // ---- a list on its own ----

    private inner class ListSession<T : Any>(viewer: PlayerRef, val screen: ListScreen<T>) : Session(viewer) {
        val picks = Picks()

        override fun picks(): Picks = picks

        override fun first() {
            val token = next()
            settle(screen.choices(context), token) { choices ->
                if (bedrock) listForm(choices.orEmpty()) else listChest(choices.orEmpty(), 0, null)
            }
        }

        fun listChest(choices: List<Choice<T>>, page: Int, query: String?) {
            val token = next()
            val slots = Slots()
            val back = screen.back
            header(slots, null, if (back != null) ({ back(context) }) else null)
            page(slots, choices, page, query, screen.searchable, repaint = { p, q -> listChest(choices, p, q) }) { choice, click -> screen.pick(context, choice, click) }
            for (control in screen.controls) slots.put(control.slot, control.icon) { control.action(context) }
            open(screen.title, slots, token)
        }

        fun listForm(choices: List<Choice<T>>) {
            val clickable = choices.filter { it.clickable }
            val content = choices.filter { !it.clickable }.joinToString("\n") { form(it.label) }
            val back = screen.back
            val buttons = clickable.map { form(it.label) } + screen.controls.map { form(it.icon.name ?: Component.text(it.icon.item)) } +
                if (back != null) listOf(form(line(MenuMessages.back))) else emptyList()
            form(SimpleForm(form(screen.title), content, buttons)) { answer ->
                val index = (answer as? FormAnswer.Button)?.index ?: return@form end(close = false)
                val choice = clickable.getOrNull(index)
                val control = screen.controls.getOrNull(index - clickable.size)
                when {
                    choice?.refused != null -> {
                        refused(choice.refused)
                        listForm(choices)
                    }
                    choice?.action != null -> choice.action.invoke(context)
                    choice != null -> screen.pick(context, choice, Click.LEFT)
                    control != null -> control.action(context)
                    back != null -> back(context)
                    else -> end(close = false)
                }
            }
        }
    }

    // ---- a screen's slots, and its clicks ----

    private class Slots {
        val icons = arrayOfNulls<Icon>(54)
        val actions = arrayOfNulls<((Click) -> Unit)?>(54)

        fun put(slot: Int, icon: Icon, action: ((Click) -> Unit)?) {
            icons[slot] = icon
            actions[slot] = action
        }

        fun fill(range: IntRange, item: String?) {
            if (item == null) return
            val filler = Icon(item, name = Component.text(" "))
            for (slot in range) if (icons[slot] == null) icons[slot] = filler
        }
    }

    private class Clicks(private val session: Session, private val token: Int, private val slots: Slots) : MenuHandler {
        override fun click(viewer: PlayerRef, view: MenuView, slot: Int, click: Click) {
            if (session.ended || token != session.shown) return
            slots.actions.getOrNull(slot)?.invoke(click)
        }

        override fun closed(viewer: PlayerRef) {
            // Closed by the player, or by another plugin's menu: not by the next screen of ours.
            if (!session.ended && token == session.shown) session.end(close = false)
        }
    }

    private companion object {
        const val CONFIRM = -2

        // The English word for leaving a question, which works in every language.
        const val CANCEL = "cancel"
        val RED = TextColor(0xFF5555)
        val GREYED = Style(color = TextColor(0xAAAAAA), strikethrough = true)
        val LEGACY = LegacyRenderer()
    }
}
