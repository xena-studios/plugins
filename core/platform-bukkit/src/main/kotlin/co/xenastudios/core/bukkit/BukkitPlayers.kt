package co.xenastudios.core.bukkit

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.bukkit.modern.entityById
import co.xenastudios.core.common.command.CommandSource
import co.xenastudios.core.common.command.OnlinePlayers
import org.bukkit.Server
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import kotlin.uuid.Uuid
import kotlin.uuid.toJavaUuid

/**
 * The online players a command source can see, for the `player` argument: a player hidden from
 * another (`hidePlayer`, a vanish plugin) can't be named or completed by them. The console sees
 * everyone.
 */
internal class BukkitPlayers(private val server: Server, private val byServer: Boolean = true) : OnlinePlayers, Entities {

    override fun find(name: String, viewer: CommandSource): PlayerRef? {
        val player = server.getPlayerExact(name) ?: return null
        return if (canSee(viewer, player)) player.ref else null
    }

    override fun names(viewer: CommandSource): List<String> {
        val seer = viewer.player?.online(server)
        return server.onlinePlayers.filter { seer == null || seer.canSee(it) }.map { it.name }
    }

    private fun canSee(viewer: CommandSource, player: Player): Boolean {
        val seer = viewer.player?.online(server) ?: return true
        return seer.canSee(player)
    }

    /**
     * Entities by UUID, for the scheduler: by the server from 1.11 ([byServer]), by looking through
     * the worlds before. This class, not a lambda, so one class fewer as the server starts.
     */
    override fun find(uuid: Uuid): Entity? = if (byServer) modern(uuid) else legacy(uuid)

    // Its own function, so only a server with Server.getEntity(UUID) runs the code that calls it.
    private fun modern(uuid: Uuid): Entity? = server.entityById(uuid.toJavaUuid())?.takeIf(::present)

    // Players are a map lookup; anything else means looking through every world, which only
    // work tied to a mob does, and only on servers before 1.11.
    private fun legacy(uuid: Uuid): Entity? {
        val id = uuid.toJavaUuid()
        return server.getPlayer(id) ?: server.worlds.firstNotNullOfOrNull { world -> world.entities.firstOrNull { it.uniqueId == id } }?.takeIf(::present)
    }

    companion object {
        // A dead player is still there, and respawns; a mob that died or was removed isn't.
        private fun present(entity: Entity): Boolean = entity is Player || entity.isValid
    }
}
