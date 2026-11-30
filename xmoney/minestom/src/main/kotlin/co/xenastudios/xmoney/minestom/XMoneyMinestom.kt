package co.xenastudios.xmoney.minestom

import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.newPending
import co.xenastudios.core.api.resolve
import co.xenastudios.core.api.onSettled
import co.xenastudios.core.common.Outcome
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.scheduler.async
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.DriverLibrary
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.core.minestom.MinestomPermissions
import co.xenastudios.core.minestom.MinestomPlatform
import co.xenastudios.core.minestom.PlayerJoinEvent
import co.xenastudios.core.minestom.ServerStartedEvent
import co.xenastudios.core.minestom.ServerStoppingEvent
import co.xenastudios.core.minestom.onlinePlayers
import co.xenastudios.core.minestom.ref
import co.xenastudios.xmoney.BalanceSource
import co.xenastudios.xmoney.BalanceSources
import co.xenastudios.xmoney.CmiImport
import co.xenastudios.xmoney.EssentialsImport
import co.xenastudios.xmoney.JvmDatabase
import co.xenastudios.xmoney.JvmFiles
import co.xenastudios.xmoney.XMoneyPlugin
import co.xenastudios.xmoney.ZChatPlaceholders
import net.minestom.server.entity.Player
import java.net.URLClassLoader
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.TimeUnit
import java.util.function.BiFunction
import kotlin.concurrent.Volatile

/**
 * xMoney on Minestom: the shared plugin on platform-minestom, as a library the server's program
 * starts after `MinecraftServer.init()`, before `server.start(...)`:
 *
 *     XMoneyMinestom.start();
 *
 * As on Fabric and Sponge, `config.yml` (in `config/xmoney/`) is read as it starts, so the commands
 * are there at once; the database is opened (its driver downloaded the first time, unless the
 * program has one) and every balance read off the server thread. `/xmoney import` reads
 * EssentialsX's and CMI's files from `plugins/` in the program's working folder, where a server
 * moved to Minestom brings them. Minestom has no economy service
 * for other code to find (no Vault, no Sponge's), so xMoney's API (`XMoney.api()`) is the
 * integration; zChat's formats get `<balance>` if the program started zChat too. It stops with the
 * server.
 */
public object XMoneyMinestom {
    @Volatile
    private var platform: MinestomPlatform? = null

    /** Starts xMoney, its files in [folder]`/xmoney/` (`config/` unless given). Again does nothing until [stop]. */
    @JvmStatic
    @JvmOverloads
    public fun start(folder: Path = Paths.get("config")) {
        synchronized(this) {
            if (platform?.isStopped == false) return
            platform = start(MinestomPlatform(XMoneyPlugin.PLUGIN_ID, XMoneyPlugin.NAME, XMoneyPlugin.VERSION, XMoneyMinestom::class.java, folder))
        }
    }

    /** Stops xMoney, if it's started: it does so by itself as the server stops. */
    @JvmStatic
    public fun stop() {
        platform?.stop()
    }

    /**
     * Answers every Xena plugin's permission checks with [hook] ([MinestomPermissions.use]):
     * `true`, `false`, or `null` to leave a node to its default. `null` takes the hook away.
     */
    @JvmStatic
    public fun permissions(hook: BiFunction<Player, String, Boolean?>?) {
        MinestomPermissions.use(hook)
    }

    private fun start(platform: MinestomPlatform): MinestomPlatform {
        val family = platform.family
        val folder = platform.storage.root
        val files = JvmFiles(folder, family.family, platform.shipped(JvmFiles.LANGUAGES), platform.log)
        val server = MinestomMoneyServer(platform, family.players)
        val xmoney = XMoneyPlugin(
            platform, server, files, family.players,
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            players = family.players,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            version = platform.version,
        )
        platform.commands.feedback = xmoney.texts.feedback
        platform.events.subscribe(PlayerJoinEvent.TYPE) { xmoney.joined(it.player, it.name) }

        val config = files.config()
        xmoney.start(config)
        val where = JvmDatabase.where(config.config, family.family, folder, platform.configRoot.resolve("xena"))
        val drivers = Drivers(XMoneyMinestom::class.java.classLoader, platform.drivers())
        xmoney.sources = Importers(Paths.get("plugins").toAbsolutePath(), platform, drivers)
        platform.scheduler.run(Where.Async) {
            val opened = when (val result = JvmDatabase.open(where, drivers, xmoney.log)) {
                is Outcome.Ok -> Outcome.Ok(result.value)
                is Outcome.Err -> Outcome.Err("Couldn't open the database: ${result.error.detail}.")
            }
            xmoney.open(opened, where.network)
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { xmoney.apply(loaded) }
        }
        // Whoever joined while the balances were being read gets their account now.
        xmoney.ready.onSettled { ok, _ ->
            if (ok != true) return@onSettled
            platform.scheduler.run(Where.Global) {
                for (player in onlinePlayers()) xmoney.joined(player.ref, player.username)
            }
        }
        // zChat's API, if the program started zChat too: every library is on one class path, as
        // every mod is on Fabric. zChat's <balance> tags.
        platform.events.subscribe(ServerStartedEvent.TYPE) {
            xmoney.ready.onSettled { ok, _ ->
                if (ok == true) ZChatPlaceholders.fabricApi()?.let { ZChatPlaceholders.register(it, xmoney.placeholders, xmoney.log) }
            }
        }
        // No update checker: a library's updates come through the program's build (Maven Central). No
        // bStats either: bStats has no Minestom platform.
        platform.events.subscribe(ServerStoppingEvent.TYPE) {
            try {
                xmoney.stop().get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xMoney's database didn't finish saving in time: $e")
            }
        }
        platform.log.info("xMoney ${xmoney.version} on ${platform.name}")
        return platform
    }

    // EssentialsX's files and CMI's SQLite, for /xmoney import, from a server moved to Minestom.
    // No Vault import: there's no Vault on Minestom, nor another economy to ask.
    private class Importers(private val plugins: Path, private val platform: MinestomPlatform, private val drivers: Drivers) : BalanceSources {
        override val ids: List<String> get() = listOf("essentials", "cmi")

        override fun make(id: String): BalanceSource? = when (id) {
            "essentials" -> EssentialsImport(plugins, platform)
            "cmi" -> Cmi()
            else -> null
        }

        // CMI's file, read off the server thread with SQLite's driver: the program's own, else the
        // one fetched for the database (in a class loader of its own, as Drivers loads it).
        private inner class Cmi : BalanceSource {
            override val name: String get() = "CMI"

            override fun read(): Pending<BalanceSource.Read> {
                val done = newPending<BalanceSource.Read>()
                platform.scheduler.async {
                    val read = CmiImport(plugins, platform, sqlite()).readNow()
                    // Its hint for CMI on MySQL is Vault's import, which Minestom hasn't got.
                    done.resolve(if (read.missing != null) BalanceSource.Read(emptyList(), missing = "there's no plugins/CMI/cmi.sqlite.db.") else read)
                }
                return done
            }
        }

        private fun sqlite(): ClassLoader {
            val own = XMoneyMinestom::class.java.classLoader
            if (runCatching { Class.forName(DriverLibrary.SQLITE.driverClass, false, own) }.isSuccess) return own
            val jar = (drivers.fetcher?.fetch(DriverLibrary.SQLITE) as? Outcome.Ok)?.value ?: return own
            return URLClassLoader(arrayOf(jar.toUri().toURL()), ClassLoader.getSystemClassLoader().parent)
        }
    }
}
