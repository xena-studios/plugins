package co.xenastudios.core.common.permission

import co.xenastudios.core.api.PlayerRef

/**
 * A player's meta values: the text a permissions plugin keeps beside their permissions, set per
 * player or per group (`/lp group vip meta set xteleport-warmup 2`), so ranks can have different
 * numbers rather than only a permission or not. LuckPerms calls them meta, Sponge options; each
 * platform's adapter has one ([NONE] where nothing keeps them) and asks the permissions plugin
 * only once something reads a value, never at startup.
 *
 * A meta value is only ever text; [int] reads a whole number from one. When the permissions
 * plugin has none, a plugin falls back to its config, or to numbered permissions.
 */
public fun interface PlayerMeta {
    /**
     * [player]'s value for [key] as their permissions plugin works it out (their own, or their
     * highest-weighted group's), or `null` if none is set or they aren't online. Any thread.
     */
    public fun value(player: PlayerRef, key: String): String?

    public companion object {
        /** Where nothing keeps meta values: every value is unset. */
        public val NONE: PlayerMeta = PlayerMeta { _, _ -> null }
    }
}

/**
 * [player]'s value for [key] as a whole number, or `null` if it's unset or isn't one (`2`, `-1`;
 * `2.0` and `2s` aren't): a value that isn't a number is the same as none, and the caller's
 * fallback applies.
 */
public fun PlayerMeta.int(player: PlayerRef, key: String): Int? = value(player, key)?.trim()?.toIntOrNull()
