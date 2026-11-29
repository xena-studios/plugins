package co.xenastudios.xstats.hytale

import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.xstats.data.Event
import co.xenastudios.xstats.stat.Catalog
import com.hypixel.hytale.component.Holder
import com.hypixel.hytale.server.core.io.PacketHandler
import com.hypixel.hytale.server.core.modules.entity.player.ChunkTracker
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import com.hypixel.hytale.server.core.universe.PlayerRef as HytalePlayer

/**
 * xStats' reading of a Hytale player, with Hytale's own player objects (built without a
 * connection): their name, and nothing of Minecraft's counters, which Hytale doesn't keep.
 */
class HytaleStatsServerTest {
    private val alex = player("Alex")
    private val server = HytaleStatsServer(null, { listOf(alex) }) { if (it == alex.uuid.toPlayerRef()) alex else null }

    @Test
    fun aReadingHasTheirNameAndNoMinecraftStats() {
        val snapshot = Catalog.Snapshot(emptyList())
        val sample = server.read(alex.uuid.toPlayerRef(), snapshot, quit = true, placeholders = true)!!
        assertEquals("Alex", sample.name)
        assertTrue(sample.quit)
        assertTrue(sample.raw.all { it == Event.Sample.NOT_READ })
        assertNull(server.read(UUID.randomUUID().toPlayerRef(), snapshot, quit = false, placeholders = true))
    }

    @Test
    fun online() {
        assertEquals(listOf(alex.uuid.toPlayerRef()), server.online())
        assertTrue(server.isOnline(alex.uuid.toPlayerRef()))
    }

    private companion object {
        fun player(name: String): HytalePlayer = HytalePlayer::class.java
            .getConstructor(Holder::class.java, UUID::class.java, String::class.java, String::class.java, PacketHandler::class.java, ChunkTracker::class.java)
            .newInstance(null, UUID.nameUUIDFromBytes(name.toByteArray()), name, "en-US", null, null)
    }
}
