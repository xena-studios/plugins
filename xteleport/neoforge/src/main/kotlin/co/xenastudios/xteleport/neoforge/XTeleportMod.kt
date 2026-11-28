package co.xenastudios.xteleport.neoforge

import co.xenastudios.core.common.i18n.LanguageTag
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.neoforge.NeoForgePlatform
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.core.jvm.i18n.LangFolder
import co.xenastudios.xteleport.JvmDatabase
import co.xenastudios.xteleport.JvmFiles
import co.xenastudios.xteleport.XTeleportPlugin
import co.xenastudios.xteleport.config.XTeleportConfig
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import net.neoforged.bus.api.EventPriority
import net.neoforged.fml.ModList
import net.neoforged.fml.common.Mod
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.fml.loading.FMLPaths
import net.neoforged.neoforge.event.server.ServerStoppingEvent

/**
 * xTeleport as a server-side NeoForge mod: the shared plugin on platform-neoforge. As on Bukkit,
 * `config.yml` (in `config/xteleport/`) is read as the mod starts, so its commands are registered
 * when Minecraft builds its command tree; the database is opened (its driver downloaded the first
 * time: NeoForge servers have none) and the warps read off the server thread, long before anyone
 * can join. Costs go through xMoney when it's installed. EssentialsX is a Bukkit plugin, so there's
 * nothing to import here.
 */
@Mod(XTeleportPlugin.PLUGIN_ID)
public class XTeleportMod {
    // NeoForge makes every mod at once, on several threads, before Minecraft is set up: the
    // plugin starts at common setup instead, on the main thread (NeoForgePlatform.whenSetUp).
    init {
        NeoForgePlatform.whenSetUp(XTeleportPlugin.PLUGIN_ID) { start() }
    }

    private fun start() {
        val platform = NeoForgePlatform(XTeleportPlugin.PLUGIN_ID, XTeleportPlugin.NAME)
        val family = platform.family
        val folder = platform.storage.root
        val files = JvmFiles(folder, family.family, shipped(), platform.log)
        val version = ModList.get().getModContainerById(XTeleportPlugin.PLUGIN_ID).map { it.modInfo.version.toString() }
            .orElse(XTeleportPlugin.VERSION).substringBefore('+')
        val server = NeoForgeTeleportServer(platform)
        val xteleport = XTeleportPlugin(
            platform, server, files, family.players, platform.players, family.players,
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            version = version,
        )
        platform.commands.feedback = xteleport.texts.feedback

        val config = files.config()
        xteleport.start(config)
        val where = JvmDatabase.where(config.config, family.family, folder, FMLPaths.CONFIGDIR.get().resolve("xena"))
        val drivers = Drivers(XTeleportMod::class.java.classLoader, platform.drivers(XTeleportMod::class.java.classLoader))
        platform.scheduler.run(Where.Async) {
            xteleport.open(JvmDatabase.open(where, drivers, xteleport.log))
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { xteleport.apply(loaded) }
        }
        // The update checker; bStats has no NeoForge platform, so there's no metrics here.
        xteleport.updates = platform.checkUpdates(XTeleportPlugin.PLUGIN_ID, xteleport.admin.updates, XTeleportConfig.updates.settings(config.config)) {
            xteleport.texts.translations
        }
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ServerStoppingEvent::class.java) { _ ->
            try {
                xteleport.stop().get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xTeleport's database didn't finish saving in time: $e")
            }
        }
        platform.log.info("xTeleport ${xteleport.version} on ${platform.name}")
    }

    // The jar's translations, from this mod's own module: NeoForge's game loader looks a
    // resource outside a package up in every mod, so lang/ could be another mod's.
    private fun shipped(): Map<LanguageTag, String> {
        val module = XTeleportMod::class.java.module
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
