package co.xenastudios.xbans

import co.xenastudios.core.common.command.CommandSource
import co.xenastudios.xbans.config.XBansConfig
import co.xenastudios.xbans.config.XBansMenusConfig

/**
 * What 2.0's menus' commands do (`/punish`, and a player's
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
        }
    }

    /** `/history <player>` with nothing after the name: the menu; `false` for the chat list. */
    fun history(plugin: XBansPlugin, source: CommandSource, name: String, words: List<String>): Boolean {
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
