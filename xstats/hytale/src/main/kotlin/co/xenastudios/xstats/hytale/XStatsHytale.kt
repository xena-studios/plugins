package co.xenastudios.xstats.hytale

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.i18n.LanguageTag
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.hytale.HytaleBootstrap
import co.xenastudios.core.hytale.HytaleFamily
import co.xenastudios.core.hytale.HytalePlatform
import co.xenastudios.core.hytale.PlayerJoinEvent
import co.xenastudios.core.hytale.PlayerQuitEvent
import co.xenastudios.core.hytale.ServerStartedEvent
import co.xenastudios.core.hytale.ServerStoppingEvent
import co.xenastudios.core.hytale.location
import co.xenastudios.core.hytale.player
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.xstats.FamilyHooks
import co.xenastudios.xstats.JvmDatabase
import co.xenastudios.xstats.JvmExtras
import co.xenastudios.xstats.JvmFiles
import co.xenastudios.xstats.JvmZones
import co.xenastudios.xstats.XStatsPlugin
import com.hypixel.hytale.common.plugin.PluginIdentifier
import com.hypixel.hytale.server.core.plugin.JavaPluginInit
import com.hypixel.hytale.server.core.plugin.PluginManager
import com.hypixel.hytale.server.core.universe.Universe
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * xStats as a Hytale plugin (experimental, not yet tried in-game): the shared plugin on
 * platform-hytale, which Hytale makes from `manifest.json`'s `Main` and sets up. `config.yml` (in
 * `mods/XenaStudios_xStats/`) is read here; the database is opened (its driver downloaded the
 * first time: Hytale ships none) off the setup thread. The family's plugins on this server are
 * hooked once Hytale has booted, each through its own class loader, which Hytale's plugin
 * manager names.
 */
public class XStatsHytale(init: JavaPluginInit) : HytaleBootstrap(init) {
    override fun setup() {
        val platform = HytalePlatform(this, XStatsPlugin.NAME, XStatsPlugin.VERSION)
        val family = platform.family
        val folder = platform.storage.root
        val files = object : JvmFiles(folder, family.family, null, platform.log) {
            override fun shipped(): Map<LanguageTag, String> = platform.shipped(LANGUAGES)
        }
        val server = HytaleStatsServer(platform)
        val config = files.config()
        val drivers = Drivers(XStatsHytale::class.java.classLoader, platform.drivers())
        val xstats = XStatsPlugin(
            platform, server, files, family.players, platform.players, family.players,
            opener = JvmDatabase(family.family, folder, platform.modsFolder.resolve(HytaleFamily.FOLDER), drivers, platform.log),
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            // No Minecraft stats files to import on Hytale: no world folder for them, no names.
            makeExtras = { JvmExtras(folder, NoWorld, platform.modsFolder.parent, NoNames, XStatsHytale::class.java.classLoader) },
            zones = JvmZones,
            version = platform.version,
            family = family.family,
        )
        platform.commands.feedback = xstats.texts.feedback
        xstats.start(config)
        xstats.open()
        platform.scheduler.run(Where.Async) {
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { xstats.apply(loaded) }
        }
        platform.events.subscribe(PlayerJoinEvent.TYPE) { event ->
            val at = Universe.get()?.player(event.player)?.location
            xstats.joined(event.player, event.name, 0, at?.yaw ?: 0f, at?.pitch ?: 0f)
        }
        platform.events.subscribe(PlayerQuitEvent.TYPE) { xstats.quit(it.player) }
        var hooks: FamilyHooks? = null
        platform.events.subscribe(ServerStartedEvent.TYPE) {
            xstats.ready.thenAccept { open ->
                if (open != true) return@thenAccept
                // A family plugin's API is on once its own database is open, which can be after
                // xStats': Hytale says nothing then, so they're looked for again every few seconds
                // for a minute (one already hooked is skipped).
                val found = FamilyHooks(xstats, Family).also { hooks = it }
                var tries = HOOK_TRIES
                platform.scheduler.run(Where.Global, period = HOOK_EVERY) { task ->
                    found.hookAll()
                    if (--tries <= 0) task.cancel()
                }
            }
        }
        // No update checker on Hytale yet (platform-hytale).
        platform.events.subscribe(ServerStoppingEvent.TYPE) {
            hooks?.close()
            // Players still online: one last reading each, without placeholders.
            val readings = server.online().mapNotNull { server.read(it, xstats.catalog.snapshot, quit = true, placeholders = false) }
            try {
                xstats.stop(readings).get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xStats' last save didn't finish in time: $e")
            }
        }
        // bStats: bstats.org/plugin/hytale/xStats/35780.
        platform.metrics(35780)
        platform.log.info("xStats ${xstats.version} on ${platform.name}")
    }

    private companion object {
        val HOOK_EVERY: Duration = 5.seconds
        const val HOOK_TRIES: Int = 12
    }

    /** No main world folder of Minecraft's stats files on Hytale. */
    private object NoWorld : () -> Path? {
        override fun invoke(): Path? = null
    }

    private object NoNames : (PlayerRef) -> String? {
        override fun invoke(player: PlayerRef): String? = null
    }

    /** A Xena plugin's class loader by its name (`xMoney`), from Hytale's plugin manager, if it's on this server. */
    private object Family : (String) -> ClassLoader? {
        override fun invoke(name: String): ClassLoader? = PluginManager.get()?.getPlugin(PluginIdentifier(GROUP, name))?.javaClass?.classLoader

        private const val GROUP = "XenaStudios"
    }
}
