package co.xenastudios.zchat.sponge

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.command.CommandSource
import co.xenastudios.core.common.config.Sound
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.jvm.text.AdventureRenderer
import co.xenastudios.core.sponge.SpongePlatform
import co.xenastudios.core.sponge.SpongeText
import co.xenastudios.core.sponge.player
import co.xenastudios.core.sponge.ref
import co.xenastudios.zchat.ChatServer
import net.kyori.adventure.key.Key
import org.spongepowered.api.Sponge
import org.spongepowered.api.command.selector.Selector
import org.spongepowered.api.data.Keys
import org.spongepowered.api.entity.living.player.server.ServerPlayer
import net.kyori.adventure.sound.Sound as AdventureSound

/**
 * What zChat does to players on a Sponge server. Sponge has no vanish of its own that every
 * plugin uses, so who may see whom is zChat's API's alone (a vanish plugin registers through it),
 * and no placeholder plugin is read yet, so `%placeholders%` show nothing, as on Fabric.
 */
internal class SpongeChatServer(private val platform: SpongePlatform) : ChatServer {
    private fun player(ref: PlayerRef): ServerPlayer? = if (Sponge.isServerAvailable()) Sponge.server().player(ref) else null

    override fun name(player: PlayerRef): String? = player(player)?.name()

    override fun displayName(player: PlayerRef): Component {
        val p = player(player) ?: return Component.text("")
        return Component.text(p.get(Keys.DISPLAY_NAME).map(SpongeText::plain).orElse(p.name()))
    }

    override fun has(player: PlayerRef, node: String): Boolean = player(player)?.let { platform.permissions.has(it, node) } == true

    override fun canSee(viewer: PlayerRef, target: PlayerRef): Boolean = true

    override fun send(player: PlayerRef, message: Component) {
        platform.delivery.deliver(player, AdventureRenderer.draw(message))
    }

    override fun console(message: Component) {
        platform.log.info(message.plain())
    }

    override fun playSound(player: PlayerRef, sound: Sound) {
        if (sound.isNone) return
        val p = player(player) ?: return
        val key = try {
            Key.key(sound.name)
        } catch (_: RuntimeException) {
            return
        }
        p.playSound(AdventureSound.sound(key, AdventureSound.Source.PLAYER, sound.volume, sound.pitch))
    }

    // Sponge's selectors, read as whoever ran the command (Minecraft's own reading underneath).
    override fun select(source: CommandSource, selector: String): List<PlayerRef>? {
        val cause = platform.commands.cause(source) ?: return null
        val parsed = Selector.parse(selector)
        val found = try {
            parsed.select(cause)
        } catch (e: RuntimeException) {
            throw IllegalArgumentException(e.message, e)
        }
        return found.filterIsInstance<ServerPlayer>().map { it.ref }
    }
}
