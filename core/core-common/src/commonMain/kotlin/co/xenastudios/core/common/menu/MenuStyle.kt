package co.xenastudios.core.common.menu

import co.xenastudios.core.common.config.Config
import co.xenastudios.core.common.config.ConfigGroup
import co.xenastudios.core.common.config.ConfigKey
import co.xenastudios.core.common.config.ConfigSection

/** One of a screen's controls: the item it shows and its slot, in the top or bottom row. */
public class Control(public val item: String, public val slot: Int) {
    override fun equals(other: Any?): Boolean = other is Control && other.item == item && other.slot == slot

    override fun hashCode(): Int = item.hashCode() * 31 + slot

    override fun toString(): String = "$item@$slot"
}

/**
 * How [Flows]' screens look: each a chest of six rows, the top row for [back], the [summary] of
 * what's chosen so far and [cancel], the bottom one for the pages, [search], [typed] and
 * [confirm], and the four rows between for the choices. Every slot of the top and bottom rows
 * no control takes shows [filler]. Owners set it in a plugin's `menus.yml` ([MenuStyleSection]).
 */
public class MenuStyle(
    public val back: Control = Control("minecraft:arrow", 0),
    public val summary: Control = Control("minecraft:book", 4),
    public val cancel: Control = Control("minecraft:barrier", 8),
    public val previous: Control = Control("minecraft:arrow", 45),
    public val search: Control = Control("minecraft:compass", 47),
    public val typed: Control = Control("minecraft:name_tag", 49),
    public val confirm: Control = Control("minecraft:lime_wool", 49),
    public val next: Control = Control("minecraft:arrow", 53),
    /** What a choice that can't be picked shows as, greyed out. */
    public val refused: String = "minecraft:gray_dye",
    /** The empty slots of the top and bottom rows; `null` leaves them empty. */
    public val filler: String? = "minecraft:gray_stained_glass_pane",
    /** What each chosen step shows as on the confirm screen. */
    public val chosen: String = "minecraft:paper",
) {
    init {
        for (control in listOf(back, summary, cancel, previous, search, typed, confirm, next)) {
            require(control.slot in TOP || control.slot in BOTTOM) { "a control's slot is in the top row (0-8) or the bottom row (45-53), not ${control.slot}" }
        }
    }

    public companion object {
        /** The top row's slots. */
        public val TOP: IntRange = 0..8

        /** The bottom row's slots. */
        public val BOTTOM: IntRange = 45..53

        /** The slots choices take: the four rows between. */
        public val CONTENT: IntRange = 9..44

        // After the rows, which making it checks against.
        /** The defaults, as [MenuStyleSection] writes them. */
        public val DEFAULT: MenuStyle = MenuStyle()
    }
}

/**
 * [MenuStyle] in a plugin's `menus.yml`: each control's item and slot, the greyed-out item and
 * the filler. Every plugin with flows has the same keys, so its screens and xPerms' look alike.
 */
public class MenuStyleSection(parent: ConfigGroup, name: String = "screens") : ConfigSection(
    parent, name,
    "How every menu's screens look: six rows, the top and bottom ones for the controls, the four",
    "between for the choices. A control's slot is in the top row (0 to 8) or the bottom one",
    "(45 to 53); items are Minecraft's ids. Words are in lang/.",
) {
    private val d = MenuStyle.DEFAULT
    public val back: ControlSection = ControlSection(this, "back", d.back, "Goes back a step. Not shown on a flow's first screen.")
    public val summary: ControlSection = ControlSection(this, "summary", d.summary, "Lists what's chosen so far.")
    public val cancel: ControlSection = ControlSection(this, "cancel", d.cancel, "Closes the menu, applying nothing.")
    public val previous: ControlSection = ControlSection(this, "previous", d.previous, "The page before, on a list of more than one page.")
    public val search: ControlSection = ControlSection(this, "search", d.search, "Asks in chat what to look for, and shows only what matches.")
    public val typed: ControlSection = ControlSection(this, "typed", d.typed, "Asks in chat for a choice that isn't listed (a name, a duration, a reason).")
    public val confirm: ControlSection = ControlSection(this, "confirm", d.confirm, "On the last screen: applies everything chosen.")
    public val next: ControlSection = ControlSection(this, "next", d.next, "The next page.")
    public val refused: ConfigKey<String> = string("refused", d.refused, "What a choice the player can't pick shows as, greyed out, with why under it.")
    public val filler: ConfigKey<String> = string("filler", d.filler ?: "", "What fills the top and bottom rows' empty slots; empty for nothing.")
    public val chosen: ConfigKey<String> = string("chosen", d.chosen, "What each choice shows as on the confirm screen.")

    /** The style [config] sets: a control in a slot outside the top and bottom rows keeps its default. */
    public fun style(config: Config): MenuStyle = MenuStyle(
        back.control(config), summary.control(config), cancel.control(config), previous.control(config),
        search.control(config), typed.control(config), confirm.control(config), next.control(config),
        config[refused], config[filler].ifBlank { null }, config[chosen],
    )

    /** One control: its item and slot. */
    public class ControlSection(parent: ConfigGroup, name: String, private val default: Control, comment: String) : ConfigSection(parent, name, comment) {
        public val item: ConfigKey<String> = string("item", default.item, "Its item.")
        public val slot: ConfigKey<Int> = int("slot", default.slot, "Its slot: 0 to 8 (top row) or 45 to 53 (bottom row).", min = 0, max = 53)

        /** The control [config] sets. */
        public fun control(config: Config): Control {
            val at = config[slot]
            return Control(config[item], if (at in MenuStyle.TOP || at in MenuStyle.BOTTOM) at else default.slot)
        }
    }
}
