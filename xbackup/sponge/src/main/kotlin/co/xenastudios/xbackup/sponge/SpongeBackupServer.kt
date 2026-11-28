package co.xenastudios.xbackup.sponge

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.core.common.scheduler.Task
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.jvm.text.AdventureRenderer
import co.xenastudios.core.sponge.PlayerJoinEvent
import co.xenastudios.core.sponge.SpongePlatform
import co.xenastudios.xbackup.AutosaveGate
import co.xenastudios.xbackup.BackupServer
import co.xenastudios.xbackup.JvmServer
import co.xenastudios.xbackup.Pauses
import co.xenastudios.xbackup.backup.Backup
import org.spongepowered.api.Sponge
import java.nio.file.Path
import kotlin.time.Duration.Companion.milliseconds

/** The server, as xBackup's plugin and engine see it on Sponge. */
internal class SpongeBackupServer(private val platform: SpongePlatform, private val root: Path) : BackupServer, JvmServer {
    override fun broadcast(draw: (PlayerRef?) -> Component?) {
        platform.scheduler.run(Where.Global) {
            if (!Sponge.isServerAvailable()) return@run
            for (player in Sponge.server().onlinePlayers()) {
                draw(player.uniqueId().toPlayerRef())?.let { player.sendMessage(AdventureRenderer.draw(it)) }
            }
            draw(null)?.let { Sponge.systemSubject().sendMessage(AdventureRenderer.draw(it)) }
        }
    }

    override val anyoneOnline: Boolean get() = Sponge.isServerAvailable() && Sponge.server().onlinePlayers().isNotEmpty()

    override fun watchJoins(joined: () -> Unit): AutoCloseable {
        val subscription = platform.events.subscribe(PlayerJoinEvent.TYPE) { joined() }
        return AutoCloseable { subscription.cancel() }
    }

    /** Each loaded world's folder, the ones inside another's left to it: SpongeVanilla keeps every dimension under the main world's. */
    override fun worldFolders(): List<Path> {
        if (!Sponge.isServerAvailable()) return emptyList()
        val all = Sponge.server().worldManager().worlds().map { it.directory().toAbsolutePath().normalize() }.distinct()
        return all.filter { folder -> all.none { other -> other != folder && folder.startsWith(other) } }
    }

    override fun pause(maxPauseMillis: Long, onWatchdog: () -> Unit): Backup.Pause = SpongePause(platform, maxPauseMillis, onWatchdog)

    override val pluginsFolder: Path get() = root.resolve("mods").toAbsolutePath().normalize()

    // Plugins can't be turned off while the server runs.
    override fun enabled(owner: String): Boolean = true
}

/**
 * The server's part of a backup on Sponge, through Minecraft's own commands, the same on every API
 * line (SpongeAPI's world-saving calls changed shape after API 8): `/save-off` for the pause,
 * `/save-all flush` to write every changed chunk and the players and wait for the region writers,
 * and `/save-on` to resume, always, from `finally`, from a watchdog if a backup hangs, and as the
 * server stops. The server's autosave is one switch here, not one a world, and it's taken as on
 * when a backup starts: an owner's own `/save-off` is turned back on after a backup.
 */
internal class SpongePause(
    private val platform: SpongePlatform,
    private val maxPauseMillis: Long,
    private val onWatchdog: () -> Unit,
) : Backup.Pause {
    private val gate = AutosaveGate(Saving)

    @Volatile
    private var watchdog: Task? = null

    private object Server

    private inner class Switch : AutosaveGate.Switch<Server> {
        override fun isOn(world: Server): Boolean = true

        override fun set(world: Server, on: Boolean) {
            val line = if (on) "save-on" else "save-off"
            if (Sponge.isServerAvailable() && Sponge.server().onMainThread()) run(line) else platform.scheduler.run(Where.Global) { run(line) }
        }
    }

    private val Saving get() = Switch()

    private fun run(line: String) {
        try {
            Sponge.server().commandManager().process(line)
        } catch (e: Exception) {
            platform.log.warn("Couldn't run /$line for a backup: $e")
        }
    }

    override fun pause(): Long {
        gate.open()
        watchdog = platform.scheduler.run(Where.Async, delay = maxPauseMillis.milliseconds) {
            if (gate.isWanted) {
                platform.log.warn("A backup kept autosave off for longer than performance.max-pause, so autosave is back on and that backup was abandoned. Nothing was lost.")
                onWatchdog()
                resume()
            }
        }
        // One task on the server thread: saving off, then everything flushed. If the backup gave
        // up waiting before it ran, it does nothing at all.
        return Pauses.onGlobal(platform.scheduler, 120) {
            if (!Sponge.isServerAvailable()) return@onGlobal 0L
            val start = System.nanoTime()
            gate.turnOff(listOf(Server)) ?: return@onGlobal 0L
            run("save-all flush")
            (System.nanoTime() - start) / 1_000_000
        }
    }

    /** Saving back on, if this pause turned it off. Any thread, any number of times. */
    override fun resume() {
        watchdog?.cancel()
        gate.close()
    }
}
