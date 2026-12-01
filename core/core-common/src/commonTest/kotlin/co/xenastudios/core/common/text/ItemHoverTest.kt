package co.xenastudios.core.common.text

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

class ItemHoverTest {
    @Test
    fun aChildInheritsItsParentsItemUnlessItSetsOne() {
        val sword = ItemHover("minecraft:diamond_sword")
        val stick = ItemHover("minecraft:stick", 3)
        assertSame(sword, Style(item = sword).merge(Style(bold = true)).item)
        assertSame(stick, Style(item = sword).merge(Style(item = stick)).item)
        assertNull(Style.EMPTY.merge(Style(color = TextColor(0xFFFFFF))).item)
    }

    @Test
    fun markupNeverMakesAnItemHover() {
        val drawn = Markup.parse("<hover:show_item:minecraft:diamond_sword>x").render()
        assertEquals("<hover:show_item:minecraft:diamond_sword>x", drawn.plain())
        fun items(c: Component): List<ItemHover> = listOfNotNull(c.style.item) + c.children.flatMap(::items)
        assertEquals(emptyList(), items(drawn))
    }
}
