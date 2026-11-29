package co.xenastudios.xvanish.hytale

import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.hytale.HytaleBootstrap
import co.xenastudios.core.hytale.HytaleFamily
import co.xenastudios.core.hytale.HytalePlatform
import co.xenastudios.core.hytale.ServerStartedEvent
import co.xenastudios.core.hytale.ServerStoppingEvent
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.xvanish.JvmFiles
import co.xenastudios.xvanish.JvmNetwork
import co.xenastudios.xvanish.XVanishPlugin
import co.xenastudios.xvanish.ZChatHidden
import com.hypixel.hytale.server.core.plugin.JavaPluginInit
import java.util.concurrent.TimeUnit

/**
 * xVanish as a Hytale plugin (experimental, not yet tried in-game): the shared plugin on
 * platform-hytale, which Hytale makes from `manifest.json`'s `Main` and sets up. `config.yml` (in
 * `mods/XenaStudios_xVanish/`) is read here; who's vanished is kept in `vanished.txt` beside it,
 * or in network mode's database. Hytale's own hiding (`HiddenPlayersManager`) does the hiding
 * ([HytaleVanishServer]), whose world events and damage system are registered here, as Hytale
 * takes them while a plugin sets up.
 */
public class XVanishHytale(init: JavaPluginInit) : HytaleBootstrap(init) {
    override fun setup() {
        val platform = HytalePlatform(this, XVanishPlugin.NAME, XVanishPlugin.VERSION)
        val family = platform.family
        val folder = platform.storage.root
        val files = JvmFiles(folder, family.family, platform.shipped(JvmFiles.LANGUAGES), platform.log)
        val server = HytaleVanishServer(platform)
        server.register(this)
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
                val drivers = Drivers(XVanishHytale::class.java.classLoader, platform.drivers())
                xvanish.openNetwork(JvmNetwork.open(config.config, family.family, folder, platform.modsFolder.resolve(HytaleFamily.FOLDER), drivers, xvanish.log))
            }
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { xvanish.apply(loaded) }
        }
        // zChat's API, if zChat is on this server (an optional dependency, so its classes are in reach).
        platform.events.subscribe(ServerStartedEvent.TYPE) {
            ZChatHidden.fabricApi()?.let { ZChatHidden.register(it, xvanish, xvanish.log) }
        }
        // No update checker on Hytale yet (platform-hytale).
        platform.events.subscribe(ServerStoppingEvent.TYPE) {
            try {
                xvanish.stop().get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xVanish didn't finish saving in time: $e")
            }
        }
        // bStats: bstats.org/plugin/hytale/xVanish/35779.
        platform.metrics(35779)
        platform.log.info("xVanish ${xvanish.version} on ${platform.name}")
    }
}
