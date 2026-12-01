package co.xenastudios.xutilities

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.concurrentMap
import co.xenastudios.core.common.family.Afk
import co.xenastudios.core.common.family.Family
import co.xenastudios.core.common.locked
import co.xenastudios.core.common.module.Module
import co.xenastudios.core.common.module.ModuleContext
import co.xenastudios.core.common.platform.Platform
import co.xenastudios.core.common.scheduler.Task
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.scheduler.every
import co.xenastudios.core.common.scheduler.now
import co.xenastudios.core.common.text.Component
import co.xenastudios.xutilities.config.XUtilitiesConfig
import kotlin.concurrent.Volatile
import kotlin.time.Duration

/**
 * `/afk` and what follows a player going AFK or coming back: their own message, everyone else's
 * (`announce`), the tab-list marker and the kick. The state is the family's ([Afk], on the board),
 * so xStats' `%xstats_afk%` says the same; [Afk] is made on first use, and read only while `/afk`
 * is on, once a player has joined (its module, [enable]).
 */
public class Away internal constructor(
    private val plugin: XUtilitiesPlugin,
    private val platform: Platform,
    private val family: Family,
) : Afk.Watcher, Module {
    private val lock = Any()

    @Volatile
    private var made: Afk? = null

    // Players whose tab-list name has the marker, to take it off when /afk turns off.
    private val marked = concurrentMap<PlayerRef, Boolean>()

    /** The family's AFK state, made on first use. */
    public val afk: Afk get() = made ?: locked(lock) { made ?: Afk(family.board).also { made = it } }

    /** Whether [player] is AFK, without making the state if nothing has needed it yet. */
    public fun isAfk(player: PlayerRef): Boolean = made?.isAfk(player) ?: false

    /** `/afk`: [player] goes AFK, or comes back. [by] is who ran it, told the result if not [player]. On [player]'s thread. */
    internal fun toggle(player: PlayerRef, by: PlayerRef?): Boolean? {
        val look = plugin.server.look(player)
        if (look == Afk.NO_LOOK) return null
        val state = afk
        val change = state.set(player, !state.isAfk(player), look, platform.clock.now().toEpochMilliseconds()) ?: return state.isAfk(player)
        changed(player, change.afk, by)
        return change.afk
    }

    override fun online(): Collection<PlayerRef> = plugin.server.online()

    override fun look(player: PlayerRef): Long = plugin.server.look(player)

    override fun after(): Duration = Afk.after(family)

    /** After each reading of [player]'s camera ([Afk.watch]): a change, and the kick. On their thread. */
    override fun heard(player: PlayerRef, change: Afk.Change?) {
        if (change != null) changed(player, change.afk, null)
        val section = XUtilitiesConfig.commands.afk
        val kickAfter = plugin.config[section.kickAfter]
        if (kickAfter <= Duration.ZERO) return
        val since = afk.since(player)
        if (since <= 0 || platform.clock.now().toEpochMilliseconds() - since < kickAfter.inWholeMilliseconds) return
        if (plugin.server.hasPermission(player, KICK_EXEMPT)) return
        plugin.server.kick(player, plugin.texts.render(player, XUtilitiesMessages.afkKicked) ?: Component.EMPTY)
    }

    private fun changed(player: PlayerRef, away: Boolean, by: PlayerRef?) {
        val server = plugin.server
        val texts = plugin.texts
        val config = plugin.config
        val section = XUtilitiesConfig.commands.afk
        texts.render(player, if (away) XUtilitiesMessages.afkOnSelf else XUtilitiesMessages.afkOffSelf)?.let { server.send(player, it) }
        val name = server.name(player) ?: "?"
        val others = if (away) XUtilitiesMessages.afkNow else XUtilitiesMessages.afkBack
        if (config[section.announce]) {
            for (other in server.online()) {
                if (other == player || other == by) continue
                texts.render(other, others, "player" to name)?.let { server.send(other, it) }
            }
        }
        if (config[section.tabMarker] && server.features.tabMarker == null) {
            if (away) {
                server.tabMarker(player, texts.render(null, XUtilitiesMessages.afkMarker))
                marked[player] = true
            } else if (marked.remove(player) != null) {
                server.tabMarker(player, null)
            }
        }
    }

    @Volatile
    private var watching: Task? = null

    // `/afk`'s watch, a module on only while `/afk` is: it waits for the first player, then reads
    // every online player's camera, until `/afk` turns off.
    override fun enable(context: ModuleContext) {
        val scheduler = platform.scheduler
        watching = scheduler.every(Where.Global, Afk.PERIOD) { task ->
            if (plugin.server.online().isEmpty()) return@every
            task.cancel()
            watching = afk.watch(scheduler, platform.clock, this)
        }
        context.onDisable {
            watching?.cancel()
            watching = null
            // The markers off, where that can still be done: a stopping server refuses new tasks.
            for (player in marked.keys.toList()) {
                marked.remove(player)
                runCatching { scheduler.now(Where.on(player)) { plugin.server.tabMarker(player, null) } }
            }
        }
    }

    // It reads the config as it goes, so a reload keeps it.
    override fun reload(context: ModuleContext): Boolean = true

    public companion object {
        /** Never kicked for being AFK. */
        public const val KICK_EXEMPT: String = "xutilities.command.afk.kick-exempt"
    }
}
