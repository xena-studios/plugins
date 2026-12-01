package co.xenastudios.zchat.bukkit

import co.xenastudios.core.bukkit.BukkitPlatform
import co.xenastudios.core.common.menu.MenuStack
import co.xenastudios.core.common.menu.Menus
import co.xenastudios.zchat.ChatText
import co.xenastudios.zchat.HeldItem
import co.xenastudios.zchat.bukkit.modern.itemId
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack

/**
 * What `[item]`, `[inv]` and `[ender]` read on Bukkit, and the menus their views open in: made on
 * the first tag ([BukkitChatServer]), never as zChat starts.
 */
internal class BukkitChatItems(private val platform: BukkitPlatform, private val itemIds: Boolean) {

    val menus: Menus get() = platform.menus

    // Read on the chat thread, as Bukkit's [item] plugins do: a copy of the stack, which nothing changes after.
    fun held(player: Player): HeldItem? {
        @Suppress("DEPRECATION")
        val stack = player.itemInHand ?: return null
        if (stack.type == Material.AIR || stack.amount <= 0) return null
        val copy = stack.clone()
        val meta = if (copy.hasItemMeta()) copy.itemMeta else null
        val custom = if (meta != null && meta.hasDisplayName()) ChatText.legacy(meta.displayName) else null
        return HeldItem(if (itemIds) itemId(copy.type) else "", HeldItem.nameOf(copy.type.name), copy.amount, custom, copy)
    }

    // 1.9 on, a player's contents are the game's 41 slots in its own order; 1.8's are the 36, its armour apart.
    fun inventory(player: Player, ender: Boolean): List<MenuStack?> {
        val contents: Array<ItemStack?> = if (ender) {
            player.enderChest.contents
        } else {
            val inventory = player.inventory
            val all = inventory.contents
            if (all.size >= 41) all else Array(41) { slot -> if (slot < all.size) all[slot] else if (slot in 36..39) inventory.armorContents.getOrNull(slot - 36) else null }
        }
        return contents.map { stack ->
            if (stack == null || stack.type == Material.AIR || stack.amount <= 0) null
            else MenuStack(if (itemIds) itemId(stack.type) else stack.type.name, stack.amount, stack.clone())
        }
    }
}
