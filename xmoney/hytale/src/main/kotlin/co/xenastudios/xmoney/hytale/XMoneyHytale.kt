package co.xenastudios.xmoney.hytale

import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.newPending
import co.xenastudios.core.api.onSettled
import co.xenastudios.core.api.resolve
import co.xenastudios.core.common.Outcome
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.scheduler.async
import co.xenastudios.core.hytale.HytaleBootstrap
import co.xenastudios.core.hytale.HytaleFamily
import co.xenastudios.core.hytale.HytalePlatform
import co.xenastudios.core.hytale.PlayerJoinEvent
import co.xenastudios.core.hytale.ServerStartedEvent
import co.xenastudios.core.hytale.ServerStoppingEvent
import co.xenastudios.core.hytale.ref
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.DriverLibrary
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.xmoney.BalanceSource
import co.xenastudios.xmoney.BalanceSources
import co.xenastudios.xmoney.CmiImport
import co.xenastudios.xmoney.EssentialsImport
import co.xenastudios.xmoney.JvmDatabase
import co.xenastudios.xmoney.JvmFiles
import co.xenastudios.xmoney.XMoneyPlugin
import co.xenastudios.xmoney.ZChatPlaceholders
import com.hypixel.hytale.server.core.plugin.JavaPluginInit
import com.hypixel.hytale.server.core.universe.Universe
import java.net.URLClassLoader
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * xMoney as a Hytale plugin (experimental, not yet tried in-game): the shared plugin on
 * platform-hytale, which Hytale makes from `manifest.json`'s `Main` and sets up. `config.yml` (in
 * `mods/XenaStudios_xMoney/`) is read here, so the commands are there once Hytale starts; the
 * database is opened (its driver downloaded the first time: Hytale ships none) and the balances
 * read off the setup thread. Other plugins reach xMoney through its API (`XMoney.api()`), with
 * xMoney as their dependency in their manifest.
 */
public class XMoneyHytale(init: JavaPluginInit) : HytaleBootstrap(init) {
    override fun setup() {
        val platform = HytalePlatform(this, XMoneyPlugin.NAME, XMoneyPlugin.VERSION)
        val family = platform.family
        val folder = platform.storage.root
        val files = JvmFiles(folder, family.family, platform.shipped(JvmFiles.LANGUAGES), platform.log)
        val server = HytaleMoneyServer(platform, family.players)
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
        val where = JvmDatabase.where(config.config, family.family, folder, platform.modsFolder.resolve(HytaleFamily.FOLDER))
        val drivers = Drivers(XMoneyHytale::class.java.classLoader, platform.drivers())
        xmoney.sources = Importers(platform.modsFolder, platform, drivers)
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
                for (player in Universe.get()?.players.orEmpty()) xmoney.joined(player.ref, player.username)
            }
        }
        // zChat's API, if zChat is on this server (an optional dependency, so its classes are in
        // reach): zChat's <balance> tags.
        platform.events.subscribe(ServerStartedEvent.TYPE) {
            xmoney.ready.onSettled { ok, _ ->
                if (ok == true) ZChatPlaceholders.fabricApi()?.let { ZChatPlaceholders.register(it, xmoney.placeholders, xmoney.log) }
            }
        }
        // No update checker on Hytale yet (platform-hytale).
        platform.events.subscribe(ServerStoppingEvent.TYPE) {
            try {
                xmoney.stop().get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xMoney's database didn't finish saving in time: $e")
            }
        }
        // bStats: bstats.org/plugin/hytale/xMoney/35776.
        platform.metrics(35776)
        platform.log.info("xMoney ${xmoney.version} on ${platform.name}")
    }

    // EssentialsX's files and CMI's SQLite, for /xmoney import, from a Bukkit server moved to
    // Hytale, its plugins' folders brought to mods/. No Vault import: there's no Vault on Hytale.
    private class Importers(private val plugins: Path, private val platform: HytalePlatform, private val drivers: Drivers) : BalanceSources {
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
                    // Its hint for CMI on MySQL is Vault's import, which Hytale hasn't got.
                    done.resolve(if (read.missing != null) BalanceSource.Read(emptyList(), missing = "there's no mods/CMI/cmi.sqlite.db.") else read)
                }
                return done
            }
        }

        private fun sqlite(): ClassLoader {
            val own = XMoneyHytale::class.java.classLoader
            if (runCatching { Class.forName(DriverLibrary.SQLITE.driverClass, false, own) }.isSuccess) return own
            val jar = (drivers.fetcher?.fetch(DriverLibrary.SQLITE) as? Outcome.Ok)?.value ?: return own
            return URLClassLoader(arrayOf(jar.toUri().toURL()), ClassLoader.getSystemClassLoader().parent)
        }
    }
}
