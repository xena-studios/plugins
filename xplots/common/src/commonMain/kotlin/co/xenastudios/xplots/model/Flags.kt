package co.xenastudios.xplots.model

/**
 * What the world may do in a field, besides its players: a field's flags, each `allow` or
 * `deny`, as bits of one number (the bits allowed). `deny`, every flag's default, is 1.x's
 * protection: nothing an explosion or a mob does changes a field, and fire, fluids and pistons
 * stop at a plot's edge. `allow` leaves that to the world (and to the server's own rules, such
 * as `mobGriefing`). The config's `protection` says what every field does, and
 * `/xplots field set <field> <flag> allow|deny` what one does; plot signs are always kept.
 * Read on every change the world makes in a field, so they're bits.
 */
public object Flags {
    /** Explosions break blocks, item frames and paintings in the field. */
    public const val EXPLOSIONS: Int = 1

    /** Fire burns blocks across a plot's edge, and on the paths. */
    public const val FIRE: Int = 2

    /** Water and lava flow across a plot's edge. */
    public const val FLUIDS: Int = 4

    /** Pistons push and pull blocks across a plot's edge. */
    public const val PISTONS: Int = 8

    /** Mobs change blocks in the field: endermen, ravagers, withers, silverfish, mobs trampling farmland. */
    public const val MOB_GRIEFING: Int = 16

    /** Every flag by its key, in the order players see them. */
    public val KEYS: List<String> = listOf("explosions", "fire", "fluids", "pistons", "mob-griefing")

    /** The flag's bit, or 0 for a key that's no flag. */
    public fun bit(key: String): Int = when (key) {
        "explosions" -> EXPLOSIONS
        "fire" -> FIRE
        "fluids" -> FLUIDS
        "pistons" -> PISTONS
        "mob-griefing" -> MOB_GRIEFING
        else -> 0
    }

    /** [defaults] (the config's) with a field's own flags from [overrides] on top. */
    public fun apply(defaults: Int, overrides: Map<String, String>): Int {
        var allowed = defaults
        for ((key, value) in overrides) {
            val bit = bit(key)
            if (bit == 0) continue
            allowed = when (value.lowercase()) {
                "allow" -> allowed or bit
                "deny" -> allowed and bit.inv()
                else -> allowed
            }
        }
        return allowed
    }

    /** `allow` or `deny`, as the flag is in [allowed]. */
    public fun shown(allowed: Int, bit: Int): String = if (allowed and bit != 0) "allow" else "deny"
}
