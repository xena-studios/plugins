package co.xenastudios.core.sponge

import co.xenastudios.core.common.permission.PermissionDefault
import co.xenastudios.core.common.permission.PermissionResolver
import co.xenastudios.core.common.permission.PermissionSet
import org.spongepowered.api.util.Tristate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private object Nodes : PermissionSet("xstats") {
    val exclude = permission("leaderboard.exclude", "Kept off leaderboards.", PermissionDefault.NOBODY)
    val admin = permission("admin", "Everything.")
}

class SpongePermissionsTest {
    @Test
    fun `the service's answer counts for a subject not given everything`() {
        assertEquals(true, SpongePermissions.answer(Tristate.TRUE, everything = false))
        assertEquals(false, SpongePermissions.answer(Tristate.FALSE, everything = false))
        assertNull(SpongePermissions.answer(Tristate.UNDEFINED, everything = false))
    }

    @Test
    fun `a subject given everything gets the declared defaults, as a Bukkit operator does`() {
        assertNull(SpongePermissions.answer(Tristate.TRUE, everything = true))
        val resolver = PermissionResolver()
        resolver.sync(Nodes.permissions)
        val ask = { _: String -> SpongePermissions.answer(Tristate.TRUE, everything = true) }
        assertFalse(resolver.has(Nodes.exclude.node, operator = true, explicit = ask))
        assertTrue(resolver.has(Nodes.admin.node, operator = true, explicit = ask))
    }
}
