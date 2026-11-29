package co.xenastudios.xvanish.sponge

import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.core.sponge.ServerStartedEvent
import co.xenastudios.core.sponge.ServerStoppingEvent
import co.xenastudios.core.sponge.SpongeBootstrap
import co.xenastudios.core.sponge.SpongePlatform
import co.xenastudios.xvanish.JvmFiles
import co.xenastudios.xvanish.JvmNetwork
import co.xenastudios.xvanish.XVanishPlugin
import co.xenastudios.xvanish.ZChatHidden
import co.xenastudios.xvanish.config.XVanishConfig
import com.google.inject.Inject
import org.spongepowered.plugin.PluginContainer
import java.util.concurrent.TimeUnit

/**
 * xVanish as a Sponge plugin: the shared plugin on platform-sponge, made by Sponge as it constructs
 * plugins. As on Fabric, `config.yml` (in `config/xvanish/`) and `vanished.txt` are read here, long
 * before anyone can join; the lang files, and network mode's database if it's on, off the server
 * thread. zChat is told who's hidden once the server has started (every Sponge plugin shares one
 * class loader). A vanished player is hidden from everyone through SpongeAPI's `VANISH_STATE`
 * ([SpongeVanishServer]): SpongeAPI can't hide a player from some viewers and not others.
 */
public class XVanishSponge @Inject constructor(container: PluginContainer) : SpongeBootstrap(container) {
    init {
        val platform = SpongePlatform(this, XVanishPlugin.NAME, XVanishPlugin.VERSION)
        val family = platform.family
        val folder = platform.storage.root
        val files = JvmFiles(folder, family.family, platform.shipped(JvmFiles.LANGUAGES), platform.log)
        val server = SpongeVanishServer(platform)
        val xvanish = XVanishPlugin(
            platform, server, files, family.players, platform.players, family.players,
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            version = platform.version,
        )
        platform.commands.feedback = xvanish.texts.feedback

        val config = files.config()
        xvanish.start(config)
        platform.scheduler.run(Where.Async) {
            if (JvmNetwork.wanted(config.config)) {
                val drivers = Drivers(XVanishSponge::class.java.classLoader, platform.drivers())
                xvanish.openNetwork(JvmNetwork.open(config.config, family.family, folder, platform.configRoot.resolve("xena"), drivers, xvanish.log))
            }
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { xvanish.apply(loaded) }
        }
        // The update checker.
        xvanish.updates = platform.checkUpdates(XVanishPlugin.PLUGIN_ID, xvanish.admin.updates, XVanishConfig.updates.settings(config.config)) {
            xvanish.texts.translations
        }
        // bStats: bstats.org/plugin/sponge/xVanish/35762.
        platform.metrics(35762)
        platform.events.subscribe(ServerStartedEvent.TYPE) {
            ZChatHidden.fabricApi()?.let { ZChatHidden.register(it, xvanish, xvanish.log) }
        }
        platform.events.subscribe(ServerStoppingEvent.TYPE) {
            try {
                xvanish.stop().get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xVanish didn't finish saving in time: $e")
            }
        }
        platform.log.info("xVanish ${xvanish.version} on ${platform.name}")
    }
}
