package co.xenastudios.zchat.hytale

import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.scheduler.now
import co.xenastudios.core.hytale.HytaleBootstrap
import co.xenastudios.core.hytale.HytalePlatform
import co.xenastudios.core.hytale.PlayerJoinEvent
import co.xenastudios.core.hytale.PlayerQuitEvent
import co.xenastudios.core.hytale.ServerStoppingEvent
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.zchat.JvmFiles
import co.xenastudios.zchat.ZChatPlugin
import co.xenastudios.zchat.config.ZChatConfig
import com.hypixel.hytale.server.core.plugin.JavaPluginInit

/**
 * zChat as a Hytale plugin (experimental, not yet tried in-game): the shared plugin on
 * platform-hytale, which Hytale makes from `manifest.json`'s `Main` and sets up. As on Sponge,
 * `config.yml` (in `mods/XenaStudios_zChat/`) is read here, so the commands are there once Hytale
 * starts; the family's settings, `lang/` and the remembered choices are read off the setup thread
 * after. Chat comes through the platform's chat bridge (Hytale's `PlayerChatEvent`).
 *
 * No network chat (the proxy layer has no Hytale end: Hytale has no proxies of ours) and no update
 * checker, as platform-hytale says. bStats reports under zChat's Hytale service.
 */
public class ZChatHytale(init: JavaPluginInit) : HytaleBootstrap(init) {
    override fun setup() {
        val platform = HytalePlatform(this, ZChatPlugin.NAME, ZChatPlugin.VERSION)
        val family = platform.family
        val files = JvmFiles(platform.storage.root, family.family, platform.shipped(JvmFiles.LANGUAGES), platform.log)
        val zchat = ZChatPlugin(
            platform, HytaleChatServer(platform), files, family.players, { priority -> platform.chat(priority) },
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            lookup = family.players.asLookup(),
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            version = platform.version,
        )
        platform.commands.feedback = zchat.texts.feedback
        platform.events.subscribe(PlayerJoinEvent.TYPE) { zchat.joined(it.player, it.name) }
        platform.events.subscribe(PlayerQuitEvent.TYPE) { zchat.quit(it.player) }

        val config = files.config()
        if (config.config[ZChatConfig.network.enabled]) {
            platform.log.warn("network.enabled is on, but network chat isn't on Hytale (the proxy layer has no Hytale end): this server's chat stays here.")
        }
        platform.scheduler.now(Where.Global) { zchat.start(config) }
        platform.scheduler.run(Where.Async) {
            zchat.settings.open()?.let(platform.log::warn)
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { zchat.apply(loaded) }
        }
        platform.events.subscribe(ServerStoppingEvent.TYPE) { zchat.stop() }
        // bStats: bstats.org/plugin/hytale/zChat/35775.
        platform.metrics(35775)
        platform.log.info("zChat ${zchat.version} on ${platform.name}")
    }
}
