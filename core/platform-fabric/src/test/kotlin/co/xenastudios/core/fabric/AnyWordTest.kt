package co.xenastudios.core.fabric

import com.mojang.brigadier.StringReader
import com.mojang.brigadier.arguments.ArgumentType
import com.mojang.brigadier.arguments.StringArgumentType
import io.netty.buffer.Unpooled
import net.minecraft.SharedConstants
import net.minecraft.commands.synchronization.ArgumentTypeInfo
import net.minecraft.commands.synchronization.ArgumentTypeInfos
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.server.Bootstrap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertSame

class AnyWordTest {
    @Test
    fun `a selector is one word, up to the next space`() {
        val reader = StringReader("@a[distance=..10,tag=x] hello there")
        assertEquals("@a[distance=..10,tag=x]", AnyWord.parse(reader))
        assertEquals(' ', reader.peek())
        assertEquals("", AnyWord.parse(StringReader(" ")))
    }

    @Test
    fun `the client is sent Brigadier's word`() {
        // Listed before Minecraft's own types, as when a mod starts.
        assertSame(AnyWord, AnyWord.type())
        SharedConstants.tryDetectVersion()
        Bootstrap.bootStrap()
        // The packet writes the template's info (its id), then what the info writes of it.
        assertEquals(sent(StringArgumentType.word()), sent(AnyWord))
        assertNotEquals(sent(StringArgumentType.word()), sent(StringArgumentType.string()))
    }

    private fun sent(type: ArgumentType<*>): List<Any> {
        val template = ArgumentTypeInfos.unpack(type)
        val buffer = FriendlyByteBuf(Unpooled.buffer())
        @Suppress("UNCHECKED_CAST")
        (template.type() as ArgumentTypeInfo<ArgumentType<*>, ArgumentTypeInfo.Template<ArgumentType<*>>>)
            .serializeToNetwork(template, buffer)
        val bytes = ByteArray(buffer.readableBytes()).also(buffer::readBytes)
        return listOf(template.type(), bytes.toList())
    }
}
