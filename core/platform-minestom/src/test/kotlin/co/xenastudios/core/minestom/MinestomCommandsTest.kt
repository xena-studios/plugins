package co.xenastudios.core.minestom

import kotlin.test.Test
import kotlin.test.assertEquals

class MinestomCommandsTest {
    @Test
    fun `the dispatcher reads the line as typed, without the slash`() {
        assertEquals("xsample give Joiner 5", MinestomCommands.line("xsample give Joiner 5"))
        assertEquals("xsample", MinestomCommands.line("/xsample "))
    }

    @Test
    fun `a completion after a space completes the next argument from nothing`() {
        // Minestom appends a NUL to a line that ends in a space, so its parser reaches the argument.
        assertEquals("pay ", MinestomCommands.completionLine("pay \u0000"))
        assertEquals("xsample gi", MinestomCommands.completionLine("xsample gi"))
    }
}
