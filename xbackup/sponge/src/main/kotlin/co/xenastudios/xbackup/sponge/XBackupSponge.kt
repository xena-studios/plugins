package co.xenastudios.xbackup.sponge

import co.xenastudios.core.common.Outcome
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.DriverFetcher
import co.xenastudios.core.jvm.db.DriverLibrary
import co.xenastudios.core.jvm.db.IsolatedDriver
import co.xenastudios.core.sponge.ServerStoppingEvent
import co.xenastudios.core.sponge.SpongeBootstrap
import co.xenastudios.core.sponge.SpongePlatform
import co.xenastudios.xbackup.Engine
import co.xenastudios.xbackup.JvmEngine
import co.xenastudios.xbackup.JvmFiles
import co.xenastudios.xbackup.RestoreOnStart
import co.xenastudios.xbackup.XBackupPlugin
import co.xenastudios.xbackup.backup.Databases
import co.xenastudios.xbackup.config.XBackupConfig
import com.google.inject.Inject
import org.apache.logging.log4j.Logger
import org.spongepowered.api.Sponge
import org.spongepowered.plugin.PluginContainer
import java.nio.file.Path
import java.nio.file.Paths

/**
 * xBackup as a Sponge plugin: the shared plugin on platform-sponge. Its folder is
 * `config/xbackup/`, its repository `config/xbackup/repository/` unless `repository.path` says
 * otherwise, as on Fabric.
 *
 * - As Sponge constructs the plugin (before any world loads): `running.lock` held, and a staged
 *   restore put in place ([RestoreOnStart]).
 * - Then `config.yml` and `lang/` are read and the commands registered; the repository isn't read
 *   until something needs it.
 */
public class XBackupSponge @Inject constructor(container: PluginContainer) : SpongeBootstrap(container) {
    init {
        val started = System.nanoTime()
        val root = Sponge.game().gameDirectory().toAbsolutePath().normalize()
        val home = Sponge.configManager().pluginConfig(container).directory().toAbsolutePath().normalize()
        RestoreOnStart.run(home, Say(container.logger()), root)
        val platform = SpongePlatform(this, XBackupPlugin.NAME, XBackupPlugin.VERSION)
        val family = platform.family
        val server = SpongeBackupServer(platform, root)
        val files = JvmFiles(home, family.family, platform.shipped(JvmFiles.LANGUAGES), platform.log)
        val engine = Engines(platform, server, root, home, ownJar())
        val xbackup = XBackupPlugin(
            platform, server, files, family.players, engine,
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else Mclogs,
            version = platform.version,
        )
        platform.commands.feedback = co.xenastudios.core.common.command.CommandFeedback.of(xbackup.texts.admin)
        RestoreOnStart.report(home) { platform.log.info(it) }
        // config.yml alone here; the family's settings and the lang files (eight languages) are read
        // on an async task right after, as on Bukkit: English until then.
        val loaded = files.config()
        xbackup.start(loaded)
        platform.scheduler.run(Where.Async) {
            val translated = files.translations(loaded.config, loaded.problems)
            platform.scheduler.run(Where.Global) { xbackup.translated(translated) }
        }
        // The update checker.
        xbackup.updates = platform.checkUpdates(XBackupPlugin.PLUGIN_ID, xbackup.admin.updates, XBackupConfig.updates.settings(loaded.config)) {
            xbackup.texts.translations
        }
        // bStats: bstats.org/plugin/sponge/xBackup/35766.
        platform.metrics(35766)
        platform.events.subscribe(ServerStoppingEvent.TYPE) {
            try {
                xbackup.stop()
            } catch (e: Exception) {
                platform.log.warn("Stopping xBackup: $e")
            }
        }
        val millis = (System.nanoTime() - started) / 1_000_000
        platform.log.info("xBackup ${xbackup.version} on ${platform.name}, enabled in $millis ms")
    }

    private class Say(private val log: Logger) : RestoreOnStart.Say {
        override fun info(message: String) = log.info(message)
        override fun error(message: String, cause: Throwable?) = log.error(message, cause)
    }

    /** The engine, made with the plugin: the JVM's, with the game folder and the family's board. */
    private class Engines(
        private val platform: SpongePlatform,
        private val server: SpongeBackupServer,
        private val root: Path,
        private val home: Path,
        private val jar: Path?,
    ) : (XBackupPlugin) -> Engine {
        override fun invoke(xbackup: XBackupPlugin): Engine = JvmEngine(
            xbackup, server, root, home, home.resolve("repository"), platform.family.family.board,
            Sqlite(platform.drivers()), jar,
        )
    }

    /** SQLite's own copy for the databases no Xena plugin has open: Sponge ships no driver, so it's fetched the first time a backup needs one. */
    private class Sqlite(private val fetcher: DriverFetcher?) : () -> Databases? {
        @Volatile
        private var made: Databases? = null

        override fun invoke(): Databases? {
            made?.let { return it }
            val driver = (IsolatedDriver.open(fetcher, DriverLibrary.SQLITE) as? Outcome.Ok)?.value ?: return null
            return Databases.Sqlite(Connect(driver)).also { made = it }
        }

        private class Connect(private val driver: IsolatedDriver) : (String) -> java.sql.Connection? {
            override fun invoke(url: String): java.sql.Connection? = driver.connect(url, java.util.Properties())
        }
    }

    // The plugin's own jar, which a backup leaves out of the server's mods it copies.
    private fun ownJar(): Path? = try {
        Paths.get(XBackupSponge::class.java.protectionDomain.codeSource.location.toURI())
    } catch (_: Exception) {
        null
    }

    private object Mclogs : co.xenastudios.core.common.admin.PasteService {
        override val name: String get() = "mclo.gs"
        override fun upload(text: String) = MclogsPaste().upload(text)
    }
}
