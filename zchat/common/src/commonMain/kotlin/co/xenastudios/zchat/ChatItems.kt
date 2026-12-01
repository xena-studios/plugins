package co.xenastudios.zchat

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.concurrentMap
import co.xenastudios.core.common.config.Config
import co.xenastudios.core.common.locked
import co.xenastudios.core.common.menu.Click
import co.xenastudios.core.common.menu.Icon
import co.xenastudios.core.common.menu.Menu
import co.xenastudios.core.common.menu.MenuHandler
import co.xenastudios.core.common.menu.MenuStack
import co.xenastudios.core.common.menu.MenuView
import co.xenastudios.core.common.text.ClickEvent
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.common.text.ItemHover
import co.xenastudios.core.common.text.Markup
import co.xenastudios.core.common.text.Placeholder
import co.xenastudios.core.common.text.Style
import co.xenastudios.core.common.text.Theme
import co.xenastudios.zchat.api.event.ChatItemEvent
import co.xenastudios.zchat.api.event.ChatItemKind
import co.xenastudios.zchat.config.ZChatConfig
import kotlin.concurrent.Volatile
import kotlin.math.ceil

/**
 * The item a player holds, as their platform's adapter reads it for `[item]`: on the thread chat
 * arrived on, a copy that nothing changes after.
 */
public class HeldItem(
    /** Its namespaced id (`minecraft:diamond_sword`), or empty where the platform has none (Bukkit before 1.13). */
    public val id: String,
    /** Its type's name, as the server names it (`Diamond Sword`); from [id] if the adapter has nothing better. */
    public val typeName: String,
    /** How many. */
    public val amount: Int,
    /** The name it was given (an anvil's, a plugin's), with its colours; `null` if it has none. */
    public val customName: Component?,
    /** The platform's own item, for its hover: a copy. */
    public val native: Any?,
) {
    public companion object {
        /** `minecraft:diamond_sword` (or `DIAMOND_SWORD`) as `Diamond Sword`. */
        public fun nameOf(id: String): String =
            id.substringAfter(':').lowercase().split('_').filter { it.isNotEmpty() }.joinToString(" ") { word ->
                word.replaceFirstChar { it.uppercaseChar() }
            }
    }
}

/**
 * `[item]`, `[inv]` and `[ender]` in chat (`chat-items`). Made the first time a message has a
 * `[`, so a server whose players never write one loads none of it.
 *
 * `[item]` becomes the held item's name (its own, through the filter, or its type's) with its
 * tooltip on hover. `[inv]` and `[ender]` become a link (`/zchat view <id>`) to a view of what
 * the player carried when they wrote it: read on their own thread just after, kept for
 * `chat-items.seconds`, and opened as a menu nobody can take from. The views are a small map
 * by number, swept as new ones are made, so they never grow past what a few minutes of chat
 * leave.
 */
internal class ChatItems(private val plugin: ZChatPlugin) {

    /** The settings, compiled from one config snapshot. */
    class Settings(config: Config, theme: Theme) {
        val enabled: Boolean = config[ZChatConfig.chatItems.enabled]
        val cooldownMillis: Long = config[ZChatConfig.chatItems.cooldown] * 1000L
        val viewMillis: Long = config[ZChatConfig.chatItems.seconds] * 1000L
        val item: Tag = tag(ChatItemKind.ITEM, config[ZChatConfig.chatItems.item.tags], config[ZChatConfig.chatItems.item.format], config[ZChatConfig.chatItems.item.permission], theme)
        val itemMany: Markup = Markup.parse(config[ZChatConfig.chatItems.item.formatMany!!], theme.tags)
        val inventory: Tag = with(ZChatConfig.chatItems.inventory) { tag(ChatItemKind.INVENTORY, config[tags], config[format], config[permission], theme) }
        val enderchest: Tag = with(ZChatConfig.chatItems.enderchest) { tag(ChatItemKind.ENDER_CHEST, config[tags], config[format], config[permission], theme) }

