package co.xenastudios.xrewind.neoforge

import co.xenastudios.core.common.i18n.LanguageTag
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.neoforge.NeoForgePlatform
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.core.jvm.i18n.LangFolder
import co.xenastudios.xrewind.JvmDatabase
import co.xenastudios.xrewind.JvmFiles
import co.xenastudios.xrewind.XRewindPlugin
import co.xenastudios.xrewind.config.XRewindConfig
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import net.neoforged.bus.api.EventPriority
import net.neoforged.fml.ModList
import net.neoforged.fml.common.Mod
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.fml.loading.FMLPaths
import net.neoforged.neoforge.event.server.ServerStoppingEvent

/**
 * xRewind as a server-side NeoForge mod: the shared plugin on platform-neoforge, with the core's world
 * hooks (their mixins in this jar, `xrewind-world.mixins.json`). `config.yml` (in
 * `config/xrewind/`) is read as the mod starts, so its commands are registered when Minecraft
 * builds its command tree; the lang files and the database (its driver downloaded the first time)
 * are read off the server thread, and changes wait in memory until it's open. CoreProtect is a
 * Bukkit plugin, so there's nothing to import here.
 */
@Mod(XRewindPlugin.PLUGIN_ID)
public class XRewindMod {
    // NeoForge makes every mod at once, on several threads, before Minecraft is set up: the
    // plugin starts at common setup instead, on the main thread (NeoForgePlatform.whenSetUp).
    init {
        NeoForgePlatform.whenSetUp(XRewindPlugin.PLUGIN_ID) { start() }
    }

    private fun start() {
        val platform = NeoForgePlatform(XRewindPlugin.PLUGIN_ID, XRewindPlugin.NAME)
        val family = platform.family
        val folder = platform.storage.root
        val files = JvmFiles(folder, family.family, shipped(), platform.log)
        val version = ModList.get().getModContainerById(XRewindPlugin.PLUGIN_ID).map { it.modInfo.version.toString() }
            .orElse(XRewindPlugin.VERSION).substringBefore('+')
        val server = NeoForgeRewindServer(platform)
        val drivers = Drivers(XRewindMod::class.java.classLoader, platform.drivers(XRewindMod::class.java.classLoader))
        val opener = JvmDatabase(family.family, folder, FMLPaths.CONFIGDIR.get().resolve("xena"), drivers, platform.log)
        val xrewind = XRewindPlugin(
            platform, server, files, family.players, platform.players, family.players, opener,
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            version = version,
        )
        platform.commands.feedback = xrewind.texts.feedback

        val config = files.config()
        xrewind.start(config)
        xrewind.open()
        platform.scheduler.run(Where.Async) {
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { xrewind.apply(loaded) }
        }
        // The update checker; bStats has no NeoForge platform, so there's no metrics here.
        xrewind.updates = platform.checkUpdates(XRewindPlugin.PLUGIN_ID, xrewind.admin.updates, XRewindConfig.updates.settings(config.config)) {
            xrewind.texts.translations
        }
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ServerStoppingEvent::class.java) { _ ->
            try {
                xrewind.stop().get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xRewind's database didn't finish saving in time: $e")
            }
        }
        platform.log.info("xRewind ${xrewind.version} on ${platform.name}")
    }

    // The jar's translations, from this mod's own module: NeoForge's game loader looks a
    // resource outside a package up in every mod, so lang/ could be another mod's.
    private fun shipped(): Map<LanguageTag, String> {
        val module = XRewindMod::class.java.module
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
