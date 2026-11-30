package co.xenastudios.core.common.menu

import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.pendingOf
import co.xenastudios.core.common.i18n.MessageKey
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.common.text.Placeholder

/*
 * A flow (decisions/2026-11-30-menu-flows.md): the screens of "pick a player, pick what to give
 * them, how long, why, confirm", as xBans' /punish and xPerms' /grant both are. A flow is a list
 * of steps, each a pick from a list (a chest menu, or a Bedrock form) or a question answered in
 * chat, then a confirm screen listing everything picked. [Flows] runs one for a player: Back and
 * Cancel on every screen, the picks so far at the top, pages and search where a list is long.
 *
 * A flow has no rules of its own. What it picks is handed to [Flow.confirm], which goes through
 * the plugin's own change path (the one its command uses), and that checks everything again: the
 * target may have left, the staff member's permission or limit may have changed. A choice can be
 * shown greyed out with why ([Choice.refused]), which only saves a click: the confirm decides.
 */

/** What a step picks, by name: the key to read it back from [Picks]. */
public class FlowKey<T : Any>(public val name: String) {
    /** [value] picked for this key, shown in the summary as [label]: a preset for [Flows.start]. */
    public fun picked(value: T, label: Component): Picked<T> = Picked(this, value, label)

    override fun toString(): String = name
}

/** One pick: its [key], the [value] and how the summary shows it. */
public class Picked<T : Any>(public val key: FlowKey<T>, public val value: T, public val label: Component)

/** What's picked so far in a flow, by key. Read on the viewer's thread. */
public class Picks(vararg presets: Picked<*>) {
    private val values = LinkedHashMap<FlowKey<*>, Picked<*>>()

    init {
        for (preset in presets) values[preset.key] = preset
    }

    /** What [key]'s step picked, or `null` if it hasn't (yet, or it was skipped). */
    @Suppress("UNCHECKED_CAST")
    public operator fun <T : Any> get(key: FlowKey<T>): T? = values[key]?.value as T?

    /** How [key]'s pick is shown. */
    public fun label(key: FlowKey<*>): Component? = values[key]?.label

    /** Whether [key]'s step has picked. */
    public operator fun contains(key: FlowKey<*>): Boolean = key in values

    /** Every key picked, in the order they were. */
    public val keys: Set<FlowKey<*>> get() = values.keys

    internal fun put(picked: Picked<*>) {
        values[picked.key] = picked
    }

    internal fun remove(key: FlowKey<*>) {
        values.remove(key)
    }

    internal fun copy(): Picks = Picks(*values.values.toTypedArray())
}

/** Who a flow's screen is for and what's picked: what a step's options and the confirm are worked out from. */
public class FlowContext internal constructor(
    /** The player the flow is for. */
    public val viewer: PlayerRef,
    /** What's picked so far. */
    public val picks: Picks,
    private val kit: FlowKit,
) {
    /** [message] in the viewer's language. */
    public fun line(message: MessageKey, placeholders: Map<String, Placeholder> = emptyMap()): Component = kit.text.line(viewer, message, placeholders)

    /** [message] in the viewer's language, with [placeholders]. */
    public fun line(message: MessageKey, vararg placeholders: Pair<String, Placeholder>): Component = line(message, placeholders.toMap())
}

/**
 * One entry of a list: a step's option, or a row of a list screen ([ListScreen]). It shows as
 * [icon] (a Bedrock form shows [label]), a search finds it by [words], and clicking it picks
 * [value]. With [refused], it's greyed out with that reason under it, and clicking it only says
 * why. With [action], clicking it runs that instead (another menu: a player's history). With
 * neither a value nor an action, it's only shown.
 */
public class Choice<out T : Any>(
    public val value: T?,
    public val icon: Icon,
    public val label: Component = icon.name ?: Component.text(icon.item),
    public val words: String = label.plain(),
    public val refused: Component? = null,
    public val action: ((FlowContext) -> Unit)? = null,
) {
    /** Whether clicking it does something: it has a value or an action. */
    public val clickable: Boolean get() = value != null || action != null

    /** The same choice, greyed out with [reason]; `null` leaves it as it is. */
    public fun refusing(reason: Component?): Choice<T> = if (reason == null) this else Choice(value, icon, label, words, reason, action)

    public companion object {
        /** An icon that's only shown: a player's record, a note. */
        public fun shown(icon: Icon): Choice<Nothing> = Choice(null, icon)

        /** An icon that runs [action] when clicked: another menu. */
        public fun action(icon: Icon, label: Component = icon.name ?: Component.text(icon.item), action: (FlowContext) -> Unit): Choice<Nothing> =
            Choice(null, icon, label, action = action)
    }
}

/** What a typed answer ([Typed]) reads as. */
public sealed class Parsed<out T : Any> {
    /** It's [value], shown in the summary as [label]. */
    public class Ok<T : Any>(public val value: T, public val label: Component) : Parsed<T>()

