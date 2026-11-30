package co.xenastudios.core.common.menu

import co.xenastudios.core.common.i18n.MessageBundle
import co.xenastudios.core.common.i18n.MessageKey

/**
 * The words of the core's menu flows ([Flows]): the controls every screen has (Back, Cancel,
 * the pages, search), the chat prompts' hints and the steps' common refusals. A plugin with
 * flows puts this bundle in its catalog (`MessageCatalog.of(CoreMessages, MenuMessages, …)`),
 * so its `lang/` files carry them; a plugin without flows doesn't. Every language's text is in
 * `core/lang/menu/<tag>.yml`, to copy into the plugin's files (`MenuLangTest` keeps them whole).
 */
public object MenuMessages : MessageBundle() {
    public val back: MessageKey = message("core.menu.back", "<highlight>« Back</highlight>", "The control that goes back a step.")
    public val cancel: MessageKey = message("core.menu.cancel", "<error>Cancel</error>", "The control that closes a menu and drops what was chosen.")
    public val summary: MessageKey = message("core.menu.summary", "<highlight>So far</highlight>", "The icon at the top of a flow's screens, listing what's chosen so far.")
    public val summaryLine: MessageKey = message(
        "core.menu.summary.line", "<gray><step>:</gray> <choice>",
        "One line of that list: a step's name and what was chosen.",
        placeholders = listOf("step", "choice"),
    )
    public val summaryNone: MessageKey = message("core.menu.summary.none", "<gray>Nothing yet.</gray>", "That list, before anything is chosen.")
    public val previous: MessageKey = message("core.menu.previous", "<highlight>« Page <page></highlight>", "The control to the page before.", placeholders = listOf("page"))
    public val next: MessageKey = message("core.menu.next", "<highlight>Page <page> »</highlight>", "The control to the next page.", placeholders = listOf("page"))
    public val pageOf: MessageKey = message("core.menu.page-of", "<gray>Page <page> of <pages></gray>", "Under the page controls.", placeholders = listOf("page", "pages"))
    public val search: MessageKey = message("core.menu.search", "<highlight>Search</highlight>", "The search control.")
    public val searchHint: MessageKey = message("core.menu.search.hint", "<gray>Click, then type in chat.</gray>", "Under the search control.")
    public val searching: MessageKey = message("core.menu.search.active", "<highlight>Search: <query></highlight>", "The search control while a search is on.", placeholders = listOf("query"))
    public val searchClear: MessageKey = message("core.menu.search.clear", "<gray>Click to show everything again.</gray>", "Under it.")
    public val searchAsk: MessageKey = message(
        "core.menu.search.ask", "<prefix>Type what to look for in chat.",
        "Sent when the search control is clicked.",
    )
    public val nothing: MessageKey = message("core.menu.nothing", "<gray>Nothing here.</gray>", "An empty list.")
    public val noMatch: MessageKey = message("core.menu.no-match", "<gray>Nothing matches <query>.</gray>", "A search that found nothing.", placeholders = listOf("query"))
    public val typed: MessageKey = message("core.menu.typed", "<highlight>Type one</highlight>", "The control to type a choice in chat instead of picking one.")
    public val typedHint: MessageKey = message("core.menu.typed.hint", "<gray>Click, then type it in chat.</gray>", "Under it.")
    public val askHint: MessageKey = message(
        "core.menu.ask.hint", "<gray>Type <highlight><cancel></highlight> to go back. You have <seconds> seconds.</gray>",
        "Sent after every question a menu asks in chat.",
        placeholders = listOf("cancel", "seconds"),
    )
    public val cancelWord: MessageKey = message(
        "core.menu.cancel-word", "cancel",
        "The word a player types to stop answering a question in chat. The English word always works too.",
    )
    public val timedOut: MessageKey = message("core.menu.timed-out", "<prefix><error>No answer in time, so the menu was closed.</error>", "A question in chat not answered in time.")
    public val refused: MessageKey = message("core.menu.refused", "<prefix><error><reason></error>", "Why a choice or the confirm was refused.", placeholders = listOf("reason"))
    public val confirm: MessageKey = message("core.menu.confirm", "<success>Confirm</success>", "The control that applies everything chosen.")
    public val confirmHint: MessageKey = message("core.menu.confirm.hint", "<gray>Click to apply everything listed.</gray>", "Under it.")
    public val confirmRefused: MessageKey = message("core.menu.confirm.refused", "<error>Can't be applied</error>", "The confirm control, after the last confirm was refused.")
    public val permanent: MessageKey = message("core.menu.permanent", "Permanent", "A duration with no end.")
    public val overLimit: MessageKey = message("core.menu.over-limit", "Longer than your limit of <limit>", "Why a duration can't be picked.", placeholders = listOf("limit"))
    public val badDuration: MessageKey = message(
        "core.menu.bad-duration", "<input> isn't a length of time, such as 30m, 7d or 1w 2d",
        "A typed duration that can't be read.",
        placeholders = listOf("input"),
    )
    public val durationAsk: MessageKey = message("core.menu.duration.ask", "<prefix>Type how long, such as 30m, 7d or 1w 2d.", "Asked when a duration is typed.")
    public val reasonAsk: MessageKey = message("core.menu.reason.ask", "<prefix>Type the reason.", "Asked when a reason is typed.")
    public val reasonNeeded: MessageKey = message("core.menu.reason.needed", "A reason is needed", "A blank reason where one is required.")
    public val nameAsk: MessageKey = message("core.menu.name.ask", "<prefix>Type the player's name.", "Asked when a player's name is typed.")
    public val typeName: MessageKey = message("core.menu.name.typed", "<highlight>Someone else</highlight>", "The player picker's control for a player who isn't online.")
    public val typeNameHint: MessageKey = message("core.menu.name.hint", "<gray>Click, then type their name in chat.</gray>", "Under it.")
    public val unknownPlayer: MessageKey = message("core.menu.name.unknown", "No player called <name> has played here", "A typed name nobody has.", placeholders = listOf("name"))
    public val online: MessageKey = message("core.menu.player.online", "<success>Online</success>", "Under an online player's head.")
    public val unavailable: MessageKey = message(
        "core.menu.unavailable", "<prefix>There are no menus here: use <highlight><command></highlight>.",
        "A menu opened where the platform has none (proxies, Minestom, Hytale).",
        placeholders = listOf("command"),
    )
    public val goBack: MessageKey = message("core.menu.form.back", "Go back", "On a Bedrock form: the switch that goes back a step.")
    public val orType: MessageKey = message("core.menu.form.or-type", "Or type one", "On a Bedrock form: the text field beside a list, which wins when it isn't empty.")
}
