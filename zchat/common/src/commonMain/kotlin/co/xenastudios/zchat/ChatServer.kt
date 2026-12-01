package co.xenastudios.zchat

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.command.CommandSource
import co.xenastudios.core.common.config.Sound
import co.xenastudios.core.common.text.Component

/**
 * What zChat needs from the server it's on, as each platform's adapter does it: the one thing
 * its shared code can't do itself. Each adapter picks how once, at startup.
 *
 * Chat arrives on many threads at once (a chat thread per message on Paper, Folia and Spigot),
 * so everything here but [playSound] may be called from any thread, and answers from memory.
 */
public interface ChatServer {
    /** [player]'s name, if they're online. */
    public fun name(player: PlayerRef): String?

    /** [player]'s display name (a nickname plugin's, with its colours), or their name. */
    public fun displayName(player: PlayerRef): Component

    /** Whether [player] has the permission [node]. `false` if they're offline. */
    public fun has(player: PlayerRef, node: String): Boolean

    /** Whether the server shows [target] to [viewer] (Bukkit's `canSee`): another plugin's vanish. */
    public fun canSee(viewer: PlayerRef, target: PlayerRef): Boolean

    /** Sends [message] to [player], if they're online. */
    public fun send(player: PlayerRef, message: Component)

    /** Logs [message] on the console as a chat line, colours and all. */
    public fun console(message: Component)

    /** Plays [sound] to [player], where they stand. On the player's thread. */
    public fun playSound(player: PlayerRef, sound: Sound)

    /**
     * A PlaceholderAPI value (`vault_prefix`, written `%vault_prefix%` in a format) for
     * [player], as the placeholder plugin gives it (`&` codes and all), or `null` where there's
     * no such plugin. Asked on the chat thread.
     */
    public fun placeholder(player: PlayerRef, identifier: String): String? = null

    /** Whether a placeholder plugin is there, so a format's `%placeholders%` can be filled in. */
    public val placeholders: Boolean get() = false

    /**
     * The players a target selector (`@a`, `@p[distance=..10]`) names for [source], where the
     * server has selectors for plugins (Paper and Spigot 1.12.2+, not Folia; Fabric, NeoForge, Forge,
     * Sponge); `null` where it hasn't, so the selector is read as a name. Throws [IllegalArgumentException] for one it can't read.
     */
    public fun select(source: CommandSource, selector: String): List<PlayerRef>? = null

    /**
     * The item in [player]'s main hand, for `[item]`: a copy, read on the thread chat arrived on;
     * `null` if their hand is empty, they're offline, or the platform can't say.
     */
    public fun heldItem(player: PlayerRef): HeldItem? = null

    /**
     * What [player] carries, for `[inv]` (or their ender chest, with [ender]), by the game's own
     * slot numbers: 0 to 8 the hotbar, 9 to 35 inside, 36 to 39 armour from the feet up, 40 the
     * off hand; an ender chest's 0 to 26. Each a copy, `null` for an empty slot. On [player]'s
     * thread; `null` if they're offline or the platform can't say.
     */
    public fun inventory(player: PlayerRef, ender: Boolean): List<co.xenastudios.core.common.menu.MenuStack?>? = null

    /**
     * The platform's menus, for `[inv]` and `[ender]`'s views: made the first time they're asked
     * for, never at startup; `null` where the platform has none (Minestom, Hytale), so those
     * tags stay text there.
     */
    public val menus: co.xenastudios.core.common.menu.Menus? get() = null

    /**
     * Another plugin that shows items in chat (InteractiveChat on Bukkit), if one is enabled: zChat
     * then leaves `[item]`, `[inv]` and `[ender]` to it, so the two don't both draw them.
     */
    public val otherChatItems: String? get() = null
}
