package co.xenastudios.xmarket.sponge

import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.core.sponge.ServerStoppingEvent
import co.xenastudios.core.sponge.SpongeBootstrap
import co.xenastudios.core.sponge.SpongePlatform
import co.xenastudios.xmarket.JvmDatabase
import co.xenastudios.xmarket.JvmFiles
import co.xenastudios.xmarket.XMarketPlugin
import co.xenastudios.xmarket.config.XMarketConfig
import com.google.inject.Inject
import org.spongepowered.plugin.PluginContainer
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

/**
 * xMarket as a Sponge plugin: the shared plugin on platform-sponge, made by Sponge as it constructs
 * plugins. As on Fabric, `config.yml` (in `config/xmarket/`) is read here, so the commands are there
 * when Sponge asks for them; the price list, the lang files and the database (its driver downloaded
 * the first time: Sponge ships none) are read off the server thread, long before anyone can join.
 * Money goes through xMoney, or any plugin that is Sponge's economy service. EconomyShopGUI and
 * ShopGUI+ are Bukkit plugins, so there's nothing to import here.
 */
public class XMarketSponge @Inject constructor(container: PluginContainer) : SpongeBootstrap(container) {
    init {
        val platform = SpongePlatform(this, XMarketPlugin.NAME, XMarketPlugin.VERSION)
        val family = platform.family
        val folder = platform.storage.root
        val files = JvmFiles(folder, family.family, platform.shipped(JvmFiles.LANGUAGES), platform.log) { name ->
            platform.resource(name)?.let { String(it, StandardCharsets.UTF_8) }
        }
        val server = SpongeMarketServer(platform)
        val xmarket = XMarketPlugin(
            platform, server, files, family.players, platform.players, family.players,
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            version = platform.version,
        )
        server.xmarket = xmarket
        platform.commands.feedback = xmarket.texts.feedback

        val config = files.config()
        xmarket.start(config)
        val where = JvmDatabase.where(config.config, family.family, folder, platform.configRoot.resolve("xena"))
        val drivers = Drivers(XMarketSponge::class.java.classLoader, platform.drivers())
        platform.scheduler.run(Where.Async) {
            xmarket.loadPrices()
            xmarket.open(JvmDatabase.open(where, drivers, xmarket.log))
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { xmarket.apply(loaded) }
        }
        // The update checker.
        xmarket.updates = platform.checkUpdates(XMarketPlugin.PLUGIN_ID, xmarket.admin.updates, XMarketConfig.updates.settings(config.config)) {
            xmarket.texts.translations
        }
        // bStats: bstats.org/plugin/sponge/xMarket/35764.
        platform.metrics(35764)
        platform.events.subscribe(ServerStoppingEvent.TYPE) {
            try {
                xmarket.stop().get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xMarket's database didn't finish saving in time: $e")
            }
        }
        platform.log.info("xMarket ${xmarket.version} on ${platform.name}")
    }
}
