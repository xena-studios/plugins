package co.xenastudios.xsample.bukkit

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.javaUuid
import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.core.bukkit.BukkitPlatform
import co.xenastudios.core.common.family.PlayerCache
import co.xenastudios.core.common.i18n.MessageKey
import co.xenastudios.core.common.i18n.Translations
import co.xenastudios.core.common.menu.FlowKit
import co.xenastudios.core.common.menu.MenuText
import co.xenastudios.core.common.menu.PickedPlayer
import co.xenastudios.core.common.menu.PlayerDirectory
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.common.text.Placeholder
import co.xenastudios.core.sample.SampleMenus

/**
 * xSample's gift menu on Bukkit, made the first time `/xsample gift` opens (never at startup):
 * the platform's chest menus, each player's words in their client's language, and the players
 * online as Bukkit shows them to the viewer (`Player.canSee`, which every vanish plugin hides
 * players through), with the family's cache for anyone offline.
 */
internal object SampleMenusBukkit {
    fun make(platform: BukkitPlatform, cache: PlayerCache, translations: () -> Translations): SampleMenus {
        val server = platform.plugin.server
        val text = object : MenuText {
            override fun line(viewer: PlayerRef, message: MessageKey, placeholders: Map<String, Placeholder>): Component {
                val words = translations()
                return words.render(message, words.languageFor(platform.locale(viewer)), placeholders) ?: Component.EMPTY
            }

            override fun send(viewer: PlayerRef, message: MessageKey, placeholders: Map<String, Placeholder>) {
                val player = server.getPlayer(viewer.javaUuid) ?: return
                val words = translations()
                words.render(message, words.languageFor(platform.locale(viewer)), placeholders)?.let { platform.text.send(player, it) }
            }
        }
        val directory = PlayerDirectory.of(
            { server.onlinePlayers.map { PickedPlayer(it.uniqueId.toPlayerRef(), it.name) } },
            cache,
        ) { viewer, target ->
            val looking = server.getPlayer(viewer.javaUuid)
            val seen = server.getPlayer(target.javaUuid)
            looking == null || seen == null || looking.canSee(seen)
        }
        return SampleMenus(FlowKit(platform.menus, platform.scheduler, text, log = platform.log), directory)
    }
}
