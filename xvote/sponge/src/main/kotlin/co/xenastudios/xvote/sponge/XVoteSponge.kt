package co.xenastudios.xvote.sponge

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.core.common.Outcome
import co.xenastudios.core.common.config.Sound
import co.xenastudios.core.common.family.PlayerCache
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.core.jvm.text.AdventureRenderer
import co.xenastudios.core.sponge.PlayerJoinEvent
import co.xenastudios.core.sponge.PlayerQuitEvent
import co.xenastudios.core.sponge.ServerStartedEvent
import co.xenastudios.core.sponge.ServerStoppingEvent
import co.xenastudios.core.sponge.SpongeBootstrap
import co.xenastudios.core.sponge.SpongePlatform
import co.xenastudios.core.sponge.player
import co.xenastudios.xvote.DeferredImports
import co.xenastudios.xvote.JvmDatabase
import co.xenastudios.xvote.JvmFiles
import co.xenastudios.xvote.JvmZones
import co.xenastudios.xvote.VoteServer
import co.xenastudios.xvote.XMoneyEconomy
import co.xenastudios.xvote.XVotePlugin
import co.xenastudios.xvote.config.XVoteConfig
import co.xenastudios.xvote.receiver.ReceiverHost
import com.google.inject.Inject
import org.spongepowered.api.Sponge
import org.spongepowered.api.entity.living.player.server.ServerPlayer
import org.spongepowered.plugin.PluginContainer
import java.util.concurrent.TimeUnit

/**
 * xVote as a Sponge plugin: the shared plugin on platform-sponge, with its own Votifier receiver,
 * as on Fabric. `config.yml` (in `config/xvote/`) is read as Sponge constructs the plugin, so the
 * commands are there when Sponge asks for them; the database is opened (its driver downloaded the
 * first time: Sponge ships none) and every voter read off the server thread, then the receiver
 * listens. Rewards run through Minecraft's own commands (`/give`, `/playsound`) and money through
 * xMoney's API when it's installed. Behind a proxy, votes the proxy receives reach a Sponge server
 * through the database's change feed, as on Fabric (the proxy layer has no Sponge end).
 */
public class XVoteSponge @Inject constructor(container: PluginContainer) : SpongeBootstrap(container) {
    init {
        val platform = SpongePlatform(this, XVotePlugin.NAME, XVotePlugin.VERSION)
        val family = platform.family
        val folder = platform.storage.root
        val files = JvmFiles(folder, family.family, platform.shipped(JvmFiles.LANGUAGES), platform.log)
        val server = SpongeVoteServer(platform, family.players)
        val config = files.config()
        val drivers = Drivers(XVoteSponge::class.java.classLoader, platform.drivers())
        val gameDir = Sponge.game().gameDirectory()
        val receiver = ReceiverHost(folder, platform.log, "config/xvote/rsa/public.key", null, files)
        val xvote = XVotePlugin(
            platform, server, files, family.players, platform.players, family.players,
            opener = JvmDatabase(family.family, folder, platform.configRoot.resolve("xena"), drivers, platform.log),
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            receiver = receiver,
            imports = DeferredImports(gameDir.resolve("plugins"), folder, drivers, platform.log, files),
            zones = JvmZones,
            version = platform.version,
        )
        receiver.plugin = xvote
        platform.commands.feedback = xvote.texts.feedback
        xvote.start(config)
        xvote.open()
        platform.scheduler.run(Where.Async) { _ ->
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { _ -> xvote.apply(loaded) }
        }
        platform.events.subscribe(PlayerJoinEvent.TYPE) { xvote.joined(it.player, it.name) }
        platform.events.subscribe(PlayerQuitEvent.TYPE) { xvote.quit(it.player, it.name) }
        platform.events.subscribe(ServerStartedEvent.TYPE) {
            XMoneyEconomy.shared()?.let { api ->
                val (economy, why) = XMoneyEconomy.of(api)
                if (economy != null) {
                    xvote.economy = economy
                    xvote.log.info("Money rewards are paid through xMoney.")
                } else {
                    xvote.log.warn("Couldn't pay money rewards through xMoney: $why")
                }
            }
        }
        xvote.updates = platform.checkUpdates(XVotePlugin.PLUGIN_ID, xvote.admin.updates, XVoteConfig.updates.settings(config.config)) {
            xvote.texts.translations
        }
        // bStats: bstats.org/plugin/sponge/xVote/35763.
        platform.metrics(35763)
        platform.events.subscribe(ServerStoppingEvent.TYPE) {
            try {
                xvote.stop().get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xVote's database didn't finish in time: $e")
            }
        }
        platform.log.info("xVote ${xvote.version} on ${platform.name}")
    }
}

