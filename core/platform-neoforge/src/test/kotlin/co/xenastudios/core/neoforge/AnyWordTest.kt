package co.xenastudios.core.neoforge

import com.mojang.brigadier.StringReader
import net.minecraft.commands.synchronization.ArgumentTypeInfos
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

// What reaches the client is checked on Fabric (AnyWordTest there), where Minecraft can be
// bootstrapped in a test; NeoForge's needs FML running, so here it's the boots' and clients'.
class AnyWordTest {
    @Test
    fun `a selector is one word, up to the next space`() {
        val reader = StringReader("@a[distance=..10,tag=x] hello there")
        assertEquals("@a[distance=..10,tag=x]", AnyWord.parse(reader))
        assertEquals(' ', reader.peek())
        assertEquals("", AnyWord.parse(StringReader(" ")))
    }

    @Test
    fun `it is listed with Minecraft's argument types`() {
        assertSame(AnyWord, AnyWord.type())
        assertTrue(ArgumentTypeInfos.isClassRecognized(AnyWord::class.java))
    }
}
