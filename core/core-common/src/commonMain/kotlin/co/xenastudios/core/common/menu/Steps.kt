package co.xenastudios.core.common.menu

import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.map
import co.xenastudios.core.api.pendingOf
import co.xenastudios.core.common.Outcome
import co.xenastudios.core.common.family.PlayerCache
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.common.text.Placeholder
import co.xenastudios.core.common.time.Durations
import kotlin.time.Duration

/** A player picked in a flow: who, and the name they were picked by. */
public class PickedPlayer(public val player: PlayerRef, public val name: String) {
    override fun equals(other: Any?): Boolean = other is PickedPlayer && other.player == player

    override fun hashCode(): Int = player.hashCode()

    override fun toString(): String = "$name ($player)"
}

/** Where the player picker finds players: who's online for a viewer, and anyone by name. */
public interface PlayerDirectory {
    /** The players online that [viewer] may see, vanished ones left out unless they may see those. On the viewer's thread. */
    public fun visible(viewer: PlayerRef): List<PickedPlayer>

    /** The player called [name], online or not, or `null` if no one by that name has played here. */
    public fun find(name: String): Pending<PickedPlayer?>

    public companion object {
        /**
         * The usual directory: [online] players (with their names); the family's player [cache]
         * for anyone offline (`null`: online players only); and who a viewer may see, [canSee]:
         * xVanish's `canSee` through its API, or the platform's own (Bukkit's `Player.canSee`,
         * which every vanish plugin hides players through). Without it, a player the family's
         * cache marks vanished is left out for everyone but themselves.
         */
        public fun of(online: () -> List<PickedPlayer>, cache: PlayerCache?, canSee: ((viewer: PlayerRef, target: PlayerRef) -> Boolean)? = null): PlayerDirectory = object : PlayerDirectory {
            override fun visible(viewer: PlayerRef): List<PickedPlayer> = online().filter { target ->
                target.player == viewer || (canSee?.invoke(viewer, target.player) ?: (cache?.isVanished(target.player) != true))
            }

            override fun find(name: String): Pending<PickedPlayer?> {
                online().firstOrNull { it.name.equals(name, ignoreCase = true) }?.let { return pendingOf(it) }
                if (cache == null) return pendingOf(null)
                return cache.lookup(name).map { found -> (found as? Outcome.Ok)?.value?.let { PickedPlayer(it.player, it.name) } }
            }
        }
    }
}

/** The steps xBans' /punish and xPerms' /grant share, each one way for both. */
public object Steps {
    /**
     * Pick a player: the [directory]'s visible players' heads, by name, searchable, with "someone
     * else" to type the name of a player who isn't online. [lore] adds lines under a head (a
     * short record); [refuse] greys one out with why (yourself, someone above you).
     */
    public fun player(
        key: FlowKey<PickedPlayer>,
        name: (FlowContext) -> Component,
        directory: PlayerDirectory,
        lore: (FlowContext, PickedPlayer) -> List<Component> = { _, _ -> emptyList() },
        refuse: (FlowContext, PickedPlayer) -> Component? = { _, _ -> null },
        skip: (Picks) -> Boolean = { false },
    ): PickStep<PickedPlayer> = PickStep(
        key, name,
        options = { context ->
            val online = context.line(MenuMessages.online)
            pendingOf(
                directory.visible(context.viewer).sortedBy { it.name.lowercase() }.map { player ->
                    Choice(player, Icon.head(player.player, player.name, lore = listOf(online) + lore(context, player)), Component.text(player.name))
                        .refusing(refuse(context, player))
                },
            )
        },
        typed = Typed(MenuMessages.nameAsk, "Steve") { context, typed ->
            directory.find(typed).map { found ->
                when {
                    found == null -> Parsed.Refused(context.line(MenuMessages.unknownPlayer, "name" to Placeholder.text(typed)))
                    else -> refuse(context, found)?.let { Parsed.Refused(it) } ?: Parsed.Ok(found, Component.text(found.name))
                }
            }
        },
        searchable = true,
        skip = skip,
    )

    /**
     * Pick a duration: [presets] (each [Duration.INFINITE] for permanent), or one typed (`7d`,
     * `1w 2d`, `permanent`). Over the viewer's [limit] (`null`: none), it's greyed out with "longer
     * than your limit of 7d", and a typed one is refused. A slider on a Bedrock form.
     */
    public fun duration(
        key: FlowKey<Duration>,
        name: (FlowContext) -> Component,
        presets: (FlowContext) -> List<Duration>,
        limit: (FlowContext) -> Duration? = { null },
        skip: (Picks) -> Boolean = { false },
    ): PickStep<Duration> = PickStep(
        key, name,
        options = { context ->
            val max = limit(context)
            pendingOf(
                presets(context).map { length ->
                    val label = durationLabel(context, length)
                    Choice(length, Icon("minecraft:clock", name = label), label).refusing(overLimit(context, length, max))
                },
            )
        },
        typed = Typed(MenuMessages.durationAsk, "7d") { context, typed ->
            val permanent = context.line(MenuMessages.permanent).plain()
            val length = if (typed.equals(permanent, ignoreCase = true) || typed.lowercase() in PERMANENT) {
                Duration.INFINITE
            } else {
                when (val parsed = Durations.parse(typed)) {
                    is Outcome.Ok -> parsed.value
                    is Outcome.Err -> return@Typed pendingOf(Parsed.Refused(context.line(MenuMessages.badDuration, "input" to Placeholder.text(typed))))
                }
            }
            if (!length.isPositive()) return@Typed pendingOf(Parsed.Refused(context.line(MenuMessages.badDuration, "input" to Placeholder.text(typed))))
            val refused = overLimit(context, length, limit(context))
            pendingOf(if (refused != null) Parsed.Refused(refused) else Parsed.Ok(length, durationLabel(context, length)))
        },
        slider = true,
        skip = skip,
    )

    /**
     * Pick a reason: [presets] (from the plugin's config), or one typed. With [required], a blank
     * one is refused.
     */
    public fun reason(
        key: FlowKey<String>,
        name: (FlowContext) -> Component,
        presets: (FlowContext) -> List<String>,
        required: Boolean = true,
        skip: (Picks) -> Boolean = { false },
    ): PickStep<String> = PickStep(
        key, name,
        options = { context ->
            pendingOf(presets(context).map { reason -> Choice(reason, Icon("minecraft:paper", name = Component.text(reason)), Component.text(reason)) })
        },
        typed = Typed(MenuMessages.reasonAsk) { context, typed ->
            val reason = typed.trim()
            pendingOf(
                if (reason.isEmpty() && required) Parsed.Refused(context.line(MenuMessages.reasonNeeded)) else Parsed.Ok(reason, Component.text(reason)),
            )
        },
        skip = skip,
    )

    /** How a duration shows: `7d`, `1w 2d`, or the word for permanent. */
    public fun durationLabel(context: FlowContext, length: Duration): Component =
        if (length.isInfinite()) context.line(MenuMessages.permanent) else Component.text(Durations.format(length))

    private fun overLimit(context: FlowContext, length: Duration, limit: Duration?): Component? =
        if (limit != null && length > limit) context.line(MenuMessages.overLimit, "limit" to Placeholder.text(Durations.format(limit))) else null

    // Typed words for permanent in every language: the English ones and the usual short forms.
    private val PERMANENT = setOf("permanent", "perm", "forever", "never", "p")
}
