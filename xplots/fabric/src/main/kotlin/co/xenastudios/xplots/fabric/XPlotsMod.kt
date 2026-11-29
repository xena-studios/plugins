package co.xenastudios.xplots.fabric

import co.xenastudios.core.api.event.EventPriority
import co.xenastudios.core.common.i18n.LanguageTag
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.fabric.FabricPlatform
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.core.jvm.i18n.LangFolder
import co.xenastudios.xplots.JvmDatabase
import co.xenastudios.xplots.JvmDeflate
import co.xenastudios.xplots.JvmFiles
import co.xenastudios.xplots.WorldProtection
import co.xenastudios.xplots.XPlotsPlugin
import co.xenastudios.xplots.config.XPlotsConfig
import net.fabricmc.api.ModInitializer
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.loader.api.FabricLoader
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.concurrent.TimeUnit

/**
 * xPlots as a server-side Fabric mod: the shared plugin on platform-fabric, protecting its fields
 * with regions of its own, as there's no WorldGuard here: the core's world hooks (their mixins
 * in this jar, `xplots-world.mixins.json`) for what players, explosions, fire, pistons, fluids
 * and mobs change ([WorldProtection]), Fabric API's events for what players use ([FabricPlay]).
 * `config.yml` (in `config/xplots/`) is read as the mod starts, so its commands are registered
 * when Minecraft builds its command tree, and protection listens at once, refusing changes in
 * fields until the plots are in; the database, the player cache and the lang files are read off
 * the server thread. Rent goes through xMoney, or an item.
 */
public object XPlotsMod : ModInitializer {
    override fun onInitialize() {
        val platform = FabricPlatform(XPlotsPlugin.PLUGIN_ID, XPlotsPlugin.NAME)
        val family = platform.family
        val folder = platform.storage.root
        val files = JvmFiles(folder, family.family, shipped(), platform.log)
        val version = FabricLoader.getInstance().getModContainer(XPlotsPlugin.PLUGIN_ID).map { it.metadata.version.friendlyString }
            .orElse(XPlotsPlugin.VERSION).substringBefore('+')
        val server = FabricPlotServer(platform, family.players)
        val drivers = Drivers(XPlotsMod::class.java.classLoader, platform.drivers(XPlotsMod::class.java.classLoader))
        val opener = JvmDatabase(family.family, folder, FabricLoader.getInstance().configDir.resolve("xena"), drivers, platform.log)
        val xplots = XPlotsPlugin(
            platform, server, files, family.players, platform.players, family.players, opener, FabricHooks(XPlotsMod::class.java.classLoader), JvmDeflate,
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
        FabricPlay.register(platform, xplots, server, protection)
        xplots.open()
        platform.scheduler.run(Where.Async) {
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { xplots.apply(loaded) }
        }
        // The update checker; bStats has no Fabric platform, so there's no metrics here.
        xplots.updates = platform.checkUpdates(XPlotsPlugin.PLUGIN_ID, xplots.admin.updates, XPlotsConfig.updates.settings(config.config)) {
            xplots.texts.translations
        }
        ServerLifecycleEvents.SERVER_STOPPING.register { _ ->
            FabricPlay.stop()
            protection.close()
            try {
                xplots.stop().get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xPlots' database didn't finish saving in time: $e")
            }
        }
        platform.log.info("xPlots ${xplots.version} on ${platform.name}, with xPlots' own regions")
    }

    private fun shipped(): Map<LanguageTag, String> {
        val mod = FabricLoader.getInstance().getModContainer(XPlotsPlugin.PLUGIN_ID).orElse(null) ?: return emptyMap()
        val out = LinkedHashMap<LanguageTag, String>()
        val bundle = mod.findPath(LangFolder.BUNDLE).orElse(null)?.let { LangFolder.bundle(String(Files.readAllBytes(it), StandardCharsets.UTF_8)) }.orEmpty()
        for (tag in JvmFiles.LANGUAGES) {
            val path = mod.findPath("lang/$tag.yml").orElse(null)
            if (path == null) {
                bundle[tag.toString()]?.let { out[tag] = it }
                continue
            }
            out[tag] = String(Files.readAllBytes(path), StandardCharsets.UTF_8)
        }
        return out
    }
}