        private fun tag(kind: ChatItemKind, tags: List<String>, format: String, permission: String, theme: Theme): Tag {
            val written = tags.map { it.trim() }.filter { it.isNotEmpty() }
            val pattern = if (written.isEmpty()) null else Regex(written.joinToString("|") { Regex.escape(it) }, RegexOption.IGNORE_CASE)
            return Tag(kind, pattern, Markup.parse(format, theme.tags), permission)
        }
    }

    class Tag(val kind: ChatItemKind, val pattern: Regex?, val format: Markup, val permission: String)

    private class View(val owner: String, val ender: Boolean, val expires: Long) {
        @Volatile
        var icons: List<Icon?>? = null
    }

    private val views = concurrentMap<Int, View>()
    private val lock = Any()
    private var next = 0
    private val lastUsed = concurrentMap<PlayerRef, Long>()

    @Volatile
    private var settings: Pair<ZChatPlugin.Compiled, Settings>? = null

    private fun settings(): Settings {
        val compiled = plugin.compiled
        settings?.let { (from, s) -> if (from === compiled) return s }
        return Settings(compiled.config, compiled.theme).also { settings = compiled to it }
    }

    /**
     * [message] with [sender]'s tags replaced by what they show, or [message] itself when it has
     * none they may use. On the thread chat arrived on.
     */
    fun apply(sender: PlayerRef, name: String, message: Component, plain: String): Component {
        val settings = settings()
        if (!settings.enabled) return message
        val server = plugin.server
        if (server.otherChatItems != null) return message
        val found = ArrayList<Tag>(3)
        for (tag in listOf(settings.item, settings.inventory, settings.enderchest)) {
            val pattern = tag.pattern ?: continue
            if (!pattern.containsMatchIn(plain)) continue
            if (tag.kind != ChatItemKind.ITEM && server.menus == null) continue
            if (tag.permission.isNotEmpty() && !server.has(sender, tag.permission)) continue
            found += tag
        }
        if (found.isEmpty()) return message
        val now = plugin.millis()
        if (settings.cooldownMillis > 0 && !server.has(sender, ZChatPermissions.BYPASS_CHAT_ITEMS)) {
            val last = lastUsed[sender]
            if (last != null && now - last < settings.cooldownMillis) {
                plugin.tell(sender, ZChatMessages.chatItemsCooldown, "seconds" to ceil((last + settings.cooldownMillis - now) / 1000.0).toLong())
                return message
            }
        }
        var out = message
        var used = false
        for (tag in found) {
            val shown = when (tag.kind) {
                ChatItemKind.ITEM -> item(sender, settings) ?: continue
                else -> view(sender, name, tag, settings) ?: continue
            }
            out = ChatText.replace(out, tag.pattern!!) { shown }
            used = true
        }
        if (used) lastUsed[sender] = now
        return out
    }

    /** [player] left: their cooldown goes. Their views stay until they expire, for whoever clicks. */
    fun quit(player: PlayerRef) {
        lastUsed.remove(player)
    }

    private fun item(sender: PlayerRef, settings: Settings): Component? {
        val held = try {
            plugin.server.heldItem(sender)
        } catch (e: Exception) {
            plugin.log.warn("Couldn't read the item ${plugin.state.name(sender) ?: sender} holds: $e")
            null
        } ?: return null
        if (!allowed(sender, ChatItemKind.ITEM, held.id)) return null
        val name = name(sender, held)
        val markup = if (held.amount > 1) settings.itemMany else settings.item.format
        val drawn = markup.render("item" to Placeholder.component(name), "amount" to Placeholder.text(held.amount.toString()))
        val hover = ItemHover(held.id, held.amount, held.native, fallback = name)
        return Component(children = listOf(drawn), style = Style(item = hover))
    }

    // The item's own name through the filter (words and advertising): censored as a message
    // would be, or its type's name if the filter would block it.
    private fun name(sender: PlayerRef, held: HeldItem): Component {
        val type = Component.text(held.typeName.ifEmpty { HeldItem.nameOf(held.id) })
        val custom = held.customName ?: return type
        val plain = custom.plain()
        if (plain.isBlank()) return type
        val checked = plugin.checkName(sender, plain) ?: return type
        return if (checked == plain) ChatText.inert(custom) else Component.text(checked)
    }

