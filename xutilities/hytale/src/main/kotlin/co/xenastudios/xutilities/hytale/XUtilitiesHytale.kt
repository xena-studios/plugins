package co.xenastudios.xutilities.hytale

import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.scheduler.now
import co.xenastudios.core.hytale.HytaleBootstrap
import co.xenastudios.core.hytale.HytalePlatform
import co.xenastudios.core.hytale.ServerStoppingEvent
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.xutilities.JvmFiles
import co.xenastudios.xutilities.XUtilitiesPlugin
import com.hypixel.hytale.server.core.plugin.JavaPluginInit

/**
 * xUtilities as a Hytale plugin (experimental, not yet tried in-game): the shared plugin on
 * platform-hytale, which Hytale makes from `manifest.json`'s `Main` and sets up. As on Sponge,
 * `config.yml` (in `mods/XenaStudios_xUtilities/`) is read here, so the commands are there once
 * Hytale starts; the family's settings and `lang/` are read off the setup thread after.
 *
 * No update checker (it reads Modrinth; Hytale builds go to CurseForge), as platform-hytale
 * says. bStats reports under xUtilities' Hytale service.
 */
public class XUtilitiesHytale(init: JavaPluginInit) : HytaleBootstrap(init) {
    override fun setup() {
        val platform = HytalePlatform(this, XUtilitiesPlugin.NAME, XUtilitiesPlugin.VERSION)
        val family = platform.family
        val server = HytaleXServer(platform)
        val files = JvmFiles(platform.storage.root, family.family, platform.shipped(JvmFiles.LANGUAGES), platform.log)
        val xutilities = XUtilitiesPlugin(
            platform, server, platform.players, files, family.players,
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            version = platform.version,
            family = family.family,
        )
        platform.commands.feedback = xutilities.texts.feedback
        // Deaths, for /back: a system on every world's entities, registered while Hytale sets up.
        entityStoreRegistry.registerSystem(server.deaths)

        val config = files.config()
        platform.scheduler.now(Where.Global) { xutilities.start(config) }
        platform.scheduler.run(Where.Async) {
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { xutilities.apply(loaded) }
        }
        platform.events.subscribe(ServerStoppingEvent.TYPE) { xutilities.stop() }
        // bStats: bstats.org/plugin/hytale/xUtilities/35774.
        platform.metrics(35774)
        platform.log.info("xUtilities ${xutilities.version} on ${platform.name}")
    }
}
