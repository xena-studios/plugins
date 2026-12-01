package co.xenastudios.core.minestom

import co.xenastudios.core.common.text.ClickEvent
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.common.text.ItemHover
import co.xenastudios.core.common.text.Style
import co.xenastudios.core.common.text.TextColor
import co.xenastudios.core.common.text.TextRenderer
import net.kyori.adventure.key.Key
import net.kyori.adventure.text.event.HoverEventSource
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import net.kyori.adventure.text.Component as AdventureComponent
import net.kyori.adventure.text.event.ClickEvent as AdventureClick
import net.kyori.adventure.text.event.HoverEvent as AdventureHover
import net.kyori.adventure.text.format.Style as AdventureStyle
import net.kyori.adventure.text.format.TextColor as AdventureColor

/**
 * Draws our components to Adventure's on Minestom: core-jvm's AdventureRenderer, compiled here
 * against Minestom's own Adventure instead of 4.7.0. Adventure 5.1, which Minestom's 1.21.11
 * builds ship, took `BuildableComponent` away (5.2 brought a bridge back), and every
 * `builder.build()` compiled against Adventure 4 returns one: so core-jvm's renderer can't link
 * on those builds, and R8 refuses a library that still reaches it. Compiled against the floor
 * build's 5.1, this one links on 5.1 and 5.2 alike (xena.minestom-library's checkApiNewest).
 *
 * A named colour becomes Adventure's [NamedTextColor]; any other colour is RGB.
 */
public object MinestomRenderer : TextRenderer<AdventureComponent> {

    private val NAMED: Map<Int, NamedTextColor> = listOf(
        NamedTextColor.BLACK, NamedTextColor.DARK_BLUE, NamedTextColor.DARK_GREEN, NamedTextColor.DARK_AQUA,
        NamedTextColor.DARK_RED, NamedTextColor.DARK_PURPLE, NamedTextColor.GOLD, NamedTextColor.GRAY,
        NamedTextColor.DARK_GRAY, NamedTextColor.BLUE, NamedTextColor.GREEN, NamedTextColor.AQUA,
        NamedTextColor.RED, NamedTextColor.LIGHT_PURPLE, NamedTextColor.YELLOW, NamedTextColor.WHITE,
    ).associateBy { it.value() }

    override fun draw(component: Component): AdventureComponent {
        val builder = AdventureComponent.text().content(component.text)
        if (!component.style.isEmpty()) builder.style(style(component.style))
        for (child in component.children) builder.append(draw(child))
        return builder.build()
    }

    /** Our colour as Adventure's: named where it's one of the sixteen. */
    public fun color(color: TextColor): AdventureColor = NAMED[color.rgb] ?: AdventureColor.color(color.rgb)

    private fun style(style: Style): AdventureStyle {
        val builder = AdventureStyle.style()
        style.color?.let { builder.color(color(it)) }
        decoration(builder, TextDecoration.BOLD, style.bold)
        decoration(builder, TextDecoration.ITALIC, style.italic)
        decoration(builder, TextDecoration.UNDERLINED, style.underlined)
        decoration(builder, TextDecoration.STRIKETHROUGH, style.strikethrough)
        decoration(builder, TextDecoration.OBFUSCATED, style.obfuscated)
        style.click?.let { builder.clickEvent(click(it)) }
        val item = style.item?.let(::item)
        if (item != null) builder.hoverEvent(item)
        else (style.hover ?: style.item?.fallback)?.let { builder.hoverEvent(AdventureHover.showText(draw(it))) }
        return builder.build()
    }

    /**
     * An item hover: the platform's own item where it's one (Paper's, Sponge's and Minestom's
     * items are hover sources), else the item by its id and count; `null` for an id that isn't one.
     */
    private fun item(item: ItemHover): AdventureHover<*>? {
        (item.native as? HoverEventSource<*>)?.let { return it.asHoverEvent() }
        return try {
            AdventureHover.showItem(Key.key(item.id), item.count)
        } catch (_: RuntimeException) {
            null
        }
    }

    private fun decoration(builder: AdventureStyle.Builder, decoration: TextDecoration, on: Boolean?) {
        if (on != null) builder.decoration(decoration, if (on) TextDecoration.State.TRUE else TextDecoration.State.FALSE)
    }

    private fun click(click: ClickEvent): AdventureClick<*> = when (click.action) {
        ClickEvent.Action.RUN_COMMAND -> AdventureClick.runCommand(click.value)
        ClickEvent.Action.SUGGEST_COMMAND -> AdventureClick.suggestCommand(click.value)
        ClickEvent.Action.OPEN_URL -> AdventureClick.openUrl(click.value)
        ClickEvent.Action.COPY_TO_CLIPBOARD -> AdventureClick.copyToClipboard(click.value)
    }
}
