package co.xenastudios.xmoney.neoforge

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.onSettled
import co.xenastudios.core.common.Outcome
import co.xenastudios.core.common.i18n.LanguageTag
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.neoforge.NeoForgePlatform
import co.xenastudios.core.neoforge.PlayerJoinEvent
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.core.jvm.i18n.LangFolder
import co.xenastudios.xmoney.JvmDatabase
import co.xenastudios.xmoney.JvmFiles
import co.xenastudios.xmoney.XMoneyPlugin
import co.xenastudios.xmoney.ZChatPlaceholders
import co.xenastudios.xmoney.config.XMoneyConfig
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
 * xMoney as a server-side NeoForge mod (and Forge 1.20.1's): the shared plugin on
 * platform-neoforge, as its Fabric mod is on platform-fabric. `config.yml` (in `config/xmoney/`) is
 * read as the mod is made, so its commands are registered when Minecraft builds its command tree;
 * the database is opened (its driver downloaded the first time: NeoForge servers have none) and
 * every balance read off the server thread, long before anyone can join. zChat's formats get
 * `<balance>` once the server has started. NeoForge and Forge have no shared economy API like
 * Fabric's Common Economy API, so other mods reach the economy through xMoney's own.
 */
@Mod(XMoneyPlugin.PLUGIN_ID)
public class XMoneyMod {
    // NeoForge makes every mod at once, on several threads, before Minecraft is set up: the
    // plugin starts at common setup instead, on the main thread (NeoForgePlatform.whenSetUp).
    init {
        NeoForgePlatform.whenSetUp(XMoneyPlugin.PLUGIN_ID) { start() }
    }

    private fun start() {
        val platform = NeoForgePlatform(XMoneyPlugin.PLUGIN_ID, XMoneyPlugin.NAME)
        val family = platform.family
        val folder = platform.storage.root
        val files = JvmFiles(folder, family.family, shipped(), platform.log)
        val version = ModList.get().getModContainerById(XMoneyPlugin.PLUGIN_ID).map { it.modInfo.version.toString() }
            .orElse(XMoneyPlugin.VERSION).substringBefore('+')
        val server = NeoForgeMoneyServer(platform, family.players)
        val xmoney = XMoneyPlugin(
            platform, server, files, family.players,
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            players = family.players,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            version = version,
        )
        platform.commands.feedback = xmoney.texts.feedback
        platform.events.subscribe(PlayerJoinEvent.TYPE) { xmoney.joined(it.player, it.name) }

        val config = files.config()
        xmoney.start(config)
        val where = JvmDatabase.where(config.config, family.family, folder, FMLPaths.CONFIGDIR.get().resolve("xena"))
        val drivers = Drivers(XMoneyMod::class.java.classLoader, platform.drivers(XMoneyMod::class.java.classLoader))
        platform.scheduler.run(Where.Async) {
            val opened = when (val result = JvmDatabase.open(where, drivers, xmoney.log)) {
                is Outcome.Ok -> Outcome.Ok(result.value)
                is Outcome.Err -> Outcome.Err("Couldn't open the database: ${result.error.detail}.")
            }
            xmoney.open(opened, where.network)
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { xmoney.apply(loaded) }
        }
        xmoney.ready.onSettled { ok, _ ->
            if (ok != true) return@onSettled
            platform.scheduler.run(Where.Global) {
                for (player in platform.server?.playerList?.players.orEmpty()) {
                    xmoney.joined(PlayerRef.parseOrNull(player.uuid.toString())!!, player.scoreboardName)
                }
            }
        }
        // zChat's API once every mod has started; zChat's <balance> tags.
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ServerStartedEvent::class.java) { _ ->
            xmoney.ready.onSettled { ok, _ ->
                if (ok == true) ZChatPlaceholders.fabricApi()?.let { ZChatPlaceholders.register(it, xmoney.placeholders, xmoney.log) }
            }
        }
        // The update checker; bStats has no NeoForge platform, so there's no metrics here.
        xmoney.updates = platform.checkUpdates(XMoneyPlugin.PLUGIN_ID, xmoney.admin.updates, XMoneyConfig.updates.settings(config.config)) {
            xmoney.texts.translations
        }
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ServerStoppingEvent::class.java) { _ ->
            try {
                xmoney.stop().get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xMoney's database didn't finish saving in time: $e")
            }
        }
        platform.log.info("xMoney ${xmoney.version} on ${platform.name}")
    }

    // The jar's translations, from this mod's own module: NeoForge's game loader looks a
    // resource outside a package up in every mod, so lang/ could be another mod's.
    private fun shipped(): Map<LanguageTag, String> {
        val module = XMoneyMod::class.java.module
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
