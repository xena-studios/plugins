package co.xenastudios.core.bukkit

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.bukkit.modern.PaperCommands
import co.xenastudios.core.common.command.CommandDispatcher
import co.xenastudios.core.common.command.CommandFeedback
import co.xenastudios.core.common.command.CommandNode
import co.xenastudios.core.common.command.CommandRegistrar
import co.xenastudios.core.common.command.CommandSource
import co.xenastudios.core.common.platform.Log
import co.xenastudios.core.common.text.Component
import org.bukkit.Server
import org.bukkit.command.Command
import org.bukkit.command.CommandMap
import org.bukkit.command.CommandSender
import org.bukkit.command.PluginIdentifiableCommand
import org.bukkit.command.SimpleCommandMap
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import java.lang.reflect.Method
import kotlin.concurrent.Volatile

/**
 * A plugin's commands on Bukkit's command map, registered at runtime as today's core does
 * (DECISIONS.md, "Commands are registered at runtime"), so none are in `plugin.yml`: one Bukkit
 * command per root of the tree, under its name and aliases and `<plugin>:<name>`, that hands
 * the whole line to the [CommandDispatcher] and completes it with the same. Each root carries its
 * permission, so 1.13+ clients aren't sent commands they can't use. A command of the server's
 * own by the same name (vanilla `/gamemode`, Bukkit's `/version`) gives way to ours and comes
 * back when ours is turned off, as today's core does; another plugin's is never replaced.
 *
 * Bukkit's command map is reached the one way every version allows: `getCommandMap()` on the
 * server object, and its map of names (`getKnownCommands()` from 1.13, the field before) to
 * unregister, each looked up once. After a reload changes the commands, 1.13+ servers rebuild
 * the tree they send clients (`syncCommands`); at startup the server does that itself, once
 * every plugin is enabled.
 *
 * On Paper with its commands lifecycle API (1.20.6 on), the roots go on Paper's Brigadier
 * instead ([PaperCommands]), so players get each command's whole tree, its argument names and our
 * suggestions, as on Fabric; on Spigot and older Paper they're Bukkit commands, as above. Which,
 * is picked once as the plugin starts; `-Dxena.commands.brigadier=false` keeps Paper on Bukkit's.
 *
 * Results are shown in [feedback]: English, or the plugin's lang files once it sets [CommandFeedback.of].
 */
