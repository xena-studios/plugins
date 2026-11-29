package co.xenastudios.xmoney.hytale

import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.core.common.family.PlayerCache
import co.xenastudios.core.common.family.PlayerStore
import co.xenastudios.core.testing.FakePlatform
import com.hypixel.hytale.component.Holder
import com.hypixel.hytale.server.core.io.PacketHandler
import com.hypixel.hytale.server.core.modules.entity.player.ChunkTracker
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import com.hypixel.hytale.server.core.universe.PlayerRef as HytalePlayer

/**
 * xMoney's view of Hytale's players, with Hytale's own player objects (built without a
 * connection): who's online, and names for `/pay` and `/eco` from them first, then from the
 * family's cache of everyone who has joined. No client joins a server in CI.
 */
class HytaleMoneyServerTest {
    private val platform = FakePlatform()
    private val cache = PlayerCache(platform.family.board, PlayerStore.None, platform.scheduler, platform.clock, platform.log, "xmoney", 100)
    private val alex = player("Alex")
    private val steve = UUID.nameUUIDFromBytes("Steve".toByteArray()).toPlayerRef()
    private val server = HytaleMoneyServer(null, cache, { listOf(alex) }) { if (it == alex.uuid.toPlayerRef()) alex else null }

    @Test
    fun onlinePlayersFirst() {
        assertTrue(server.isOnline(alex.uuid.toPlayerRef()))
        assertEquals(listOf("Alex"), server.onlineNames())
        assertEquals(alex.uuid.toPlayerRef(), server.known("alex").get()?.player)
        assertEquals("Alex", server.cachedName(alex.uuid.toPlayerRef()))
    }

    @Test
    fun thenWhoeverHasJoined() {
        assertNull(server.known("Steve").get())
        cache.joined(steve, "Steve", null)
        assertFalse(server.isOnline(steve))
        assertEquals("Steve", server.known("steve").get()?.name)
        assertEquals("Steve", server.cachedName(steve))
    }

    private companion object {
        fun player(name: String): HytalePlayer = HytalePlayer::class.java
            .getConstructor(Holder::class.java, UUID::class.java, String::class.java, String::class.java, PacketHandler::class.java, ChunkTracker::class.java)
            .newInstance(null, UUID.nameUUIDFromBytes(name.toByteArray()), name, "en-US", null, null)
    }
}
