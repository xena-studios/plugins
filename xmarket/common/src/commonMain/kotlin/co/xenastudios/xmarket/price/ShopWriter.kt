package co.xenastudios.xmarket.price

/**
 * A category written as its file, `shops/<id>.yml`, the way [ShopFiles] reads it: an edit's, an
 * import's. Its own object, so a server that only reads its shops never loads it.
 */
public object ShopWriter {
    /** [category] as its file: what [ShopFiles.read] reads back to the same category. */
    public fun write(category: Category, header: List<String> = emptyList()): String = buildString {
        for (line in header) append(if (line.isEmpty()) "#\n" else "# $line\n")
        category.description?.let { append("description: ").append(quote(it)).append('\n') }
        append("name: ").append(quote(category.name)).append('\n')
        append("icon: ").append(quote(category.icon.key)).append('\n')
        if (category.slot >= 0) append("slot: ").append(category.slot).append('\n')
        append("currency: ").append(quote(ShopFiles.currencyText(category.currency))).append('\n')
        category.permission?.let { append("permission: ").append(quote(it)).append('\n') }
        if (category.requires.isNotEmpty()) append("requires: ").append(flowList(category.requires.map { it.toString() })).append('\n')
        append("items:\n")
        for (e in category.entries) {
            val simple = e.item.data == null && e.item.key == e.id && e.name == null && e.lore.isEmpty() && e.commands.isEmpty() &&
                e.icon == null && e.permission == null && e.limits.isEmpty() && e.requires.isEmpty() && e.slot < 0 && e.amount == 1
            append("  ").append(quote(e.id)).append(':')
            if (simple) {
                val parts = ArrayList<String>(2)
                e.buy?.let { parts += "buy: $it" }
                e.sell?.let { parts += "sell: $it" }
                append(" {").append(parts.joinToString(", ")).append("}\n")
                continue
            }
            append('\n')
            if (e.item.key != e.id || e.item.data != null) line("item", quote(e.item.key))
            e.item.data?.let { block("data", it) }
            e.buy?.let { line("buy", it.toString()) }
            e.sell?.let { line("sell", it.toString()) }
            if (e.amount != 1) line("amount", e.amount.toString())
            e.name?.let { line("name", quote(it)) }
            if (e.lore.isNotEmpty()) line("lore", flowList(e.lore))
            e.icon?.let { line("icon", quote(it.key)) }
            if (e.commands.isNotEmpty()) line("commands", flowList(e.commands))
            e.permission?.let { line("permission", quote(it)) }
            for (server in listOf(false, true)) {
                val mine = e.limits.filter { it.server == server }
                if (mine.isEmpty()) continue
                val parts = mine.map { "${it.kind.name.lowercase()}: ${it.amount}" } + "per: ${mine.first().period.word}"
                line(if (server) "server-limit" else "limit", parts.joinToString(", ", "{", "}"))
            }
            if (e.requires.isNotEmpty()) line("requires", flowList(e.requires.map { it.toString() }))
            if (e.slot >= 0) line("slot", e.slot.toString())
        }
    }

    private fun StringBuilder.line(key: String, value: String) {
        append("    ").append(key).append(": ").append(value).append('\n')
    }

    private fun StringBuilder.block(key: String, value: String) {
        append("    ").append(key).append(": |\n")
        for (l in value.trimEnd('\n').lines()) append("      ").append(l).append('\n')
    }

    private fun flowList(items: List<String>): String = items.joinToString(", ", "[", "]") { quote(it, always = true) }

    private val PLAIN = Regex("^[a-z0-9_.]+$")

    /** [text] as a YAML scalar: as it is when that's safe, otherwise in double quotes. */
    public fun quote(text: String, always: Boolean = false): String {
        if (!always && PLAIN.matches(text) && text !in setOf("yes", "no", "true", "false", "null", "on", "off", "y", "n")) return text
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
    }
}