public class BukkitCommands internal constructor(
    private val plugin: Plugin,
    private val text: BukkitText,
    private val log: Log,
    private val map: CommandMap,
    private val known: MutableMap<String, Command>,
    private val refresh: (() -> Unit)?,
) : CommandRegistrar {

    /** What sources are told after a command; set it when the plugin's translations are loaded. */
    @Volatile
    public var feedback: CommandFeedback = CommandFeedback.ENGLISH

    private val prefix = plugin.name.lowercase()
    private val registered = LinkedHashMap<String, Root>()

    // The server's own commands ours took a label from, to give back when ours goes.
    private val displaced = HashMap<String, Command>()
    private var synced = false

    // Paper's Brigadier, where the server has it (create): then nothing goes on the command map.
    private var paper: CommandRegistrar? = null

    override fun sync(dispatcher: CommandDispatcher): List<String> {
        paper?.let { return it.sync(dispatcher) }
        return syncMap(dispatcher)
    }

    private fun syncMap(dispatcher: CommandDispatcher): List<String> = synchronized(this) {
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
        paper?.let { return it.clear() }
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

    /** Whoever ran a command, and what they're told after it, for Paper's path: one object, not a lambda each. */
    internal inner class Host : java.util.function.Function<CommandSender, CommandSource>, java.util.function.Supplier<CommandFeedback> {
        override fun apply(sender: CommandSender): CommandSource = Source(sender)

        override fun get(): CommandFeedback = feedback
    }

    /** Who ran a command, as the dispatcher sees them. */
    internal inner class Source(private val sender: CommandSender) : CommandSource {
        override val name: String get() = sender.name
        override val player: PlayerRef? = (sender as? Player)?.ref

        override fun hasPermission(node: String): Boolean = sender.hasPermission(node)

        override fun reply(message: Component) {
            text.send(sender, message)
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
            val source = Source(sender)
            val result = dispatcher.dispatch(source, line(label, args))
            feedback.message(result, source)?.let(source::reply)
            return true
        }

        override fun tabComplete(sender: CommandSender, alias: String, args: Array<out String>): List<String> =
            dispatcher.suggest(Source(sender), line(alias, args))

        private fun line(label: String, args: Array<out String>): String =
            if (args.isEmpty()) label else label + " " + args.joinToString(" ")
    }

    internal companion object {
        /** The registrar on [server]'s command map, or why it can't be reached. */
        fun create(plugin: Plugin, server: Server, text: BukkitText, log: Log, refreshes: Boolean): BukkitCommands {
            val map = commandMap(server)
            val known = knownCommands(map)
            val commands = BukkitCommands(plugin, text, log, map, known, if (refreshes) refresher(server) else null)
            if (paperBrigadier()) commands.paper = paper(commands, plugin, log, known)
            return commands
        }

        // Paper's commands lifecycle event and Brigadier registrar, 1.20.6 on.
        private fun paperBrigadier(): Boolean {
            if (System.getProperty("xena.commands.brigadier") == "false") return false
            return try {
                Class.forName("io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents").getField("COMMANDS")
                Class.forName("io.papermc.paper.command.brigadier.Commands")
                true
            } catch (e: ReflectiveOperationException) {
                false
            } catch (e: LinkageError) {
                false
            }
        }

        // Paper's path, or null (Bukkit's) where the plugin can't ask for Paper's event.
        private fun paper(commands: BukkitCommands, plugin: Plugin, log: Log, known: MutableMap<String, Command>): CommandRegistrar? {
            val host = commands.Host()
            val paper = PaperCommands(plugin, log, host, host, known)
            return try {
                paper.listen()
                paper
            } catch (e: IllegalStateException) {
                // Paper takes the handler only while a plugin enables; a plugin that starts later
                // (xLimbo, on the first world load) keeps Bukkit's commands, which work the same.
                log.info("${plugin.name}'s commands are Bukkit commands: it started after Paper takes command handlers (${e.message})")
                null
            } catch (e: Exception) {
                log.warn("Couldn't register ${plugin.name}'s commands with Paper's Brigadier, so they're Bukkit commands: $e")
                null
            }
        }

        // Paper has Server.getCommandMap(); Spigot only CraftServer's own, found on its class,
        // whose thousand-odd methods take a while to look through.
        private fun commandMap(server: Server): CommandMap {
            val method = try {
                Server::class.java.getMethod("getCommandMap")
            } catch (e: NoSuchMethodException) {
                server.javaClass.getMethod("getCommandMap")
            }
            return method.invoke(server) as CommandMap
        }

        @Suppress("UNCHECKED_CAST")
        internal fun knownCommands(map: CommandMap): MutableMap<String, Command> {
            val method = map.javaClass.methods.firstOrNull { it.name == "getKnownCommands" && it.parameterTypes.isEmpty() }
            if (method != null) return method.invoke(map) as MutableMap<String, Command>
            // Before 1.13 the map is only a protected field.
            val field = SimpleCommandMap::class.java.getDeclaredField("knownCommands")
            field.isAccessible = true
            return field.get(map) as MutableMap<String, Command>
        }

        // CraftServer.syncCommands(), 1.13 on: rebuilds the tree clients are sent, and sends it.
        private fun refresher(server: Server): () -> Unit = Refresher(server)
    }
}

/**
 * `syncCommands()` on [server], looked up the first time it's needed, a reload's: at startup the
 * server sends the commands itself, and CraftServer's thousand-odd methods take a while to look
 * through. A server without it sends the new commands as players rejoin.
 */
private class Refresher(private val server: Server) : () -> Unit {
    private var sync: Method? = null
    private var missing = false

    @Synchronized
    override fun invoke() {
        if (missing) return
        val method = sync ?: try {
            server.javaClass.getMethod("syncCommands").also { sync = it }
        } catch (e: NoSuchMethodException) {
            missing = true
            return
        }
        method.invoke(server)
    }
}
