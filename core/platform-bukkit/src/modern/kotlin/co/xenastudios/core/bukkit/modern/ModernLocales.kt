package co.xenastudios.core.bukkit.modern

import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.core.common.scheduler.Scheduler
import co.xenastudios.core.common.scheduler.Where
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.EventPriority
import org.bukkit.event.HandlerList
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerLocaleChangeEvent
import org.bukkit.plugin.EventExecutor
import org.bukkit.plugin.Plugin
import java.util.function.Consumer

/**
 * Each player's client locale from 1.12 on: `Player.getLocale()`, a field read, and
 * [PlayerLocaleChangeEvent] when they change it.
 *
 * The event comes before the server stores the new locale, so a change is passed on at the
 * player's next tick, on their own thread, when [locale] already says the new one.
 */
internal class ModernLocales(private val plugin: Plugin, private val scheduler: Scheduler) : AutoCloseable, Listener, EventExecutor {

    @Volatile
    private var changed: Consumer<Player>? = null

    fun locale(player: Player): String? = player.clientLocale()

    /** Calls [changed] with each player whose client changes language, once the new locale is readable. */
    fun listen(changed: Consumer<Player>) {
        this.changed = changed
        // Itself the listener and the executor, not an object and a lambda: two classes fewer as the server starts.
        plugin.server.pluginManager.registerEvent(PlayerLocaleChangeEvent::class.java, this, EventPriority.MONITOR, this, plugin)
    }

    override fun execute(listener: Listener, event: Event) {
        val player = (event as? PlayerLocaleChangeEvent)?.player ?: return
        val changed = changed ?: return
        scheduler.run(Where.on(player.uniqueId.toPlayerRef())) { changed.accept(player) }
    }

    override fun close() {
        HandlerList.unregisterAll(this as Listener)
    }
}