    /** It can't be used, for [reason], which the player is told. */
    public class Refused(public val reason: Component) : Parsed<Nothing>()
}

/**
 * A step's answer typed in chat (a Bedrock form's text field): [question] is sent first (with
 * the core's hint to type `cancel`), and [parse] reads the line.
 */
public class Typed<T : Any>(
    public val question: MessageKey,
    /** What a Bedrock form's text field shows while it's empty. */
    public val placeholder: String = "",
    public val parse: (FlowContext, String) -> Pending<Parsed<T>>,
)

/** One step of a [Flow]: what it picks ([key]), and its [name] (the screen's title, and its line in the summary). */
public sealed class Step<T : Any>(
    public val key: FlowKey<T>,
    public val name: (FlowContext) -> Component,
    /** Whether to skip it, given what's picked: a kick has no duration. */
    public val skip: (Picks) -> Boolean,
)

/**
 * Pick one of [options], worked out for the viewer when the step is shown (maybe from the
 * database, so a [Pending]). With [typed], an answer can be typed instead (a name, a duration,
 * a reason). [searchable] adds the search control. [slider] shows the options as a slider on
 * a Bedrock form with a text field (durations), rather than a dropdown.
 */
public class PickStep<T : Any>(
    key: FlowKey<T>,
    name: (FlowContext) -> Component,
    public val options: (FlowContext) -> Pending<List<Choice<T>>>,
    public val typed: Typed<T>? = null,
    public val searchable: Boolean = false,
    public val slider: Boolean = false,
    skip: (Picks) -> Boolean = { false },
) : Step<T>(key, name, skip)

/** A question answered in chat (a Bedrock form's text field), with no list. */
public class AskStep<T : Any>(
    key: FlowKey<T>,
    name: (FlowContext) -> Component,
    public val typed: Typed<T>,
    skip: (Picks) -> Boolean = { false },
) : Step<T>(key, name, skip)

/**
 * A flow: its [steps], then a confirm screen. [title] is its summary's name ("Punish Steve").
 * [command] is the command that does the same, which a player is told to use where there are no
 * menus (a proxy). [confirm] applies what's picked through the plugin's own change path and
 * settles with `null` once it's done (the flow closes; that path sends its own messages), or with
 * why it was refused (the confirm screen stays, saying so).
 */
public class Flow(
    public val title: (FlowContext) -> Component,
    public val steps: List<Step<*>>,
    public val command: String,
    public val confirm: (FlowContext) -> Pending<Component?>,
) {
    init {
        require(steps.map { it.key }.toSet().size == steps.size) { "each step of a flow picks its own key" }
    }

    public companion object {
        /** Builds a flow: `Flow.build("/punish <player>", { … }) { pick(…); ask(…); confirm { … } }`. */
        public fun build(command: String, title: (FlowContext) -> Component, steps: FlowBuilder.() -> Unit): Flow {
            val builder = FlowBuilder()
            builder.steps()
            return Flow(title, builder.steps.toList(), command, checkNotNull(builder.confirmed) { "a flow needs a confirm { }" })
        }
    }
}

/** Builds a [Flow]'s steps, in order. */
public class FlowBuilder internal constructor() {
    internal val steps = ArrayList<Step<*>>()
    internal var confirmed: ((FlowContext) -> Pending<Component?>)? = null

    /** Adds [step]: one of [Steps]' (a player, a duration, a reason), or a plugin's own. */
    public fun step(step: Step<*>) {
        steps += step
    }

    /** A pick from a list: see [PickStep]. */
    public fun <T : Any> pick(
        key: FlowKey<T>,
        name: (FlowContext) -> Component,
        typed: Typed<T>? = null,
        searchable: Boolean = false,
        slider: Boolean = false,
        skip: (Picks) -> Boolean = { false },
        options: (FlowContext) -> Pending<List<Choice<T>>>,
    ) {
        steps += PickStep(key, name, options, typed, searchable, slider, skip)
    }

    /** A pick from a list known at once. */
    public fun <T : Any> choose(
        key: FlowKey<T>,
        name: (FlowContext) -> Component,
        skip: (Picks) -> Boolean = { false },
        options: (FlowContext) -> List<Choice<T>>,
    ) {
        steps += PickStep(key, name, { pendingOf(options(it)) }, skip = skip)
    }

    /** A question answered in chat: see [AskStep]. */
    public fun <T : Any> ask(key: FlowKey<T>, name: (FlowContext) -> Component, typed: Typed<T>, skip: (Picks) -> Boolean = { false }) {
        steps += AskStep(key, name, typed, skip)
    }

    /** What confirming does: see [Flow.confirm]. */
    public fun confirm(apply: (FlowContext) -> Pending<Component?>) {
        confirmed = apply
    }
}
