package co.xenastudios.xbans.config

import co.xenastudios.core.common.Outcome
import co.xenastudios.core.common.config.ConfigContext
import co.xenastudios.core.common.config.ConfigGroup
import co.xenastudios.core.common.config.ConfigKey
import co.xenastudios.core.common.config.ConfigSchema
import co.xenastudios.core.common.config.ConfigSection
import co.xenastudios.core.common.config.ConfigType
import co.xenastudios.core.common.config.YamlNode
import co.xenastudios.core.common.menu.MenuStyleSection
import co.xenastudios.xbans.model.Length

/**
 * xBans' `menus.yml`: how `/punish`, `/history`, `/alts` and `/reports` look, and the presets
 * they offer. Read the first time a menu opens and again after `/xbans reload`, never as the
 * server starts. The menus have no rules of their own: what they offer is checked by the same
 * code as the commands (decisions/2026-11-30-xbans-menus.md).
 */
public object XBansMenusConfig : ConfigSchema(
    1,
    "xBans' menus: /punish, /history, /alts, /report and /reports. Words are in lang/.",
    "Docs: https://plugins.xenastudios.co/xbans/menus/",
    "",
    "Items are Minecraft's ids (minecraft:iron_axe). Apply changes with /xbans reload.",
) {
    public val punish: Punish = Punish(this)
    public val items: Items = Items(this)
    public val lookups: Lookups = Lookups(this)

    /** How every screen looks: the core's controls, the same keys as every Xena plugin's menus. */
    public val screens: MenuStyleSection = MenuStyleSection(this)

    public class Punish(parent: ConfigGroup) : ConfigSection(parent, "punish", "/punish: what its steps offer.") {
        public val durations: ConfigKey<List<Length>> = list(
            "durations", Length.TYPE, listOf("1h", "1d", "3d", "7d", "30d").map { Length.parse(it)!! },
            "The lengths offered for a temporary ban or mute (\"type one\" takes any other). Those",
            "longer than a staff member's staff-limits are greyed out.",
        )
        public val reasons: ConfigKey<List<String>> = stringList(
            "reasons", listOf("Hacking", "Spamming", "Griefing", "Inappropriate language", "Advertising", "Harassment"),
            "The reasons offered for a custom punishment (\"type one\" takes any other).",
        )
        public val revokeReasons: ConfigKey<List<String>> = stringList(
            "revoke-reasons", listOf("Appealed", "Served", "A mistake"),
            "The reasons offered when lifting a punishment from /history.",
        )
        public val closeNotes: ConfigKey<List<String>> = stringList(
            "close-notes", listOf("Handled", "Punished", "Not enough proof"),
            "The notes offered when closing a report from /reports (\"type one\" takes any other).",
        )
    }

    public class Items(parent: ConfigGroup) : ConfigSection(parent, "items", "The items the menus show.") {
        public val ban: ConfigKey<String> = string("ban", "minecraft:iron_axe", "A ban.")
        public val tempban: ConfigKey<String> = string("tempban", "minecraft:stone_axe", "A temporary ban.")
        public val ipban: ConfigKey<String> = string("ipban", "minecraft:diamond_axe", "An IP ban.")
        public val mute: ConfigKey<String> = string("mute", "minecraft:string", "A mute.")
        public val tempmute: ConfigKey<String> = string("tempmute", "minecraft:feather", "A temporary mute.")
        public val ipmute: ConfigKey<String> = string("ipmute", "minecraft:lead", "An IP mute.")
        public val warn: ConfigKey<String> = string("warn", "minecraft:redstone", "A warning.")
        public val kick: ConfigKey<String> = string("kick", "minecraft:leather_boots", "A kick.")
        public val custom: ConfigKey<String> = string("custom", "minecraft:anvil", "/punish's Custom: pick the type, length and reason yourself.")
        public val history: ConfigKey<String> = string("history", "minecraft:writable_book", "The button to a player's /history.")
        public val alts: ConfigKey<String> = string("alts", "minecraft:ender_eye", "The button to a player's /alts.")
        public val public: ConfigKey<String> = string("public", "minecraft:emerald", "Announced to everyone.")
        public val silent: ConfigKey<String> = string("silent", "minecraft:coal", "Silent: only staff are told (-s).")
        public val extraSilent: ConfigKey<String> = string("extra-silent", "minecraft:obsidian", "Only the console is told (-S).")
        public val everywhere: ConfigKey<String> = string("everywhere", "minecraft:map", "On a network: every server.")
        public val here: ConfigKey<String> = string("here", "minecraft:dirt", "On a network: this server only.")
        public val filter: ConfigKey<String> = string("filter", "minecraft:hopper", "/history's filters: the type, and in force only.")
        public val ended: ConfigKey<String> = string("ended", "minecraft:paper", "A punishment in /history that's over or lifted.")
        public val templates: ConfigKey<Map<String, String>> = key(
            "templates", ItemMap, linkedMapOf("hacking" to "minecraft:diamond_sword", "spam" to "minecraft:string", "language" to "minecraft:redstone"),
            "Each template's item, by its name. A template not listed shows its type's item.",
        )
    }

    public class Lookups(parent: ConfigGroup) : ConfigSection(parent, "lookups", "/history and /alts.") {
        public val menus: ConfigKey<Boolean> = boolean(
            "open-menus", true,
            "A player typing /history <player> or /alts <player> with nothing after the name gets",
            "the menu; with a filter or page, or from the console, the chat list as before.",
        )
        public val filterSlot: ConfigKey<Int> = int("filter-slot", 51, "/history's filter button: a slot of the bottom row (45 to 53) no control takes.", min = 45, max = 53)
    }

    /** A section of item ids by name: `hacking: minecraft:diamond_sword`. */
    private object ItemMap : ConfigType<Map<String, String>>() {
        override val name: String get() = "items by name"

        override fun empty(): Map<String, String> = emptyMap()

        override fun decode(node: YamlNode, context: ConfigContext): Outcome<Map<String, String>, String> {
            if (node is YamlNode.Null) return Outcome.Ok(emptyMap())
            if (node !is YamlNode.Mapping) return Outcome.Err("should be a section of items by name")
            val out = LinkedHashMap<String, String>()
            for (entry in node.entries) (entry.value as? YamlNode.Scalar)?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { out[entry.key.lowercase()] = it }
            return Outcome.Ok(out)
        }

        override fun encode(value: Map<String, String>): YamlNode =
            YamlNode.Mapping(value.map { YamlNode.Mapping.Entry(it.key, YamlNode.Scalar(it.value)) })
    }
}
