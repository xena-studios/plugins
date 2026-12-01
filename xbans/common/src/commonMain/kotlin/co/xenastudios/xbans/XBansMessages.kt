package co.xenastudios.xbans

import co.xenastudios.core.common.i18n.CoreMessages
import co.xenastudios.core.common.i18n.MessageBundle
import co.xenastudios.core.common.i18n.MessageCatalog
import co.xenastudios.core.common.i18n.MessageKey

/**
 * Every message xBans sends, in `lang/<language>.yml` (English here, in code). The keys are the
 * 1.x config's message settings: `screens.ban` and `broadcasts.ban` as they were, and 1.x's
 * `messages.<name>` without `messages.`, so an owner's 1.x wording carries straight over
 * ([co.xenastudios.xbans.config.Legacy]). 1.x's `messages.error.*` are the core's
 * `core.command.*`. The English is 1.x's, word for word.
 *
 * A message about a punishment fills every placeholder a punishment has (as 1.x did: `<reason>`,
 * `<staff>`, `<id>`, `<expires>`, `<time-left>`, `<duration>`, `<appeal>`...), so an owner can use
 * any of them in any such message, whether or not the English does.
 */
public object XBansMessages : MessageBundle() {
    /** What a punishment fills in. */
    public val PUNISHMENT: List<String> = listOf(
        "id", "player", "staff", "reason", "scope", "date", "expires", "time-left", "length", "duration", "appeal", "type", "status",
    )

    // A message about a punishment: the placeholders its English uses, and the rest of a
    // punishment's offered.
    private fun about(key: String, english: String, vararg comment: String, extra: List<String> = emptyList()): MessageKey {
        val used = tags(english)
        val all = PUNISHMENT + extra
        return message(
            key, english, *comment,
            placeholders = all.filter { it in used }.distinct(),
            optional = all.filter { it !in used }.distinct(),
        )
    }

    // The tags [english] names, `<id>` and `<reason>`: a loop rather than a regex and its lambda.
    private fun tags(english: String): Set<String> {
        val found = HashSet<String>()
        var i = english.indexOf('<')
        while (i >= 0) {
            var end = i + 1
            while (end < english.length && english[end].let { it in 'a'..'z' || it in '0'..'9' || it == '_' || it == '-' }) end++
            if (end > i + 1) found += english.substring(i + 1, end)
            i = english.indexOf('<', end)
        }
        return found
    }

    private const val SCREEN_END = "\n\n<gray>Appeal at <white><appeal></white>\n<dark_gray>ID #<id>"

    public val info: MessageKey = message(
        "info", "<prefix>xBans <highlight><version></highlight> on <platform>, with <count> bans and mutes in force from <storage>. <gray>/xbans reload | debug | import",
        "/xbans on its own.", placeholders = listOf("version", "platform", "count", "storage"),
    )

    // ---- screens ----

    public val screenBan: MessageKey = about(
        "screens.ban", "<#FF6B6B><bold>You are banned from this server.</bold>\n\n<gray>Reason: <white><reason>$SCREEN_END",
        "What punished players see. <reason>, <staff>, <id>, <expires> (a date), <time-left>,",
        "<duration> and <appeal> (screens.appeal-link in config.yml) work in each.",
        "A permanent ban, shown when they're kicked and each time they try to join.",
    )
    public val screenTempBan: MessageKey = about(
        "screens.temp-ban",
        "<#FF6B6B><bold>You are banned from this server.</bold>\n\n<gray>Reason: <white><reason>\n<gray>Ends in <white><time-left></white> (<expires>)$SCREEN_END",
    )
    public val screenIpBan: MessageKey = about(
        "screens.ip-ban", "<#FF6B6B><bold>Your IP is banned from this server.</bold>\n\n<gray>Reason: <white><reason>\n<gray>Ends: <white><expires>$SCREEN_END",
        "A ban on their IP rather than their account.",
    )
    public val screenKick: MessageKey = about("screens.kick", "<#EB2F4A><bold>You were kicked.</bold>\n\n<gray>Reason: <white><reason>")
    public val screenNotReady: MessageKey = message(
        "screens.not-ready", "<#EB2F4A>The server is still starting.</#EB2F4A>\n<gray>Try again in a few seconds.",
        "Shown when they can't join because xBans is still loading its bans (only in the first",
        "seconds after a start, or while the database can't be reached at startup).",
    )
    public val muted: MessageKey = about("screens.muted", "<prefix><error>You're muted:</error> <reason>", "Told to a muted player who tries to chat.")
    public val tempMuted: MessageKey = about("screens.temp-muted", "<prefix><error>You're muted</error> for <highlight><time-left></highlight>: <reason>")
    public val youWereMuted: MessageKey = about(
        "screens.you-were-muted", "<prefix><error>You were muted</error> by <highlight><staff></highlight> <duration>: <reason>",
        "Told to a player when they're muted, warned or unmuted, if they're online.",
    )
    public val youWereWarned: MessageKey = about("screens.you-were-warned", "<prefix><error>You were warned</error> by <highlight><staff></highlight>: <reason>")
    public val youWereUnmuted: MessageKey = about("screens.you-were-unmuted", "<prefix><success>You can chat again.</success>")

