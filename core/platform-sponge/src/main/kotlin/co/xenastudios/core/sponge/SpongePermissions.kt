package co.xenastudios.core.sponge

import co.xenastudios.core.common.permission.Permission
import co.xenastudios.core.common.permission.PermissionRegistrar
import co.xenastudios.core.common.permission.PermissionResolver
import org.spongepowered.api.SystemSubject
import org.spongepowered.api.service.permission.Subject
import org.spongepowered.api.util.Tristate

/**
 * Permissions on Sponge: the server's permission service answers (LuckPerms, or Sponge's own),
 * and when it says nothing about a node, the plugin's declared defaults apply by whether the
 * subject is an operator, as [PermissionResolver] describes.
 *
 * **A subject given every node is asked nothing.** Sponge's own service gives an operator every
 * node there is (as a `*` does under a permissions plugin), so it would answer yes to nodes the
 * plugin declares for no one by default: an operator excluded from xStats' leaderboards, given
 * every xMarket discount, chatting in zChat's admin format. A subject that has [EVERYTHING], a
 * node no one gives, is taken as given everything, and the declared defaults decide for them, as
 * they do for a Bukkit operator: an operator gets what's for operators and not what's for no one. Sponge has no API for operators, so a player is one when the service grants them
 * vanilla's level-2 `/gamemode` (`minecraft.command.gamemode`), which is what an operator is to
 * Sponge's own service; the console is always one.
 *
 * [sync] is the plugin's [PermissionRegistrar]: the declarations are only kept here.
 */
public class SpongePermissions : PermissionRegistrar {
    private val resolver = PermissionResolver()

    override fun sync(permissions: List<Permission>) {
        resolver.sync(permissions)
    }

    /** Whether [subject] has [node]. */
    public fun has(subject: Subject, node: String): Boolean {
        val everything = subject.permissionValue(EVERYTHING) == Tristate.TRUE
        return resolver.has(node, isOperator(subject)) { asked -> answer(subject.permissionValue(asked), everything) }
    }

    public companion object {
        /** A node no one gives: a subject that has it is given every node. */
        public const val EVERYTHING: String = "xena.internal.granted-everything"

        /**
         * What the service's [value] for a node says, for a subject who is or isn't given
         * [everything]: nothing (`null`, so the declared defaults decide) for one given everything.
         */
        internal fun answer(value: Tristate, everything: Boolean): Boolean? = when {
            everything -> null
            value == Tristate.TRUE -> true
            value == Tristate.FALSE -> false
            else -> null
        }

        /** What an operator has on Sponge without a permission plugin: vanilla's level-2 commands. */
        public const val OPERATOR_NODE: String = "minecraft.command.gamemode"

        /** Whether [subject] is an operator for the plugin's defaults. */
        public fun isOperator(subject: Subject): Boolean = subject is SystemSubject || subject.hasPermission(OPERATOR_NODE)
    }
}
