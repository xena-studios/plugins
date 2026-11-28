package co.xenastudios.core.sponge

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import kotlin.test.Test
import kotlin.test.assertEquals

class SpongeTextTest {
    @Test
    fun `a message's words come out without their style, children in order`() {
        assertEquals("hello there", SpongeText.plain(Component.text("hello there")))
        val styled = Component.text("[", NamedTextColor.GRAY).append(Component.text("Admin", NamedTextColor.RED)).append(Component.text("] Joiner"))
        assertEquals("[Admin] Joiner", SpongeText.plain(styled))
    }
}
