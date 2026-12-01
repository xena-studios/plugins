package co.xenastudios.core.common.menu

import co.xenastudios.core.api.PlayerRef

/*
 * Bedrock players' forms (decisions/2026-11-30-menu-flows.md). A Bedrock player behind Geyser
 * sees a Java chest menu as a clumsy grid, so a flow shows them Bedrock's own forms instead,
 * from the same definition: a simple form (buttons) for a pick, a custom form (a dropdown or a
 * slider, and a text field) for a pick that can also be typed, and a modal (two buttons) for the
 * confirm. These are the forms as data; the platform sends them through Floodgate or Geyser
 * (core-jvm's BedrockForms), loaded only when a Bedrock player opens one.
 *
 * Text in a form is a plain string, which may carry the legacy `§` codes Bedrock reads.
 */

/** A form shown to a Bedrock player. */
public sealed class Form {
    /** The form's title. */
    public abstract val title: String
}

/** Buttons under some text: the answer is the button pressed ([FormAnswer.Button]). */
public class SimpleForm(
    override val title: String,
    public val content: String,
    public val buttons: List<String>,
) : Form()

/** Fields to fill in: the answer is each field's value, in order ([FormAnswer.Values]). */
public class CustomForm(
    override val title: String,
    public val elements: List<FormElement>,
) : Form()

/** Text and two buttons: the answer is which ([FormAnswer.Modal]). */
public class ModalForm(
    override val title: String,
    public val content: String,
    public val yes: String,
    public val no: String,
) : Form()

/** One field of a [CustomForm]. */
public sealed class FormElement {
    /** Text alone: its value is `null`. */
    public class Label(public val text: String) : FormElement()

    /** A list to pick one from: its value is the picked option's index. */
    public class Dropdown(public val text: String, public val options: List<String>, public val default: Int = 0) : FormElement()

    /** A slider over [steps], each a label: its value is the picked step's index. */
    public class StepSlider(public val text: String, public val steps: List<String>, public val default: Int = 0) : FormElement()

    /** A slider over numbers: its value is the number (a [Float]). */
    public class Slider(public val text: String, public val min: Float, public val max: Float, public val step: Float, public val default: Float) : FormElement()

    /** A text field: its value is the text, maybe empty. */
    public class Input(public val text: String, public val placeholder: String = "", public val default: String = "") : FormElement()

    /** A switch: its value is a [Boolean]. */
    public class Toggle(public val text: String, public val default: Boolean = false) : FormElement()
}

/** How a Bedrock player answered a form. A closed form isn't an answer: `null` is passed. */
public sealed class FormAnswer {
    /** The [index] of the [SimpleForm]'s button pressed. */
    public class Button(public val index: Int) : FormAnswer()

    /**
     * A [CustomForm]'s [values], one per element in order: `null` for a label, an [Int] for a
     * dropdown or step slider, a [Float] for a slider, a [String] for an input and a [Boolean]
     * for a toggle.
     */
    public class Values(public val values: List<Any?>) : FormAnswer()

    /** A [ModalForm]'s answer: [yes] for its first button. */
    public class Modal(public val yes: Boolean) : FormAnswer()
}

/** Sends [Form]s to Bedrock players: Floodgate's or Geyser's, as [Menus.forms] finds them. */
public interface Forms {
    /** Whether [player] plays on Bedrock, through Geyser. Any thread. */
    public fun isBedrock(player: PlayerRef): Boolean

    /**
     * Shows [form] to [player], and calls [answer] with how they answered it, or `null` if they
     * closed it or the answer couldn't be read, on whatever thread Floodgate or Geyser answers
     * on. `false` if it couldn't be sent, and [answer] is never called.
     */
    public fun send(player: PlayerRef, form: Form, answer: (FormAnswer?) -> Unit): Boolean
}
