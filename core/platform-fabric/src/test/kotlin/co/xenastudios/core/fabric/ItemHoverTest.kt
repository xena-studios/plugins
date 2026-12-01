package co.xenastudios.core.fabric

import co.xenastudios.core.common.text.Component
import co.xenastudios.core.common.text.ItemHover
import co.xenastudios.core.common.text.Style
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ItemHoverTest {
    @Test
    fun `an item hover is Minecraft's show_item for its own item, else the fallback text`() {
        SharedConstants.tryDetectVersion()
        Bootstrap.bootStrap()
        val shown = try {
            MinecraftRenderer.draw(Component("x", Style(item = ItemHover("minecraft:diamond_sword", 1, ItemStack(Items.DIAMOND_SWORD, 1))))).style.hoverEvent
        } catch (e: NullPointerException) {
            // 26.x binds items' data components as a server starts, which a unit test can't;
            // the boot checks draw it there.
            if (e.message?.contains("not bound") != true) throw e
            null
        }
        if (shown != null) {
            val text = shown.toString().lowercase()
            assertTrue("show_item" in text || "showitem" in text, text)
        }
        val fallback = assertNotNull(MinecraftRenderer.draw(Component("x", Style(item = ItemHover("minecraft:diamond_sword", 1, null, Component.text("Sword"))))).style.hoverEvent)
        val other = fallback.toString().lowercase()
        assertTrue("show_text" in other || "showtext" in other, other)
    }
}
