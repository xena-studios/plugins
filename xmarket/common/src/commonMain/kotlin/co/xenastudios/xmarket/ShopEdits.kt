package co.xenastudios.xmarket

import co.xenastudios.core.common.command.CommandSource
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.scheduler.now
import co.xenastudios.xmarket.api.ItemKey
import co.xenastudios.xmarket.api.Money
import co.xenastudios.xmarket.price.Audit
import co.xenastudios.xmarket.price.Category
import co.xenastudios.xmarket.price.Currency
import co.xenastudios.xmarket.price.RecipeBook

/**
 * What only an admin's `/shop audit` and the price list's edits do ([XMarketPlugin.audit],
 * [XMarketPlugin.save]): an object of its own, loaded with the first of them, not as the
 * plugin starts (decisions/2026-11-25-a-lighter-core.md).
 */
internal object ShopEdits {
    fun audit(plugin: XMarketPlugin, files: Files): AuditReport {
        val list = plugin.prices
        val known = try {
            plugin.server.knownItems()
        } catch (e: Exception) {
            emptySet()
        }
        val unobtainable = files.resource("xmarket/unobtainable.txt")?.lines()?.map { it.trim() }?.filter { it.isNotEmpty() && !it.startsWith("#") }?.map { ItemKey.namespaced(it) }?.toSet().orEmpty()
        val missing = known.filter { it !in list.ids && it !in unobtainable && !it.endsWith("_spawn_egg") && it != "minecraft:air" }.sorted()
        val buy = HashMap<String, Money>()
        val sell = HashMap<String, Money>()
        for (p in list.all()) {
            if (p.entry.commands.isNotEmpty() || p.entry.item.data != null || p.currency !is Currency.Money) continue
            val per = p.entry.amount.toLong()
            p.entry.buy?.let { b -> buy[p.entry.item.key] = minOf(buy[p.entry.item.key] ?: b.divide(per, true), b.divide(per, true)) }
            p.entry.sell?.let { s -> sell[p.entry.item.key] = maxOf(sell[p.entry.item.key] ?: s.divide(per, false), s.divide(per, false)) }
        }
        val book = files.resource("xmarket/recipes.txt")?.let(RecipeBook::parse) ?: RecipeBook(emptyList())
        return AuditReport(missing, Audit.loops(buy, sell, book))
    }

    fun save(plugin: XMarketPlugin, files: Files, categories: List<Category>, source: CommandSource, done: () -> Unit) {
        val scheduler = plugin.platform.scheduler
        scheduler.run(Where.Async) {
            var error: Pair<String, String>? = null
            for (c in categories) {
                val e = files.save(c)
                if (e != null) {
                    error = c.id to e
                    break
                }
            }
            if (error == null) for (c in categories) plugin.replace(c)
            scheduler.now(source.player?.let { Where.on(it) } ?: Where.Global) {
                val e = error
                if (e == null) done() else plugin.texts.reply(source, XMarketMessages.editNotSaved, "category" to e.first, "reason" to e.second)
            }
        }
    }
}
