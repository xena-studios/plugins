package co.xenastudios.xlimits.neoforge

import co.xenastudios.core.api.event.EventPriority
import co.xenastudios.core.common.i18n.LanguageTag
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.neoforge.NeoForgePlatform
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.i18n.LangFolder
import co.xenastudios.xlimits.JvmFiles
import co.xenastudios.xlimits.XLimitsPlugin
import co.xenastudios.xlimits.config.XLimitsConfig
import java.nio.charset.StandardCharsets
import net.neoforged.bus.api.EventPriority as NeoPriority
import net.neoforged.fml.ModList
import net.neoforged.fml.common.Mod
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.server.ServerStoppingEvent

/**
 * xLimits as a server-side NeoForge mod: the shared plugin on platform-neoforge. `config.yml` (in
 * `config/xlimits/`) is read as the mod starts, long before anyone can join; the lang files off
 * the server thread. FarmControl and Insights are Bukkit plugins, so there's nothing to import here.
 */
@Mod(XLimitsPlugin.PLUGIN_ID)
public class XLimitsMod {
    // NeoForge makes every mod at once, on several threads, before Minecraft is set up: the
    // plugin starts at common setup instead, on the main thread (NeoForgePlatform.whenSetUp).
    init {
        NeoForgePlatform.whenSetUp(XLimitsPlugin.PLUGIN_ID) { start() }
    }

    private fun start() {
        val platform = NeoForgePlatform(XLimitsPlugin.PLUGIN_ID, XLimitsPlugin.NAME)
        val family = platform.family
        val folder = platform.storage.root
        val files = JvmFiles(folder, family.family, shipped(), platform.log)
        val version = ModList.get().getModContainerById(XLimitsPlugin.PLUGIN_ID).map { it.modInfo.version.toString() }
            .orElse(XLimitsPlugin.VERSION).substringBefore('+')
        val server = NeoForgeLimitsServer(platform, platform.world(EventPriority.HIGH))
        val xlimits = XLimitsPlugin(
            platform, server, files, family.players, platform.players,
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            version = version,
        )
        platform.commands.feedback = xlimits.texts.feedback

        val config = files.config()
        xlimits.start(config)
        platform.scheduler.run(Where.Async) {
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { xlimits.apply(loaded) }
        }
        // The update checker; bStats has no NeoForge platform, and xLimits no bStats id yet.
        xlimits.updates = platform.checkUpdates(XLimitsPlugin.PLUGIN_ID, xlimits.admin.updates, XLimitsConfig.updates.settings(config.config)) {
            xlimits.texts.translations
        }
        NeoForge.EVENT_BUS.addListener(NeoPriority.NORMAL, false, ServerStoppingEvent::class.java) { _ -> xlimits.stop() }
        platform.log.info("xLimits ${xlimits.version} on ${platform.name}")
    }

    // The jar's translations, from this mod's own module: NeoForge's game loader looks a
    // resource outside a package up in every mod, so lang/ could be another mod's.
    // The jar's translations, from this mod's own module: NeoForge's game loader looks a
    // resource outside a package up in every mod, so lang/ could be another mod's.
    private fun shipped(): Map<LanguageTag, String> {
        val module = XLimitsMod::class.java.module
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
