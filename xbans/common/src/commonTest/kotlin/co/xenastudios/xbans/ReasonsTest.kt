package co.xenastudios.xbans

import co.xenastudios.core.common.text.Component
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReasonsTest {
    @Test
    fun typedCodesAndTagsAreTakenOut() {
        assertEquals("hacking", Reasons.clean("&chacking", false))
        assertEquals("hacking", Reasons.clean("§c§lhacking", false))
        assertEquals("hacking", Reasons.clean("<red>hacking</red>", false))
        assertEquals("hacking", Reasons.clean("&#B48CFFhacking", false))
        assertEquals("hacking", Reasons.clean("&x&B&4&8&C&F&Fhacking", false))
        assertEquals("click me", Reasons.clean("<click:run_command:'/op Steve'>click me</click>", false))
        assertEquals("a < b and <3", Reasons.clean("a < b and <3", false), "what isn't a tag stays")
        assertNull(Reasons.clean("&c", false), "nothing left: the default reason")
        assertNull(Reasons.clean(null, false))
    }

    @Test
    fun whatsLeftCantBecomeATag() {
        // `\<red>` shows as `<red>`: saved as that, it would be a tag; taken out again instead.
        val saved = Reasons.clean("\\<red>hacking", false)!!
        assertEquals(saved, plain(Reasons.shown(saved)))
        assertEquals("hacking", saved)
    }

    @Test
    fun withColourLegacyCodesBecomeTags() {
        assertEquals("<red>hacking", Reasons.clean("&chacking", true))
        assertEquals("<red><bold>bad<reset><green>ok", Reasons.clean("&c&lbad&aok", true))
        assertEquals("<#B48CFF>x", Reasons.clean("&#B48CFFx", true))
        assertEquals("<#B48CFF>x", Reasons.clean("&x&B&4&8&C&F&Fx", true))
        assertEquals("<gold>kept", Reasons.clean("<gold>kept", true))
        assertEquals("hacking", plain(Reasons.shown("<red>hacking")))
        assertTrue(Reasons.shown("<red>hacking") is Component)
        assertEquals("plain", Reasons.shown("plain"))
    }

    private fun plain(shown: Any) = (shown as? Component)?.plain() ?: shown.toString()
}
