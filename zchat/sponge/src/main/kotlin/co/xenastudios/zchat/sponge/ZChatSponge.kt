package co.xenastudios.zchat.sponge

import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.scheduler.now
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.sponge.PlayerJoinEvent
import co.xenastudios.core.sponge.PlayerQuitEvent
import co.xenastudios.core.sponge.ServerStoppingEvent
import co.xenastudios.core.sponge.SpongeBootstrap
import co.xenastudios.core.sponge.SpongePlatform
import co.xenastudios.zchat.JvmFiles
import co.xenastudios.zchat.ZChatPlugin
import co.xenastudios.zchat.config.ZChatConfig
import com.google.inject.Inject
import org.spongepowered.plugin.PluginContainer

/**
 * zChat as a Sponge plugin: the shared plugin on platform-sponge, made by Sponge as it constructs
 * plugins. As on Fabric, `config.yml` (in `config/zchat/`) is read here, so the commands are there
 * when Sponge asks for them; the family's settings, `lang/` and the remembered choices are read off
 * the server thread after. Chat comes through the platform's chat bridge (Sponge's chat event).
 */
public class ZChatSponge @Inject constructor(container: PluginContainer) : SpongeBootstrap(container) {
    init {
        val platform = SpongePlatform(this, ZChatPlugin.NAME, ZChatPlugin.VERSION)
        val family = platform.family
        val files = JvmFiles(platform.storage.root, family.family, platform.shipped(JvmFiles.LANGUAGES), platform.log)
        val zchat = ZChatPlugin(
            platform, SpongeChatServer(platform), files, family.players, { priority -> platform.chat(priority) },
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
            platform.log.warn("network.enabled is on, but network chat isn't on Sponge yet (the proxy layer has no Sponge end): this server's chat stays here.")
        }
        // The update checker.
        zchat.updates = platform.checkUpdates(ZChatPlugin.PLUGIN_ID, zchat.admin.updates, ZChatConfig.updates.settings(config.config)) {
            zchat.texts.translations
        }
        // bStats: bstats.org/plugin/sponge/zChat/35758.
        platform.metrics(35758)
        platform.scheduler.now(Where.Global) { zchat.start(config) }
        platform.scheduler.run(Where.Async) {
            zchat.settings.open()?.let(platform.log::warn)
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { zchat.apply(loaded) }
        }
        platform.events.subscribe(ServerStoppingEvent.TYPE) { zchat.stop() }
        platform.log.info("zChat ${zchat.version} on ${platform.name}")
    }
}
