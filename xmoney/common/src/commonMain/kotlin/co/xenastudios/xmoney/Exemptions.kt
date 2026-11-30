package co.xenastudios.xmoney

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.Outcome
import co.xenastudios.core.common.concurrentMap
import co.xenastudios.core.common.locked
import co.xenastudios.core.common.platform.StoragePath
import co.xenastudios.core.common.platform.readText
import co.xenastudios.core.common.platform.writeText
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.scheduler.Task
import co.xenastudios.xmoney.config.XMoneyConfig
import co.xenastudios.xmoney.ledger.Accounts

/**
 * Who's left off `/baltop`, the top placeholders and the API's top list: players seen with
 * `xmoney.baltop.exempt`, and the names and uuids in `commands.baltop.exempt`. Their balances,
 * and by default the total, don't change.
 *
 * A permission plugin can't say what an offline player has, so a player's exemption is
 * remembered as they join: `baltop-exempt.txt` in the plugin's folder, a player a line
 * (`<uuid> <name>`), written whole on an async task after each change. Each server keeps its
 * own, as with xVanish's `vanished.txt`; the config's list is the same everywhere it's copied.
 *
 * Made on first use (the first join or top list once the ledger runs), never as the server
 * starts: the file is read then, on that thread, as it's a few lines.
 */
internal class Exemptions(private val plugin: XMoneyPlugin, private val accounts: Accounts) : (Task) -> Unit {
    private val seen = concurrentMap<PlayerRef, String>()
    private val lock = Any()
    private var writing = false
    private var again = false

    init {
        read()
        apply()
    }

    private fun read() {
        val text = when (val read = plugin.platform.storage.readText(FILE)) {
            is Outcome.Ok -> read.value ?: return
            is Outcome.Err -> return plugin.log.warn("Couldn't read $FILE (${read.error.detail}): players with xmoney.baltop.exempt are left off /baltop again as they join.")
        }
        for (line in text.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            val player = PlayerRef.parseOrNull(trimmed.substringBefore(' ')) ?: continue
            seen[player] = trimmed.substringAfter(' ', "").trim()
        }
    }

    /** [player] joined as [name], with `xmoney.baltop.exempt` or not ([has]): remembered, and the top list follows. */
    fun joined(player: PlayerRef, name: String, has: Boolean) {
        val changed = if (has) seen.put(player, name) != name else seen.remove(player) != null
        if (changed) save()
        // A name in the config finds its account only once it's known, so a join may be its first.
        if (changed || listed(name)) apply()
    }

    private fun listed(name: String): Boolean = plugin.config[XMoneyConfig.commands.baltop.exempt].any { it.trim().equals(name, ignoreCase = true) }

    /** Works out who's left off again, from what's remembered and the config, and moves accounts off or back on the list. */
    fun apply() {
        val ids = HashSet<PlayerRef>(seen.keys)
        for (entry in plugin.config[XMoneyConfig.commands.baltop.exempt]) {
            val trimmed = entry.trim()
            if (trimmed.isEmpty()) continue
            (PlayerRef.parseOrNull(trimmed) ?: accounts.named(trimmed)?.id)?.let { ids += it }
        }
        val (on, off) = accounts.exemptOnly(ids)
        for (account in off) locked(account) { accounts.exempt(account, false) }
        for (account in on) locked(account) { accounts.exempt(account, true) }
    }

    /** Who's remembered, by uuid, with their name as last seen: for tests and `/xmoney forget`. */
    fun remembered(): Map<PlayerRef, String> = HashMap(seen)

    /** Forgets [player] (`/xmoney forget`). */
    fun forget(player: PlayerRef) {
        if (seen.remove(player) != null) {
            save()
            apply()
        }
    }

    private fun save() {
        val start = locked(lock) {
            if (writing) {
                again = true
                false
            } else {
                writing = true
                true
            }
        }
        if (start) plugin.platform.scheduler.run(Where.Async, action = this)
    }

    // The write, on an async task: itself rather than a lambda of its own.
    override fun invoke(task: Task) {
        while (true) {
            val text = buildString {
                append("# Players seen with xmoney.baltop.exempt, left off /baltop while they're offline: xMoney writes this as it changes.\n")
                for ((player, name) in seen.entries.sortedBy { it.value.lowercase() }) append(player).append(' ').append(name).append('\n')
            }
            val written = plugin.platform.storage.writeText(FILE, text)
            if (written is Outcome.Err) plugin.log.warn("Couldn't write $FILE (${written.error.detail}); tried again with the next change.")
            val done = locked(lock) {
                if (again) {
                    again = false
                    false
                } else {
                    writing = false
                    true
                }
            }
            if (done) return
        }
    }

    companion object {
        val FILE: StoragePath = StoragePath.of("baltop-exempt.txt")
    }
}
