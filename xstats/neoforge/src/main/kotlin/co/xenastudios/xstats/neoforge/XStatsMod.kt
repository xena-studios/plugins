package co.xenastudios.xstats.neoforge

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.family.PlayerCache
import co.xenastudios.core.common.i18n.LanguageTag
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.neoforge.NeoForgePlatform
import co.xenastudios.core.neoforge.MinecraftRenderer
import co.xenastudios.core.neoforge.player
import co.xenastudios.core.neoforge.ref
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.core.jvm.i18n.LangFolder
import co.xenastudios.xstats.FamilyHooks
import co.xenastudios.xstats.JvmDatabase
import co.xenastudios.xstats.JvmExtras
import co.xenastudios.xstats.JvmFiles
import co.xenastudios.xstats.JvmZones
import co.xenastudios.xstats.StatsServer
import co.xenastudios.xstats.XStatsPlugin
import co.xenastudios.xstats.config.XStatsConfig
import co.xenastudios.xstats.data.Event
import co.xenastudios.xstats.stat.Catalog
import co.xenastudios.xstats.stat.StatDef
import co.xenastudios.xstats.stat.Vanilla
import co.xenastudios.xstats.stat.VanillaReader
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.stats.Stat
import net.minecraft.stats.Stats
import net.minecraft.world.level.storage.LevelResource
import java.nio.charset.StandardCharsets
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import net.neoforged.bus.api.EventPriority
import net.neoforged.fml.ModList
import net.neoforged.fml.common.Mod
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.fml.loading.FMLPaths
import net.neoforged.neoforge.event.server.ServerStartedEvent
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.event.server.ServerStoppingEvent
//? if identifier {
import net.minecraft.resources.Identifier
//?} else
//import net.minecraft.resources.ResourceLocation as Identifier

/**
 * xStats as a server-side NeoForge mod: the shared plugin on platform-neoforge. `config.yml` (in
 * `config/xstats/`) is read as the mod starts, so its commands are registered when Minecraft builds
 * its command tree; the database is opened (its driver downloaded the first time: NeoForge servers have
 * none) and every player read off the server thread. Minecraft's own counters are read from each
 * player's stat counter at each save, on the server thread; joins and quits are the only events.
 * Text Placeholder API, which gives Fabric placeholders and placeholder stats, is a Fabric mod, so
 * neither is here. Boards in the world are Minecraft's text displays ([NeoForgeBoards]).
 */
@Mod(XStatsPlugin.PLUGIN_ID)
public class XStatsMod {
    // NeoForge makes every mod at once, on several threads, before Minecraft is set up: the
    // plugin starts at common setup instead, on the main thread (NeoForgePlatform.whenSetUp).
    init {
        NeoForgePlatform.whenSetUp(XStatsPlugin.PLUGIN_ID) { start() }
    }

