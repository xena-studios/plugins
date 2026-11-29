package co.xenastudios.core.hytale

import co.xenastudios.core.common.text.ClickEvent
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.common.text.Style
import co.xenastudios.core.common.text.TextRenderer
import com.hypixel.hytale.server.core.Message

/**
 * Draws our [Component]s to Hytale's [Message]: each run of text one raw message with its whole
 * style set on it (colour, bold, italic, underline, strikethrough, and a link for
 * `<click:open_url>`), joined in order. Hytale's text has no obfuscation, hover text or click
 * actions besides links, so those are left out; the words always stay. The underline is set on
 * the message's protocol form, which has it, as `Message` has no setter for it.
 */
public object HytaleRenderer : TextRenderer<Message> {
    override fun draw(component: Component): Message {
        val parts = ArrayList<Message>()
        walk(component, Style.EMPTY, parts)
        return when (parts.size) {
            0 -> Message.raw("")
            1 -> parts[0]
            else -> Message.empty().insertAll(parts)
        }
    }

    private fun walk(component: Component, inherited: Style, out: MutableList<Message>) {
        val style = inherited.merge(component.style)
        if (component.text.isNotEmpty()) out += styled(Message.raw(component.text), style)
        for (child in component.children) walk(child, style, out)
    }

    private fun styled(message: Message, style: Style): Message {
        style.color?.let { message.color(it.hex()) }
        if (style.bold == true) message.bold(true)
        if (style.italic == true) message.italic(true)
        if (style.strikethrough == true) message.strikethrough(true)
        if (style.underlined == true) message.formattedMessage.underlined = true
        style.click?.takeIf { it.action == ClickEvent.Action.OPEN_URL }?.let { message.link(it.value) }
        return message
    }
}
