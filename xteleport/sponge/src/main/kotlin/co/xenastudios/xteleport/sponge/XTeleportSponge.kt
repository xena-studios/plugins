package co.xenastudios.xteleport.sponge

import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.core.sponge.ServerStoppingEvent
import co.xenastudios.core.sponge.SpongeBootstrap
import co.xenastudios.core.sponge.SpongePlatform
import co.xenastudios.xteleport.JvmDatabase
import co.xenastudios.xteleport.JvmFiles
import co.xenastudios.xteleport.XTeleportPlugin
import co.xenastudios.xteleport.config.XTeleportConfig
import com.google.inject.Inject
import org.spongepowered.plugin.PluginContainer
import java.util.concurrent.TimeUnit

/**
 * xTeleport as a Sponge plugin: the shared plugin on platform-sponge, made by Sponge as it
 * constructs plugins. As on Fabric, `config.yml` (in `config/xteleport/`) is read here, so the
 * commands are there when Sponge asks for them; the database is opened (its driver downloaded the
 * first time: Sponge ships none) and the warps read off the server thread. Costs go through
 * xMoney when it's installed. EssentialsX is a Bukkit plugin, so there's nothing to import here.
 */
public class XTeleportSponge @Inject constructor(container: PluginContainer) : SpongeBootstrap(container) {
    init {
        val platform = SpongePlatform(this, XTeleportPlugin.NAME, XTeleportPlugin.VERSION)
        val family = platform.family
        val folder = platform.storage.root
        val files = JvmFiles(folder, family.family, platform.shipped(JvmFiles.LANGUAGES), platform.log)
        val server = SpongeTeleportServer(platform)
        val xteleport = XTeleportPlugin(
            platform, server, files, family.players, platform.players, family.players,
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            version = platform.version,
        )
        platform.commands.feedback = xteleport.texts.feedback

        val config = files.config()
        xteleport.start(config)
        val where = JvmDatabase.where(config.config, family.family, folder, platform.configRoot.resolve("xena"))
        val drivers = Drivers(XTeleportSponge::class.java.classLoader, platform.drivers())
        platform.scheduler.run(Where.Async) {
            xteleport.open(JvmDatabase.open(where, drivers, xteleport.log))
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { xteleport.apply(loaded) }
        }
        // The update checker.
        xteleport.updates = platform.checkUpdates(XTeleportPlugin.PLUGIN_ID, xteleport.admin.updates, XTeleportConfig.updates.settings(config.config)) {
            xteleport.texts.translations
        }
        // bStats: bstats.org/plugin/sponge/xTeleport/35760.
        platform.metrics(35760)
        platform.events.subscribe(ServerStoppingEvent.TYPE) {
            try {
                xteleport.stop().get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xTeleport's database didn't finish saving in time: $e")
            }
        }
        platform.log.info("xTeleport ${xteleport.version} on ${platform.name}")
    }
}
