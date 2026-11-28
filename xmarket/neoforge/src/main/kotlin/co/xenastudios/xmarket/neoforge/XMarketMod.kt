package co.xenastudios.xmarket.neoforge

import co.xenastudios.core.common.i18n.LanguageTag
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.neoforge.NeoForgePlatform
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.core.jvm.i18n.LangFolder
import co.xenastudios.xmarket.JvmDatabase
import co.xenastudios.xmarket.JvmFiles
import co.xenastudios.xmarket.XMarketPlugin
import co.xenastudios.xmarket.config.XMarketConfig
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import net.neoforged.bus.api.EventPriority
import net.neoforged.fml.ModList
import net.neoforged.fml.common.Mod
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.fml.loading.FMLPaths
import net.neoforged.neoforge.event.server.ServerStoppingEvent

/**
 * xMarket as a server-side NeoForge mod: the shared plugin on platform-neoforge. `config.yml` (in
 * `config/xmarket/`) is read as the mod starts, so its commands are registered when Minecraft
 * builds its command tree; the price list, the lang files and the database (its driver downloaded
 * the first time) are read off the server thread, long before anyone can join. Money goes through
 * xMoney, or another economy mod's Common Economy API. EconomyShopGUI and ShopGUI+ are Bukkit
 * plugins, so there's nothing to import here.
 */
@Mod(XMarketPlugin.PLUGIN_ID)
public class XMarketMod {
    // NeoForge makes every mod at once, on several threads, before Minecraft is set up: the
    // plugin starts at common setup instead, on the main thread (NeoForgePlatform.whenSetUp).
    init {
        NeoForgePlatform.whenSetUp(XMarketPlugin.PLUGIN_ID) { start() }
    }

    private fun start() {
        val platform = NeoForgePlatform(XMarketPlugin.PLUGIN_ID, XMarketPlugin.NAME)
        val family = platform.family
        val folder = platform.storage.root
        val files = JvmFiles(folder, family.family, shipped(), platform.log, ::resource)
        val version = ModList.get().getModContainerById(XMarketPlugin.PLUGIN_ID).map { it.modInfo.version.toString() }
            .orElse(XMarketPlugin.VERSION).substringBefore('+')
        val server = NeoForgeMarketServer(platform)
        val xmarket = XMarketPlugin(
            platform, server, files, family.players, platform.players, family.players,
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            version = version,
        )
        server.xmarket = xmarket
        platform.commands.feedback = xmarket.texts.feedback

        val config = files.config()
        xmarket.start(config)
        val where = JvmDatabase.where(config.config, family.family, folder, FMLPaths.CONFIGDIR.get().resolve("xena"))
        val drivers = Drivers(XMarketMod::class.java.classLoader, platform.drivers(XMarketMod::class.java.classLoader))
        platform.scheduler.run(Where.Async) {
            xmarket.loadPrices()
            xmarket.open(JvmDatabase.open(where, drivers, xmarket.log))
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { xmarket.apply(loaded) }
        }
        // The update checker; bStats has no NeoForge platform, so there's no metrics here.
        xmarket.updates = platform.checkUpdates(XMarketPlugin.PLUGIN_ID, xmarket.admin.updates, XMarketConfig.updates.settings(config.config)) {
            xmarket.texts.translations
        }
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ServerStoppingEvent::class.java) { _ ->
            try {
                xmarket.stop().get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xMarket's database didn't finish saving in time: $e")
            }
        }
        platform.log.info("xMarket ${xmarket.version} on ${platform.name}")
    }

    // A file from this mod's own module: NeoForge's game loader looks a resource outside a
    // package up in every mod.
    private fun resource(name: String): String? =
        XMarketMod::class.java.module.getResourceAsStream(name)?.use { String(it.readBytes(), StandardCharsets.UTF_8) }

    private fun shipped(): Map<LanguageTag, String> {
        val out = LinkedHashMap<LanguageTag, String>()
        val bundle = resource(LangFolder.BUNDLE)?.let { LangFolder.bundle(it) }.orEmpty()
        for (tag in JvmFiles.LANGUAGES) {
            val text = resource("lang/$tag.yml") ?: bundle[tag.toString()] ?: continue
            out[tag] = text
        }
        return out
    }
}
