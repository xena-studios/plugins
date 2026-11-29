package co.xenastudios.zchat.minestom

import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.scheduler.now
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.minestom.MinestomPermissions
import co.xenastudios.core.minestom.MinestomPlatform
import co.xenastudios.core.minestom.PlayerJoinEvent
import co.xenastudios.core.minestom.PlayerQuitEvent
import co.xenastudios.core.minestom.ServerStoppingEvent
import co.xenastudios.zchat.JvmFiles
import co.xenastudios.zchat.ZChatPlugin
import co.xenastudios.zchat.config.ZChatConfig
import net.minestom.server.entity.Player
import java.nio.file.Path
import java.nio.file.Paths
import java.util.function.BiFunction
import kotlin.concurrent.Volatile

/**
 * zChat on Minestom: the shared plugin on platform-minestom, as a library the server's program
 * starts after `MinecraftServer.init()`, before `server.start(...)`:
 *
 *     ZChatMinestom.start();
 *
 * As on Fabric and Sponge, `config.yml` (in `config/zchat/`) is read as it starts, so the commands
 * are there at once; the family's settings, `lang/` and the remembered choices are read off the
 * server thread after, and apply once the server ticks. Chat comes through the platform's chat
 * bridge (Minestom's `PlayerChatEvent`). It stops with the server.
 */
public object ZChatMinestom {
    @Volatile
    private var platform: MinestomPlatform? = null

    /** Starts zChat, its files in [folder]`/zchat/` (`config/` unless given). Again does nothing until [stop]. */
    @JvmStatic
    @JvmOverloads
    public fun start(folder: Path = Paths.get("config")) {
        synchronized(this) {
            if (platform?.isStopped == false) return
            platform = start(MinestomPlatform(ZChatPlugin.PLUGIN_ID, ZChatPlugin.NAME, ZChatPlugin.VERSION, ZChatMinestom::class.java, folder))
        }
    }

    /** Stops zChat, if it's started: it does so by itself as the server stops. */
    @JvmStatic
    public fun stop() {
        platform?.stop()
    }

    /**
     * Answers every Xena plugin's permission checks with [hook] ([MinestomPermissions.use]):
     * `true`, `false`, or `null` to leave a node to its default. `null` takes the hook away.
     */
    @JvmStatic
    public fun permissions(hook: BiFunction<Player, String, Boolean?>?) {
        MinestomPermissions.use(hook)
    }

    private fun start(platform: MinestomPlatform): MinestomPlatform {
        val family = platform.family
        val files = JvmFiles(platform.storage.root, family.family, platform.shipped(JvmFiles.LANGUAGES), platform.log)
        val zchat = ZChatPlugin(
            platform, MinestomChatServer(platform), files, family.players, { priority -> platform.chat(priority) },
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            lookup = family.players.asLookup(),
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            version = platform.version,
        )
        platform.commands.feedback = zchat.texts.feedback
        platform.events.subscribe(PlayerJoinEvent.TYPE) { zchat.joined(it.player, it.name) }
        platform.events.subscribe(PlayerQuitEvent.TYPE) { zchat.quit(it.player) }

        val config = files.config()
        if (config.config[ZChatConfig.network.enabled]) {
            platform.log.warn("network.enabled is on, but network chat isn't on Minestom yet (the proxy layer has no Minestom end): this server's chat stays here.")
        }
        // No update checker: a library's updates come through the program's build (Maven Central).
        platform.scheduler.now(Where.Global) { zchat.start(config) }
        platform.scheduler.run(Where.Async) {
            zchat.settings.open()?.let(platform.log::warn)
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { zchat.apply(loaded) }
        }
        platform.events.subscribe(ServerStoppingEvent.TYPE) { zchat.stop() }
        platform.log.info("zChat ${zchat.version} on ${platform.name}")
        return platform
    }
}
