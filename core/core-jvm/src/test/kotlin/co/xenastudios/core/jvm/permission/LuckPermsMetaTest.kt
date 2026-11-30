package co.xenastudios.core.jvm.permission

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.permission.PlayerMeta
import co.xenastudios.core.common.permission.int
import net.luckperms.api.LuckPermsProvider
import java.util.UUID
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.uuid.toKotlinUuid

/** LuckPerms' meta through reflection, against a stand-in with LuckPerms' names (net.luckperms.api in the tests). */
class LuckPermsMetaTest {
    private val vip = UUID.randomUUID()
    private val nobody = UUID.randomUUID()
    private fun ref(uuid: UUID) = PlayerRef.of(uuid.toKotlinUuid())

    @AfterTest
    fun reset() {
        LuckPermsProvider.users = null
    }

    @Test
    fun readsAUsersMeta() {
        LuckPermsProvider.users = mapOf(vip to mapOf("xteleport-warmup" to "2", "prefix-ish" to "two"), nobody to emptyMap())
        val meta = assertNotNull(LuckPermsMeta.find(javaClass.classLoader))
        assertEquals("2", meta.value(ref(vip), "xteleport-warmup"))
        assertEquals(2, meta.int(ref(vip), "xteleport-warmup"))
        assertNull(meta.int(ref(vip), "prefix-ish"), "not a number: none")
        assertNull(meta.value(ref(nobody), "xteleport-warmup"))
        assertNull(meta.value(ref(UUID.randomUUID()), "xteleport-warmup"), "not loaded (offline)")
    }

    @Test
    fun nothingUntilLuckPermsIsEnabled() {
        val meta = assertNotNull(LuckPermsMeta.find(javaClass.classLoader))
        assertNull(meta.value(ref(vip), "xteleport-warmup"))
        LuckPermsProvider.users = mapOf(vip to mapOf("xteleport-warmup" to "3"))
        assertEquals("3", meta.value(ref(vip), "xteleport-warmup"))
    }

    @Test
    fun noLuckPermsIsNone() {
        // A loader that sees no LuckPerms: the platform's own class path alone.
        val bare = object : ClassLoader(null) {}
        assertNull(LuckPermsMeta.find(bare))
    }

    @Test
    fun theFirstSourceWins() {
        LuckPermsProvider.users = mapOf(vip to mapOf("a" to "luckperms", "b" to "luckperms"))
        val own = PlayerMeta { _, key -> if (key == "a") "own" else null }
        val both = LuckPermsMeta.either(own, LuckPermsMeta.find(javaClass.classLoader))
        assertEquals("own", both.value(ref(vip), "a"))
        assertEquals("luckperms", both.value(ref(vip), "b"))
        assertSame(own, LuckPermsMeta.either(own, null))
    }
}