    // ---- broadcasts ----

    public val broadcastBan: MessageKey = about(
        "broadcasts.ban", "<prefix><highlight><staff></highlight> banned <highlight><player></highlight> <duration>: <reason>",
        "Told to the server when someone is punished. <player>, <staff>, <reason>, <duration>",
        "(\"for 7d\" or \"permanently\", from the words below) and <id>. Silent punishments (-s)",
        "go only to staff with xbans.notify.silent, with silent-prefix in front.",
    )
    public val broadcastIpBan: MessageKey = about("broadcasts.ip-ban", "<prefix><highlight><staff></highlight> IP-banned <highlight><player></highlight> <duration>: <reason>")
    public val broadcastMute: MessageKey = about("broadcasts.mute", "<prefix><highlight><staff></highlight> muted <highlight><player></highlight> <duration>: <reason>")
    public val broadcastIpMute: MessageKey = about("broadcasts.ip-mute", "<prefix><highlight><staff></highlight> IP-muted <highlight><player></highlight> <duration>: <reason>")
    public val broadcastWarn: MessageKey = about("broadcasts.warn", "<prefix><highlight><staff></highlight> warned <highlight><player></highlight>: <reason>")
    public val broadcastKick: MessageKey = about("broadcasts.kick", "<prefix><highlight><staff></highlight> kicked <highlight><player></highlight>: <reason>")
    public val broadcastUnban: MessageKey = about("broadcasts.unban", "<prefix><highlight><staff></highlight> unbanned <highlight><player></highlight>.", "<staff> is who lifted it.")
    public val broadcastUnmute: MessageKey = about("broadcasts.unmute", "<prefix><highlight><staff></highlight> unmuted <highlight><player></highlight>.")
    public val broadcastUnwarn: MessageKey = about("broadcasts.unwarn", "<prefix><highlight><staff></highlight> removed a warning from <highlight><player></highlight>.")
    public val silentPrefix: MessageKey = message("broadcasts.silent-prefix", "<dark_gray>[Silent]</dark_gray> ", "Put after the theme's <prefix> of a silent punishment's broadcast.")
    public val permanently: MessageKey = message("broadcasts.permanently", "permanently", "<duration> for a permanent punishment, and for one with an end (<time> is how long).")
    public val forTime: MessageKey = message("broadcasts.for-time", "for <time>", placeholders = listOf("time"))
    public val bannedJoin: MessageKey = about(
        "broadcasts.banned-join", "<prefix><highlight><player></highlight> tried to join but is banned: <reason>",
        "Told to staff with xbans.notify.banned-join when a banned player tries to join. <player>,",
        "<reason>. Blank for none.",
    )
    public val altJoin: MessageKey = message(
        "broadcasts.alt-join", "<prefix><highlight><player></highlight> shares an IP with banned <highlight><alts></highlight>.",
        "Told to staff with xbans.notify.alts when a player joins who shares an IP with a banned",
        "account. <player>, and <alts>: the banned accounts. Blank for none.",
        placeholders = listOf("player", "alts"),
    )

    // ---- replies to staff, and lookups (1.x's messages.*) ----

