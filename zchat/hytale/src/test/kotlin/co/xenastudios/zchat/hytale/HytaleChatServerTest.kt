package co.xenastudios.zchat.hytale

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.toPlayerRef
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
 * zChat's view of Hytale's players, with Hytale's own player objects (built without a
 * connection): names, and who Hytale hides from whom, which zChat's mentions, /msg and social
 * spy respect. No client joins a server in CI, so this is what's checked of it.
 */
class HytaleChatServerTest {
    private val alex = player("Alex")
    private val sam = player("Sam")
    private val players = listOf(alex, sam).associateBy { it.uuid.toPlayerRef() }
    private val server = HytaleChatServer(null) { players[it] }

    private val alexRef: PlayerRef = alex.uuid.toPlayerRef()
    private val samRef: PlayerRef = sam.uuid.toPlayerRef()
    private val gone: PlayerRef = UUID.randomUUID().toPlayerRef()

    @Test
    fun namesAreUsernames() {
        assertEquals("Alex", server.name(alexRef))
        assertEquals("Alex", server.displayName(alexRef).plain())
        assertNull(server.name(gone))
        assertEquals("", server.displayName(gone).plain())
    }

    @Test
    fun hiddenPlayersAreUnseen() {
        assertTrue(server.canSee(alexRef, samRef))
        hidden(alex).add(sam.uuid)
        assertFalse(server.canSee(alexRef, samRef))
        // Only from Alex: Sam still sees Alex.
        assertTrue(server.canSee(samRef, alexRef))
        hidden(alex).remove(sam.uuid)
        assertTrue(server.canSee(alexRef, samRef))
    }

    @Test
    fun theOfflineHaveNoPermissions() {
        assertFalse(server.has(gone, "zchat.command.msg"))
    }

    private companion object {
        // Who Hytale hides from [viewer], as hidePlayer keeps it: hidePlayer itself also tells
        // Hytale's player list, a module only a running server has.
        @Suppress("UNCHECKED_CAST")
        fun hidden(viewer: HytalePlayer): MutableSet<UUID> = viewer.hiddenPlayersManager.let { manager ->
            manager.javaClass.getDeclaredField("hiddenPlayers").apply { isAccessible = true }.get(manager) as MutableSet<UUID>
        }

        fun player(name: String): HytalePlayer = HytalePlayer::class.java
            .getConstructor(Holder::class.java, UUID::class.java, String::class.java, String::class.java, PacketHandler::class.java, ChunkTracker::class.java)
            .newInstance(null, UUID.nameUUIDFromBytes(name.toByteArray()), name, "en-US", null, null)
    }
}
