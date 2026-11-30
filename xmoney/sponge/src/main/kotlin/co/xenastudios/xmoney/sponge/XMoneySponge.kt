package co.xenastudios.xmoney.sponge

import co.xenastudios.core.api.onSettled
import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.core.common.Outcome
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.core.sponge.PlayerJoinEvent
import co.xenastudios.core.sponge.ServerStartedEvent
import co.xenastudios.core.sponge.ServerStoppingEvent
import co.xenastudios.core.sponge.SpongeBootstrap
import co.xenastudios.core.sponge.SpongePlatform
import co.xenastudios.xmoney.JvmDatabase
import co.xenastudios.xmoney.JvmFiles
import co.xenastudios.xmoney.XMoneyPlugin
import co.xenastudios.xmoney.ZChatPlaceholders
import co.xenastudios.xmoney.config.XMoneyConfig
import com.google.inject.Inject
import org.spongepowered.api.Sponge
import org.spongepowered.plugin.PluginContainer
import java.util.concurrent.TimeUnit

/**
 * xMoney as a Sponge plugin: the shared plugin on platform-sponge, made by Sponge as it constructs
 * plugins. As on Fabric, `config.yml` (in `config/xmoney/`) is read here, so the commands are there
 * when Sponge asks for them; the database is opened (its driver downloaded the first time: Sponge
 * ships none) and every balance read off the server thread, long before anyone can join. Other
 * plugins find the economy through Sponge's own economy service ([SpongeEconomy]), and zChat's
 * formats get `<balance>` once the server has started.
 */
public class XMoneySponge @Inject constructor(container: PluginContainer) : SpongeBootstrap(container) {
    init {
        val platform = SpongePlatform(this, XMoneyPlugin.NAME, XMoneyPlugin.VERSION)
        val family = platform.family
        val folder = platform.storage.root
        val files = JvmFiles(folder, family.family, platform.shipped(JvmFiles.LANGUAGES), platform.log)
        val server = SpongeMoneyServer(platform, family.players)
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
        SpongeEconomy.provide(platform, xmoney)

        val config = files.config()
        xmoney.start(config)
        val where = JvmDatabase.where(config.config, family.family, folder, platform.configRoot.resolve("xena"))
        val drivers = Drivers(XMoneySponge::class.java.classLoader, platform.drivers())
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
                if (!Sponge.isServerAvailable()) return@run
                for (player in Sponge.server().onlinePlayers()) xmoney.joined(player.uniqueId().toPlayerRef(), player.name())
            }
        }
        // zChat's API once every plugin has started (every Sponge plugin shares one class loader,
        // as on Fabric); zChat's <balance> tags.
        platform.events.subscribe(ServerStartedEvent.TYPE) {
            xmoney.ready.onSettled { ok, _ ->
                if (ok == true) ZChatPlaceholders.fabricApi()?.let { ZChatPlaceholders.register(it, xmoney.placeholders, xmoney.log) }
            }
        }
        // The update checker.
        xmoney.updates = platform.checkUpdates(XMoneyPlugin.PLUGIN_ID, xmoney.admin.updates, XMoneyConfig.updates.settings(config.config)) {
            xmoney.texts.translations
        }
        // bStats: bstats.org/plugin/sponge/xMoney/35759.
        platform.metrics(35759)
        platform.events.subscribe(ServerStoppingEvent.TYPE) {
            try {
                xmoney.stop().get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xMoney's database didn't finish saving in time: $e")
            }
        }
        platform.log.info("xMoney ${xmoney.version} on ${platform.name}")
    }
}
