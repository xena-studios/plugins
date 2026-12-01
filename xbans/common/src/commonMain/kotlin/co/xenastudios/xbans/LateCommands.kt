package co.xenastudios.xbans

import co.xenastudios.core.api.onSettled
import co.xenastudios.core.common.command.CommandSource
import co.xenastudios.core.common.i18n.CoreMessages
import co.xenastudios.xbans.config.XBansConfig
import co.xenastudios.xbans.config.XBansMenusConfig

/**
 * What 2.0's menus and reports commands do (`/punish`, `/report`, `/reports`, and a player's
 * `/history` and `/alts` opening menus), apart from [Commands], which loads as the server starts:
 * this loads with the first of them. Pinned in xBans' R8 rules so it isn't inlined back.
 */
internal object LateCommands {
    fun run(plugin: XBansPlugin, id: Int, source: CommandSource, first: Any?, second: Any?) {
        when (id) {
            Commands.PUNISH_MENU -> if (plugin.server.menus() == null) {
                // Where there are no menus (a proxy, Minestom, Hytale), the command to use, without
                // making the menus: a jar whose server never has menus doesn't carry them.
                plugin.texts.reply(source, XBansMessages.catalog["core.menu.unavailable"]!!, "command" to "/" + XBansConfig.commands.ban.command + " <player> [template] [reason]")
            } else {
                plugin.menus().openPunish(source, first as String?)
            }
            Commands.REPORT -> {
                val name = first as String?
                val reason = second as String?
                if (reason.isNullOrBlank()) {
                    // Without a reason: the menu of reasons, where there are menus.
                    if (source.player != null && plugin.server.menus() != null) plugin.menus().openReport(source, name)
                    else plugin.texts.reply(source, CoreMessages.commandUsage, "usage" to "/" + XBansConfig.commands.report.command + " <player> <reason>")
                } else {
                    plugin.reports().report(source, name!!, reason).onSettled { done, _ -> if (done != null) plugin.actions().tell(source, done) }
                }
            }
            Commands.REPORTS -> if (source.player != null && plugin.server.menus() != null) plugin.menus().openReports(source)
            else plugin.reports().list(source, false, 1)
            Commands.REPORTS_LIST, Commands.REPORTS_CLOSED -> plugin.reports().list(source, id == Commands.REPORTS_CLOSED, first as Int? ?: 1)
            Commands.REPORTS_CLAIM -> plugin.reports().claim(source, (first as Int).toLong()).onSettled { done, _ -> if (done != null) plugin.actions().tell(source, done) }
            Commands.REPORTS_CLOSE -> plugin.reports().close(source, (first as Int).toLong(), second as String?).onSettled { done, _ -> if (done != null) plugin.actions().tell(source, done) }
        }
    }

    /** `/history <player> [words]`: `reports [page]`, or the menu; `false` for the chat list. */
    fun history(plugin: XBansPlugin, source: CommandSource, name: String, words: List<String>): Boolean {
        if (words.firstOrNull().equals("reports", true)) {
            plugin.reports().about(source, name, words.getOrNull(1)?.toIntOrNull() ?: 1)
            return true
        }
        if (words.isNotEmpty() || !menus(plugin, source)) return false
        plugin.menus().openHistory(source, name)
        return true
    }

    /** `/alts <player>` with no page: the menu; `false` for the chat list. */
    fun alts(plugin: XBansPlugin, source: CommandSource, name: String, page: Int?): Boolean {
        if (page != null || !menus(plugin, source)) return false
        plugin.menus().openAlts(source, name)
        return true
    }

    // A player's lookup opens the menu where there are menus and menus.yml says so.
    private fun menus(plugin: XBansPlugin, source: CommandSource): Boolean =
        source.player != null && plugin.server.menus() != null && plugin.menus().settings[XBansMenusConfig.lookups.menus]
}
