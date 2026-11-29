package co.xenastudios.core.hytale

import co.xenastudios.core.common.permission.Permission
import co.xenastudios.core.common.permission.PermissionRegistrar
import co.xenastudios.core.common.permission.PermissionResolver
import com.hypixel.hytale.server.core.permissions.PermissionsModule
import com.hypixel.hytale.server.core.permissions.provider.PermissionProvider
import java.util.UUID

/**
 * Permissions on Hytale: the server's permission providers answer (its own `permissions.json`,
 * or a permissions plugin that adds a provider), and when they say nothing about a node, the
 * plugin's declared defaults apply by whether the player is an operator, as [PermissionResolver]
 * describes.
 *
 * A provider's answer is read the way Hytale reads it: the player's own nodes first, then each of
 * their groups' (with the groups' parents), through Hytale's own matcher, which knows its
 * wildcards (`*`, `xutilities.*`) and denials (`-node`). Hytale's [com.hypixel.hytale.server.core.permissions.PermissionHolder]
 * answers only yes or no, which can't tell "denied" from "never set", so the providers are asked
 * directly. The groups Hytale adds by game mode (its virtual groups, for its builder tools) aren't
 * asked: no plugin of ours gives a node by game mode.
 *
 * **An operator is a player in `hytale:Admin`**, the group `/op` adds them to, whose `*` gives
 * every node there is. As on Sponge, a player given every node is asked nothing ([EVERYTHING]),
 * and the declared defaults decide for them: an operator gets what's for operators and not what
 * the plugin gives no one by default (an xStats leaderboard exclusion, an admin chat format). The
 * console is always an operator.
 *
 * [sync] is the plugin's [PermissionRegistrar]: the declarations are only kept here.
 */
public class HytalePermissions internal constructor(
    private val providers: () -> List<PermissionProvider>,
    private val matches: (Set<String>, String) -> Boolean?,
) : PermissionRegistrar {

    public constructor() : this(
        { PermissionsModule.get()?.providers.orEmpty() },
        { nodes, node -> PermissionsModule.hasPermission(nodes, node) },
    )

    private val resolver = PermissionResolver()

    override fun sync(permissions: List<Permission>) {
        resolver.sync(permissions)
    }

    /** Whether the player with this [uuid] has [node]. */
    public fun has(uuid: UUID, node: String): Boolean {
        val all = providers()
        val everything = answer(all, uuid, EVERYTHING) == true
        return resolver.has(node, isOperator(all, uuid)) { asked -> if (everything) null else answer(all, uuid, asked) }
    }

    /** Whether the console has [node]: it's an operator, and no provider speaks for it. */
    public fun console(node: String): Boolean = resolver.has(node, true) { null }

    /** Whether the player with this [uuid] is an operator for the plugin's defaults. */
    public fun isOperator(uuid: UUID): Boolean = isOperator(providers(), uuid)

    private fun isOperator(all: List<PermissionProvider>, uuid: UUID): Boolean = all.any { OPERATORS in it.getGroupsForUser(uuid).orEmpty() }

    // The first provider with an answer, and in each its player's nodes before their groups'.
    private fun answer(all: List<PermissionProvider>, uuid: UUID, node: String): Boolean? {
        for (provider in all) {
            matches(provider.getUserPermissions(uuid).orEmpty(), node)?.let { return it }
            for (group in provider.getGroupsForUser(uuid).orEmpty()) {
                matches(provider.getEffectiveGroupPermissions(group).orEmpty(), node)?.let { return it }
            }
        }
        return null
    }

    public companion object {
        /** A node no one gives: a player who has it is given every node. */
        public const val EVERYTHING: String = "xena.internal.granted-everything"

        /** The group an operator is in: Hytale's `/op` adds a player to it. */
        public const val OPERATORS: String = "hytale:Admin"
    }
}
