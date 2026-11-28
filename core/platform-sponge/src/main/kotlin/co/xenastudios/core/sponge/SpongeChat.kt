package co.xenastudios.core.sponge

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.event.EventPriority
import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.core.common.chat.ChatBridge
import co.xenastudios.core.common.chat.ChatDrawing
import co.xenastudios.core.common.chat.ChatEvent
import co.xenastudios.core.common.chat.ChatRecipients
import co.xenastudios.core.common.chat.RecipientAction
import co.xenastudios.core.common.chat.RecipientFilter
import co.xenastudios.core.common.platform.Log
import co.xenastudios.core.jvm.text.AdventureRenderer
import org.spongepowered.api.Server
import org.spongepowered.api.Sponge
import org.spongepowered.api.entity.living.player.server.ServerPlayer
import org.spongepowered.api.event.Cancellable
import org.spongepowered.api.event.Event
import org.spongepowered.api.event.Order
import org.spongepowered.api.event.message.PlayerChatEvent
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import net.kyori.adventure.text.Component as AdventureComponent

/**
 * Chat on Sponge, for one plugin (DECISIONS.md, "The chat bridge"), on every API line: API 8 has
 * one `PlayerChatEvent`; from API 17 that's the parent of `Decorate` and `Submit`, and only
 * `Submit` is the message going out, so the bridge listens to `Submit` where the server has it
 * (found by name, as [SpongeQuits] finds `Leave`) and to `PlayerChatEvent` below. Both are
 * cancellable and carry the message as Adventure text and the player in their cause.
 *
 * - **Nothing changed:** Sponge sends it as it would, signed where the client signed it.
 * - **Stopped:** the event is cancelled; nothing is sent.
 * - **A new message, other recipients or a rendering:** the event is cancelled and the bridge
 *   sends the line itself, to each recipient as a system message, drawn once per group of
 *   viewers ([ChatDrawing]), and to the console: unsigned, so it can't be reported, as a Spigot
 *   server's formatted chat is. Without a rendering the line is Minecraft's `<name> message`.
 *
 * Where it sits among other plugins is Sponge's listener order for [priority] (lowest first, as
 * on Bukkit; [EventPriority.MONITOR] is `POST`). Sponge's listeners stay registered; once closed
 * this one returns at once, as Fabric's does.
 */
public class SpongeChat internal constructor(
    private val platform: SpongePlatform,
    priority: EventPriority,
    log: Log,
) : ChatBridge(priority, log) {

    private val refs = SpongeChatRefs()

    init {
        val order = order(priority)
        val submit = submitEvent
        if (submit != null) platform.listen(submit, order) { event -> heard(event) } else platform.listen(PlayerChatEvent::class.java, order) { event -> heard(event) }
        SpongeQuits.listen(platform) { player -> refs.forget(player.uniqueId()) }
    }

    private fun heard(event: Event) {
        if (!heard()) return
        val cancellable = event as Cancellable
        if (cancellable.isCancelled) return
        val sender = event.cause().first(ServerPlayer::class.java).orElse(null) ?: return
        val server = runningServer() ?: return
        // PlayerChatEvent.message() on API 8, MessageEvent.message() from 17: the same call.
        val text = SpongeText.plain((event as PlayerChatEvent).message())
        val recipients = SpongeRecipients(server, refs)
        val chat = fire(ChatEvent(refs.of(sender), sender.name(), text, recipients, async = !server.onMainThread()))
        if (chat.isCancelled) {
            cancellable.isCancelled = true
            return
        }
        if (!chat.changed) {
            fireSent(chat)
            return
        }
        cancellable.isCancelled = true
        deliver(server, sender, chat, recipients)
        fireSent(chat)
    }

    private fun deliver(server: Server, sender: ServerPlayer, chat: ChatEvent, recipients: SpongeRecipients) {
        val rendering = chat.rendering
        if (rendering != null) {
            try {
                val drawing = ChatDrawing(chat, rendering, AdventureRenderer)
                for (player in recipients.players) player.sendMessage(drawing.of(refs.of(player)))
                Sponge.systemSubject().sendMessage(drawing.of(null))
                return
            } catch (e: Throwable) {
                renderingFailed(e)
            }
        }
        val line = AdventureComponent.text("<${sender.name()}> ${chat.message}")
        for (player in recipients.players) player.sendMessage(line)
        Sponge.systemSubject().sendMessage(line)
    }

    override fun unregister() {
        refs.clear()
    }

    internal companion object {
        /** `PlayerChatEvent.Submit`, from API 17; `null` on older servers. */
        @Suppress("UNCHECKED_CAST")
        val submitEvent: Class<out Event>? = try {
            Class.forName("org.spongepowered.api.event.message.PlayerChatEvent\$Submit", false, SpongeChat::class.java.classLoader) as Class<out Event>
        } catch (_: ClassNotFoundException) {
            null
        }

        fun order(priority: EventPriority): Order = when (priority) {
            EventPriority.LOWEST -> Order.FIRST
            EventPriority.LOW -> Order.EARLY
            EventPriority.NORMAL -> Order.DEFAULT
            EventPriority.HIGH -> Order.LATE
            EventPriority.HIGHEST -> Order.LAST
            EventPriority.MONITOR -> Order.POST
        }
    }
}

/** One [PlayerRef] per online player, so chat names recipients without making one each message. */
internal class SpongeChatRefs {
    private val refs = ConcurrentHashMap<UUID, PlayerRef>()

    fun of(player: ServerPlayer): PlayerRef = refs.computeIfAbsent(player.uniqueId(), MAKE)

    fun forget(player: UUID) {
        refs.remove(player)
    }

    fun clear() {
        refs.clear()
    }

    private companion object {
        val MAKE: java.util.function.Function<UUID, PlayerRef> = java.util.function.Function { it.toPlayerRef() }
    }
}

/** Who sees a chat message on Sponge: every player online, in a list of the bridge's own. */
internal class SpongeRecipients(private val server: Server, private val refs: SpongeChatRefs) : ChatRecipients {
    val players: ArrayList<ServerPlayer> = ArrayList(server.onlinePlayers())

    override var changed: Boolean = false
        private set

    override val size: Int get() = players.size

    override fun contains(player: PlayerRef): Boolean = index(player) >= 0

    override fun add(player: PlayerRef): Boolean {
        if (contains(player)) return false
        val online = server.player(player) ?: return false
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