    public val notReady: MessageKey = message("not-ready", "<prefix><error>xBans is still opening its database.</error> Try again in a moment.", "xBans is still opening its database, just after a start.")
    public val neverJoined: MessageKey = message("never-joined", "<prefix><error><highlight><player></highlight> has never joined this server.", "<player> is the name typed.", placeholders = listOf("player"))
    public val badIp: MessageKey = message("bad-ip", "<prefix><error>That isn't an IP address.")
    public val noIp: MessageKey = message(
        "no-ip", "<prefix><error>xBans doesn't know <highlight><player></highlight>'s IP yet.",
        "<player>'s IP isn't known (they haven't joined since IPs were recorded).", placeholders = listOf("player"),
    )
    public val ipsOff: MessageKey = message("ips-off", "<prefix><error>IP punishments are off on this server.", "IP commands are off because ips.enabled is false.")
    public val badDuration: MessageKey = message(
        "bad-duration", "<prefix><error><highlight><input></highlight> isn't a length of time.</error> Use 30m, 1d12h, 2mo or perm.",
        "<input> isn't a length of time.", placeholders = listOf("input"),
    )
    public val alreadyBanned: MessageKey = about(
        "already-banned", "<prefix><error><highlight><player></highlight> is already banned until <expires>.</error> Unban them first to shorten it.",
        "<player> is already banned or muted, longer than this would. <expires> is when it ends.",
    )
    public val alreadyMuted: MessageKey = about("already-muted", "<prefix><error><highlight><player></highlight> is already muted until <expires>.</error> Unmute them first to shorten it.")
    public val notBanned: MessageKey = message("not-banned", "<prefix><error><highlight><player></highlight> isn't banned.", placeholders = listOf("player"))
    public val notMuted: MessageKey = message("not-muted", "<prefix><error><highlight><player></highlight> isn't muted.", placeholders = listOf("player"))
    public val noWarnings: MessageKey = message("no-warnings", "<prefix><error><highlight><player></highlight> has no active warnings.", placeholders = listOf("player"))
    public val noSuchId: MessageKey = message(
        "no-such-id", "<prefix><error>There's no punishment <highlight>#<id></highlight> to do that to.",
        "<id> isn't a punishment, or isn't one this command can revoke.", placeholders = listOf("id"),
    )
    public val exempt: MessageKey = message("exempt", "<prefix><error><highlight><player></highlight> can't be punished.", "<player> has xbans.exempt.", placeholders = listOf("player"))
    public val outranks: MessageKey = message(
        "outranks", "<prefix><error><highlight><player></highlight> outranks you.",
        "<player>'s weight (xbans.weight.<n>) is as high as the sender's or higher.", placeholders = listOf("player"),
    )
    public val cantLift: MessageKey = about(
        "cant-lift", "<prefix><error>That was given by someone who outranks you.</error> <dark_gray>#<id>",
        "Revoking a punishment made by someone whose weight was higher than the sender's (the",
        "console's is highest), or replacing one with a ban or mute that's no longer. Staff can",
        "always revoke their own; xbans.unban.override revokes any. <player>, <expires>, <id>.",
    )
    public val overLimit: MessageKey = message(
        "over-limit", "<prefix><error>You can give at most <highlight><max></highlight>.",
        "Over the sender's staff-limits. <max> is the longest they may give.", placeholders = listOf("max"),
    )
    public val tempPermanent: MessageKey = message(
        "temp-permanent", "<prefix><error>The <highlight><template></highlight> template's next step is permanent, so it needs /ban or /mute.",
        "/tempban or /tempmute with a template whose next step is permanent. <template> is its name.", placeholders = listOf("template"),
    )
    public val templateNoPermission: MessageKey = message(
        "template-no-permission", "<prefix><error>You can't use the <highlight><template></highlight> template.",
        "A template's permission is missing. <template> is its name.", placeholders = listOf("template"),
    )
    public val scopeNoPermission: MessageKey = message("scope-no-permission", "<prefix><error>You can't choose the server.", "Choosing a server: needs xbans.scope.")
    public val extraSilentNoPermission: MessageKey = message("extra-silent-no-permission", "<prefix><error>You can't use -S.")
    public val cancelled: MessageKey = message("cancelled", "<prefix><error>Another plugin stopped that.", "Another plugin stopped the punishment.")
    public val failed: MessageKey = message("failed", "<prefix><error>That couldn't be saved.</error> The console says why.", "Couldn't be saved. The console says why.")
    public val pruned: MessageKey = message(
        "pruned", "<prefix><success>Removed</success> <highlight><count></highlight> inactive entries from <player>'s history.",
        "/prunehistory. <count> entries of <player>'s were removed.", placeholders = listOf("count", "player"),
    )
    public val pruneConfirm: MessageKey = message(
        "prune-confirm", "<prefix>That removes <highlight><count></highlight> inactive entries from <player>'s history for good. Run it again with <highlight>confirm</highlight> on the end.",
        "/prunehistory without confirming. <count> would be removed.", placeholders = listOf("count", "player"),
    )
    public val historyHeader: MessageKey = message("history-header", "<prefix><highlight><player></highlight>'s history (<count>):", "/history and /staffhistory. <player>, <count>.", placeholders = listOf("player", "count"))
    public val staffHistoryHeader: MessageKey = message("staff-history-header", "<prefix>Punishments by <highlight><player></highlight> (<count>):", placeholders = listOf("player", "count"))
    public val historyLine: MessageKey = about(
        "history-line",
        "<dark_gray>#<id></dark_gray> <gray><date></gray> <type> <highlight><player></highlight> <dark_gray>·</dark_gray> <length> <dark_gray>·</dark_gray> <white><reason></white> <dark_gray>by</dark_gray> <staff> <status>",
        "One punishment in a list. <id>, <date>, <type> (from types below), <player>, <staff>,",
        "<reason>, <length> (\"7d\", \"permanent\"), <status> (from the words below), <scope>.",
    )
    public val historyEmpty: MessageKey = message("history-empty", "<prefix>Nothing found.")
    public val footer: MessageKey = message(
        "footer",
        "<gray>Page <page> of <pages></gray><has_previous> <click:run_command:'<previous>'><hover:show_text:'<previous>'><highlight>« Previous</highlight></hover></click></has_previous><has_next> <click:run_command:'<next>'><hover:show_text:'<next>'><highlight>Next »</highlight></hover></click></has_next>",
        "Under a list when it has more pages.", placeholders = listOf("page", "pages", "previous", "next", "has_previous", "has_next"),
    )
    public val statusActive: MessageKey = message("status.active", "<#5EE08A>(active, <time> left)</#5EE08A>", "<status> words. <time> is how long is left; <staff> who revoked it.", placeholders = listOf("time"))
    public val statusEnded: MessageKey = message("status.ended", "<dark_gray>(ended)</dark_gray>")
    public val statusRevoked: MessageKey = message("status.revoked", "<dark_gray>(revoked by <staff>)</dark_gray>", placeholders = listOf("staff"))
    public val statusKick: MessageKey = message("status.kick", "")
    public val typeBan: MessageKey = message("types.ban", "<#FF6B6B>Ban</#FF6B6B>", "<type> words.")
    public val typeIpBan: MessageKey = message("types.ip-ban", "<#FF6B6B>IP ban</#FF6B6B>")
    public val typeMute: MessageKey = message("types.mute", "<#FFB86B>Mute</#FFB86B>")
    public val typeIpMute: MessageKey = message("types.ip-mute", "<#FFB86B>IP mute</#FFB86B>")
    public val typeWarn: MessageKey = message("types.warn", "<#F5D76B>Warn</#F5D76B>")
    public val typeKick: MessageKey = message("types.kick", "<#B48CFF>Kick</#B48CFF>")
    public val checkNone: MessageKey = message(
        "check-none", "<prefix><highlight><player></highlight> has nothing active of that kind.",
        "/checkban and /checkmute: a line per active one, then its details.", placeholders = listOf("player"),
    )
    public val check: MessageKey = about(
        "check", "<prefix><type> <highlight>#<id></highlight> on <highlight><player></highlight>, <length>, ends <expires>\n<gray>Reason: <white><reason></white>\n<gray>By <staff> on <date>, scope <scope>",
    )
    public val warningsHeader: MessageKey = message("warnings-header", "<prefix><highlight><player></highlight> has <count> active warnings:", "/warnings. <player>, <count> active.", placeholders = listOf("player", "count"))
    public val warningsNone: MessageKey = message("warnings-none", "<prefix><highlight><player></highlight> has no active warnings.", placeholders = listOf("player"))
    public val banlistHeader: MessageKey = message("banlist-header", "<prefix>Banned on this server (<count>):", "/banlist and /mutelist. <count> on this server.", placeholders = listOf("count"))
    public val mutelistHeader: MessageKey = message("mutelist-header", "<prefix>Muted on this server (<count>):", placeholders = listOf("count"))
    public val listEmpty: MessageKey = message("list-empty", "<prefix>Nobody.")
    public val altsHeader: MessageKey = message(
        "alts-header", "<prefix>Accounts sharing an IP with <highlight><player></highlight> (<count>):",
        "/alts. <player>, <count>. Each account: <name>, with <state> from alt-states (banned,", "muted, online or offline).",
        placeholders = listOf("player", "count"),
    )
    public val altsLine: MessageKey = message("alts-line", "<gray>- <name> <state>", placeholders = listOf("name", "state"))
    public val altsNone: MessageKey = message("alts-none", "<prefix><highlight><player></highlight> shares no IP with anyone.", placeholders = listOf("player"))
    public val altBanned: MessageKey = message("alt-states.banned", "<#FF6B6B>(banned)</#FF6B6B>")
    public val altMuted: MessageKey = message("alt-states.muted", "<#FFB86B>(muted)</#FFB86B>")
    public val altOnline: MessageKey = message("alt-states.online", "<#5EE08A>(online)</#5EE08A>")
    public val altOffline: MessageKey = message("alt-states.offline", "")
    public val ipHistoryHeader: MessageKey = message(
        "ip-history-header", "<prefix><highlight><player></highlight>'s IPs (<count>):",
        "/iphistory. <player>, <count>. Each line: <ip>, <first>, <last> (dates).", placeholders = listOf("player", "count"),
    )
    public val ipHistoryLine: MessageKey = message("ip-history-line", "<gray>- <white><ip></white>, first <first>, last <last>", placeholders = listOf("ip", "first", "last"))
    public val ipHistoryNone: MessageKey = message("ip-history-none", "<prefix>No IPs recorded for <highlight><player></highlight>.", placeholders = listOf("player"))

