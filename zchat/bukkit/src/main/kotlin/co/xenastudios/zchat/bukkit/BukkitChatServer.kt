package co.xenastudios.zchat.bukkit

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.bukkit.BukkitPlatform
import co.xenastudios.core.bukkit.online
import co.xenastudios.core.bukkit.ref
import co.xenastudios.core.common.command.CommandSource
import co.xenastudios.core.common.config.Sound
import co.xenastudios.core.common.text.Component
import co.xenastudios.zchat.ChatServer
import co.xenastudios.zchat.ChatText
import co.xenastudios.zchat.bukkit.modern.select
import co.xenastudios.zchat.bukkit.modern.itemId
import co.xenastudios.zchat.HeldItem
import co.xenastudios.core.common.menu.MenuStack
import co.xenastudios.core.common.menu.Menus
import org.bukkit.Material
import org.bukkit.inventory.ItemStack
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.server.PluginDisableEvent
import org.bukkit.event.server.PluginEnableEvent
import org.bukkit.plugin.Plugin
import kotlin.concurrent.Volatile

/**
 * What zChat does to players on a Bukkit-family server, 1.8.8 on. Chat arrives on its own threads
 * (async on Paper, Folia and Spigot), and Bukkit's player lookup, permission checks and messages
 * are what 3.x called there too. Picked once at startup: selectors where the server has them for
 * plugins (1.12.2 on, not Folia), PlaceholderAPI while it's enabled.
 */
internal class BukkitChatServer(private val plugin: Plugin, private val platform: BukkitPlatform) : ChatServer, Listener {
    private val bukkit = plugin.server

    // 1.13 on: items have namespaced ids. Before, the hover shows the item's name as text.
    private val itemIds = platform.server.atLeast(1, 13)

    private val selectors = platform.threading != co.xenastudios.core.common.platform.Threading.REGIONS && platform.server.atLeast(1, 12, 2)

    // Read on every chat line, off the main thread, so a flag rather than a plugin-manager lookup.
    @Volatile
    private var papi = bukkit.pluginManager.isPluginEnabled(PAPI)

    private fun player(ref: PlayerRef): Player? = ref.online(bukkit)

    override fun name(player: PlayerRef): String? = player(player)?.name

    @Suppress("DEPRECATION")
    override fun displayName(player: PlayerRef): Component {
        val p = player(player) ?: return Component.EMPTY
        // The legacy display name every version has; a nickname plugin's colours come as § codes.
        return ChatText.legacy(p.displayName)
    }

    override fun has(player: PlayerRef, node: String): Boolean = player(player)?.hasPermission(node) == true

    override fun canSee(viewer: PlayerRef, target: PlayerRef): Boolean {
        val v = player(viewer) ?: return true
        val t = player(target) ?: return true
        return v.canSee(t)
    }

    override fun send(player: PlayerRef, message: Component) {
        player(player)?.let { platform.text.send(it, message) }
    }

    override fun console(message: Component) {
        platform.text.send(bukkit.consoleSender, message)
    }

    override fun playSound(player: PlayerRef, sound: Sound) {
        if (sound.isNone) return
        val p = player(player) ?: return
        p.playSound(p.location, sound.name, sound.volume, sound.pitch)
    }

    override val placeholders: Boolean get() = papi

    override fun placeholder(player: PlayerRef, identifier: String): String? {
        if (!papi) return null
        val p = player(player) ?: return null
        return Papi.value(p, identifier)
    }

    override fun select(source: CommandSource, selector: String): List<PlayerRef>? {
        if (!selectors) return null
        val sender = source.player?.let(::player) ?: bukkit.consoleSender
        return select(sender, selector).map { it.ref }
    }

    override val menus: Menus get() = platform.menus

    @Volatile
    private var interactiveChat = bukkit.pluginManager.isPluginEnabled(INTERACTIVE_CHAT)

    override val otherChatItems: String? get() = if (interactiveChat) INTERACTIVE_CHAT else null

    // Read on the chat thread, as 3.x's [item]-plugins do: a copy of the stack, which nothing changes after.
    override fun heldItem(player: PlayerRef): HeldItem? {
        val p = player(player) ?: return null
        @Suppress("DEPRECATION")
        val stack = p.itemInHand ?: return null
        if (stack.type == Material.AIR || stack.amount <= 0) return null
        val copy = stack.clone()
        val meta = if (copy.hasItemMeta()) copy.itemMeta else null
        val custom = if (meta != null && meta.hasDisplayName()) ChatText.legacy(meta.displayName) else null
        return HeldItem(if (itemIds) itemId(copy.type) else "", HeldItem.nameOf(copy.type.name), copy.amount, custom, copy)
    }

    // 1.9 on, a player's contents are the game's 41 slots in its own order; 1.8's are the 36 and its armour apart.
    override fun inventory(player: PlayerRef, ender: Boolean): List<MenuStack?>? {
        val p = player(player) ?: return null
        val contents: Array<ItemStack?> = if (ender) {
            p.enderChest.contents
        } else {
            val inventory = p.inventory
            val all = inventory.contents
            if (all.size >= 41) all else Array(41) { slot -> if (slot < all.size) all[slot] else if (slot in 36..39) inventory.armorContents.getOrNull(slot - 36) else null }
        }
        return contents.map { stack ->
            if (stack == null || stack.type == Material.AIR || stack.amount <= 0) null
            else MenuStack(if (itemIds) itemId(stack.type) else stack.type.name, stack.amount, stack.clone())
        }
    }

    @EventHandler
    fun onEnable(event: PluginEnableEvent) {
        if (event.plugin.name == PAPI) papi = true
        if (event.plugin.name == INTERACTIVE_CHAT) interactiveChat = true
    }

    @EventHandler
    fun onDisable(event: PluginDisableEvent) {
        if (event.plugin.name == PAPI) papi = false
        if (event.plugin.name == INTERACTIVE_CHAT) interactiveChat = false
    }

    private companion object {
        const val PAPI = "PlaceholderAPI"
        const val INTERACTIVE_CHAT = "InteractiveChat"
    }
}
