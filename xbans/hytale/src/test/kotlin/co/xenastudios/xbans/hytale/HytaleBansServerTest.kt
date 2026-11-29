package co.xenastudios.xbans.hytale

import co.xenastudios.core.api.toPlayerRef
import com.hypixel.hytale.component.Holder
import com.hypixel.hytale.server.core.io.PacketHandler
import com.hypixel.hytale.server.core.modules.entity.player.ChunkTracker
import java.net.InetSocketAddress
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import com.hypixel.hytale.server.core.universe.PlayerRef as HytalePlayer

/**
 * xBans' view of Hytale's players, with Hytale's own player objects (built without a
 * connection): who's online and by what name, what an address reads as, and what Hytale can't do
 * (block a command by name). No client joins a server in CI, so this is what's checked of it.
 */
class HytaleBansServerTest {
    private val alex = player("Alex")
    private val server = HytaleBansServer(null, { listOf(alex) }) { if (it == alex.uuid.toPlayerRef()) alex else null }

    @Test
    fun playersByUuid() {
        assertEquals(listOf(alex.uuid.toPlayerRef()), server.online())
        assertTrue(server.isOnline(alex.uuid.toPlayerRef()))
        assertEquals("Alex", server.name(alex.uuid.toPlayerRef()))
        val gone = UUID.randomUUID().toPlayerRef()
        assertFalse(server.isOnline(gone))
        assertNull(server.name(gone))
        assertFalse(server.hasPermission(gone, "xbans.command.ban"))
        assertEquals(0, server.weight(gone))
    }

    @Test
    fun addresses() {
        assertEquals("198.51.100.7", HytaleBansServer.address(InetSocketAddress("198.51.100.7", 5520)))
        assertNull(HytaleBansServer.address(null))
    }

    @Test
    fun noCommandIsBlockedByName() {
        // Hytale tells plugins nothing before a player's command runs.
        assertNull(server.commandNames("msg"))
    }

    @Test
    fun weightsGoDownFromAThousand() {
        val weights = HytaleBansServer.WEIGHTS
        assertEquals(1000, weights.first())
        assertEquals(1, weights.last())
        assertEquals(weights.sortedDescending(), weights.toList())
    }

    private companion object {
        fun player(name: String): HytalePlayer = HytalePlayer::class.java
            .getConstructor(Holder::class.java, UUID::class.java, String::class.java, String::class.java, PacketHandler::class.java, ChunkTracker::class.java)
            .newInstance(null, UUID.nameUUIDFromBytes(name.toByteArray()), name, "en-US", null, null)
    }
}
