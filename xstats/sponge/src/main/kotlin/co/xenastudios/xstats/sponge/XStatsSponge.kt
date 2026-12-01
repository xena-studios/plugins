package co.xenastudios.xstats.sponge

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.i18n.LanguageTag
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.core.sponge.PlayerJoinEvent
import co.xenastudios.core.sponge.PlayerQuitEvent
import co.xenastudios.core.sponge.ServerStartedEvent
import co.xenastudios.core.sponge.ServerStoppingEvent
import co.xenastudios.core.sponge.SpongeBootstrap
import co.xenastudios.core.sponge.SpongePlatform
import co.xenastudios.xstats.FamilyHooks
import co.xenastudios.xstats.JvmDatabase
import co.xenastudios.xstats.JvmExtras
import co.xenastudios.xstats.JvmFiles
import co.xenastudios.xstats.JvmZones
import co.xenastudios.xstats.XStatsPlugin
import co.xenastudios.xstats.config.XStatsConfig
import com.google.inject.Inject
import org.spongepowered.api.ResourceKey
import org.spongepowered.api.Sponge
import org.spongepowered.plugin.PluginContainer
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.TimeUnit
import kotlin.uuid.toJavaUuid

/**
 * xStats as a Sponge plugin: the shared plugin on platform-sponge, made by Sponge as it constructs
 * plugins. As on Fabric, `config.yml` (in `config/xstats/`) is read here, so the commands are there
 * when Sponge asks for them; the database is opened (its driver downloaded the first time: Sponge
 * ships none) and every player read off the server thread. Minecraft's own counters are read from
 * each player's `Keys.STATISTICS` at each save, on the server thread; joins and quits are the only
 * events. Boards in the world are Minecraft's text displays where the server has them
 * ([SpongeBoards], API 17 on). No placeholder plugin is read on Sponge, so placeholder stats are
 * skipped.
 */
public class XStatsSponge @Inject constructor(container: PluginContainer) : SpongeBootstrap(container) {
    init {
        val platform = SpongePlatform(this, XStatsPlugin.NAME, XStatsPlugin.VERSION)
        val family = platform.family
        val folder = platform.storage.root
        val files = object : JvmFiles(folder, family.family, null, platform.log) {
            override fun shipped(): Map<LanguageTag, String> = platform.shipped(LANGUAGES)
        }
        val server = SpongeStatsServer(platform, family.players)
        val config = files.config()
        val drivers = Drivers(XStatsSponge::class.java.classLoader, platform.drivers())
        val xstats = XStatsPlugin(
            platform, server, files, family.players, platform.players, family.players,
            opener = JvmDatabase(family.family, folder, platform.configRoot.resolve("xena"), drivers, platform.log),
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            makeExtras = { JvmExtras(folder, MainWorld, Paths.get(""), NoNames, XStatsSponge::class.java.classLoader) },
            zones = JvmZones,
            version = platform.version,
            family = family.family,
        )
        platform.commands.feedback = xstats.texts.feedback
        xstats.start(config)
        xstats.open()
        platform.scheduler.run(Where.Async) { _ ->
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { _ -> xstats.apply(loaded) }
        }
        platform.events.subscribe(PlayerJoinEvent.TYPE) { event ->
            val player = Sponge.server().player(event.player.uuid.toJavaUuid()).orElse(null)
            val rotation = player?.rotation()
            xstats.joined(event.player, event.name, 0, rotation?.y()?.toFloat() ?: 0f, rotation?.x()?.toFloat() ?: 0f)
        }
        platform.events.subscribe(PlayerQuitEvent.TYPE) { xstats.quit(it.player) }
        var hooks: FamilyHooks? = null
        platform.events.subscribe(ServerStartedEvent.TYPE) {
            // Every Sponge plugin shares one class loader, so the family's APIs are found by name
            // once plugins are up, and their stats registered once the database is open.
            xstats.ready.thenAccept { open ->
                if (open == true) platform.scheduler.run(Where.Global) { _ -> hooks = FamilyHooks(xstats, Shared).also { it.hookAll() } }
            }
        }
        // The update checker.
        xstats.updates = platform.checkUpdates(XStatsPlugin.PLUGIN_ID, xstats.admin.updates, XStatsConfig.updates.settings(config.config)) {
            xstats.texts.translations
        }
        // bStats: bstats.org/plugin/sponge/xStats/35765.
        platform.metrics(35765)
        platform.events.subscribe(ServerStoppingEvent.TYPE) {
            hooks?.close()
            // Players still online: one last reading each, on the server thread, without placeholders.
            val readings = Sponge.server().onlinePlayers().mapNotNull { server.read(SpongeStatsServer.ref(it), xstats.catalog.snapshot, quit = true, placeholders = false) }
            try {
                xstats.stop(readings).get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xStats' last save didn't finish in time: $e")
            }
        }
        platform.log.info("xStats ${xstats.version} on ${platform.name}")
    }

    /** The main world's folder, once the server is up: where Minecraft keeps every player's stats file. */
    private object MainWorld : () -> Path? {
        override fun invoke(): Path? {
            if (!Sponge.isServerAvailable()) return null
            return Sponge.server().worldManager().world(ResourceKey.minecraft("overworld")).map { it.directory() }.orElse(null)
        }
    }

    private object NoNames : (PlayerRef) -> String? {
        override fun invoke(player: PlayerRef): String? = null
    }

    /** Every Sponge plugin shares one class loader: the family's APIs are in it, when their plugins are. */
    private object Shared : (String) -> ClassLoader? {
        override fun invoke(name: String): ClassLoader? =
            if (Sponge.pluginManager().plugin(name.lowercase()).isPresent) XStatsSponge::class.java.classLoader else null
    }
}
