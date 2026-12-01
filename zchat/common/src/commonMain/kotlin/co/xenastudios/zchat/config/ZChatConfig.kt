package co.xenastudios.zchat.config

import co.xenastudios.core.common.Outcome
import co.xenastudios.core.common.config.ConfigGroup
import co.xenastudios.core.common.config.ConfigKey
import co.xenastudios.core.common.config.ConfigSchema
import co.xenastudios.core.common.config.ConfigSection
import co.xenastudios.core.common.config.ConfigType
import co.xenastudios.core.common.config.Sound
import co.xenastudios.core.common.family.MessagesSection
import co.xenastudios.core.common.permission.PermissionSet
import co.xenastudios.core.common.update.UpdatesSection

/**
 * zChat's `config.yml`, version 3 (zChat 4.0). Every setting 3.x had keeps its path, so a 3.x
 * config carries forward with nothing but its messages moved (to `lang/`), its theme moved into
 * `messages.theme` and `update-checker` into `updates`; the 3.2 jar put back reads the rest as
 * it was. The chat formats stay here: they're the server's look, the same for every reader.
 */
public object ZChatConfig : ConfigSchema(
    3,
    "zChat: format your chat. Keep it clean.",
    "Docs: https://plugins.xenastudios.co/zchat/configuration/",
    "",
    "Apply changes with /zchat reload (or /zc reload). Everything applies, even turning",
    "commands on or off. A bad value falls back to its default with a warning in the",
    "console; zChat never stops over config. Formats are in MiniMessage's tags:",
    "https://plugins.xenastudios.co/start/formatting/. The messages are in lang/.",
) {
    /** The look and the language: the family's (`plugins/Xena/config.yml`) unless set here. */
    public val messages: MessagesSection = MessagesSection(this)

    public val formatting: Formatting = Formatting(this)
    public val filter: Filter = Filter(this)
    public val cooldown: Cooldown = Cooldown(this)
    public val antiRepeat: AntiRepeat = AntiRepeat(this)
    public val mentions: Mentions = Mentions(this)

    /** `chat-items:` `[item]`, `[inv]` and `[ender]` in chat. */
    public val chatItems: ChatItems = ChatItems(this)

    public val clearchat: ClearChat = ClearChat(this)
    public val mutechat: CommandSettings = CommandSettings(
        this, "mutechat", listOf("mc"),
        "/mutechat: mutes chat for everyone but zchat.bypass.mute until it's run again.",
    )
    public val togglechat: ToggleChat = ToggleChat(this)
    public val privateMessages: PrivateMessages = PrivateMessages(this)

    /** Chat across a network's servers, through zChat on Velocity or BungeeCord. */
    public val network: Network = Network(this)

    /** The update checker: `updates.check` was 3.x's `update-checker.enabled`. */
    public val updates: UpdatesSection = UpdatesSection(this)

    init {
        // zChat 2's example patterns were placeholders; zChat 3 put examples in words.
        migrate(1) {
            val patterns = this["filter.patterns"]
            if (patterns is co.xenastudios.core.common.config.YamlNode.Sequence &&
                patterns.items.map { (it as? co.xenastudios.core.common.config.YamlNode.Scalar)?.content } == listOf("badword1", "badword2")
            ) {
                this["filter.patterns"] = co.xenastudios.core.common.config.YamlNode.Sequence(emptyList())
            }
        }
        // 4.0: messages go to lang/ (Legacy carries the edited ones there), the theme into messages.
        migrate(2) { Legacy.toThree(this) }
    }

    /** `formatting:` how chat looks. */
    public class Formatting(parent: ConfigGroup) : ConfigSection(
        parent, "formatting",
        "How chat looks. Formats can use <player> (the name), <displayname> (the name with",
        "any nickname colours), <message>, the theme's tags (<prefix>, <highlight>...), and",
        "PlaceholderAPI placeholders such as %vault_prefix% when PlaceholderAPI is installed.",
    ) {
        public val enabled: ConfigKey<Boolean> = boolean("enabled", true, "false leaves chat as the server shows it.")
        public val colorPermission: ConfigKey<String> = key(
            "color-permission", ConfigTypes.PERMISSION, "zchat.chat.color",
            "Players with this permission can use colour and style tags, such as <red> or",
            "<bold>, in their own messages. Never clicks or hovers. Blank lets nobody.",
        )
        public val defaultFormat: ConfigKey<String> = string(
            "default-format", "<gray><player>:</gray> <white><message></white>",
            "The format for players in no group below.",
        )
        public val groups: ConfigKey<Map<String, Group>> = key(
            "groups", Group.TYPE, Group.DEFAULTS,
            "Each group's format goes to players with its permission (zchat.group.<name> if left",
            "out). A player in several groups gets the one with the highest weight. Group",
            "permissions are given out on purpose: operators don't get them by being operators.",
        )
    }

    /** `filter:` the words chat and private messages are checked for. */
    public class Filter(parent: ConfigGroup) : ConfigSection(
        parent, "filter",
        "Catches words you don't want in chat and private messages. Players with",
        "zchat.bypass.filter skip it. caps and advertising below are checks of their own, each",
        "with its own enabled and bypass.",
    ) {
        public val enabled: ConfigKey<Boolean> = boolean("enabled", true, "The words and patterns below.")
        public val mode: ConfigKey<FilterMode> = enum(
            "mode", FilterMode.CENSOR, FilterMode.entries,
            "censor hides what matched and lets the message through; block stops the message.",
        )
        public val censorChar: ConfigKey<String> = key("censor-char", ConfigTypes.ONE_CHARACTER, "*")
        public val smart: ConfigKey<Boolean> = boolean(
            "smart", true,
            "Also catch words dressed up to get past the filter: s p a c e d out, b4dw0rd,",
            "baaadword, bädword. false matches words only as typed.",
        )
        public val words: ConfigKey<List<String>> = stringList(
            "words", listOf("badword1", "badword2"),
            "Words to catch, matched as whole words. Put * at either end to also catch longer",
            "words: \"bad*\" catches badly and bads, where \"bad\" alone misses plurals.",
            "/filter add and /filter remove change this list in game.",
        )
        public val patterns: ConfigKey<List<String>> = stringList(
            "patterns", emptyList(),
            "Regular expressions, matched anywhere in the message as typed, ignoring case.",
            "For anything words can't express. Not smart.",
        )
        public val caps: Caps = Caps(this)
        public val advertising: Advertising = Advertising(this)
        public val command: CommandSettings = CommandSettings(
            this, "command", listOf("chatfilter"),
            "/filter: add, remove and list words, and test a message, in game.",
            name = "filter", permission = "zchat.command.filter",
        )
    }

    /** `filter.caps:` messages in capitals. */
    public class Caps(parent: ConfigGroup) : ConfigSection(
        parent, "caps",
        "Messages mostly in capitals, in chat and private messages. zchat.bypass.caps skips it.",
    ) {
        public val enabled: ConfigKey<Boolean> = boolean("enabled", true)
        public val percent: ConfigKey<Int> = int(
            "percent", 70, "A message counts as caps when more than this many of its letters, in percent, are capitals.",
            min = 1, max = 100,
        )
        public val minLetters: ConfigKey<Int> = int(
            "min-letters", 8, "Only messages with at least this many letters are checked, so \"OK\" and \"GG\" pass.",
            min = 1, max = 256,
        )
        public val action: ConfigKey<CapsAction> = enum(
            "action", CapsAction.LOWERCASE, CapsAction.entries,
            "lowercase sends the message in lower case; block stops it.",
        )
    }

    /** `filter.advertising:` other servers' addresses. */
    public class Advertising(parent: ConfigGroup) : ConfigSection(
        parent, "advertising",
        "Server addresses and IPs (play.example.net, 1.2.3.4:25565, and dodges such as",
        "\"example dot net\" or \"1 . 2 . 3 . 4\"), in chat and private messages.",
        "zchat.bypass.advertising skips it.",
    ) {
        public val enabled: ConfigKey<Boolean> = boolean("enabled", true)
        public val action: ConfigKey<FilterMode> = enum(
            "action", FilterMode.CENSOR, FilterMode.entries,
            "censor hides the address and lets the message through; block stops the message.",
        )
        public val allowed: ConfigKey<List<String>> = stringList(
            "allowed", listOf("example.net"),
            "Your own domains and IPs, never caught. A domain allows its subdomains too:",
            "example.net allows play.example.net. Put your server's here.",
        )
        public val alert: ConfigKey<Boolean> = boolean(
            "alert", true,
            "Tell staff with zchat.alert.advertising, and the console, who tried and what they wrote.",
        )
    }

    /** `cooldown:` the shortest gap between one player's messages. */
    public class Cooldown(parent: ConfigGroup) : ConfigSection(
        parent, "cooldown", "The shortest gap between one player's messages. zchat.bypass.cooldown skips it.",
    ) {
        public val enabled: ConfigKey<Boolean> = boolean("enabled", true)
        public val seconds: ConfigKey<Double> = double("seconds", 3.0, min = 0.0, max = 3600.0)
    }

    /** `anti-repeat:` the same message again, too soon. */
    public class AntiRepeat(parent: ConfigGroup) : ConfigSection(
        parent, "anti-repeat",
        "Stops a player sending the same message again soon after. Messages under three",
        "letters, like \"gg\", are let through. zchat.bypass.anti-repeat skips it.",
    ) {
        public val enabled: ConfigKey<Boolean> = boolean("enabled", true)
        public val seconds: ConfigKey<Int> = int("seconds", 30, "How long a message counts as recent.", min = 1, max = 3600)
        public val similarity: ConfigKey<Int> = int(
            "similarity", 90,
            "How alike two messages must be, in percent, to count as a repeat. 100 catches",
            "only exact repeats; lower also catches small changes.",
            min = 50, max = 100,
        )
    }

    /** `mentions:` a name in chat, highlighted and pinged. */
    public class Mentions(parent: ConfigGroup) : ConfigSection(
        parent, "mentions",
        "Writing a player's name, or @name, highlights it and pings them. Players who've",
        "hidden chat aren't pinged.",
    ) {
        public val enabled: ConfigKey<Boolean> = boolean("enabled", true)
        public val format: ConfigKey<String> = string(
            "format", "<highlight>@<name></highlight>",
            "How a mention looks, to everyone. <name> is the mentioned player's name.",
        )
        public val sound: ConfigKey<Sound> = key("sound", Sound.TYPE, Sound.parse(ConfigTypes.PING), "Played to the mentioned player. Blank for none.")
        public val everyonePermission: ConfigKey<String> = key(
            "everyone-permission", ConfigTypes.PERMISSION, "zchat.mention.everyone",
            "Players with this permission can write @everyone to mention everyone. Blank lets",
            "nobody.",
        )
    }

    /** `chat-items:` a player's item or inventory, shown in chat. */
    public class ChatItems(parent: ConfigGroup) : ConfigSection(
        parent, "chat-items",
        "Tags players write in chat to show what they hold or carry. [item] (or [i]) becomes the",
        "item in their main hand, with its tooltip on hover; [inv] and [ender] become a link to",
        "a view of their inventory or ender chest, as it was, that anyone can open but nobody",
        "can take from, for a while after. The item's name goes through the filter. Each tag",
        "needs its permission. Leave this off if another plugin (InteractiveChat) shows items.",
    ) {
        public val enabled: ConfigKey<Boolean> = boolean("enabled", true)
        public val cooldown: ConfigKey<Int> = int(
            "cooldown", 10, "Seconds between one player's messages with tags. zchat.bypass.chat-items skips it.",
            min = 0, max = 3600,
        )
        public val seconds: ConfigKey<Int> = int(
            "seconds", 300, "How long an [inv] or [ender] link opens its view after the message.",
            min = 10, max = 86400,
        )
        public val item: ItemTag = ItemTag(this)
        public val inventory: ViewTag = ViewTag(
            this, "inventory", listOf("[inv]", "[inventory]"), "<aqua>[<player>'s inventory]</aqua>", "zchat.chat-items.inventory",
            "[inv]: a link to a view of the player's inventory. <player> is their name.",
        )
        public val enderchest: ViewTag = ViewTag(
            this, "enderchest", listOf("[ender]", "[echest]"), "<dark_purple>[<player>'s ender chest]</dark_purple>", "zchat.chat-items.enderchest",
            "[ender]: a link to a view of the player's ender chest. <player> is their name.",
        )
    }

    /** `chat-items.item:` */
    public class ItemTag(parent: ConfigGroup) : ConfigSection(
        parent, "item",
        "[item]: the item in the player's main hand. <item> is its name (its own, if it was",
        "renamed), <amount> how many.",
    ) {
        public val tags: ConfigKey<List<String>> = stringList("tags", listOf("[item]", "[i]"), "What players write, in any case.")
        public val format: ConfigKey<String> = string("format", "<white>[<item>]</white>", "How it shows. The item's own colours win over these.")
        public val formatMany: ConfigKey<String> = string("format-many", "<white>[<item> x<amount>]</white>", "How more than one shows.")
        public val permission: ConfigKey<String> = key("permission", ConfigTypes.PERMISSION, "zchat.chat-items.item")
    }

    /** `chat-items.inventory:` and `chat-items.enderchest:` */
    public class ViewTag(
        parent: ConfigGroup,
        section: String,
        defaultTags: List<String>,
        defaultFormat: String,
        defaultPermission: String,
        vararg comment: String,
    ) : ConfigSection(parent, section, *comment) {
        public val tags: ConfigKey<List<String>> = stringList("tags", defaultTags, "What players write, in any case.")
        public val format: ConfigKey<String> = string("format", defaultFormat)
        public val permission: ConfigKey<String> = key("permission", ConfigTypes.PERMISSION, defaultPermission)
    }

    /** `clearchat:` */
    public class ClearChat(parent: ConfigGroup) : CommandSettings(
        parent, "clearchat", listOf("cc"),
        "Every command has the same settings:",
        "  enabled     false removes the command entirely",
        "  aliases     other names for it",
        "  permission  needed to use it; blank (\"\") lets anyone",
        "The messages are in lang/<language>.yml.",
        "",
        "/clearchat: clears chat for everyone. zchat.bypass.clearchat keeps a player's.",
    ) {
        public val lines: ConfigKey<Int> = int("lines", 100, "How many blank lines push chat out of view.", min = 1, max = 500)
    }

    /** `togglechat:` */
    public class ToggleChat(parent: ConfigGroup) : CommandSettings(
        parent, "togglechat", listOf("tc"), "/togglechat: hides other players' chat for yourself, or shows it again.",
    ) {
        public val remember: ConfigKey<Boolean> = boolean("remember", true, "Keep a player's choice when they rejoin.")
    }

    /** `private-messages:` /msg, /reply and /socialspy. */
    public class PrivateMessages(parent: ConfigGroup) : ConfigSection(
        parent, "private-messages", "Private messages. The filter applies to them; the mute and cooldown don't.",
    ) {
        public val msg: Msg = Msg(this)
        public val reply: CommandSettings = CommandSettings(
            this, "reply", listOf("r"), "/reply <message>: answers whoever you last messaged, or who last messaged you.",
        )
        public val socialspy: SocialSpy = SocialSpy(this)
    }

    /** `private-messages.msg:` */
    public class Msg(parent: ConfigGroup) : CommandSettings(
        parent, "msg", listOf("tell", "w", "whisper", "m", "pm"),
        "/msg <player> <message>. Replaces Minecraft's /msg, /tell and /w. <player> is the",
        "other player and <message> what was said.",
    ) {
        public val formatSent: ConfigKey<String> = string("format-sent", "<highlight>You → <player></highlight><gray>:</gray> <white><message>")
        public val formatReceived: ConfigKey<String> = string("format-received", "<highlight><player> → You</highlight><gray>:</gray> <white><message>")
        public val sound: ConfigKey<Sound> = key("sound", Sound.TYPE, Sound.parse(ConfigTypes.PING), "Played to whoever receives a message. Blank for none.")
    }

    /** `private-messages.socialspy:` */
    public class SocialSpy(parent: ConfigGroup) : CommandSettings(
        parent, "socialspy", listOf("spy"), "/socialspy: shows staff every private message. <sender> and <receiver> are filled in.",
    ) {
        public val remember: ConfigKey<Boolean> = boolean("remember", true, "Keep a player's choice when they rejoin.")
        public val logToConsole: ConfigKey<Boolean> = boolean("log-to-console", true, "Also log every private message to the console.")
        public val format: ConfigKey<String> = string("format", "<dark_gray>[Spy]</dark_gray> <gray><sender> → <receiver>: <message>")
    }

    /** `network:` chat and private messages across a network's servers. */
    public class Network(parent: ConfigGroup) : ConfigSection(
        parent, "network",
        "Chat across a network: with zChat on the Velocity or BungeeCord proxy too, chat on this",
        "server goes to the others and theirs comes here, and /msg reaches players on any server.",
        "Needs the network's secret (plugins/Xena/proxy.secret, or Velocity's forwarding secret",
        "with modern forwarding). Each server checks its own players' messages (the filter, the",
        "mute, mute providers) before they leave it. Read at startup: restart to turn it on or off.",
    ) {
        public val enabled: ConfigKey<Boolean> = boolean("enabled", false)
        public val chat: ConfigKey<Boolean> = boolean("chat", true, "Chat goes to every server of the network, and theirs comes here.")
        public val privateMessages: ConfigKey<Boolean> = boolean("private-messages", true, "/msg and /reply reach players on other servers.")
        public val serverFormat: ConfigKey<String> = string(
            "server-format", "<dark_gray>[<server>]</dark_gray> ",
            "Shown before a line from another server. <server> is its name, as the proxy calls it.",
        )
    }

    /** What `filter.mode` and `filter.advertising.action` can be. */
    public enum class FilterMode { CENSOR, BLOCK }

    /** What `filter.caps.action` can be. */
    public enum class CapsAction { LOWERCASE, BLOCK }
}

/**
 * A command's settings: whether it's on, its aliases and its permission. [name] is the command
 * (it can't change); the section's own name is usually the same (`/filter`'s is `command`).
 */
public open class CommandSettings(
    parent: ConfigGroup,
    section: String,
    defaultAliases: List<String>,
    vararg comment: String,
    name: String = section,
    permission: String = "zchat.command.$name",
) : ConfigSection(parent, section, *comment) {
    /** The command's name. */
    public val command: String = name

    public val enabled: ConfigKey<Boolean> = boolean("enabled", true)
    public val aliases: ConfigKey<List<String>> = list("aliases", ConfigTypes.ALIAS, defaultAliases)
    public val permission: ConfigKey<String> = key("permission", ConfigTypes.PERMISSION, permission)
}
