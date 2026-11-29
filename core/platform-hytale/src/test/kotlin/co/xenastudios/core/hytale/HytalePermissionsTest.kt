package co.xenastudios.core.hytale

import co.xenastudios.core.common.permission.PermissionDefault
import co.xenastudios.core.common.permission.PermissionSet
import com.hypixel.hytale.server.core.permissions.PermissionsModule
import com.hypixel.hytale.server.core.permissions.provider.PermissionProvider
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private object Nodes : PermissionSet("xstats") {
    val exclude = permission("leaderboard.exclude", "Kept off leaderboards.", PermissionDefault.NOBODY)
    val admin = permission("admin", "Everything.")
    val top = permission("top", "The leaderboards.", PermissionDefault.EVERYONE)
}

/** A permission provider holding a few players' nodes and groups, as `permissions.json` would. */
private class Provider(
    val users: Map<UUID, Set<String>> = emptyMap(),
    val memberships: Map<UUID, Set<String>> = emptyMap(),
    val groups: Map<String, Set<String>> = emptyMap(),
) : PermissionProvider {
    override fun getName() = "test"
    override fun getUserPermissions(uuid: UUID) = users[uuid].orEmpty()
    override fun getGroupsForUser(uuid: UUID) = memberships[uuid].orEmpty()
    override fun getEffectiveGroupPermissions(group: String) = groups[group].orEmpty()
    override fun getGroupPermissions(group: String) = groups[group].orEmpty()
    override fun getGroupParent(group: String): String? = null
    override fun getAllRegisteredGroups() = groups.keys
    override fun getUsersWithPermission(node: String) = emptySet<UUID>()
    override fun addUserPermissions(uuid: UUID, nodes: Set<String>) = Unit
    override fun removeUserPermissions(uuid: UUID, nodes: Set<String>) = Unit
    override fun addGroupPermissions(group: String, nodes: Set<String>) = Unit
    override fun removeGroupPermissions(group: String, nodes: Set<String>) = Unit
    override fun addUserToGroup(uuid: UUID, group: String) = Unit
    override fun removeUserFromGroup(uuid: UUID, group: String) = Unit
    override fun setUserGroup(uuid: UUID, group: String) = Unit
}

class HytalePermissionsTest {
    private val op = UUID.randomUUID()
    private val player = UUID.randomUUID()
    private val denied = UUID.randomUUID()

    // Hytale's own matcher, as the server uses it: wildcards and `-` denials.
    private fun permissions(provider: Provider) = HytalePermissions({ listOf(provider) }, PermissionsModule::hasPermission).apply { sync(Nodes.permissions) }

    private val provider = Provider(
        users = mapOf(player to setOf("xstats.admin"), denied to setOf("-xstats.top")),
        memberships = mapOf(op to setOf(HytalePermissions.OPERATORS)),
        groups = mapOf(HytalePermissions.OPERATORS to setOf("*")),
    )

    @Test
    fun `an operator, given every node by Hytale's star, gets what's for operators and not what's for no one`() {
        val permissions = permissions(provider)
        assertTrue(permissions.isOperator(op))
        assertTrue(permissions.has(op, Nodes.admin.node))
        assertFalse(permissions.has(op, Nodes.exclude.node))
    }

    @Test
    fun `a player's own nodes count, denials too, and the defaults decide the rest`() {
        val permissions = permissions(provider)
        assertTrue(permissions.has(player, Nodes.admin.node))
        assertTrue(permissions.has(player, Nodes.top.node))
        assertFalse(permissions.has(player, Nodes.exclude.node))
        assertFalse(permissions.has(denied, Nodes.top.node))
        assertFalse(permissions.has(denied, Nodes.admin.node))
    }

    @Test
    fun `a group's wildcard gives its nodes`() {
        val member = UUID.randomUUID()
        val permissions = permissions(Provider(memberships = mapOf(member to setOf("staff")), groups = mapOf("staff" to setOf("xstats.*"))))
        assertFalse(permissions.isOperator(member))
        assertTrue(permissions.has(member, Nodes.admin.node))
    }

    @Test
    fun `the console is an operator`() {
        val permissions = permissions(Provider())
        assertTrue(permissions.console(Nodes.admin.node))
        assertFalse(permissions.console(Nodes.exclude.node))
    }
}
