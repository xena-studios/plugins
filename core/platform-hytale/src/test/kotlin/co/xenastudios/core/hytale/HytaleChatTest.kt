package co.xenastudios.core.hytale

import co.xenastudios.core.api.event.EventPriority
import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.core.common.chat.ChatRendering
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.testing.RecordingLog
import com.hypixel.hytale.component.Holder
import com.hypixel.hytale.server.core.Message
import com.hypixel.hytale.server.core.io.PacketHandler
import com.hypixel.hytale.server.core.modules.entity.player.ChunkTracker
import com.hypixel.hytale.server.core.event.events.player.PlayerChatEvent
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import com.hypixel.hytale.server.core.universe.PlayerRef as HytalePlayer

/** The chat bridge's say over Hytale's `PlayerChatEvent`, with players no connection stands behind. */
class HytaleChatTest {
    private val alex = player("Alex")
    private val sam = player("Sam")
    private val sent = mutableListOf<String>()
    private var closed = false

    private val chat = HytaleChat(
        EventPriority.NORMAL, RecordingLog(),
        object : HytaleChat.Sink {
            override fun player(player: HytalePlayer, line: Message) {
                sent += "${player.username}: ${plain(line)}"
            }

            override fun console(line: Message) {
                sent += "console: ${plain(line)}"
            }
        },
        subscribe = { AutoCloseable { closed = true } },
    )

    private fun event(message: String = "hi") = PlayerChatEvent(alex, listOf(alex, sam), message)

    @Test
    fun `a message nobody listens to is Hytale's to send`() {
        val event = event()
        chat.heard(event)
        assertFalse(event.isCancelled)
        assertTrue(sent.isEmpty())
    }

    @Test
    fun `unchanged, it's still Hytale's, and stopped, nothing goes out`() {
        var heard = 0
        val listening = chat.listen { heard++ }
        val event = event()
        chat.heard(event)
        assertEquals(1, heard)
        assertFalse(event.isCancelled)
        listening.cancel()

        chat.listen { it.isCancelled = true }
        val stopped = event()
        chat.heard(stopped)
        assertTrue(stopped.isCancelled)
        assertTrue(sent.isEmpty())
    }

    @Test
    fun `a change is sent by the bridge, to the recipients left and the console`() {
        var after: String? = null
        chat.onSent { after = it.chat.message }
        chat.listen { event ->
            event.message = "hello"
            event.recipients.remove(sam.uuid.toPlayerRef())
        }
        val event = event()
        chat.heard(event)
        assertTrue(event.isCancelled)
        assertEquals(listOf("Alex: ${plain(PlayerChatEvent.DEFAULT_FORMATTER.format(alex, "hello"))}", "console: ${plain(PlayerChatEvent.DEFAULT_FORMATTER.format(alex, "hello"))}"), sent)
        assertEquals("hello", after)
    }

    @Test
    fun `a rendering draws each viewer's line`() {
        chat.listen { event ->
            event.rendering = ChatRendering.same { e -> Component.text("[${e.senderName}] ${e.message}") }
        }
        chat.heard(event())
        assertEquals(listOf("Alex: [Alex] hi", "Sam: [Alex] hi", "console: [Alex] hi"), sent)
    }

    @Test
    fun `closing stops hearing`() {
        chat.close()
        assertTrue(closed)
        val event = event()
        chat.heard(event)
        assertFalse(event.isCancelled)
    }

    @Test
    fun `priorities keep their order`() {
        val orders = EventPriority.entries.map(HytaleChat::order)
        assertEquals(orders.sorted(), orders)
        assertEquals(0, HytaleChat.order(EventPriority.NORMAL).toInt())
    }

    private companion object {
        // No holder, connection or chunk tracker: the constructor only keeps them, and the bridge never asks.
        fun player(name: String): HytalePlayer = HytalePlayer::class.java
            .getConstructor(Holder::class.java, UUID::class.java, String::class.java, String::class.java, PacketHandler::class.java, ChunkTracker::class.java)
            .newInstance(null, UUID.nameUUIDFromBytes(name.toByteArray()), name, "en-US", null, null)

        fun plain(message: Message): String {
            val out = StringBuilder()
            fun walk(part: Message) {
                part.rawText?.let(out::append)
                part.children.forEach(::walk)
            }
            walk(message)
            return out.toString()
        }
    }
}