    // ---- /xbans import ----

    public val importCounted: MessageKey = message(
        "imports.counted",
        "<prefix>Found in <highlight><source></highlight>: <bans> bans, <mutes> mutes, <warnings> warnings, <kicks> kicks and <players> players. Nothing was imported yet: run it again with <highlight>confirm</highlight> on the end.",
        "A dry run. <source>, <bans>, <mutes>, <warnings>, <kicks>, <players> found.",
        placeholders = listOf("source", "bans", "mutes", "warnings", "kicks", "players"),
    )
    public val importStarted: MessageKey = message("imports.started", "<prefix>Importing from <highlight><source></highlight>…", placeholders = listOf("source"))
    public val importDone: MessageKey = message(
        "imports.done", "<prefix><success>Imported</success> <highlight><added></highlight> punishments from <source> (<skipped> already there).",
        "<source>, <added> new punishments, <skipped> already imported.", placeholders = listOf("added", "source", "skipped"),
    )
    public val importFailed: MessageKey = message("imports.failed", "<prefix><error>Couldn't import:</error> <reason>", "<reason> it couldn't, in English.", placeholders = listOf("reason"))
    public val importWildcards: MessageKey = message(
        "imports.wildcards", "<prefix><highlight><count></highlight> wildcard IP bans (such as 192.168.1.*) aren't imported: xBans bans whole addresses only.",
        "A dry run or an import that found LiteBans wildcard IP bans (192.168.1.*), which aren't imported. <count>.", placeholders = listOf("count"),
    )
    public val importReading: MessageKey = message(
        "imports.reading", "<prefix>Reading <highlight><file></highlight> with <driver>…",
        "LiteBans' H2 or AdvancedBan's HSQLDB file, read from a copy with a driver fetched for it (downloaded once into plugins/Xena/libraries/). <file>, <driver>.",
        placeholders = listOf("file", "driver"),
    )
    public val importInUse: MessageKey = message(
        "imports.in-use",
        "<prefix><error><source> is still using <file>.</error> Stop it first: move its jar out of the plugins folder (keep its folder), restart, then import again.",
        "<source>'s database file <file> is open: the plugin is running, here or on another server.",
        placeholders = listOf("source", "file"),
    )
    public val importNoDriver: MessageKey = message(
        "imports.no-driver", "<prefix><error>Couldn't get <driver> to read <file>:</error> <reason>",
        "<reason>, in English, says why and which jar to put where to import without a download. <driver>, <file>.",
        placeholders = listOf("driver", "file", "reason"),
    )
    public val importRunning: MessageKey = message("imports.running", "<prefix><error>An import is already running.")
    public val importUnknown: MessageKey = message("imports.unknown-source", "<prefix><error>Import from what?</error> One of: <sources>", "<sources>: the ones xBans knows.", placeholders = listOf("sources"))

