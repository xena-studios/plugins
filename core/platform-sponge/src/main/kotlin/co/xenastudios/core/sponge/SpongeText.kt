package co.xenastudios.core.sponge

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TextComponent

/** Sponge's Adventure text as the core needs it. */
public object SpongeText {
    /**
     * [component]'s words without their style: the content of its text parts, in order, as a
     * player typed a chat message or a display name reads. Translated parts are left out.
     */
    @JvmStatic
    public fun plain(component: Component): String {
        if (component is TextComponent && component.children().isEmpty()) return component.content()
        val out = StringBuilder()
        walk(component, out)
        return out.toString()
    }

    private fun walk(part: Component, out: StringBuilder) {
        if (part is TextComponent) out.append(part.content())
        for (child in part.children()) walk(child, out)
    }
}
