package co.xenastudios.xstats.sponge

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.family.PlayerCache
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.jvm.text.AdventureRenderer
import co.xenastudios.core.sponge.SpongePlatform
import co.xenastudios.core.sponge.ref
import co.xenastudios.xstats.BoardHost
import co.xenastudios.xstats.StatsServer
import co.xenastudios.xstats.data.Event
import co.xenastudios.xstats.stat.Catalog
import co.xenastudios.xstats.stat.StatDef
import co.xenastudios.xstats.stat.Vanilla
import co.xenastudios.xstats.stat.VanillaReader
import org.spongepowered.api.ResourceKey
import org.spongepowered.api.Sponge
import org.spongepowered.api.data.Keys
import org.spongepowered.api.entity.living.player.server.ServerPlayer
import org.spongepowered.api.registry.DefaultedRegistryType
import org.spongepowered.api.registry.RegistryTypes
import org.spongepowered.api.statistic.Statistic
import org.spongepowered.api.statistic.StatisticCategory
import java.util.concurrent.TimeUnit
import kotlin.uuid.toJavaUuid

/**
 * xStats' [StatsServer] on Sponge: the players' own counters, read on the server thread from their
 * `Keys.STATISTICS` (one map of every counter they have, once a player each save), with SpongeAPI's
 * registries for the blocks, items and mobs a `mined:*` adds up.
 *
 * Minecraft's stat types are looked up by their ids in the statistic category registry (`mined`,
 * `killed`, `custom` ...): SpongeAPI's own constants for them were renamed between API 8 and 17
 * (`BLOCKS_BROKEN` is `MINED`), and on 1.16.5 they aren't typed categories, nor is the statistic
 * registry's value a statistic ([counterOf], [customs]).
 */
internal class SpongeStatsServer(private val platform: SpongePlatform, private val cache: PlayerCache) : StatsServer, VanillaReader {
    private fun player(ref: PlayerRef): ServerPlayer? =
        if (Sponge.isServerAvailable()) Sponge.server().player(ref.uuid.toJavaUuid()).orElse(null) else null

    @Volatile
    private var madeBoards: SpongeBoards? = null

    /** Text displays, where the server has them (Minecraft 1.19.4, SpongeAPI 17, on); `null` below. */
    override val boards: BoardHost?
        get() = madeBoards ?: synchronized(this) { madeBoards ?: SpongeBoards.make(platform)?.also { madeBoards = it } }

    /** The worlds, as a board names them: Minecraft's own by their id's path (`overworld`), which a command can type. */
    override fun worlds(): List<String> =
        if (Sponge.isServerAvailable()) Sponge.server().worldManager().worlds().map { SpongeBoards.name(it.key()) } else emptyList()

    // None until the server exists: Sponge constructs plugins before its registries are there, so
    // the config's stats are read again (XStatsPlugin.apply, with the translations) on the first tick.
    override val vanilla: VanillaReader? get() = if (Sponge.isServerAvailable()) this else null

    override fun about(): Map<String, String> = platform.about()

    override fun online(): List<PlayerRef> = if (Sponge.isServerAvailable()) Sponge.server().onlinePlayers().map { it.ref } else emptyList()

    override fun isOnline(player: PlayerRef): Boolean = player(player) != null

    // A milestone's or streak's command, as the console, on the main thread.
    override fun dispatch(line: String) {
        if (!Sponge.isServerAvailable()) return
        Sponge.server().scheduler().executor(platform.bootstrap.container).execute {
            try {
                Sponge.server().commandManager().process(line)
            } catch (e: Exception) {
                platform.log.warn("A reward's command failed: $line ($e)")
            }
        }
    }

    override fun send(player: PlayerRef, message: Component) {
        val text = AdventureRenderer.draw(message)
        if (!Sponge.isServerAvailable()) return
        val server = Sponge.server()
        if (server.onMainThread()) player(player)?.sendMessage(text) else server.scheduler().executor(platform.bootstrap.container).execute { player(player)?.sendMessage(text) }
    }

    override fun hasPermission(player: PlayerRef, node: String): Boolean = player(player)?.let { platform.permissions.has(it, node) } ?: false

    override fun look(player: PlayerRef): Long = player(player)?.rotation()?.let { co.xenastudios.core.common.family.Afk.look(it.y().toFloat(), it.x().toFloat()) } ?: Long.MIN_VALUE

    /** The server's ban service's banned profiles (vanilla's list, unless a plugin provides the service). */
    override fun banned(): Set<PlayerRef> {
        if (!Sponge.isServerAvailable()) return emptySet()
        return try {
            Sponge.server().serviceProvider().banService().profileBans().get(5, TimeUnit.SECONDS)
                .mapNotNullTo(HashSet()) { cache.find(it.profile().name().orElse(null) ?: return@mapNotNullTo null)?.player }
        } catch (e: Exception) {
            emptySet()
        }
    }

    override fun customStats(): Int = customs()?.size ?: 0

    private fun <T> registry(type: DefaultedRegistryType<T>) = try {
        type.get()
    } catch (e: Exception) {
        null
    }

    private class Prepared(val stats: List<Pair<Vanilla.Term, List<Statistic>>>, override val missing: List<Vanilla.Term>) : VanillaReader.Prepared

