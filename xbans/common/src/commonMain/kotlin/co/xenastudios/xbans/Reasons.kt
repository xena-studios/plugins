package co.xenastudios.xbans

import co.xenastudios.core.common.text.Markup

/**
 * Reasons as they're saved and shown. A reason is markup: what's typed is kept as plain text
 * unless the sender may colour it (`xbans.reason.color`), when `&c`, `§c`, `&#RRGGBB` and our tags
 * are kept, the legacy codes as our tags. Loaded with the first punishment, not at enable.
 */
internal object Reasons {
    /**
     * [text] as it's saved: with [colour], legacy codes become tags; without, every code and tag
     * is taken out, leaving text that shows as it reads. `null` when nothing is left.
     */
    fun clean(text: String?, colour: Boolean): String? {
        if (text == null) return null
        val out = if (colour) tags(text) else plain(text)
        return out.replace('\n', ' ').trim().ifEmpty { null }
    }

    /** What a saved [reason] shows: text as it is, or the markup it holds. */
    fun shown(reason: String): Any = if ('<' in reason || '\\' in reason) Markup.parse(reason).render() else reason

    // Codes and tags out, until what's left reads the same as markup as it does as text: so
    // `\<red>` (which shows as `<red>`) can't become a tag once saved.
    private fun plain(text: String): String {
        var current = text
        repeat(MAX_ROUNDS) {
            val next = Markup.parse(withoutLegacy(current)).render().plain()
            if (next == current) return current
            current = next
        }
        return Markup.escape(current)
    }

    private const val MAX_ROUNDS = 8

    private fun isCode(c: Char) = c == '&' || c == '§'

    private fun isHex(c: Char) = c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F'

    private fun hexAt(s: String, at: Int) = at + 6 <= s.length && (at until at + 6).all { isHex(s[it]) }

    private fun withoutLegacy(text: String): String {
        if (text.none(::isCode)) return text
        val out = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (isCode(c) && i + 1 < text.length) {
                val code = text[i + 1].lowercaseChar()
                if (code == '#' && hexAt(text, i + 2)) { i += 8; continue }
                if (code in LEGACY || code == 'x') { i += 2; continue }
            }
            out.append(c)
            i++
        }
        return out.toString()
    }

    // `&c` as `<red>`, `&l` as `<bold>`, `&#B48CFF` and `&x&B&4&8&C&F&F` as `<#B48CFF>`. A colour
    // ends the decorations before it, as in Minecraft's own codes.
    private fun tags(text: String): String {
        if (text.none(::isCode)) return text
        val out = StringBuilder(text.length + 16)
        var open = false
        var i = 0
        fun colour(tag: String) {
            if (open) out.append("<reset>")
            out.append('<').append(tag).append('>')
            open = true
        }
        while (i < text.length) {
            val c = text[i]
            if (isCode(c) && i + 1 < text.length) {
                val code = text[i + 1].lowercaseChar()
                if (code == '#' && hexAt(text, i + 2)) {
                    colour("#" + text.substring(i + 2, i + 8))
                    i += 8
                    continue
                }
                if (code == 'x' && i + 14 <= text.length && (0 until 6).all { isCode(text[i + 2 + it * 2]) && isHex(text[i + 3 + it * 2]) }) {
                    colour("#" + (0 until 6).map { text[i + 3 + it * 2] }.joinToString(""))
                    i += 14
                    continue
                }
                val tag = LEGACY[code]
                if (tag != null) {
                    when {
                        code == 'r' -> { if (open) out.append("<reset>"); open = false }
                        code in 'k'..'o' -> { out.append('<').append(tag).append('>'); open = true }
                        else -> colour(tag)
                    }
                    i += 2
                    continue
                }
            }
            out.append(c)
            i++
        }
        return out.toString()
    }

    private val LEGACY: Map<Char, String> = mapOf(
        '0' to "black", '1' to "dark_blue", '2' to "dark_green", '3' to "dark_aqua", '4' to "dark_red", '5' to "dark_purple",
        '6' to "gold", '7' to "gray", '8' to "dark_gray", '9' to "blue", 'a' to "green", 'b' to "aqua", 'c' to "red",
        'd' to "light_purple", 'e' to "yellow", 'f' to "white", 'k' to "obfuscated", 'l' to "bold", 'm' to "strikethrough",
        'n' to "underlined", 'o' to "italic", 'r' to "reset",
    )
}
