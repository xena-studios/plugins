package co.xenastudios.core.hytale

import co.xenastudios.core.jvm.family.JvmFamilyBoard
import com.hypixel.hytale.server.core.plugin.JavaPlugin
import com.hypixel.hytale.server.core.plugin.JavaPluginInit
import java.util.concurrent.CopyOnWriteArrayList
import java.util.function.Supplier
import kotlin.concurrent.Volatile

/**
 * What every Xena plugin's Hytale main class extends: Hytale makes the class `manifest.json`
 * names (`Main`) with its [JavaPluginInit], then calls `setup()`, `start()` and, as the server
 * stops or the plugin is unloaded, `shutdown()`:
 *
 *     class XSampleHytale(init: JavaPluginInit) : HytaleBootstrap(init) {
 *         override fun setup() { val platform = HytalePlatform(this, "xSample", "1.0.0") ... }
 *     }
 *
 * The plugin makes its [HytalePlatform] in `setup()`, and the platform stops with `shutdown()`,
 * which this class keeps for itself.
 *
 * It's how the Xena plugins on a server find each other's family board (DECISIONS.md, "The
 * family"): Hytale has no registry for objects plugins share, so the board goes on each plugin's
 * main object, which hands it out as a JDK [Supplier] ([JvmFamilyBoard.fromShims], by this
 * class's name in whatever package the plugin relocated its core to), as on Sponge. Its name is
 * kept by the jar's R8 rules.
 */
public abstract class HytaleBootstrap(init: JavaPluginInit) : JavaPlugin(init), Supplier<Any?> {

    @Volatile
    private var board: Any? = null

    private val stops = CopyOnWriteArrayList<() -> Unit>()

    /** The family board this plugin shares, once its platform found it. */
    final override fun get(): Any? = board

    internal fun share(root: Any) {
        board = root
    }

    /** Runs [stop] as the plugin shuts down, last added first. */
    internal fun onShutdown(stop: () -> Unit) {
        stops.add(0, stop)
    }

    /** Stops the plugin's platform: its last saves, its scheduler, its commands. */
    final override fun shutdown() {
        for (stop in stops) {
            try {
                stop()
            } catch (e: Exception) {
                logger.at(java.util.logging.Level.SEVERE).withCause(e).log("Stopping failed")
            }
        }
        stops.clear()
    }

    internal companion object {
        /** The class name [JvmFamilyBoard.fromShims] looks for, in any package. */
        const val SHIM: String = "core.hytale.HytaleBootstrap"
    }
}