/** xVote's [VoteServer] on Sponge: Sponge's players, on the server thread, and Minecraft's `/give` and `/playsound` for rewards. */
internal class SpongeVoteServer(private val platform: SpongePlatform, private val cache: PlayerCache) : VoteServer {
    private fun player(ref: PlayerRef): ServerPlayer? = if (Sponge.isServerAvailable()) Sponge.server().player(ref) else null

    override fun online(): List<PlayerRef> = if (Sponge.isServerAvailable()) Sponge.server().onlinePlayers().map { it.uniqueId().toPlayerRef() } else emptyList()

    override fun name(player: PlayerRef): String? = player(player)?.name()

    override fun send(player: PlayerRef, message: Component) {
        platform.delivery.deliver(player, AdventureRenderer.draw(message))
    }

    override fun console(message: Component) {
        platform.log.info(message.plain())
    }

    override fun hasPermission(player: PlayerRef, node: String): Boolean = player(player)?.let { platform.permissions.has(it, node) } ?: false

    // At once when already on the server thread, as a reward is (paid in its player's task, which
    // found them online): scheduled, it ran a tick later, and a player who left in that tick (a
    // client that quits on the thanks, a slow tick) was gone by then, "No player was found".
    override fun dispatch(line: String) {
        if (platform.scheduler.owns(Where.Global)) process(line) else platform.scheduler.run(Where.Global) { process(line) }
    }

    private fun process(line: String) {
        try {
            Sponge.server().commandManager().process(line)
        } catch (e: Exception) {
            platform.log.warn("Couldn't run /$line: $e")
        }
    }

    override fun known(name: String): Pair<PlayerRef, String>? = cache.find(name)?.let { it.player to it.name }

    override fun item(written: String): Outcome<Any, String> {
        var text = written.trim()
        var amount = 1
        val space = text.lastIndexOf(' ')
        if (space > 0 && text.substring(space + 1).let { it.length in 1..4 && it.all(Char::isDigit) }) {
            amount = text.substring(space + 1).toInt()
            text = text.substring(0, space).trim()
        }
        if (text.isEmpty() || amount < 1 || ' ' in text.substringBefore('[')) return Outcome.Err("isn't an item, such as diamond 3")
        if (text.removePrefix("minecraft:").substringBefore('[') == "air") return Outcome.Err("is air")
        return Outcome.Ok("$text ${minOf(amount, 6400)}")
    }

    override fun give(player: PlayerRef, items: List<Any>): Pair<List<ByteArray>, Int> {
        val name = name(player) ?: return emptyList<ByteArray>() to 0
        for (item in items) dispatch("give $name $item")
        return emptyList<ByteArray>() to 0
    }

    override fun handOut(player: PlayerRef, held: List<ByteArray>): Triple<Int, List<ByteArray>, Int> = Triple(0, held, held.size)

    override fun playSound(player: PlayerRef, sound: Sound) {
        if (sound.isNone) return
        val name = name(player) ?: return
        dispatch("execute as $name at @s run playsound ${sound.name} master @s ~ ~ ~ ${sound.volume} ${sound.pitch}")
    }
}
