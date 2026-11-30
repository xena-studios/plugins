package co.xenastudios.xmarket.price

import co.xenastudios.core.common.config.YamlNode
import co.xenastudios.xmarket.api.Money
import co.xenastudios.xmarket.api.TradeKind

/**
 * A category's file, `shops/<id>.yml`, read from the YAML parser's tree, every problem said in
 * English with its line ([ShopWriter] writes it back, as the owner would write it, one line per
 * plain item):
 *
 * ```yaml
 * name: "<aqua>Ores & Minerals"
 * icon: diamond
 * slot: 11
 * currency: money
 * items:
 *   diamond: {buy: 200, sell: 60}
 *   vip:
 *     icon: nether_star
 *     buy: 5000
 *     commands: ["lp user {player} parent add vip"]
 * ```
 */
public object ShopFiles {
    /** What reading a file found: the category, and each problem in it. */
    public class Read(public val category: Category?, public val problems: List<String>)

    public fun read(id: String, root: YamlNode?, defaultCurrency: Currency = Currency.Money): Read {
        val problems = ArrayList<String>()
        val map = root as? YamlNode.Mapping ?: return Read(null, listOf("shops/$id.yml isn't a mapping of settings, so the category is left out."))
        val at = At(id, map.line)
        val name = text(map["name"]) ?: id.replaceFirstChar { it.uppercase() }
        val icon = text(map["icon"])?.let(ItemSpec::ofKey) ?: ItemSpec("minecraft:chest")
        val slot = int(map["slot"]) ?: -1
        val currencyText = text(map["currency"])
        val currency = if (currencyText == null) defaultCurrency else Currency.of(currencyText) ?: defaultCurrency.also { problems += "${at.of(map["currency"])}: currency is money, xp or item:<id>, not $currencyText; using money." }
        val permission = text(map["permission"])?.takeIf { it.isNotBlank() }
        val requires = requirements(map["requires"], problems, at)
        val entries = ArrayList<Entry>()
        val items = map["items"]
        if (items != null && items !is YamlNode.Mapping) problems += "${at.of(items)}: items is a mapping of entries."
        val seen = HashSet<String>()
        for (e in (items as? YamlNode.Mapping)?.entries.orEmpty()) {
            if (!seen.add(e.key.lowercase())) {
                problems += "${at.of(e.value)}: ${e.key} is in the category twice; the first is kept."
                continue
            }
            entry(e.key, e.value, problems, at)?.let { entries += it }
        }
        val description = text(map["description"])
        return Read(Category(id, name, icon, slot, currency, permission, requires, entries, description), problems)
    }

    private fun entry(key: String, node: YamlNode, problems: MutableList<String>, where: At): Entry? {
        // A bare number is a buy price; a mapping says the rest.
        if (node is YamlNode.Scalar) {
            val buy = Money.parse(node.content) ?: return null.also { problems += "${where.of(node)}: $key is a price or a mapping, not ${node.content}." }
            return Entry(key, ItemSpec.ofKey(itemKey(key)), buy, null)
        }
        val m = node as? YamlNode.Mapping ?: return null.also { problems += "${where.of(node)}: $key isn't a mapping." }
        val item = ItemSpec.ofKey(text(m["item"]) ?: itemKey(key))
        val data = text(m["data"])
        val spec = if (data != null) ItemSpec(item.id, item.potion, item.enchantments, data) else item
        val buy = price(m["buy"], "buy", key, problems, where)
        val sell = price(m["sell"], "sell", key, problems, where)
        val amount = (int(m["amount"]) ?: 1).coerceIn(1, 64 * 36)
        val commands = list(m["commands"])
        if (buy == null && sell == null && commands.isEmpty()) problems += "${where.of(m)}: $key has no buy or sell price, so it's shown but can't be traded."
        if (commands.isNotEmpty() && sell != null) problems += "${where.of(m["sell"])}: $key runs commands, which can't be sold back; its sell price is ignored."
        val limits = ArrayList<Limit>()
        limit(m["limit"], server = false, limits, key, problems, where)
        limit(m["server-limit"], server = true, limits, key, problems, where)
        return Entry(
            key, spec, buy, if (commands.isEmpty()) sell else null, amount,
            name = text(m["name"]), lore = list(m["lore"]), commands = commands,
            icon = text(m["icon"])?.let(ItemSpec::ofKey),
            permission = text(m["permission"])?.takeIf { it.isNotBlank() },
            limits = limits, requires = requirements(m["requires"], problems, where),
            slot = int(m["slot"]) ?: -1,
        )
    }

    // Where in a file a problem is, for its message.
    internal class At(private val id: String, private val line: Int) {
        fun of(node: YamlNode?): String = "shops/$id.yml line ${(node?.line ?: line) + 1}"
    }

    // An entry's key names its item unless it says otherwise: `diamond`, `potion{swiftness}`.
    private fun itemKey(key: String): String = key

    private fun price(node: YamlNode?, what: String, key: String, problems: MutableList<String>, where: At): Money? {
        val t = text(node) ?: return null
        if (t.equals("no", true) || t.equals("false", true) || t == "-") return null
        val m = Money.parse(t)
        if (m == null || m.isNegative) {
            problems += "${where.of(node)}: $key's $what price is a number of 0 or more, not $t; it can't be ${if (what == "buy") "bought" else "sold"}."
            return null
        }
        return m
    }

    private fun limit(node: YamlNode?, server: Boolean, into: MutableList<Limit>, key: String, problems: MutableList<String>, where: At) {
        val m = node as? YamlNode.Mapping ?: run {
            if (node != null) problems += "${where.of(node)}: $key's ${if (server) "server-limit" else "limit"} is a mapping, such as {buy: 16, per: day}."
            return
        }
        val periodText = text(m["per"]) ?: "day"
        val period = Period.of(periodText) ?: Period.DAY.also { problems += "${where.of(m["per"])}: per is day, week or ever, not $periodText; using day." }
        for ((field, kind) in listOf("buy" to TradeKind.BUY, "sell" to TradeKind.SELL)) {
            val n = int(m[field]) ?: continue
            if (n < 0) problems += "${where.of(m[field])}: a limit is 0 or more." else into += Limit(kind, n, period, server)
        }
    }

    private fun requirements(node: YamlNode?, problems: MutableList<String>, where: At): List<Requirement> {
        val out = ArrayList<Requirement>()
        for (text in list(node)) {
            val r = Requirement.parse(text)
            if (r == null) problems += "${where.of(node)}: a requirement is like \"%player_level% >= 10\", not $text; it's left out." else out += r
        }
        return out
    }

    internal fun text(node: YamlNode?): String? = (node as? YamlNode.Scalar)?.content

    private fun int(node: YamlNode?): Int? = text(node)?.trim()?.toIntOrNull()

    private fun list(node: YamlNode?): List<String> = when (node) {
        is YamlNode.Sequence -> node.items.mapNotNull(::text)
        is YamlNode.Scalar -> listOf(node.content)
        else -> emptyList()
    }

    public fun currencyText(currency: Currency): String = when (currency) {
        is Currency.Items -> "item:" + currency.item.key
        else -> currency.id
    }
}
