package co.xenastudios.core.minestom

import co.xenastudios.core.common.permission.PermissionDefault
import co.xenastudios.core.common.permission.PermissionSet
import net.minestom.server.command.ConsoleSender
import net.minestom.server.entity.Player
import java.util.function.BiFunction
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

private object Nodes : PermissionSet("xsample") {
    val exclude = permission("leaderboard.exclude", "Kept off leaderboards.", PermissionDefault.NOBODY)
    val admin = permission("admin", "Everything.")
    val use = permission("use", "Everyone.", PermissionDefault.EVERYONE)
}

class MinestomPermissionsTest {
    @AfterTest
    fun noHook() {
        MinestomPermissions.use(null)
    }

    @Test
    fun `the console is an operator for the declared defaults`() {
        val permissions = MinestomPermissions()
        permissions.sync(Nodes.permissions)
        val console = ConsoleSender()
        assertTrue(permissions.has(console, Nodes.admin.node))
        assertTrue(permissions.has(console, Nodes.use.node))
        assertFalse(permissions.has(console, Nodes.exclude.node))
    }

    @Test
    fun `one hook in the system properties serves every plugin, and goes away again`() {
        val hook = BiFunction<Player, String, Boolean?> { _, node -> node == Nodes.exclude.node }
        MinestomPermissions.use(hook)
        assertSame(hook, MinestomPermissions.hook())
        assertSame(hook, System.getProperties()[MinestomPermissions.HOOK])
        MinestomPermissions.use(null)
        assertNull(MinestomPermissions.hook())
    }

    @Test
    fun `something else under the hook's name is ignored`() {
        System.getProperties()[MinestomPermissions.HOOK] = "not a hook"
        assertNull(MinestomPermissions.hook())
        assertEquals(2, MinestomPermissions.OPERATOR_LEVEL)
    }
}
