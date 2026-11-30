package co.xenastudios.xstats.stat

import co.xenastudios.xstats.api.StatUnit
import kotlin.math.abs

/**
 * Numbers as players read them: `12,345`, `3h 12m`, `1.2 km`, `4.5 hearts`. The same text goes to
 * chat, placeholders and the website, so they always agree: 1.x's, written the same way whatever
 * the reader's language.
 */
public object Format {
    /** [value] as [stat]'s `format` says, or its unit's way. */
    public fun value(stat: StatDef, value: Long): String {
        val format = stat.format
        if (format.isEmpty()) return value(stat.unit, stat.decimals, value)
        if ('{' !in format) return style(format.lowercase(), stat, value) ?: value(stat.unit, stat.decimals, value)
        // Words around styles in braces: "{compact} coins".
        val out = StringBuilder()
        var i = 0
        while (i < format.length) {
            val open = format.indexOf('{', i)
            val close = if (open < 0) -1 else format.indexOf('}', open)
            if (open < 0 || close < 0) {
                out.append(format, i, format.length)
                break
            }
            out.append(format, i, open)
            val written = style(format.substring(open + 1, close).trim().lowercase(), stat, value)
            out.append(written ?: format.substring(open, close + 1))
            i = close + 1
        }
        return out.toString()
    }

    /** [value] for a leaderboard's `<value>`: in [stat]'s colour, if it has one. */
    public fun shown(stat: StatDef, value: Long): Any {
        val text = value(stat, value)
        val colour = stat.colour ?: return text
        return co.xenastudios.core.common.text.Component(text, co.xenastudios.core.common.text.Style(color = colour))
    }

    /** [value] with [stat]'s colour as `§` codes, for placeholders: as it is when it has none. */
    public fun coloured(stat: StatDef, value: Long): String {
        val text = value(stat, value)
        val colour = stat.colour ?: return text
        val named = co.xenastudios.core.common.text.TextColor.NAMED.entries.indexOfFirst { it.value == colour }
        if (named >= 0) return "§" + "0123456789abcdef"[named] + text
        val hex = colour.hex().substring(1)
        val out = StringBuilder("§x")
        for (c in hex) out.append('§').append(c)
        return out.append(text).toString()
    }

    /** [stat] with its config's [colour] and [format], each checked: one that can't be used is said in [warnings] and left out. */
    public fun styled(stat: StatDef, colour: String, format: String, warnings: MutableList<String>): StatDef {
        var color: co.xenastudios.core.common.text.TextColor? = null
        if (colour.isNotEmpty()) {
            color = co.xenastudios.core.common.text.TextColor.parse(colour)
            if (color == null) warnings += "config.yml: stats.${stat.id}.colour \"$colour\" isn't a colour (a name such as gold, or #RRGGBB), so its numbers keep the message's."
        }
        var checked = format
        if (format.isNotEmpty()) {
            check(format)?.let { problem ->
                warnings += "config.yml: stats.${stat.id}.format \"$format\": $problem, so it's written the usual way."
                checked = ""
            }
        }
        return StatDef(stat.index, stat.id, stat.name, stat.unit, stat.decimals, stat.periods, stat.inGame, stat.website, stat.owner, stat.source, color, checked)
    }

    /** Why [format] can't be used, or `null` if it can: a style it names that isn't one. */
    public fun check(format: String): String? {
        if ('{' !in format) return if (format.lowercase() in STYLES) null else "isn't one of ${STYLES.joinToString(", ")}, or words around one in braces"
        var at = format.indexOf('{')
        var found = false
        while (at >= 0) {
            val close = format.indexOf('}', at)
            if (close < 0) break
            val name = format.substring(at + 1, close).trim().lowercase()
            if (name !in STYLES) return "{$name} isn't one of ${STYLES.joinToString(", ")}"
            found = true
            at = format.indexOf('{', close)
        }
        return if (found) null else "has no style in braces, such as {number}"
    }

    // One style of [STYLES], or null for none.
    private fun style(name: String, stat: StatDef, value: Long): String? = when (name) {
        "auto" -> value(stat.unit, stat.decimals, value)
        "number" -> if (stat.decimals == 0) whole(value) else places(value, stat.decimals)
        "compact" -> compact(value, stat.decimals)
        "time" -> time(value)
        "hours" -> oneDecimal(value, 3600) + "h"
        "km" -> oneDecimal(value, 100_000) + " km"
        "m" -> whole(value / 100) + " m"
        "hearts" -> value(StatUnit.DAMAGE, 0, value)
        "raw" -> value.toString()
        else -> null
    }

    /** The styles a `format` can name. */
    public val STYLES: List<String> = listOf("auto", "number", "compact", "time", "hours", "km", "m", "hearts", "raw")

    /** `950`, `1.2k`, `3.4M`, `5B`: [decimals] places kept in [value] first taken off. */
    public fun compact(value: Long, decimals: Int): String {
        var scale = 1L
        repeat(decimals) { scale *= 10 }
        val whole = value / scale
        val size = abs(whole)
        if (size < 1000) return if (decimals == 0) whole(value) else places(value, decimals)
        var unit = 1000L
        var suffix = "k"
        for ((at, name) in listOf(1_000_000L to "M", 1_000_000_000L to "B", 1_000_000_000_000L to "T")) {
            if (size >= at) {
                unit = at
                suffix = name
            }
        }
        return oneDecimal(whole, unit) + suffix
    }

