package co.xenastudios.core.minestom

import co.xenastudios.core.common.text.ClickEvent
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.common.text.Style
import co.xenastudios.core.common.text.TextColor
import net.kyori.adventure.text.TextComponent
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import kotlin.test.Test
import kotlin.test.assertEquals
import net.kyori.adventure.text.Component as AdventureComponent
import net.kyori.adventure.text.event.ClickEvent as AdventureClick

class MinestomTextTest {
    @Test
    fun `a message's words come out without their style, children in order`() {
        assertEquals("hello there", MinestomText.plain(AdventureComponent.text("hello there")))
        val styled = AdventureComponent.text("[", NamedTextColor.GRAY).append(AdventureComponent.text("Admin", NamedTextColor.RED)).append(AdventureComponent.text("] Joiner"))
        assertEquals("[Admin] Joiner", MinestomText.plain(styled))
    }

    @Test
    fun `our components draw to Minestom's Adventure, named colours as named`() {
        val drawn = MinestomRenderer.draw(
            Component(
                "Hi ",
                Style(color = TextColor(0xFF5555), bold = true),
                listOf(Component("there", Style(color = TextColor(0x123456), click = ClickEvent(ClickEvent.Action.RUN_COMMAND, "/xsample")))),
            ),
        ) as TextComponent
        assertEquals("Hi ", drawn.content())
        assertEquals(NamedTextColor.RED, drawn.color())
        assertEquals(TextDecoration.State.TRUE, drawn.decoration(TextDecoration.BOLD))
        val child = drawn.children().single() as TextComponent
        assertEquals("there", child.content())
        assertEquals(0x123456, child.color()?.value())
        assertEquals(AdventureClick.Action.RUN_COMMAND, child.clickEvent()?.action())
        assertEquals("Hi there", MinestomText.plain(drawn))
    }
}
