package co.xenastudios.xsample.minestom

import co.xenastudios.core.common.admin.AdminText
import co.xenastudios.core.common.i18n.Translations
import co.xenastudios.core.minestom.MinestomPermissions
import co.xenastudios.core.minestom.MinestomPlatform
import co.xenastudios.core.minestom.ServerStartedEvent
import co.xenastudios.core.minestom.ServerStoppingEvent
import co.xenastudios.core.sample.SampleMessages
import co.xenastudios.core.sample.SamplePermissions
import co.xenastudios.core.sample.XSample
import net.minestom.server.entity.Player
import java.nio.file.Path
import java.nio.file.Paths
import java.util.function.BiFunction
import kotlin.concurrent.Volatile

/**
 * xSample as a Minestom library: the core's sample plugin on platform-minestom, never released. CI
 * starts it in the test server on Minestom's floor and newest builds (scripts/boot-minestom.sh):
 * it starts, its commands run from the console, `debug` writes its report, and the server stops
 * cleanly.
 *
 * Everything a real plugin's Minestom entry does, in the same order, as the server's program
 * starts it, after `MinecraftServer.init()`:
 *
 *     XSampleMinestom.start();
 *
 * make the platform, join the family (its folder, board and player cache), declare permissions
 * and commands, turn modules on, and turn everything off as the server stops.
 */
public object XSampleMinestom {
    @Volatile
    private var platform: MinestomPlatform? = null

    /** Starts xSample, its files in [folder]`/xsample/`. Once: again does nothing until [stop]. */
    @JvmStatic
    @JvmOverloads
    public fun start(folder: Path = Paths.get("config")) {
        synchronized(this) {
            if (platform?.isStopped == false) return
            platform = start(MinestomPlatform("xsample", "xSample", "1.0.0", XSampleMinestom::class.java, folder))
        }
    }

    /** Stops xSample, if it's started: it does so by itself as the server stops. */
    @JvmStatic
    public fun stop() {
        platform?.stop()
    }

    /** Answers every Xena plugin's permission checks with [hook] ([MinestomPermissions.use]); `null` takes it away. */
    @JvmStatic
    public fun permissions(hook: BiFunction<Player, String, Boolean?>?) {
        MinestomPermissions.use(hook)
    }

    private fun start(platform: MinestomPlatform): MinestomPlatform {
        val family = platform.family
        // English from the code, read for each source's language.
        val translations = Translations.of(SampleMessages.catalog, emptyMap())
        val sample = XSample(
            platform, platform.players,
            lookup = family.players.asLookup(),
            registrar = platform.commands,
            about = platform::about,
            adminText = AdminText.of(translations, platform::locale),
            // The chat format, through Minestom's chat event.
            chat = { platform.chat() },
        )
        platform.permissions.sync(SamplePermissions.permissions + sample.admin.permissions.permissions)
        sample.enable()
        platform.events.subscribe(ServerStoppingEvent.TYPE) { sample.disable() }
        // The boot checks see it: the event comes on the server's first tick, after the program started every plugin.
        platform.events.subscribe(ServerStartedEvent.TYPE) { platform.log.info("The server is ticking") }
        platform.log.info("Enabled on ${platform.name} (Kotlin ${KotlinVersion.CURRENT})")
        return platform
    }
}
