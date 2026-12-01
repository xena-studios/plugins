package co.xenastudios.core.bukkit

import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.core.common.family.PlayerCache
import co.xenastudios.core.common.scheduler.Scheduler
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.jvm.family.JvmFamilyBoard
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.EventPriority
import org.bukkit.event.HandlerList
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.plugin.EventExecutor
import org.bukkit.plugin.Plugin
import org.bukkit.plugin.ServicePriority
import java.util.concurrent.ConcurrentMap
import kotlin.time.Duration.Companion.seconds

/**
 * The family's side of the Bukkit platform: the board the Xena plugins on this server share, and
 * the player cache's joins, quits and languages (DECISIONS.md, "The family").
 */
internal object BukkitFamily {

    /**
     * The server's family board, from Bukkit's `ServicesManager` under `ConcurrentMap`, a JDK
     * type every plugin's copy of the core sees as the same class; made by the first plugin to
     * start. Every plugin registers it too, not only the first: Bukkit drops a plugin's services
     * when it's disabled, and the board must outlive the first plugin.
     */
    fun board(plugin: Plugin): JvmFamilyBoard {
        val services = plugin.server.servicesManager
        val board = JvmFamilyBoard.find(services.getRegistrations(ConcurrentMap::class.java).map { it.provider })
        services.register(ConcurrentMap::class.java, board.root, plugin, ServicePriority.Lowest)
        // Where the plugin's database finds the board for the family's backups.
        JvmFamilyBoard.server = board
        return board
    }

    /**
     * Records in [cache] each player who joins (with their name and client locale), who quits,
     * and whose client changes language; and the players already online, for a plugin enabled
     * while they're on. Every Xena plugin does this for the shared cache: the first records a
     * change, the rest find it already there. Returns what to undo it with.
     */
    fun record(plugin: Plugin, cache: PlayerCache, locales: ClientLocales, scheduler: Scheduler): AutoCloseable {
        val recorder = Recorder(cache, locales, scheduler)
        recorder.listens = locales.listen(recorder)
        val plugins = plugin.server.pluginManager
        plugins.registerEvent(PlayerJoinEvent::class.java, recorder, EventPriority.MONITOR, recorder, plugin)
        plugins.registerEvent(PlayerQuitEvent::class.java, recorder, EventPriority.MONITOR, recorder, plugin)
        for (player in plugin.server.onlinePlayers) recorder.joined(player)
        return recorder
    }

    /**
     * [record]'s listener, its events' executor, the language changes' callback and what undoes
     * it, as one class: a lambda or object each would be a class of its own, made as every
     * plugin starts (decisions/2026-11-25-a-lighter-core.md).
     */
    private class Recorder(private val cache: PlayerCache, private val locales: ClientLocales, private val scheduler: Scheduler) :
        Listener, EventExecutor, AutoCloseable, (Player) -> Unit {
        @Volatile
        var listens = false

        fun joined(player: Player) {
            val ref = player.uniqueId.toPlayerRef()
            cache.joined(ref, player.name, locales.of(player))
            // Before 1.12 nothing says when the client's settings arrive, which is just after it
            // joins: until then the server says en_US. So look again once they're in.
            if (!listens) {
                scheduler.run(Where.on(ref), delay = LOCALE_SETTLES) {
                    locales.of(player)?.let { cache.languageChanged(ref, it) }
                }
            }
        }

        override fun execute(listener: Listener, event: Event) {
            if (event is PlayerJoinEvent) joined(event.player) else if (event is PlayerQuitEvent) cache.left(event.player.uniqueId.toPlayerRef())
        }

        // The player's client changed language.
        override fun invoke(player: Player) {
            locales.of(player)?.let { cache.languageChanged(player.uniqueId.toPlayerRef(), it) }
        }

        override fun close() {
            HandlerList.unregisterAll(this as Listener)
        }
    }

    private val LOCALE_SETTLES = 2.seconds
}
