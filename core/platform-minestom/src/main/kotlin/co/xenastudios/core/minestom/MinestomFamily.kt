package co.xenastudios.core.minestom

import co.xenastudios.core.common.family.Family
import co.xenastudios.core.common.family.FamilyLoad
import co.xenastudios.core.common.family.PlayerCache
import co.xenastudios.core.common.family.PlayerStore
import co.xenastudios.core.jvm.config.JvmYaml
import co.xenastudios.core.jvm.family.JvmFamilyBoard
import co.xenastudios.core.jvm.platform.FolderStorage
import net.minestom.server.event.player.PlayerDisconnectEvent
import net.minestom.server.event.player.PlayerSettingsChangeEvent
import net.minestom.server.event.player.PlayerSpawnEvent
import java.util.concurrent.ConcurrentMap

/**
 * The family on Minestom (DECISIONS.md, "The family"): `<folder>/xena/`, beside each plugin's own
 * folder, the board every Xena plugin on the server shares, and the player cache on it.
 *
 * **The board is in the JVM's system properties,** under `xena:board`, as on NeoForge: Minestom
 * has no registry for objects plugins share, and every plugin is on the program's class path, so
 * the first plugin's board is taken with `putIfAbsent`, which is atomic there. It's a map of JDK
 * objects, never a string, so `System.getProperty` and the property listings never see it.
 *
 * **Joins, quits and language changes go into the player cache.** A client sends its settings in
 * the configuration phase, before it spawns, so the language it joins with is usually its own;
 * Minestom's `PlayerSettingsChangeEvent` gives every change after that.
 *
 * Made by [MinestomPlatform.family] as the plugin starts, which reads `xena/config.yml` there;
 * [reload] reads it again on a reload, from an async task.
 */
public class MinestomFamily internal constructor(private val platform: MinestomPlatform) {

    /** The family's folder, `<folder>/xena/`, and its settings. */
    public val family: Family = Family(FolderStorage(platform.configRoot.resolve(FOLDER)), board(platform), JvmYaml)

    /** What loading `xena/config.yml` found as the plugin started. */
    public val loaded: FamilyLoad = family.load()

    /** The family's player cache: names, last seen, languages, by UUID, kept in `xena/`. */
    public val players: PlayerCache = PlayerCache(
        family.board, PlayerStore.InFile(family.folder), platform.scheduler, platform.clock, platform.log,
        platform.id, family.cacheSize,
    )

    init {
        for (problem in loaded.problems) platform.log.warn("xena/config.yml: $problem")
        loaded.error?.let { platform.log.warn("xena/config.yml couldn't be read, so the family's defaults are used: $it") }
        players.load()
        platform.listen(PlayerSpawnEvent::class.java) { event ->
            if (!event.isFirstSpawn) return@listen
            val player = event.player
            players.joined(player.ref, player.username, MinestomLanguages.clientLocale(player))
        }
        platform.listen(PlayerSettingsChangeEvent::class.java) { event ->
            val player = event.player
            // Settings sent before the player spawned are the ones they join with.
            if (player.instance == null) return@listen
            val locale = MinestomLanguages.clientLocale(player)
            if (players.clientLocale(player.ref) != locale) players.languageChanged(player.ref, locale)
        }
        platform.listen(PlayerDisconnectEvent::class.java) { event -> players.left(event.player.ref) }
    }

    /** Reads `xena/config.yml` again: on a plugin's reload, off the server's threads. */
    public fun reload(): FamilyLoad = family.load()

    public companion object {
        /** The family's folder, beside each plugin's. */
        public const val FOLDER: String = "xena"

        private fun board(platform: MinestomPlatform): JvmFamilyBoard {
            val made = JvmFamilyBoard.newRoot()
            val found = System.getProperties().putIfAbsent(JvmFamilyBoard.NAME, made) ?: made
            val board = if (!JvmFamilyBoard.isRoot(found)) {
                // Something else took the name: the family still works within this plugin, alone.
                platform.log.warn("${JvmFamilyBoard.NAME} in the system properties isn't the family's board, so this plugin keeps its own")
                JvmFamilyBoard(made)
            } else {
                @Suppress("UNCHECKED_CAST")
                JvmFamilyBoard(found as ConcurrentMap<String, Any>)
            }
            // Where the plugin's database finds the board for the family's backups.
            JvmFamilyBoard.server = board
            return board
        }
    }
}
