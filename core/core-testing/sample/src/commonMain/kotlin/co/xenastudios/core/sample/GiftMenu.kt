package co.xenastudios.core.sample

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.pendingOf
import co.xenastudios.core.common.i18n.MessageKey
import co.xenastudios.core.common.i18n.Translations
import co.xenastudios.core.common.menu.Choice
import co.xenastudios.core.common.menu.Flow
import co.xenastudios.core.common.menu.FlowKey
import co.xenastudios.core.common.menu.FlowKit
import co.xenastudios.core.common.menu.Flows
import co.xenastudios.core.common.menu.Icon
import co.xenastudios.core.common.menu.MenuText
import co.xenastudios.core.common.menu.Parsed
import co.xenastudios.core.common.menu.PickedPlayer
import co.xenastudios.core.common.menu.PlayerDirectory
import co.xenastudios.core.common.menu.Steps
import co.xenastudios.core.common.menu.Typed
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.common.text.Placeholder

/** What xSample's gift menu needs from the platform: the menus' [kit], and who's online and who has played ([directory]). */
public class SampleMenus(public val kit: FlowKit, public val directory: PlayerDirectory) {
    public companion object {
        /** The menus' words from [translations], in the language [locale] says a player's client is in, sent with [send]. */
        public fun text(translations: Translations, locale: (PlayerRef) -> String?, send: (PlayerRef, Component) -> Unit): MenuText = object : MenuText {
            override fun line(viewer: PlayerRef, message: MessageKey, placeholders: Map<String, Placeholder>): Component =
                translations.render(message, translations.languageFor(locale(viewer)), placeholders) ?: Component.EMPTY

            override fun send(viewer: PlayerRef, message: MessageKey, placeholders: Map<String, Placeholder>) {
                translations.render(message, translations.languageFor(locale(viewer)), placeholders)?.let { send(viewer, it) }
            }
        }
    }
}

/**
 * `/xsample gift`: the core's menu flows as xBans' /punish and xPerms' /grant use them, small.
 * Pick a player (heads, vanish respected, or a name typed), pick an amount (or type one), confirm;
 * the confirm gives through [XSample.give], exactly as `/xsample give` does, so the menu has no
 * rules of its own and the permission is checked again as it's confirmed.
 */
internal class GiftMenu(private val sample: XSample, private val menus: SampleMenus) {
    private val kit = menus.kit
    private val flows = Flows(kit)

    val flow: Flow = Flow.build("/xsample give <player> <amount>", { Component.text("Gift for " + (it.picks[TO]?.name ?: "…")) }) {
        step(Steps.player(TO, { Component.text("Who gets them") }, menus.directory))
        pick(
            AMOUNT, { Component.text("How many") },
            typed = Typed(SampleMessages.giftAmount, "64") { _, typed ->
                val amount = typed.toIntOrNull()
                pendingOf(if (amount == null) Parsed.Refused(Component.text("$typed isn't a number.")) else Parsed.Ok(amount, Component.text("$amount coins")))
            },
        ) {
            pendingOf(PRESETS.map { Choice(it, Icon("minecraft:gold_nugget", it.coerceAtMost(64), Component.text("$it coins")), Component.text("$it coins")) })
        }
        confirm { context ->
            val to = context.picks[TO]!!
            val amount = context.picks[AMOUNT]!!
            val refused = sample.give(context.viewer, to.player, amount)
            if (refused == null) kit.text.send(context.viewer, SampleMessages.gave, mapOf("player" to Placeholder.text(to.name), "amount" to Placeholder.text(amount)))
            pendingOf(refused)
        }
    }

    fun open(viewer: PlayerRef): Boolean = flows.start(viewer, flow)

    fun closeAll() = flows.closeAll()

    companion object {
        val TO = FlowKey<PickedPlayer>("player")
        val AMOUNT = FlowKey<Int>("amount")
        val PRESETS = listOf(10, 50, 100, 1000)
    }
}
