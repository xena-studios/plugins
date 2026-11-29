package co.xenastudios.zchat.hytale

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.javaUuid
import co.xenastudios.core.common.config.Sound
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.hytale.HytalePlatform
import co.xenastudios.core.hytale.HytaleRenderer
import co.xenastudios.core.hytale.player
import co.xenastudios.zchat.ChatServer
import com.hypixel.hytale.protocol.SoundCategory
import com.hypixel.hytale.server.core.asset.type.soundevent.config.SoundEvent
import com.hypixel.hytale.server.core.universe.Universe
import com.hypixel.hytale.server.core.universe.world.SoundUtil
import com.hypixel.hytale.server.core.universe.PlayerRef as HytalePlayer

/**
 * What zChat does to players on a Hytale server (experimental, not yet tried in-game). Who may
 * see whom is Hytale's own hiding (`HiddenPlayersManager`, which a vanish plugin uses) and
 * zChat's API's. Hytale has no display names and no placeholder plugin, so a player's name is
 * their username and `%placeholders%` show nothing, as on Minestom. A sound is a Hytale sound
 * event's id (`SFX_Sleep_Success`); zChat's default sounds are Minecraft's, which play nothing.
 */
internal class HytaleChatServer(
    private val platform: HytalePlatform?,
    /** The player online by reference: Hytale's universe, but in tests. */
    private val online: (PlayerRef) -> HytalePlayer? = { Universe.get()?.player(it) },
) : ChatServer {
    override fun name(player: PlayerRef): String? = online(player)?.username

    override fun displayName(player: PlayerRef): Component = Component.text(online(player)?.username ?: "")

    override fun has(player: PlayerRef, node: String): Boolean {
        if (online(player) == null) return false
        return platform?.permissions?.has(player.javaUuid, node) == true
    }

    override fun canSee(viewer: PlayerRef, target: PlayerRef): Boolean {
        val p = online(viewer) ?: return true
        return !p.hiddenPlayersManager.isPlayerHidden(target.javaUuid)
    }

    override fun send(player: PlayerRef, message: Component) {
        platform?.delivery?.deliver(player, HytaleRenderer.draw(message))
    }

    override fun console(message: Component) {
        platform?.delivery?.deliver(null, HytaleRenderer.draw(message))
    }

    override fun playSound(player: PlayerRef, sound: Sound) {
        if (sound.isNone) return
        val p = online(player) ?: return
        val index = SoundEvent.getAssetMap().getIndexOrDefault(sound.name, -1)
        if (index < 0) return
        SoundUtil.playSoundEvent2dToPlayer(p, index, SoundCategory.SFX, sound.volume, sound.pitch)
    }
}
