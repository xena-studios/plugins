package co.xenastudios.xstats

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.family.Afk
import co.xenastudios.core.common.family.Family
import co.xenastudios.core.common.locked
import co.xenastudios.core.common.scheduler.Task
import co.xenastudios.xstats.api.event.AfkChangeEvent
import kotlin.concurrent.Volatile
import kotlin.time.Duration

/**
 * Who's AFK, for `isAfk`, `%xstats_afk%`, [AfkChangeEvent] and playtime: the family's state ([Afk],
 * on the board), the one xUtilities' `/afk` reads and sets too (decisions/2026-11-30-one-afk-state.md).
 * Made the first time it's asked or a player joins, never as the server starts; it reads players'
 * cameras from the first join on, so without xUtilities xStats makes the state itself, and with
 * it both make the same one.
 */
internal class Away(private val plugin: XStatsPlugin, private val family: Family) : Afk.Watcher {
    val afk: Afk = Afk(family.board)

    @Volatile
    private var watching: Task? = null

    /** Reads online players' cameras from now on, if it isn't already. */
    fun watch() {
        if (watching != null) return
        locked(this) {
            if (watching == null) watching = afk.watch(plugin.platform.scheduler, plugin.platform.clock, this)
        }
    }

    fun stop() {
        watching?.cancel()
        watching = null
    }

    override fun online(): Collection<PlayerRef> = plugin.server.online()

    override fun look(player: PlayerRef): Long = plugin.server.look(player)

    override fun after(): Duration = Afk.after(family)

    override fun heard(player: PlayerRef, change: Afk.Change?) {
        if (change == null || !plugin.hasListeners(AfkChangeEvent.TYPE)) return
        plugin.bus.fire(AfkChangeEvent.TYPE, AfkChangeEvent(player, change.afk, change.manual))
    }
}

/** The AFK state, made on first use; `null` where there's none (the proxy, which has no cameras). */
internal fun XStatsPlugin.away(): Away? {
    if (server.proxy) return null
    madeAway?.let { return it }
    val family = family ?: return null
    return locked(this) { madeAway ?: Away(this, family).also { madeAway = it; engine.afk = it.afk } }
}

/** A player joined: from the first join on, players' cameras are read. */
internal fun XStatsPlugin.watchAway() {
    away()?.watch()
}

internal fun XStatsPlugin.isAfkNow(player: PlayerRef): Boolean = away()?.afk?.isAfk(player) ?: false

internal fun XStatsPlugin.afkSinceNow(player: PlayerRef): Long = away()?.afk?.since(player) ?: 0
