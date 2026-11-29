package co.xenastudios.core.minestom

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
import net.minestom.server.MinecraftServer
import net.minestom.server.entity.Player
import net.minestom.server.event.EventNode
import net.minestom.server.event.player.PlayerChatEvent
import net.minestom.server.event.player.PlayerDisconnectEvent
import net.minestom.server.event.trait.PlayerEvent
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import net.kyori.adventure.text.Component as AdventureComponent

/**
 * Chat on Minestom, for one plugin (DECISIONS.md, "The chat bridge"), through its cancellable
 * `PlayerChatEvent`. Minestom's chat is never signed: it sends each recipient the event's
 * formatted line (`<name> message`) as a system message.
 *
 * - **Nothing changed:** Minestom sends it as it would.
 * - **Stopped:** the event is cancelled; nothing is sent.
 * - **A new message, other recipients or a rendering:** the event is cancelled and the bridge
 *   sends the line itself, to each recipient, drawn once per group of viewers ([ChatDrawing]),
 *   and to the console. Without a rendering the line is Minecraft's `<name> message`.
 *
 * Where it sits among other plugins is an event node of its own at [priority] (Minestom runs a
 * lower priority first, as Bukkit runs LOWEST first): LOWEST is -200, MONITOR 200. Closing the
 * bridge takes the node away.
 */
public class MinestomChat internal constructor(
    private val platform: MinestomPlatform,
    priority: EventPriority,
    log: Log,
) : ChatBridge(priority, log) {

    private val refs = MinestomChatRefs()

    private val node: EventNode<PlayerEvent> = EventNode.type("${platform.id}:chat", net.minestom.server.event.EventFilter.PLAYER).setPriority(order(priority))

    init {
        node.addListener(PlayerChatEvent::class.java) { event -> heard(event) }
        node.addListener(PlayerDisconnectEvent::class.java) { event -> refs.forget(event.player.uuid) }
        MinecraftServer.getGlobalEventHandler().addChild(node)
    }

    private fun heard(event: PlayerChatEvent) {
        if (!heard() || event.isCancelled) return
        val sender = event.player
        val recipients = MinestomRecipients(recipientsOf(event), refs)
        val chat = fire(ChatEvent(refs.of(sender), sender.username, event.rawMessage, recipients, async = !onServerThread()))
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

    private fun deliver(sender: Player, chat: ChatEvent, recipients: MinestomRecipients) {
        val console = MinecraftServer.getCommandManager().consoleSender
        val rendering = chat.rendering
        if (rendering != null) {
            try {
                val drawing = ChatDrawing(chat, rendering, MinestomRenderer)
                for (player in recipients.players) player.sendMessage(drawing.of(refs.of(player)))
                console.sendMessage(drawing.of(null))
                return
            } catch (e: Throwable) {
                renderingFailed(e)
            }
        }
        val line = AdventureComponent.text("<${sender.username}> ${chat.message}")
        for (player in recipients.players) player.sendMessage(line)
        console.sendMessage(line)
    }

    override fun unregister() {
        MinecraftServer.getGlobalEventHandler().removeChild(node)
        refs.clear()
    }

    internal companion object {
        /** Minestom's node priority for [priority]: lower runs first. */
        fun order(priority: EventPriority): Int = when (priority) {
            EventPriority.LOWEST -> -200
            EventPriority.LOW -> -100
            EventPriority.NORMAL -> 0
            EventPriority.HIGH -> 100
            EventPriority.HIGHEST -> 150
            EventPriority.MONITOR -> 200
        }

        // PlayerChatEvent.getRecipients() returns a Collection on the 1.21.11 builds and a List on
        // 26.x: found once by name, so one jar calls the one the server has.
        private val recipients: MethodHandle = PlayerChatEvent::class.java.methods
            .first { it.name == "getRecipients" && it.parameterCount == 0 }
            .let(MethodHandles.publicLookup()::unreflect)

        @Suppress("UNCHECKED_CAST")
        fun recipientsOf(event: PlayerChatEvent): Collection<Player> = recipients.invoke(event) as Collection<Player>
    }
}

/** One [PlayerRef] per online player, so chat names recipients without making one each message. */
internal class MinestomChatRefs {
    private val refs = ConcurrentHashMap<UUID, PlayerRef>()

    fun of(player: Player): PlayerRef = refs.computeIfAbsent(player.uuid, MAKE)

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

/** Who sees a chat message on Minestom: the event's recipients, in a list of the bridge's own. */
internal class MinestomRecipients(from: Collection<Player>, private val refs: MinestomChatRefs) : ChatRecipients {
    val players: ArrayList<Player> = ArrayList(from)

    override var changed: Boolean = false
        private set

    override val size: Int get() = players.size

    override fun contains(player: PlayerRef): Boolean = index(player) >= 0

    override fun add(player: PlayerRef): Boolean {
        if (contains(player)) return false
        val online = onlinePlayer(player) ?: return false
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
