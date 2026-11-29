package co.xenastudios.xbackup.neoforge

import co.xenastudios.core.common.i18n.LanguageTag
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.neoforge.NeoForgePlatform
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.DriverFetcher
import co.xenastudios.core.jvm.db.DriverLibrary
import co.xenastudios.core.jvm.db.IsolatedDriver
import co.xenastudios.core.jvm.i18n.LangFolder
import co.xenastudios.core.common.Outcome
import co.xenastudios.xbackup.Engine
import co.xenastudios.xbackup.JvmEngine
import co.xenastudios.xbackup.JvmFiles
import co.xenastudios.xbackup.RestoreOnStart
import co.xenastudios.xbackup.XBackupPlugin
import co.xenastudios.xbackup.backup.Databases
import co.xenastudios.xbackup.config.XBackupConfig
import java.nio.charset.StandardCharsets
import java.nio.file.Path
import net.neoforged.bus.api.EventPriority
import net.neoforged.fml.ModList
import net.neoforged.fml.common.Mod
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.fml.loading.FMLPaths
import net.neoforged.neoforge.event.server.ServerStoppingEvent

/**
 * xBackup as a server-side NeoForge mod: the shared plugin on platform-neoforge. Its folder is
 * `config/xbackup/`, its repository `config/xbackup/repository/` unless `repository.path` says
 * otherwise.
 *
 * - As the mod initializes (before any world loads): `running.lock` held, and a staged restore
 *   put in place ([RestoreOnStart]).
 * - Then `config.yml` and `lang/` are read and the commands registered; the repository isn't read
 *   until something needs it.
 */
@Mod(XBackupPlugin.PLUGIN_ID)
public class XBackupMod {
    // NeoForge makes every mod at once, on several threads, before Minecraft is set up: the
    // plugin starts at common setup instead, on the main thread (NeoForgePlatform.whenSetUp).
    init {
        NeoForgePlatform.whenSetUp(XBackupPlugin.PLUGIN_ID) { start() }
    }

    private fun start() {
        val started = System.nanoTime()
        val root = FMLPaths.GAMEDIR.get().toAbsolutePath().normalize()
        val home = FMLPaths.CONFIGDIR.get().resolve(XBackupPlugin.PLUGIN_ID).toAbsolutePath().normalize()
        RestoreOnStart.run(home, Say, root)

        val platform = NeoForgePlatform(XBackupPlugin.PLUGIN_ID, XBackupPlugin.NAME)
        val family = platform.family
        val server = NeoForgeBackupServer(platform)
        val files = JvmFiles(home, family.family, shipped(), platform.log)
        val version = ModList.get().getModContainerById(XBackupPlugin.PLUGIN_ID).map { it.modInfo.version.toString() }
            .orElse(XBackupPlugin.VERSION).substringBefore('+')
        val engine = Engines(platform, server, root, home)
        val xbackup = XBackupPlugin(
            platform, server, files, family.players, engine,
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else Mclogs,
            version = version,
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
        // The update checker; bStats has no NeoForge platform, so there's no metrics here.
        xbackup.updates = platform.checkUpdates(XBackupPlugin.PLUGIN_ID, xbackup.admin.updates, XBackupConfig.updates.settings(loaded.config)) {
            xbackup.texts.translations
        }
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ServerStoppingEvent::class.java) { _ ->
            try {
                xbackup.stop()
            } catch (e: Exception) {
                platform.log.warn("Stopping xBackup: $e")
            }
        }
        val millis = (System.nanoTime() - started) / 1_000_000
        platform.log.info("xBackup ${xbackup.version} on ${platform.name}, enabled in $millis ms")
    }

    private object Say : RestoreOnStart.Say {
        private val log = org.slf4j.LoggerFactory.getLogger("xBackup")

        override fun info(message: String) = log.info(message)

        override fun error(message: String, cause: Throwable?) = log.error(message, cause)
    }

    /** The engine, made with the plugin: the JVM's, with the game folder and the family's board. */
    private class Engines(
        private val platform: NeoForgePlatform,
        private val server: NeoForgeBackupServer,
        private val root: Path,
        private val home: Path,
    ) : (XBackupPlugin) -> Engine {
        override fun invoke(xbackup: XBackupPlugin): Engine = JvmEngine(
            xbackup, server, root, home, home.resolve("repository"), platform.family.family.board,
            Sqlite(platform.drivers(XBackupMod::class.java.classLoader)), ownJar(),
        )
    }

    /**
     * SQLite's own copy for the databases no Xena mod has open: NeoForge servers have no driver, so
     * it's fetched the first time a backup needs one.
     */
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


    private object Mclogs : co.xenastudios.core.common.admin.PasteService {
        override val name: String get() = "mclo.gs"

        override fun upload(text: String) = MclogsPaste().upload(text)
    }

    // The jar's translations, from this mod's own module: NeoForge's game loader looks a
    // resource outside a package up in every mod, so lang/ could be another mod's.
    private fun shipped(): Map<LanguageTag, String> {
        val module = XBackupMod::class.java.module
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

/** The mod's own jar, which the backups' restore tool is. */
private fun ownJar(): Path? = ModList.get().getModFileById(XBackupPlugin.PLUGIN_ID)?.file?.filePath