    public fun value(unit: StatUnit, decimals: Int, value: Long): String = when (unit) {
        StatUnit.COUNT -> if (decimals == 0) whole(value) else places(value, decimals)
        StatUnit.TIME -> time(value)
        StatUnit.DISTANCE -> distance(value)
        StatUnit.DAMAGE -> oneDecimal(value, 20) + if (value == 20L) " heart" else " hearts"
    }

    /** `1,234,567`. */
    public fun whole(value: Long): String {
        if (value == Long.MIN_VALUE) return "-9,223,372,036,854,775,808"
        val digits = abs(value).toString()
        val out = StringBuilder(digits.length + digits.length / 3 + 1)
        if (value < 0) out.append('-')
        for ((i, c) in digits.withIndex()) {
            if (i > 0 && (digits.length - i) % 3 == 0) out.append(',')
            out.append(c)
        }
        return out.toString()
    }

    /** [value] holding [decimals] places as a whole number: 1234 with 2 is `12.34`. */
    public fun places(value: Long, decimals: Int): String {
        var scale = 1L
        repeat(decimals) { scale *= 10 }
        val negative = value < 0
        val magnitude = if (negative) -value else value
        val fraction = (magnitude % scale).toString().padStart(decimals, '0')
        return (if (negative) "-" else "") + whole(magnitude / scale) + "." + fraction
    }

    /** [value] divided by [by], to at most one place, halves to even as 1.x's `#,##0.#` did. */
    private fun oneDecimal(value: Long, by: Long): String {
        val negative = value < 0
        val scaled = abs(value) * 10
        var tenths = scaled / by
        val rest = scaled % by
        if (rest * 2 > by || rest * 2 == by && tenths % 2 == 1L) tenths++
        val whole = (if (negative && tenths > 0) "-" else "") + whole(tenths / 10)
        val decimal = tenths % 10
        return if (decimal == 0L) whole else "$whole.$decimal"
    }

    /** Seconds as `45s`, `12m`, `3h 12m` or `2d 4h`. */
    public fun time(seconds: Long): String {
        if (seconds < 60) return "${seconds}s"
        val minutes = seconds / 60
        if (minutes < 60) return "${minutes}m"
        val hours = minutes / 60
        if (hours < 24) return "${hours}h ${minutes % 60}m"
        return whole(hours / 24) + "d " + hours % 24 + "h"
    }

    /** Centimetres as `350 m` or `1.2 km`. */
    public fun distance(centimetres: Long): String {
        val metres = centimetres / 100
        if (metres < 1000) return "$metres m"
        return (if (metres < 100_000) oneDecimal(metres, 1000) else whole(metres / 1000)) + " km"
    }

    /** Kills per death, to two places: `2.50`, or the kills when there are no deaths. */
    public fun ratio(kills: Long, deaths: Long): String {
        if (deaths == 0L) return "$kills.00"
        val hundredths = (kills * 1000 / deaths + 5) / 10
        return "${hundredths / 100}.${(hundredths % 100).toString().padStart(2, '0')}"
    }
}

/** Numbers out of placeholder text: `1,234.56`, `$12.5k`, `§a42`, `&#FF0000 42`. */
public object Numbers {
    /**
     * Colour and format codes, which hold digits that aren't the number: hex colours (`&#RRGGBB`,
     * `{#RRGGBB}`, Spigot's `&x&R&R&G&G&B&B`), MiniMessage and other tags in angle brackets, then
     * legacy codes (`§a`, `&l`).
     */
    private val CODES = Regex("(?i)[§&]#[0-9a-f]{6}|\\{#[0-9a-f]{6}}|[§&]x(?:[§&][0-9a-f]){6}|<[^<>]*>|[§&][0-9a-fk-orx]")

    /**
     * The first number, and a k, m, b or t right after it (no space) that isn't the start of a word:
     * `12.5k` is 12,500, while `5 blocks`, `12 kills` and `3mins` are 5, 12 and 3.
     */
    private val NUMBER = Regex("(?i)(-?)(\\d[\\d,]*(?:\\.\\d+)?|\\.\\d+)([kmbt](?![a-z]))?")

    /**
     * The number in a placeholder's text, with [decimals] places kept as a whole number (`"12.34"`
     * with 2 decimals is 1234), rounded half up, or `null` if there's no number or it's too big.
     */
    public fun parse(text: String?, decimals: Int): Long? {
        if (text == null) return null
        val match = NUMBER.find(CODES.replace(text, "")) ?: return null
        val negative = match.groupValues[1] == "-"
        val number = match.groupValues[2].replace(",", "")
        val shift = decimals + when (match.groupValues[3].lowercase()) {
            "k" -> 3
            "m" -> 6
            "b" -> 9
            "t" -> 12
            else -> 0
        }
        val point = number.indexOf('.')
        val whole = if (point < 0) number else number.substring(0, point)
        val fraction = if (point < 0) "" else number.substring(point + 1)
        val digits: String
        var roundUp = false
        if (fraction.length <= shift) {
            digits = whole + fraction + "0".repeat(shift - fraction.length)
        } else {
            digits = whole + fraction.substring(0, shift)
            roundUp = fraction[shift] >= '5'
        }
        var value = (digits.ifEmpty { "0" }).trimStart('0').ifEmpty { "0" }.let { if (it.length > 18) return null else it.toLong() }
        if (roundUp) value += 1
        return if (negative) -value else value
    }
}
