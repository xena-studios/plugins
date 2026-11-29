package co.xenastudios.core.minestom

import co.xenastudios.core.common.permission.Permission
import co.xenastudios.core.common.permission.PermissionRegistrar
import co.xenastudios.core.common.permission.PermissionResolver
import net.minestom.server.command.CommandSender
import net.minestom.server.entity.Player
import java.util.function.BiFunction

/**
 * Permissions on Minestom, which has none of its own: the server's program can hand every Xena
 * plugin one hook ([use]) that answers for a player and a node (`true`, `false`, or `null` for
 * "no answer"), such as a bridge to LuckPerms or its own ranks. Where the hook has no answer, or
 * there's no hook, the plugin's declared defaults apply by whether the player is an operator, as
 * [PermissionResolver] describes: a player is one at Minestom's permission level 2 or more
 * (`Player.setPermissionLevel`, vanilla's `/op` levels, 0 by default), and the console is always one.
 *
 * **One hook for every Xena plugin.** Each plugin carries its own relocated core, so a hook kept
 * in one plugin's class wouldn't reach another's: it's kept in the JVM's system properties under
 * [HOOK], as a JDK [BiFunction] of Minestom's own [Player], which every plugin reads alike. Set
 * it through any one plugin's entry (`XUtilitiesMinestom.permissions(hook)`), before or after
 * the plugins start: each check reads it.
 *
 * [sync] is the plugin's [PermissionRegistrar]: the declarations are only kept here.
 */
public class MinestomPermissions : PermissionRegistrar {
    private val resolver = PermissionResolver()

    override fun sync(permissions: List<Permission>) {
        resolver.sync(permissions)
    }

    /** Whether [sender] has [node]: a player through the hook and the defaults, anyone else (the console) as an operator. */
    public fun has(sender: CommandSender, node: String): Boolean {
        val player = sender as? Player ?: return resolver.has(node, operator = true) { null }
        val hook = hook()
        return resolver.has(node, isOperator(player)) { asked -> hook?.apply(player, asked) }
    }

    public companion object {
        /** Where the hook is kept, in the JVM's system properties. */
        public const val HOOK: String = "xena:minestom-permissions"

        /** The permission level from which a player is an operator for the plugins' defaults, as vanilla's `/gamemode` needs. */
        public const val OPERATOR_LEVEL: Int = 2

        /**
         * Makes [hook] answer every Xena plugin's permission checks, or with `null` takes the hook
         * away, so only the declared defaults decide. It's called on whichever thread checks (a
         * player's tick thread, the scheduler's), so it must be safe there and quick.
         */
        @JvmStatic
        public fun use(hook: BiFunction<Player, String, Boolean?>?) {
            if (hook == null) System.getProperties().remove(HOOK) else System.getProperties()[HOOK] = hook
        }

        /** The hook in use, or `null`. Something else under [HOOK] isn't one, and is ignored. */
        @JvmStatic
        public fun hook(): BiFunction<Player, String, Boolean?>? {
            @Suppress("UNCHECKED_CAST")
            return System.getProperties()[HOOK] as? BiFunction<Player, String, Boolean?>
        }

        /** Whether [player] is an operator for the plugins' defaults. */
        @JvmStatic
        public fun isOperator(player: Player): Boolean = player.permissionLevel >= OPERATOR_LEVEL
    }
}