    private fun view(sender: PlayerRef, name: String, tag: Tag, settings: Settings): Component? {
        val ender = tag.kind == ChatItemKind.ENDER_CHEST
        if (!allowed(sender, tag.kind, "")) return null
        val now = plugin.millis()
        val view = View(name, ender, now + settings.viewMillis)
        val id = locked(lock) {
            next = (next + 1) and 0x7FFFFFFF
            next
        }
        sweep(now)
        views[id] = view
        // What they carry, read on their own thread, where their inventory may be touched.
        plugin.onPlayer(sender) {
            view.icons = try {
                plugin.server.inventory(sender, ender)?.let { icons(it, ender) }
            } catch (e: Exception) {
                plugin.log.warn("Couldn't read $name's ${if (ender) "ender chest" else "inventory"}: $e")
                null
            }
        }
        val drawn = tag.format.render("player" to Placeholder.text(name))
        return Component(children = listOf(drawn), style = Style(click = ClickEvent(ClickEvent.Action.RUN_COMMAND, "/zchat view $id")))
    }

    private fun allowed(sender: PlayerRef, kind: ChatItemKind, item: String): Boolean {
        val bus = plugin.bus
        if (!bus.hasListeners(ChatItemEvent.TYPE)) return true
        return !bus.fire(ChatItemEvent.TYPE, ChatItemEvent(sender, kind, item)).isCancelled
    }

    private fun sweep(now: Long) {
        if (views.size < SWEEP_AT) return
        views.entries.removeAll { it.value.expires <= now }
        // Still too many (a flood within chat-items.seconds): the oldest go.
        if (views.size >= MAX_VIEWS) views.keys.sorted().take(views.size - MAX_VIEWS + 1).forEach(views::remove)
    }

    /**
     * `/zchat view <id>`: opens the view for [viewer], or tells them it has gone. On their
     * thread.
     */
    fun open(viewer: PlayerRef, id: Int) {
        val view = views[id]?.takeIf { it.expires > plugin.millis() }
        val icons = view?.icons
        val menus = plugin.server.menus
        if (view == null || icons == null || menus == null) {
            plugin.tell(viewer, ZChatMessages.chatItemsExpired)
            return
        }
        val title = plugin.texts.render(viewer, if (view.ender) ZChatMessages.chatItemsEnderchestTitle else ZChatMessages.chatItemsInventoryTitle, "player" to view.owner)
            ?: Component.text(view.owner)
        menus.open(viewer, Menu(title, icons.size / 9, icons, ReadOnly))
    }

    /** A view's menu: every click is refused, as a menu's always are; nothing to do. */
    private object ReadOnly : MenuHandler {
        override fun click(viewer: PlayerRef, view: MenuView, slot: Int, click: Click) {}
    }

    /**
     * Each slot's item, laid out as the game's own inventory screen: the 27 inside, the hotbar
     * under them, then armour (head to feet) and the off hand. An ender chest is its 27 as they are.
     */
    private fun icons(stacks: List<MenuStack?>, ender: Boolean): List<Icon?> {
        val menus = plugin.server.menus
        fun icon(slot: Int): Icon? {
            val stack = stacks.getOrNull(slot) ?: return null
            if (stack.amount <= 0 || stack.item.isEmpty() || stack.item.endsWith(":air")) return null
            return Icon(stack.item, stack.amount.coerceIn(1, 64), data = menus?.data(stack.native))
        }
        if (ender) return List(27) { icon(it) }
        val out = ArrayList<Icon?>(45)
        for (slot in 9 until 36) out += icon(slot)
        for (slot in 0 until 9) out += icon(slot)
        for (slot in listOf(39, 38, 37, 36)) out += icon(slot)
        out += null
        out += icon(40)
        repeat(3) { out += null }
        return out
    }

    companion object {
        private const val SWEEP_AT = 64
        private const val MAX_VIEWS = 1024

        /** Whether [plain] might have a tag, so the class need not load for a message without one. */
        fun mayHave(plain: String): Boolean = '[' in plain

        /** The view number in `/zchat view <id>`, or `null`. */
        fun id(text: String): Int? = text.trim().toIntOrNull()?.takeIf { it > 0 }
    }
}
