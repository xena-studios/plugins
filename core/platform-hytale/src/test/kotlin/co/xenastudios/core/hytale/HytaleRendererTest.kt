package co.xenastudios.core.hytale

import co.xenastudios.core.common.text.Markup
import com.hypixel.hytale.server.core.Message
import kotlin.test.Test
import kotlin.test.assertEquals

class HytaleRendererTest {
    // Each run of text as Hytale holds it: its words, colour, and whether it's bold.
    private fun runs(message: Message): List<Triple<String?, String?, Boolean?>> {
        val out = ArrayList<Triple<String?, String?, Boolean?>>()
        fun walk(part: Message) {
            if (!part.rawText.isNullOrEmpty()) out += Triple(part.rawText, part.color, part.formattedMessage.bold)
            part.children.forEach(::walk)
        }
        walk(message)
        return out
    }

    @Test
    fun `each run of text gets its whole style, inherited from its parents`() {
        val message = HytaleRenderer.draw(Markup.parse("<red>Hello <bold>there</bold></red> <u>friend</u>").render())
        assertEquals(
            listOf(Triple("Hello ", "#ff5555", null), Triple("there", "#ff5555", true), Triple(" ", null, null), Triple("friend", null, null)),
            runs(message),
        )
        assertEquals(true, message.children.last().formattedMessage.underlined)
    }

    @Test
    fun `plain text is one raw message`() {
        val message = HytaleRenderer.draw(Markup.parse("Only players can use this command.").render())
        assertEquals("Only players can use this command.", message.rawText)
    }
}
