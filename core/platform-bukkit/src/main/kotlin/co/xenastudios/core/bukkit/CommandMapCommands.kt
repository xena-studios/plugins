package co.xenastudios.core.bukkit

import co.xenastudios.core.common.command.CommandDispatcher
import co.xenastudios.core.common.command.CommandNode
import co.xenastudios.core.common.command.CommandRegistrar
import co.xenastudios.core.common.platform.Log
import org.bukkit.command.Command
import org.bukkit.command.CommandMap
import org.bukkit.command.CommandSender
import org.bukkit.command.PluginIdentifiableCommand
import org.bukkit.plugin.Plugin
import kotlin.concurrent.Volatile

/**
 * [BukkitCommands]' path on Bukkit's command map (Spigot, CraftBukkit, Paper before 1.20.6): one
 * Bukkit command per root, as [BukkitCommands] describes. Its own class, so Paper's path doesn't
 * load it.
 */
internal class CommandMapCommands(
    private val owner: BukkitCommands,
    private val plugin: Plugin,
    private val log: Log,
    private val map: CommandMap,
    private val known: MutableMap<String, Command>,
    private val refresh: (() -> Unit)?,
) : CommandRegistrar {

    private val prefix = plugin.name.lowercase()
    private val registered = LinkedHashMap<String, Root>()

    // The server's own commands ours took a label from, to give back when ours goes.
    private val displaced = HashMap<String, Command>()
    private var synced = false

    override fun sync(dispatcher: CommandDispatcher): List<String> = synchronized(this) {
        val warnings = ArrayList<String>()
        val wanted = dispatcher.tree.roots.associateBy { it.name }
        var changed = false
        for ((name, root) in registered.entries.toList()) {
            val node = wanted[name]
            if (node == null || !root.sameShape(node)) {
                unregister(root)
                registered.remove(name)
                changed = true
            }
        }
        for ((name, node) in wanted) {
            val root = registered[name]
            if (root != null) {
                root.dispatcher = dispatcher
                continue
            }
            val fresh = Root(node, dispatcher)
            // The server's own command of a name (vanilla /gamemode, Bukkit's /version) gives way
            // to ours, and comes back when ours goes; another plugin's never does.
            for (label in listOf(name) + node.aliases) {
                val existing = known[label] ?: continue
                if (existing !is PluginIdentifiableCommand && existing !is Root) {
                    displaced.putIfAbsent(label, existing)
                    known.remove(label)
                }
            }
            if (!map.register(name, prefix, fresh)) warnings += "/$name is another plugin's, so ${plugin.name}'s is /$prefix:$name"
            for (alias in node.aliases) {
                if (known[alias] !== fresh) warnings += "/$alias is another plugin's, so ${plugin.name}'s is /$prefix:$alias"
            }
            registered[name] = fresh
            changed = true
        }
        if (changed && synced) refreshClients()
        synced = true
        warnings
    }

    override fun clear() {
        synchronized(this) {
            registered.values.forEach(::unregister)
            registered.clear()
        }
    }

    private fun unregister(root: Root) {
        // Key by key: Paper's map forwards to Brigadier, and its entry views may not remove.
        for (label in known.filterValues { it === root }.keys) known.remove(label)
        root.unregister(map)
        // A server command ours displaced comes back once no command of ours holds its label.
        for (label in root.labels) {
            val server = displaced[label] ?: continue
            if (!known.containsKey(label)) {
                known[label] = server
                displaced.remove(label)
            }
        }
    }

    private fun refreshClients() {
        val refresh = refresh ?: return
        try {
            refresh()
        } catch (e: Exception) {
            // Commands still run; clients see the old list until they rejoin.
            log.warn("Couldn't send players the new commands: ${e.cause ?: e}")
        }
    }

    /** One root of the tree as a Bukkit command, answered by whichever dispatcher the last sync gave. */
    private inner class Root(private val node: CommandNode, @Volatile var dispatcher: CommandDispatcher) :
        Command(node.name, node.description, node.usage, node.aliases) {

        init {
            permission = node.permission?.node
        }

        /** Its name and aliases, as registered. */
        val labels: List<String> = listOf(node.name) + node.aliases

        // What Bukkit was given: a root whose name, aliases or permission changed is registered again.
        fun sameShape(other: CommandNode): Boolean =
            other.aliases == node.aliases && other.permission?.node == node.permission?.node && other.description == node.description

        override fun execute(sender: CommandSender, label: String, args: Array<out String>): Boolean {
            val source = owner.Source(sender)
            val result = dispatcher.dispatch(source, line(label, args))
            owner.feedback.message(result, source)?.let(source::reply)
            return true
        }

        override fun tabComplete(sender: CommandSender, alias: String, args: Array<out String>): List<String> =
            dispatcher.suggest(owner.Source(sender), line(alias, args))

        private fun line(label: String, args: Array<out String>): String =
            if (args.isEmpty()) label else label + " " + args.joinToString(" ")
    }

}
