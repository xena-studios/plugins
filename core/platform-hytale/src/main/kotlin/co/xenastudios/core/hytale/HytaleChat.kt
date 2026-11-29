package co.xenastudios.core.hytale

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.event.EventPriority
import co.xenastudios.core.api.javaUuid
import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.core.common.chat.ChatBridge
import co.xenastudios.core.common.chat.ChatDrawing
import co.xenastudios.core.common.chat.ChatEvent
import co.xenastudios.core.common.chat.ChatRecipients
import co.xenastudios.core.common.chat.RecipientAction
import co.xenastudios.core.common.chat.RecipientFilter
import co.xenastudios.core.common.platform.Log
import com.hypixel.hytale.event.EventRegistration
import com.hypixel.hytale.server.core.Message
import com.hypixel.hytale.server.core.console.ConsoleSender
import com.hypixel.hytale.server.core.event.events.player.PlayerChatEvent
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import com.hypixel.hytale.server.core.universe.PlayerRef as HytalePlayer

/**
 * Chat on Hytale, for one plugin (DECISIONS.md, "The chat bridge"), through its cancellable,
 * asynchronous `PlayerChatEvent`: Hytale hands it to listeners off every world's thread, then
 * formats the line once, with the sender (`PlayerChatEvent.Formatter`), and sends that same line
 * to each target and the console. Hytale's chat is never signed.
 *
 * - **Nothing changed:** Hytale sends it as it would.
 * - **Stopped:** the event is cancelled; nothing is sent.
 * - **A new message, other recipients or a rendering:** the event is cancelled and the bridge
 *   sends the line itself, to each recipient, drawn once per group of viewers ([ChatDrawing]),
 *   and to the console, since Hytale's formatter draws one line for everyone. Without a
 *   rendering the line is Hytale's own (`PlayerChatEvent.DEFAULT_FORMATTER`).
 *
 * Where it sits among other plugins is Hytale's event priority for [priority] ([order]): Hytale
 * runs the lowest first, as Bukkit runs LOWEST first. Closing the bridge unregisters it.
 */
public class HytaleChat internal constructor(
    priority: EventPriority,
    log: Log,
    /** Where lines the bridge sends itself go: players and the console. */
    private val sink: Sink,
    /** Hears Hytale's chat for this bridge until the handle is closed. */
    subscribe: (HytaleChat) -> AutoCloseable,
) : ChatBridge(priority, log) {

    internal constructor(platform: HytalePlatform, priority: EventPriority, log: Log) : this(priority, log, Sink.SERVER, { chat ->
        val registration: EventRegistration<String, PlayerChatEvent>? =
            platform.bootstrap.eventRegistry.registerAsyncGlobal(order(priority), PlayerChatEvent::class.java) { future ->
                future.thenApply { event ->
                    chat.heard(event)
                    event
                }
            }
        val quits = platform.events.subscribe(PlayerQuitEvent.TYPE) { chat.refs.forget(it.player) }
        AutoCloseable {
            registration?.unregister()
            quits.cancel()
        }
    })

    /** Where the bridge's own lines go; the server's players and console but in tests. */
    internal interface Sink {
        fun player(player: HytalePlayer, line: Message)

        fun console(line: Message)

        companion object {
            val SERVER: Sink = object : Sink {
                override fun player(player: HytalePlayer, line: Message) = player.sendMessage(line)

                override fun console(line: Message) = ConsoleSender.INSTANCE.sendMessage(line)
            }
        }
    }

    internal val refs = HytaleChatRefs()

    private val subscription: AutoCloseable = subscribe(this)

    internal fun heard(event: PlayerChatEvent) {
        if (!heard() || event.isCancelled) return
        val sender = event.sender
        val recipients = HytaleRecipients(event.targets, refs)
        val chat = fire(ChatEvent(refs.of(sender), sender.username, event.content, recipients, async = true))
        if (chat.isCancelled) {
            event.isCancelled = true
            return
        }
        if (!chat.changed) {
            fireSent(chat)
            return
        }
        event.isCancelled = true
        deliver(sender, chat, recipients)
        fireSent(chat)
    }

    private fun deliver(sender: HytalePlayer, chat: ChatEvent, recipients: HytaleRecipients) {
        val rendering = chat.rendering
        if (rendering != null) {
            try {
                val drawing = ChatDrawing(chat, rendering, HytaleRenderer)
                for (player in recipients.players) sink.player(player, drawing.of(refs.of(player)))
                sink.console(drawing.of(null))
                return
            } catch (e: Throwable) {
                renderingFailed(e)
            }
        }
        val line: Message = PlayerChatEvent.DEFAULT_FORMATTER.format(sender, chat.message)
        for (player in recipients.players) sink.player(player, line)
        sink.console(line)
    }

    override fun unregister() {
        subscription.close()
        refs.clear()
    }

    internal companion object {
        /** Hytale's event priority for [priority]: lower runs first, from FIRST (-21844) to LAST (21844). */
        fun order(priority: EventPriority): Short = when (priority) {
            EventPriority.LOWEST -> -21844
            EventPriority.LOW -> -10922
            EventPriority.NORMAL -> 0
            EventPriority.HIGH -> 10922
            EventPriority.HIGHEST -> 16383
            EventPriority.MONITOR -> 21844
        }.toShort()
    }
}

/** One core [PlayerRef] per online player, so chat names recipients without making one each message. */
internal class HytaleChatRefs {
    private val refs = ConcurrentHashMap<UUID, PlayerRef>()

    fun of(player: HytalePlayer): PlayerRef = refs.computeIfAbsent(player.uuid, MAKE)

    fun forget(player: PlayerRef) {
        refs.remove(player.javaUuid)
    }

    fun clear() {
        refs.clear()
    }

    private companion object {
        val MAKE: java.util.function.Function<UUID, PlayerRef> = java.util.function.Function { it.toPlayerRef() }
    }
}

/** Who sees a chat message on Hytale: the event's targets, in a list of the bridge's own. */
internal class HytaleRecipients(from: Collection<HytalePlayer>, private val refs: HytaleChatRefs) : ChatRecipients {
    val players: ArrayList<HytalePlayer> = ArrayList(from)

    override var changed: Boolean = false
        private set

    override val size: Int get() = players.size

    override fun contains(player: PlayerRef): Boolean = index(player) >= 0

    override fun add(player: PlayerRef): Boolean {
        if (contains(player)) return false
        val online = universe()?.player(player) ?: return false
        players += online
        changed = true
        return true
    }

    override fun remove(player: PlayerRef): Boolean {
        val at = index(player)
        if (at < 0) return false
        players.removeAt(at)
        changed = true
        return true
    }

    override fun removeIf(filter: RecipientFilter): Int {
        val before = players.size
        players.removeAll { filter.test(refs.of(it)) }
        val removed = before - players.size
        if (removed > 0) changed = true
        return removed
    }

    override fun forEach(action: RecipientAction) {
        for (player in players) action.accept(refs.of(player))
    }

    private fun index(player: PlayerRef): Int {
        for (i in players.indices) if (refs.of(players[i]) == player) return i
        return -1
    }
}
