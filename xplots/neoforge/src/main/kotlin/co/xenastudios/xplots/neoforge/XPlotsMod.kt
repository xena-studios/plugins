package co.xenastudios.xplots.neoforge

import co.xenastudios.core.api.event.EventPriority
import co.xenastudios.core.common.i18n.LanguageTag
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.core.jvm.i18n.LangFolder
import co.xenastudios.core.neoforge.NeoForgePlatform
import co.xenastudios.xplots.JvmDatabase
import co.xenastudios.xplots.JvmDeflate
import co.xenastudios.xplots.JvmFiles
import co.xenastudios.xplots.WorldProtection
import co.xenastudios.xplots.XPlotsPlugin
import co.xenastudios.xplots.config.XPlotsConfig
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import net.neoforged.bus.api.EventPriority as NeoPriority
import net.neoforged.fml.ModList
import net.neoforged.fml.common.Mod
import net.neoforged.fml.loading.FMLPaths
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.server.ServerStoppingEvent

/**
 * xPlots as a server-side NeoForge (and Forge 1.20.1) mod: the shared plugin on
 * platform-neoforge, protecting its fields with regions of its own, as there's no WorldGuard
 * here: the core's world hooks (their mixins in this jar, `xplots-world.mixins.json`) for what
 * players, explosions, fire, pistons, fluids and mobs change ([WorldProtection]), the loader's
 * events for what players use and mobs grief ([NeoForgePlay]). `config.yml` (in `config/xplots/`)
 * is read as the mod starts, and protection listens at once, refusing changes in fields until
 * the plots are in; the database and the lang files are read off the server thread. Rent goes
 * through xMoney, or an item.
 */
@Mod(XPlotsPlugin.PLUGIN_ID)
public class XPlotsMod {
    // NeoForge makes every mod at once, on several threads, before Minecraft is set up: the
    // plugin starts at common setup instead, on the main thread (NeoForgePlatform.whenSetUp).
    init {
        NeoForgePlatform.whenSetUp(XPlotsPlugin.PLUGIN_ID) { start() }
    }

    private fun start() {
        val platform = NeoForgePlatform(XPlotsPlugin.PLUGIN_ID, XPlotsPlugin.NAME)
        val family = platform.family
        val folder = platform.storage.root
        val files = JvmFiles(folder, family.family, shipped(), platform.log)
        val version = ModList.get().getModContainerById(XPlotsPlugin.PLUGIN_ID).map { it.modInfo.version.toString() }
            .orElse(XPlotsPlugin.VERSION).substringBefore('+')
        val server = NeoForgePlotServer(platform, family.players)
        val drivers = Drivers(XPlotsMod::class.java.classLoader, platform.drivers(XPlotsMod::class.java.classLoader))
        val opener = JvmDatabase(family.family, folder, FMLPaths.CONFIGDIR.get().resolve("xena"), drivers, platform.log)
        val xplots = XPlotsPlugin(
            platform, server, files, family.players, platform.players, family.players, opener, NeoForgeHooks(XPlotsMod::class.java.classLoader), JvmDeflate,
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            version = version,
        )
        platform.commands.feedback = xplots.texts.feedback

        val config = files.config()
        xplots.start(config)
        val protection = WorldProtection(xplots, platform.world(EventPriority.LOW))
        NeoForgePlay.register(platform, xplots, server, protection)
        xplots.open()
        platform.scheduler.run(Where.Async) {
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { xplots.apply(loaded) }
        }
        // The update checker; bStats has no NeoForge platform, so there's no metrics here.
        xplots.updates = platform.checkUpdates(XPlotsPlugin.PLUGIN_ID, xplots.admin.updates, XPlotsConfig.updates.settings(config.config)) {
            xplots.texts.translations
        }
        NeoForge.EVENT_BUS.addListener(NeoPriority.NORMAL, false, ServerStoppingEvent::class.java) { _ ->
            NeoForgePlay.stop()
            protection.close()
            try {
                xplots.stop().get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xPlots' database didn't finish saving in time: $e")
            }
        }
        platform.log.info("xPlots ${xplots.version} on ${platform.name}, with xPlots' own regions")
    }

    // The jar's translations, from this mod's own module: NeoForge's game loader looks a
    // resource outside a package up in every mod, so lang/ could be another mod's.
    private fun shipped(): Map<LanguageTag, String> {
        val module = XPlotsMod::class.java.module
        fun read(path: String): String? = module.getResourceAsStream(path)?.use { String(it.readBytes(), StandardCharsets.UTF_8) }
        val out = LinkedHashMap<LanguageTag, String>()
        // The shrunk jar has them in one entry (LangFolder.BUNDLE); a dev build, one file each.
        val bundle = read(LangFolder.BUNDLE)?.let { LangFolder.bundle(it) }.orEmpty()
        for (tag in JvmFiles.LANGUAGES) {
            val text = read("lang/$tag.yml") ?: bundle[tag.toString()] ?: continue
            out[tag] = text
        }
        return out
    }
}
