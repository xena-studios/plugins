package co.xenastudios.xvanish.hytale

import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.xvanish.Switch
import com.hypixel.hytale.component.Holder
import com.hypixel.hytale.server.core.io.PacketHandler
import com.hypixel.hytale.server.core.modules.entity.player.ChunkTracker
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import com.hypixel.hytale.server.core.universe.PlayerRef as HytalePlayer

/**
 * xVanish's Hytale adapter, with Hytale's own player objects (built without a connection): who's
 * online, which switches Hytale has listeners for, and that a player is never hidden from
 * themselves. Hiding itself goes through Hytale's player list, which only a running server has.
 */
class HytaleVanishServerTest {
    private val alex = player("Alex")
    private val server = HytaleVanishServer(null, { if (it == alex.uuid.toPlayerRef()) alex else null }) { listOf(alex) }

    @Test
    fun players() {
        assertEquals(listOf(alex.uuid.toPlayerRef()), server.online().toList())
        assertEquals("Alex", server.name(alex.uuid.toPlayerRef()))
        val gone = UUID.randomUUID().toPlayerRef()
        assertNull(server.name(gone))
        assertFalse(server.hasPermission(gone, "xvanish.command.vanish"))
    }

    @Test
    fun whatHytaleHasListenersFor() {
        assertEquals(setOf(Switch.PLAYERS, Switch.INVULNERABLE, Switch.CHAT), HytaleVanishServer.FEATURES.switches)
        // Each viewer is told one by one: Hytale has no hidden-by-default.
        assertFalse(server.hiddenByDefault(alex.uuid.toPlayerRef(), true))
    }

    @Test
    fun nobodyIsHiddenFromThemselves() {
        server.hide(alex.uuid.toPlayerRef(), alex.uuid.toPlayerRef())
        assertFalse(alex.hiddenPlayersManager.isPlayerHidden(alex.uuid))
    }

    private companion object {
        fun player(name: String): HytalePlayer = HytalePlayer::class.java
            .getConstructor(Holder::class.java, UUID::class.java, String::class.java, String::class.java, PacketHandler::class.java, ChunkTracker::class.java)
            .newInstance(null, UUID.nameUUIDFromBytes(name.toByteArray()), name, "en-US", null, null)
    }
}