    override fun prepare(terms: List<Vanilla.Term>): VanillaReader.Prepared {
        val ready = ArrayList<Pair<Vanilla.Term, List<Statistic>>>()
        val missing = ArrayList<Vanilla.Term>()
        for (term in terms) {
            val stats = stats(term)
            if (stats.isEmpty()) missing += term
            ready += term to stats
        }
        return Prepared(ready, missing)
    }

    private fun stats(term: Vanilla.Term): List<Statistic> {
        if (term.category == Vanilla.Category.CUSTOM) {
            val custom = customs() ?: return emptyList()
            for (key in listOf(term.name) + Vanilla.olderKeys(term.name)) custom["minecraft:$key"]?.let { return listOf(it) }
            return emptyList()
        }
        val id = when (term.category) {
            Vanilla.Category.MINED -> "mined"
            Vanilla.Category.KILLED -> "killed"
            Vanilla.Category.KILLED_BY -> "killed_by"
            Vanilla.Category.CRAFTED -> "crafted"
            Vanilla.Category.USED -> "used"
            Vanilla.Category.BROKEN -> "broken"
            Vanilla.Category.PICKED_UP -> "picked_up"
            else -> "dropped"
        }
        val category = category(id) ?: return emptyList()
        val counter = counterOf(category) ?: return emptyList()
        val things = when (term.category) {
            Vanilla.Category.MINED -> registry(RegistryTypes.BLOCK_TYPE)?.streamEntries()
            Vanilla.Category.KILLED, Vanilla.Category.KILLED_BY -> registry(RegistryTypes.ENTITY_TYPE)?.streamEntries()
            else -> registry(RegistryTypes.ITEM_TYPE)?.streamEntries()
        } ?: return emptyList()
        val out = ArrayList<Statistic>()
        things.forEach { entry ->
            if (term.all || entry.key().value() == term.name) counter(entry.value() as Any)?.let(out::add)
        }
        return out
    }

    /**
     * The counter [category] keeps for a thing (a block, an item, a mob type): SpongeAPI's
     * `StatisticCategory.Typed.statistic` where the category is one (API 17 on), else Minecraft's
     * own `StatType.get(thing)` by reflection, which is what that calls (on 1.16.5 Sponge's stat
     * types aren't typed categories). `null` for a category that's neither.
     */
    private fun counterOf(category: StatisticCategory): ((Any) -> Statistic?)? {
        if (category is StatisticCategory.Typed<*>) {
            @Suppress("UNCHECKED_CAST")
            val typed = category as StatisticCategory.Typed<Any>
            return { thing -> try { typed.statistic(thing) } catch (e: RuntimeException) { null } }
        }
        val get = category.javaClass.methods.firstOrNull { it.name == "get" && it.parameterCount == 1 && it.parameterTypes[0] == Any::class.java } ?: return null
        return { thing -> try { get.invoke(category, thing) as? Statistic } catch (e: ReflectiveOperationException) { null } }
    }

    /**
     * Minecraft's custom stats by id (`minecraft:jump`): the custom category's own counters, each
     * by the id it counts. SpongeAPI's statistic registry can't give them: its values are the ids
     * themselves (Minecraft's ResourceLocations) on 1.16.5, and the category isn't a typed one there.
     * So each counter's id is read from Minecraft's own `Stat.getValue()`, by reflection (Sponge
     * runs Minecraft with Mojang's names on every line).
     */
    @Volatile
    private var customs: Map<String, Statistic>? = null

    private fun customs(): Map<String, Statistic>? {
        customs?.let { return it }
        val category = category("custom") ?: return null
        val out = HashMap<String, Statistic>()
        for (stat in category.statistics()) {
            val id = try {
                stat.javaClass.getMethod("getValue").invoke(stat)?.toString()
            } catch (e: ReflectiveOperationException) {
                null
            } ?: continue
            out[if (':' in id) id else "minecraft:$id"] = stat
        }
        if (out.isEmpty()) return null
        customs = out
        return out
    }

    private fun category(id: String): StatisticCategory? =
        registry(RegistryTypes.STATISTIC_CATEGORY)?.findValue<StatisticCategory>(ResourceKey.minecraft(id))?.orElse(null)

    override fun read(player: PlayerRef, stats: Catalog.Snapshot, quit: Boolean, placeholders: Boolean): Event.Sample? {
        val online = player(player) ?: return null
        val counters = online.get(Keys.STATISTICS).orElse(emptyMap())
        val raw = LongArray(stats.width) { Event.Sample.NOT_READ }
        for (stat in stats.stats) {
            // Placeholder stats: no placeholder plugin is read on Sponge.
            if (stat.source is StatDef.Placeholder) continue
            val source = stat.source as? StatDef.Vanillas ?: continue
            val prepared = source.prepared as? Prepared ?: continue
            var sum = 0L
            for ((term, each) in prepared.stats) {
                var value = 0L
                for (one in each) value += counters[one] ?: 0L
                sum += Vanilla.stored(term, value)
            }
            raw[stat.index] = sum
        }
        val rotation = online.rotation()
        return Event.Sample(player, online.name(), System.currentTimeMillis(), raw, rotation.y().toFloat(), rotation.x().toFloat(),
            platform.permissions.has(online, "xstats.leaderboard.exclude"), quit)
    }

    companion object {
        fun ref(player: ServerPlayer): PlayerRef = player.ref
    }
}