    // ---- the proxy ----

    public val proxyInfo: MessageKey = message(
        "proxy.info",
        "<prefix>xBans <highlight><version></highlight> on <platform>: <count> bans in force from <storage>, enforced at the proxy's login. <gray>/xbansproxy reload | debug",
        "/xbansproxy on the proxy. <storage>: the database, and whether the servers share it.",
        placeholders = listOf("version", "platform", "count", "storage"),
    )

    // ---- the menus' and reports' words ----

    // The core's menu words (core.menu.*, copies of its MenuMessages, which MenusTest checks),
    // xBans' (menu.*) and the reports' (reports.*), a message a line: key | English | comment |
    // its placeholders | "p" when it's about a punishment. One table read in a loop rather than a
    // bundle of their own: lang/ carries them, but nothing of the menus loads as the server starts.
    private const val LATE: String =
        "core.menu.back|<highlight>« Back</highlight>|The control that goes back a step.|\n" +
        "core.menu.cancel|<error>Cancel</error>|The control that closes a menu and drops what was chosen.|\n" +
        "core.menu.summary|<highlight>So far</highlight>|The icon at the top of a flow's screens, listing what's chosen so far.|\n" +
        "core.menu.summary.line|<gray><step>:</gray> <choice>|One line of that list: a step's name and what was chosen.|step,choice\n" +
        "core.menu.summary.none|<gray>Nothing yet.</gray>|That list, before anything is chosen.|\n" +
        "core.menu.previous|<highlight>« Page <page></highlight>|The control to the page before.|page\n" +
        "core.menu.next|<highlight>Page <page> »</highlight>|The control to the next page.|page\n" +
        "core.menu.page-of|<gray>Page <page> of <pages></gray>|Under the page controls.|page,pages\n" +
        "core.menu.search|<highlight>Search</highlight>|The search control.|\n" +
        "core.menu.search.hint|<gray>Click, then type in chat.</gray>|Under the search control.|\n" +
        "core.menu.search.active|<highlight>Search: <query></highlight>|The search control while a search is on.|query\n" +
        "core.menu.search.clear|<gray>Click to show everything again.</gray>|Under it.|\n" +
        "core.menu.search.ask|<prefix>Type what to look for in chat.|Sent when the search control is clicked.|\n" +
        "core.menu.nothing|<gray>Nothing here.</gray>|An empty list.|\n" +
        "core.menu.no-match|<gray>Nothing matches <query>.</gray>|A search that found nothing.|query\n" +
        "core.menu.typed|<highlight>Type one</highlight>|The control to type a choice in chat instead of picking one.|\n" +
        "core.menu.typed.hint|<gray>Click, then type it in chat.</gray>|Under it.|\n" +
        "core.menu.ask.hint|<gray>Type <highlight><cancel></highlight> to go back. You have <seconds> seconds.</gray>|Sent after every question a menu asks in chat.|cancel,seconds\n" +
        "core.menu.cancel-word|cancel|The word a player types to stop answering a question in chat. The English word always works too.|\n" +
        "core.menu.timed-out|<prefix><error>No answer in time, so the menu was closed.</error>|A question in chat not answered in time.|\n" +
        "core.menu.refused|<prefix><error><reason></error>|Why a choice or the confirm was refused.|reason\n" +
        "core.menu.confirm|<success>Confirm</success>|The control that applies everything chosen.|\n" +
        "core.menu.confirm.hint|<gray>Click to apply everything listed.</gray>|Under it.|\n" +
        "core.menu.confirm.refused|<error>Can't be applied</error>|The confirm control, after the last confirm was refused.|\n" +
        "core.menu.permanent|Permanent|A duration with no end.|\n" +
        "core.menu.over-limit|Longer than your limit of <limit>|Why a duration can't be picked.|limit\n" +
        "core.menu.bad-duration|<input> isn't a length of time, such as 30m, 7d or 1w 2d|A typed duration that can't be read.|input\n" +
        "core.menu.duration.ask|<prefix>Type how long, such as 30m, 7d or 1w 2d.|Asked when a duration is typed.|\n" +
        "core.menu.reason.ask|<prefix>Type the reason.|Asked when a reason is typed.|\n" +
        "core.menu.reason.needed|A reason is needed|A blank reason where one is required.|\n" +
        "core.menu.name.ask|<prefix>Type the player's name.|Asked when a player's name is typed.|\n" +
        "core.menu.name.typed|<highlight>Someone else</highlight>|The player picker's control for a player who isn't online.|\n" +
        "core.menu.name.hint|<gray>Click, then type their name in chat.</gray>|Under it.|\n" +
        "core.menu.name.unknown|No player called <name> has played here|A typed name nobody has.|name\n" +
        "core.menu.player.online|<success>Online</success>|Under an online player's head.|\n" +
        "core.menu.unavailable|<prefix>There are no menus here: use <highlight><command></highlight>.|A menu opened where the platform has none (proxies, Minestom, Hytale).|command\n" +
        "core.menu.form.back|Go back|On a Bedrock form: the switch that goes back a step.|\n" +
        "core.menu.form.or-type|Or type one|On a Bedrock form: the text field beside a list, which wins when it isn't empty.|\n" +
        "menu.punish.title|Punish <player>|/punish's title, once the player is picked.|player\n" +
        "menu.punish.title-none|Punish|/punish's title before a player is picked.|\n" +
        "menu.punish.player|Who|/punish's steps, as their screens' titles and their lines on the confirm.|\n" +
        "menu.punish.what|What for||\n" +
        "menu.punish.type|Type||\n" +
        "menu.punish.duration|How long||\n" +
        "menu.punish.reason|Reason||\n" +
        "menu.punish.announce|Who's told||\n" +
        "menu.punish.scope|Where||\n" +
        "menu.record.offline|<gray>Last seen <date></gray>|Under the player's head: when they were last online.|date\n" +
        "menu.record.never-seen|<gray>Never seen here</gray>|Under the head of a player xBans has no record of.|\n" +
        "menu.record.ban|<#FF6B6B>Banned</#FF6B6B> <gray>(<time-left> left):</gray> <white><reason></white>||time-left,reason|p\n" +
        "menu.record.mute|<#FFB86B>Muted</#FFB86B> <gray>(<time-left> left):</gray> <white><reason></white>|The mute in force on them.|time-left,reason|p\n" +
        "menu.record.warnings|<gray>Active warnings:</gray> <white><count></white>||count\n" +
        "menu.record.recent|<gray>Punishments in the last 90 days:</gray> <white><count></white>||count\n" +
        "menu.history|<highlight>History</highlight>|The button to the player's history, and /history's title.|\n" +
        "menu.history.hint|<gray>Every punishment, newest first.</gray>|Under it.|\n" +
        "menu.alts|<highlight>Alts</highlight>|The button to the accounts that share an IP with the player.|\n" +
        "menu.alts.hint|<gray>Accounts that share an IP.</gray>|Under it.|\n" +
        "menu.template.gives|<gray>Gives:</gray> <white><what></white>|Under a template: what it gives this player now, the next step of its ladder.|what\n" +
        "menu.template.count|<gray>Their number <count> for <template></gray>|Under it: which step of the ladder that is.|count,template\n" +
        "menu.template.reason|<gray>Reason:</gray> <white><reason></white>||reason\n" +
        "menu.needs|Needs <permission>|Why a choice is greyed out: a permission the staff member doesn't have.|permission\n" +
        "menu.off|<command> is off on this server|A type whose command is turned off in config.yml.|command\n" +
        "menu.custom|<highlight>Custom</highlight>|/punish's choice to pick the type, length and reason yourself.|\n" +
        "menu.custom.hint|<gray>Pick the type, length and reason yourself.</gray>||\n" +
        "menu.type.ban|Ban|The types of /punish's Custom.|\n" +
        "menu.type.tempban|Temporary ban||\n" +
        "menu.type.ipban|IP ban||\n" +
        "menu.type.mute|Mute||\n" +
        "menu.type.tempmute|Temporary mute||\n" +
        "menu.type.ipmute|IP mute||\n" +
        "menu.type.warn|Warning||\n" +
        "menu.type.kick|Kick||\n" +
        "menu.what|<type> <length>|What a template gives: its type and length (\\\"Ban 30d\\\").|type,length\n" +
        "menu.public|Public|Who's told: everyone.|\n" +
        "menu.public.hint|<gray>Everyone is told.</gray>||\n" +
        "menu.silent|Silent|Only staff are told (-s).|\n" +
        "menu.silent.hint|<gray>Only staff are told.</gray>||\n" +
        "menu.extra-silent|Console only|Only the console is told (-S).|\n" +
        "menu.extra-silent.hint|<gray>Nobody is told but the console.</gray>||\n" +
        "menu.everywhere|Every server|On a network: where it applies.|\n" +
        "menu.here|This server (<server>)||server\n" +
        "menu.meanwhile|<player> was punished meanwhile: <type> by <staff>||player,type,staff|p\n" +
        "menu.template-gone|There's no template <template> any more||template\n" +
        "menu.history.title|History of <player>|/history's menu.|player\n" +
        "menu.history.entry|<type> <dark_gray>#<id></dark_gray>||type,id|p\n" +
        "menu.history.reason|<gray>Reason:</gray> <white><reason></white>||reason|p\n" +
        "menu.history.by|<gray>By</gray> <white><staff></white> <gray>on</gray> <white><date></white>||staff,date|p\n" +
        "menu.history.length|<gray>Length:</gray> <white><length></white> <status>||length,status|p\n" +
        "menu.history.scope|<gray>Where:</gray> <white><scope></white>||scope|p\n" +
        "menu.history.lift|<highlight>Click to lift it</highlight>|Under a punishment in force the viewer may lift.|\n" +
        "menu.filter|<highlight>Showing: <what></highlight>|/history's filter, and what it shows now.|what\n" +
        "menu.filter.hint|<gray>Click for the next filter.</gray>||\n" +
        "menu.filter.all|everything||\n" +
        "menu.filter.bans|bans||\n" +
        "menu.filter.mutes|mutes||\n" +
        "menu.filter.warnings|warnings||\n" +
        "menu.filter.kicks|kicks||\n" +
        "menu.filter.active|in force||\n" +
        "menu.lift.title|Lift #<id>|Lifting a punishment from /history: its title.|id\n" +
        "menu.alts.title|Alts of <player>|/alts' menu.|player\n" +
        "menu.alts.punish|<highlight>Click to punish</highlight>|Under each account, for staff who may use /punish.|\n" +
        "reports.done|<prefix><success>Thanks: staff have been told about <highlight><player></highlight>.</success>|/report: sent.|player\n" +
        "reports.self|<prefix><error>You can't report yourself.||\n" +
        "reports.cooldown|<prefix><error>Wait <seconds>s before reporting again.|reports.cooldown hasn't passed since their last report.|seconds\n" +
        "reports.already|<prefix><error>You've reported <highlight><player></highlight> already; staff will look into it.|Their report on that player is still open.|player\n" +
        "reports.too-many|<prefix><error><highlight><player></highlight> has enough open reports already; staff are on it.|reports.max-open-per-player reached.|player\n" +
        "reports.off|<prefix><error>Reports are off on this server.||\n" +
        "reports.alert|<prefix><highlight><reporter></highlight> reported <click:run_command:'/tp <player>'><hover:show_text:'Teleport to <player>'><highlight><player></highlight></hover></click> on <server>: <white><reason></white> <dark_gray>#<id></dark_gray> <click:run_command:'/reports'><hover:show_text:'/reports'><gray>[reports]</gray></hover></click>|What staff with xbans.report.notify hear, on every server. Clicking the name runs /tp.|reporter,player,server,reason,id\n" +
        "reports.discord|Report #<id>: **<reporter>** reported **<player>** on <server>: <reason>|Posted to reports.discord-webhook, as plain text (Discord's markdown).|id,reporter,player,server,reason\n" +
        "reports.header|<prefix>Open reports (<count>):|/reports in chat.|count\n" +
        "reports.closed-header|<prefix>Closed reports (<count>):|/reports closed.|count\n" +
        "reports.about-header|<prefix>Reports about <highlight><player></highlight> (<count>):|/history <player> reports.|player,count\n" +
        "reports.line|<dark_gray>#<id></dark_gray> <gray><date></gray> <highlight><player></highlight> <gray>by</gray> <reporter> <gray>on</gray> <server><dark_gray>:</dark_gray> <white><reason></white> <claimed> <click:run_command:'/reports claim <id>'><hover:show_text:'Claim it'><gold>[claim]</gold></hover></click> <click:run_command:'/reports close <id>'><hover:show_text:'Close it'><gold>[close]</gold></hover></click> <click:run_command:'/punish <player>'><hover:show_text:'Punish <player>'><gold>[punish]</gold></hover></click>|One open report in a list.|id,date,player,reporter,server,reason,claimed\n" +
        "reports.closed-line|<dark_gray>#<id></dark_gray> <gray><date></gray> <highlight><player></highlight> <gray>by</gray> <reporter><dark_gray>:</dark_gray> <white><reason></white> <gray>(closed by <staff>) <note></gray>|One closed report in a list.|id,date,player,reporter,reason,staff,note\n" +
        "reports.claimed-by|<gray>(claimed by <staff>)</gray>|<claimed> in a list line.|staff\n" +
        "reports.none|<prefix>No reports.||\n" +
        "reports.claimed|<prefix>You claimed report <highlight>#<id></highlight>.||id\n" +
        "reports.closed|<prefix>Report <highlight>#<id></highlight> closed.||id\n" +
        "reports.not-open|<prefix><error>Report #<id> isn't open.||id\n" +
        "menu.report.title|Report <player>|/report's menu.|player\n" +
        "menu.report.title-none|Report||\n" +
        "menu.reports.title|Reports|/reports' menu.|\n" +
        "menu.reports.entry|<highlight><player></highlight> <dark_gray>#<id></dark_gray>|One report in it: its name, then the lines under it.|player,id\n" +
        "menu.reports.by|<gray>By</gray> <white><reporter></white> <gray>on</gray> <white><date></white>||reporter,date\n" +
        "menu.reports.where|<gray>On</gray> <white><server></white>||server\n" +
        "menu.reports.reason|<gray>Reason:</gray> <white><reason></white>||reason\n" +
        "menu.reports.claimed|<gray>Claimed by</gray> <white><staff></white>||staff\n" +
        "menu.reports.closed|<gray>Closed by</gray> <white><staff></white> <gray><note></gray>||staff,note\n" +
        "menu.reports.hint|<highlight>Click for what to do</highlight>||\n" +
        "menu.filter.open|open|/reports' filter.|\n" +
        "menu.filter.closed|closed||\n" +
        "menu.reports.actions|Report #<id>|What to do with one report.|id\n" +
        "menu.reports.teleport|<highlight>Teleport to <player></highlight>||player\n" +
        "menu.reports.claim|<highlight>Claim it</highlight>||\n" +
        "menu.reports.close|<highlight>Close it</highlight>||\n" +
        "menu.reports.punish|<highlight>Punish <player></highlight>|Opens /punish for them.|player\n" +
        "menu.reports.note|Note|Closing a report: the step that asks a note.|\n" +
        "menu.reports.close-title|Close #<id>||id\n" +
        "menu.reports.cant-teleport|Type /tp <player>|Teleporting from the menu where the server can't run /tp for the player.|player"

    init {
        var at = 0
        while (at < LATE.length) {
            var end = LATE.indexOf('\n', at)
            if (end < 0) end = LATE.length
            val fields = LATE.substring(at, end).split('|')
            at = end + 1
            val placeholders = if (fields[3].isEmpty()) emptyList() else fields[3].split(',')
            val optional = ArrayList<String>()
            if (fields.size > 4) for (name in PUNISHMENT) if (name !in placeholders) optional += name
            if (fields[2].isEmpty()) message(fields[0], fields[1], placeholders = placeholders, optional = optional)
            else message(fields[0], fields[1], fields[2], placeholders = placeholders, optional = optional)
        }
    }

    /** The core's messages and xBans', the menus' last, in the order `lang/` files hold them. */
    public val catalog: MessageCatalog = MessageCatalog.of(CoreMessages, this)
}
