package co.xenastudios.zchat.minestom

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.config.Sound
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.minestom.MinestomPlatform
import co.xenastudios.core.minestom.MinestomRenderer
import co.xenastudios.core.minestom.MinestomText
import co.xenastudios.core.minestom.onlinePlayer
import co.xenastudios.zchat.ChatServer
import co.xenastudios.zchat.HeldItem
import net.minestom.server.component.DataComponents
import net.kyori.adventure.key.Key
import net.kyori.adventure.sound.Sound as AdventureSound

/**
 * What zChat does to players on a Minestom server. Minestom has no vanish of its own, so who may
 * see whom is zChat's API's alone (a vanish plugin registers through it), and there's no
 * placeholder plugin, so `%placeholders%` show nothing, as on Fabric and Sponge. A display name
 * is the one the server's program set (`Player.setDisplayName`), else the player's name.
 */
internal class MinestomChatServer(private val platform: MinestomPlatform) : ChatServer {
    override fun name(player: PlayerRef): String? = onlinePlayer(player)?.username

    override fun displayName(player: PlayerRef): Component {
        val p = onlinePlayer(player) ?: return Component.text("")
        return Component.text(p.displayName?.let(MinestomText::plain)?.takeIf { it.isNotEmpty() } ?: p.username)
    }

    override fun has(player: PlayerRef, node: String): Boolean = onlinePlayer(player)?.let { platform.permissions.has(it, node) } == true

    override fun canSee(viewer: PlayerRef, target: PlayerRef): Boolean = true

    override fun send(player: PlayerRef, message: Component) {
        platform.delivery.deliver(player, MinestomRenderer.draw(message))
    }

    override fun console(message: Component) {
        platform.log.info(message.plain())
    }

    // A sound is sent by its key, and the client plays what it knows: a typo plays nothing.
    override fun playSound(player: PlayerRef, sound: Sound) {
        if (sound.isNone) return
        val p = onlinePlayer(player) ?: return
        val key = try {
            Key.key(sound.name)
        } catch (_: RuntimeException) {
            return
        }
        p.playSound(AdventureSound.sound(key, AdventureSound.Source.PLAYER, sound.volume, sound.pitch))
    }

    // Minestom's items don't change once made, so the stack itself is the copy. No menus in
    // platform-minestom, so [inv] and [ender] stay text here.
    override fun heldItem(player: PlayerRef): HeldItem? {
        val stack = onlinePlayer(player)?.itemInMainHand ?: return null
        if (stack.isAir) return null
        val id = stack.material().key().asString()
        val custom = stack.get(DataComponents.CUSTOM_NAME)?.let { Component.text(MinestomText.plain(it)) }
        return HeldItem(id, HeldItem.nameOf(id), stack.amount(), custom, stack)
    }
}