    private fun start() {
        val platform = NeoForgePlatform(XStatsPlugin.PLUGIN_ID, XStatsPlugin.NAME)
        val family = platform.family
        val folder = platform.storage.root
        val files = object : JvmFiles(folder, family.family, null, platform.log) {
            override fun shipped(): Map<LanguageTag, String> = this@XStatsMod.shipped()
        }
        val version = ModList.get().getModContainerById(XStatsPlugin.PLUGIN_ID).map { it.modInfo.version.toString() }
            .orElse(XStatsPlugin.VERSION).substringBefore('+')
        val server = NeoForgeStatsServer(platform, family.players)
        val config = files.config()
        val drivers = Drivers(XStatsMod::class.java.classLoader, platform.drivers(XStatsMod::class.java.classLoader))
        val gameDir = FMLPaths.GAMEDIR.get()
        val xstats = XStatsPlugin(
            platform, server, files, family.players, platform.players, family.players,
            opener = JvmDatabase(family.family, folder, FMLPaths.CONFIGDIR.get().resolve("xena"), drivers, platform.log),
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            makeExtras = { JvmExtras(folder, World(platform), gameDir, NoNames, XStatsMod::class.java.classLoader) },
            zones = JvmZones,
            version = version,
            family = family.family,
        )
        platform.commands.feedback = xstats.texts.feedback
        xstats.start(config)
        xstats.open()
        platform.scheduler.run(Where.Async) { _ ->
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { _ -> xstats.apply(loaded) }
        }
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, PlayerEvent.PlayerLoggedInEvent::class.java) { event ->
            val player = event.entity as? ServerPlayer ?: return@addListener
            xstats.joined(player.ref, player.scoreboardName, 0, player.yRot, player.xRot)
        }
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, PlayerEvent.PlayerLoggedOutEvent::class.java) { event ->
            (event.entity as? ServerPlayer)?.let { xstats.quit(it.ref) }
        }
        var hooks: FamilyHooks? = null
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ServerStartedEvent::class.java) { _ ->
            // Every mod shares one class loader, so the family's APIs are found by name once mods
            // are up, and their stats registered once the database is open.
            xstats.ready.thenAccept { open ->
                if (open == true) platform.scheduler.run(Where.Global) { _ -> hooks = FamilyHooks(xstats, Shared).also { it.hookAll() } }
            }
            // Placeholder stats come from Text Placeholder API, a Fabric mod: NeoForge has none.
        }
        // The update checker; bStats has no NeoForge platform, so there's no metrics here.
        xstats.updates = platform.checkUpdates(XStatsPlugin.PLUGIN_ID, xstats.admin.updates, XStatsConfig.updates.settings(config.config)) {
            xstats.texts.translations
        }
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ServerStoppingEvent::class.java) { event ->
            val minecraft = event.server
            hooks?.close()
            // Players still online: one last reading each, on the server thread, without placeholders.
            val readings = minecraft.playerList.players.mapNotNull { server.read(it.ref, xstats.catalog.snapshot, quit = true, placeholders = false) }
            try {
                xstats.stop(readings).get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xStats' last save didn't finish in time: $e")
            }
        }
        platform.log.info("xStats ${xstats.version} on ${platform.name}")
    }

    /** The main world's folder, once the server is up: where Minecraft keeps every player's stats file. */
    private class World(private val platform: NeoForgePlatform) : () -> Path? {
        override fun invoke(): Path? = platform.server?.getWorldPath(LevelResource.ROOT)
    }

    private object NoNames : (PlayerRef) -> String? {
        override fun invoke(player: PlayerRef): String? = null
    }

    /** NeoForge's mods share one class loader: the family's APIs are in it, when their mods are. */
    private object Shared : (String) -> ClassLoader? {
        override fun invoke(name: String): ClassLoader? = if (ModList.get().isLoaded(name.lowercase())) XStatsMod::class.java.classLoader else null
    }

    // The jar's translations, from this mod's own module: NeoForge's game loader looks a
    // resource outside a package up in every mod, so lang/ could be another mod's.
    private fun shipped(): Map<LanguageTag, String> {
        val module = XStatsMod::class.java.module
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

/**
 * xStats' [StatsServer] on NeoForge, as on Fabric: Minecraft's players, read on the server thread from their own
 * stat counters (`ServerPlayer.getStats()`), a map lookup each, with Minecraft's registries for the
 * blocks, items and mobs a `mined:*` adds up.
 */
internal class NeoForgeStatsServer(private val platform: NeoForgePlatform, private val cache: PlayerCache) : StatsServer, VanillaReader {
    private fun server(): MinecraftServer? = platform.server

    /** Fills placeholder stats, while Text Placeholder API is installed; `null` otherwise. */
    @Volatile
    var placeholders: PlaceholderStats? = null

    @Volatile
    private var placeholderFailed = false

    private val madeBoards: NeoForgeBoards by lazy { NeoForgeBoards(platform) }

    override val boards: co.xenastudios.xstats.BoardHost get() = madeBoards

    /** The worlds, as a board names them: Minecraft's own by their id's path (`overworld`), which a command can type. */
    override fun worlds(): List<String> = server()?.allLevels?.map { madeBoards.name(it.ref) }.orEmpty()

    private fun player(ref: PlayerRef): ServerPlayer? = server()?.player(ref)

    override val vanilla: VanillaReader get() = this

    override fun about(): Map<String, String> = platform.about()

    override fun online(): List<PlayerRef> = server()?.playerList?.players?.map { it.ref }.orEmpty()

    override fun isOnline(player: PlayerRef): Boolean = player(player) != null

    override fun send(player: PlayerRef, message: Component) {
        val text = MinecraftRenderer.draw(message)
        val server = server() ?: return
        if (server.isSameThread) player(player)?.sendSystemMessage(text) else server.execute { player(player)?.sendSystemMessage(text) }
    }

    override fun hasPermission(player: PlayerRef, node: String): Boolean = player(player)?.let { platform.permissions.has(it, node) } ?: false

    override fun look(player: PlayerRef): Long = player(player)?.let { co.xenastudios.core.common.family.Afk.look(it.yRot, it.xRot) } ?: Long.MIN_VALUE

    // A milestone's or streak's command, as the server's console, on the server thread.
    override fun dispatch(line: String) {
        val server = server() ?: return
        server.execute {
            try {
                server.commands.performPrefixedCommand(server.createCommandSourceStack(), line)
            } catch (e: Exception) {
                platform.log.warn("A reward's command failed: $line ($e)")
            }
        }
    }

    /** The server's ban list, by name (Minecraft keeps names there), matched to players through the family's cache. */
    override fun banned(): Set<PlayerRef> = server()?.playerList?.bans?.userList?.mapNotNullTo(HashSet()) { cache.find(it)?.player }.orEmpty()

    override fun customStats(): Int = BuiltInRegistries.CUSTOM_STAT.size()

    private class Prepared(val stats: List<Pair<Vanilla.Term, List<Stat<*>>>>, override val missing: List<Vanilla.Term>) : VanillaReader.Prepared

    override fun prepare(terms: List<Vanilla.Term>): VanillaReader.Prepared {
        val ready = ArrayList<Pair<Vanilla.Term, List<Stat<*>>>>()
        val missing = ArrayList<Vanilla.Term>()
        for (term in terms) {
            val stats = stats(term)
            if (stats.isEmpty()) missing += term
            ready += term to stats
        }
        return Prepared(ready, missing)
    }

    private fun stats(term: Vanilla.Term): List<Stat<*>> {
        if (term.category == Vanilla.Category.CUSTOM) {
            for (key in listOf(term.name) + Vanilla.olderKeys(term.name)) {
                val id = Identifier.tryParse("minecraft:$key") ?: continue
                if (!BuiltInRegistries.CUSTOM_STAT.containsKey(id)) continue
                // The registry's own instance: a stat's name is looked up by it.
                //? if registry_lookup {
                val registered = BuiltInRegistries.CUSTOM_STAT.getValue(id)
                //?} else
                //val registered = BuiltInRegistries.CUSTOM_STAT.get(id)
                if (registered != null) return listOf(Stats.CUSTOM.get(registered))
            }
            return emptyList()
        }
        val out = ArrayList<Stat<*>>()
        when (term.category) {
            Vanilla.Category.MINED -> for (block in BuiltInRegistries.BLOCK) {
                if (term.all || BuiltInRegistries.BLOCK.getKey(block).path == term.name) out += Stats.BLOCK_MINED.get(block)
            }
            Vanilla.Category.KILLED, Vanilla.Category.KILLED_BY -> for (type in BuiltInRegistries.ENTITY_TYPE) {
                if (term.all || BuiltInRegistries.ENTITY_TYPE.getKey(type).path == term.name) {
                    out += if (term.category == Vanilla.Category.KILLED) Stats.ENTITY_KILLED.get(type) else Stats.ENTITY_KILLED_BY.get(type)
                }
            }
            else -> {
                val statType = when (term.category) {
                    Vanilla.Category.CRAFTED -> Stats.ITEM_CRAFTED
                    Vanilla.Category.USED -> Stats.ITEM_USED
                    Vanilla.Category.BROKEN -> Stats.ITEM_BROKEN
                    Vanilla.Category.PICKED_UP -> Stats.ITEM_PICKED_UP
                    else -> Stats.ITEM_DROPPED
                }
                for (item in BuiltInRegistries.ITEM) {
                    if (term.all || BuiltInRegistries.ITEM.getKey(item).path == term.name) out += statType.get(item)
                }
            }
        }
        return out
    }

    override fun read(player: PlayerRef, stats: Catalog.Snapshot, quit: Boolean, placeholders: Boolean): Event.Sample? {
        val online = player(player) ?: return null
        val counter = online.stats
        val raw = LongArray(stats.width) { Event.Sample.NOT_READ }
        val fill = if (placeholders && !placeholderFailed) this.placeholders else null
        for (stat in stats.stats) {
            val placeholder = stat.source as? StatDef.Placeholder
            if (placeholder != null) {
                if (fill != null) placeholder(online, fill, placeholder.placeholder, stat.decimals)?.let { raw[stat.index] = it }
                continue
            }
            val source = stat.source as? StatDef.Vanillas ?: continue
            val prepared = source.prepared as? Prepared ?: continue
            var sum = 0L
            for ((term, each) in prepared.stats) {
                var value = 0L
                for (one in each) value += counter.getValue(one)
                sum += Vanilla.stored(term, value)
            }
            raw[stat.index] = sum
        }
        return Event.Sample(player, online.scoreboardName, System.currentTimeMillis(), raw, online.yRot, online.xRot,
            platform.permissions.has(online, "xstats.leaderboard.exclude"), quit)
    }

    private fun placeholder(player: ServerPlayer, fill: PlaceholderStats, placeholder: String, decimals: Int): Long? = try {
        co.xenastudios.xstats.stat.Numbers.parse(fill.fill(player, placeholder), decimals)
    } catch (e: Exception) {
        placeholderFailed = true
        platform.log.warn("Couldn't fill in $placeholder for a stat: $e. Placeholder stats are skipped until the next restart.")
        null
    } catch (e: LinkageError) {
        placeholderFailed = true
        platform.log.warn("Couldn't fill in $placeholder for a stat: $e. Placeholder stats are skipped until the next restart.")
        null
    }
}
