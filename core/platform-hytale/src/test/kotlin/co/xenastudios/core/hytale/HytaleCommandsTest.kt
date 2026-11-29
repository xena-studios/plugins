package co.xenastudios.core.hytale

import kotlin.test.Test
import kotlin.test.assertEquals

class HytaleCommandsTest {
    @Test
    fun `the dispatcher reads the label and its words, without a slash`() {
        assertEquals("xsample give Nobody 5", HytaleCommands.line("/xsample give Nobody 5"))
        assertEquals("coins", HytaleCommands.line("coins "))
    }

    @Test
    fun `languages are written as Minecraft writes them`() {
        assertEquals("pt_br", HytaleLanguages.locale("pt-BR"))
        assertEquals("en_us", HytaleLanguages.locale("en-US"))
    }
}
