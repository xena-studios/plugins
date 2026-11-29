package co.xenastudios.core.hytale

import co.xenastudios.core.common.family.Family
import co.xenastudios.core.common.family.FamilyLoad
import co.xenastudios.core.common.family.PlayerCache
import co.xenastudios.core.common.family.PlayerStore
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.scheduler.every
import co.xenastudios.core.jvm.config.JvmYaml
import co.xenastudios.core.jvm.family.JvmFamilyBoard
import co.xenastudios.core.jvm.platform.FolderStorage
import com.hypixel.hytale.server.core.plugin.PluginManager
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The family on Hytale (DECISIONS.md, "The family"): `mods/xena/`, beside each plugin's own
 * folder in `mods/`, the board every Xena plugin on the server shares, and the player cache on it.
 *
 * **The board is found on the other Xena plugins' main objects** ([HytaleBootstrap]), from
 * Hytale's plugin manager: the first Xena plugin to set up makes it, the others take it, and each
 * hands it out from then on.
 *
 * **Joins, quits and languages go into the player cache.** Hytale has no event for a player
 * changing their language, so the languages of the players online are compared every
 * [LANGUAGE_CHECK].
 *
 * Made by [HytalePlatform.family] as the plugin sets up, which reads `mods/xena/config.yml` there;
 * [reload] reads it again on a reload, from an async task.
 */
public class HytaleFamily internal constructor(private val platform: HytalePlatform) {

    /** The family's folder, `mods/xena/`, and its settings. */
    public val family: Family = Family(FolderStorage(platform.modsFolder.resolve(FOLDER)), board(platform), JvmYaml)

    /** What loading `mods/xena/config.yml` found as the plugin set up. */
    public val loaded: FamilyLoad = family.load()

    /** The family's player cache: names, last seen, languages, by UUID, kept in `mods/xena/`. */
    public val players: PlayerCache = PlayerCache(
        family.board, PlayerStore.InFile(family.folder), platform.scheduler, platform.clock, platform.log,
        platform.id, family.cacheSize,
    )

    init {
        for (problem in loaded.problems) platform.log.warn("mods/xena/config.yml: $problem")
        loaded.error?.let { platform.log.warn("mods/xena/config.yml couldn't be read, so the family's defaults are used: $it") }
        players.load()
        platform.events.subscribe(PlayerJoinEvent.TYPE) { event ->
            val locale = universe()?.player(event.player)?.let(HytaleLanguages::clientLocale)
            players.joined(event.player, event.name, locale)
        }
        platform.events.subscribe(PlayerQuitEvent.TYPE) { event -> players.left(event.player) }
        platform.scheduler.every(Where.Global, LANGUAGE_CHECK) {
            for (player in universe()?.players.orEmpty()) {
                val locale = HytaleLanguages.clientLocale(player) ?: continue
                if (players.clientLocale(player.ref) != locale) players.languageChanged(player.ref, locale)
            }
        }
    }

    /** Reads `mods/xena/config.yml` again: on a plugin's reload, off the server's threads. */
    public fun reload(): FamilyLoad = family.load()

    public companion object {
        /** The family's folder in `mods/`. */
        public const val FOLDER: String = "xena"

        /** How often the players' languages are compared with what the cache has. */
        public val LANGUAGE_CHECK: Duration = 5.seconds

        private fun board(platform: HytalePlatform): JvmFamilyBoard {
            val others = PluginManager.get().plugins.filter { it !== platform.bootstrap }
            val board = JvmFamilyBoard.fromShims(others, HytaleBootstrap.SHIM)
            platform.bootstrap.share(board.root)
            // Where the plugin's database finds the board for the family's backups.
            JvmFamilyBoard.server = board
            return board
        }
    }
}
