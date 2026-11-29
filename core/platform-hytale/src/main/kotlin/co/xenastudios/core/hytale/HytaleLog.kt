package co.xenastudios.core.hytale

import co.xenastudios.core.common.platform.Log
import com.hypixel.hytale.logger.HytaleLogger
import java.util.logging.Level

/**
 * The plugin's console lines through the logger Hytale gives each plugin, which its console shows
 * by the plugin's name with a `|P`: `[2026/11/28 12:00:00   WARN] [xSample|P] ...`. Boot tests
 * find our warnings by it.
 */
internal class HytaleLog(private val logger: HytaleLogger) : Log {
    override fun info(message: String) {
        logger.at(Level.INFO).log(message)
    }

    override fun warn(message: String, cause: Throwable?) {
        val line = logger.at(Level.WARNING)
        (if (cause == null) line else line.withCause(cause)).log(message)
    }

    override fun error(message: String, cause: Throwable?) {
        val line = logger.at(Level.SEVERE)
        (if (cause == null) line else line.withCause(cause)).log(message)
    }
}
