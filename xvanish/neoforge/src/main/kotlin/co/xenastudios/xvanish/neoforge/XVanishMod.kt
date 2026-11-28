package co.xenastudios.xvanish.neoforge

import co.xenastudios.core.common.i18n.LanguageTag
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.neoforge.NeoForgePlatform
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.core.jvm.i18n.LangFolder
import co.xenastudios.xvanish.JvmFiles
import co.xenastudios.xvanish.JvmNetwork
import co.xenastudios.xvanish.XVanishPlugin
import co.xenastudios.xvanish.ZChatHidden
import co.xenastudios.xvanish.config.XVanishConfig
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import net.neoforged.bus.api.EventPriority
import net.neoforged.fml.ModList
import net.neoforged.fml.common.Mod
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.fml.loading.FMLPaths
import net.neoforged.neoforge.event.server.ServerStartedEvent
import net.neoforged.neoforge.event.server.ServerStoppingEvent

/**
 * xVanish as a server-side NeoForge mod: the shared plugin on platform-neoforge. `config.yml` (in
 * `config/xvanish/`) and `vanished.txt` are read as the mod starts, long before anyone can join;
 * the lang files, and network mode's database if it's on, off the server thread. zChat is told who's
 * hidden once the server has started, as NeoForge (like Fabric) has no `canSee` for it to ask. SuperVanish and
 * PremiumVanish are Bukkit plugins, so there's nothing to import here.
 */
@Mod(XVanishPlugin.PLUGIN_ID)
public class XVanishMod {
    // NeoForge makes every mod at once, on several threads, before Minecraft is set up: the
    // plugin starts at common setup instead, on the main thread (NeoForgePlatform.whenSetUp).
    init {
        NeoForgePlatform.whenSetUp(XVanishPlugin.PLUGIN_ID) { start() }
    }

    private fun start() {
        val platform = NeoForgePlatform(XVanishPlugin.PLUGIN_ID, XVanishPlugin.NAME)
        val family = platform.family
        val folder = platform.storage.root
        val files = JvmFiles(folder, family.family, shipped(), platform.log)
        val version = ModList.get().getModContainerById(XVanishPlugin.PLUGIN_ID).map { it.modInfo.version.toString() }
            .orElse(XVanishPlugin.VERSION).substringBefore('+')
        val server = NeoForgeVanishServer(platform)
        val xvanish = XVanishPlugin(
            platform, server, files, family.players, platform.players, family.players,
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            version = version,
        )
        platform.commands.feedback = xvanish.texts.feedback

        val config = files.config()
        xvanish.start(config)
        platform.scheduler.run(Where.Async) {
            if (JvmNetwork.wanted(config.config)) {
                val drivers = Drivers(XVanishMod::class.java.classLoader, platform.drivers(XVanishMod::class.java.classLoader))
                xvanish.openNetwork(JvmNetwork.open(config.config, family.family, folder, FMLPaths.CONFIGDIR.get().resolve("xena"), drivers, xvanish.log))
            }
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { xvanish.apply(loaded) }
        }
        // The update checker; bStats has no NeoForge platform, and xVanish no bStats id yet.
        xvanish.updates = platform.checkUpdates(XVanishPlugin.PLUGIN_ID, xvanish.admin.updates, XVanishConfig.updates.settings(config.config)) {
            xvanish.texts.translations
        }
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ServerStartedEvent::class.java) { _ ->
            ZChatHidden.fabricApi()?.let { ZChatHidden.register(it, xvanish, xvanish.log) }
        }
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ServerStoppingEvent::class.java) { _ ->
            try {
                xvanish.stop().get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xVanish didn't finish saving in time: $e")
            }
        }
        platform.log.info("xVanish ${xvanish.version} on ${platform.name}")
    }

    // The jar's translations, from this mod's own module: NeoForge's game loader looks a
    // resource outside a package up in every mod, so lang/ could be another mod's.
    private fun shipped(): Map<LanguageTag, String> {
        val module = XVanishMod::class.java.module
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
