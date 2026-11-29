package co.xenastudios.core.minestom

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.command.CommandDispatcher
import co.xenastudios.core.common.command.CommandFeedback
import co.xenastudios.core.common.command.CommandNode
import co.xenastudios.core.common.command.CommandRegistrar
import co.xenastudios.core.common.command.CommandSource
import co.xenastudios.core.common.platform.Log
import co.xenastudios.core.common.text.Component
import net.minestom.server.MinecraftServer
import net.minestom.server.command.CommandSender
import net.minestom.server.command.ConsoleSender
import net.minestom.server.command.builder.Command
import net.minestom.server.command.builder.CommandContext
import net.minestom.server.command.builder.arguments.ArgumentType
import net.minestom.server.command.builder.suggestion.SuggestionEntry
import net.minestom.server.entity.Player
import kotlin.concurrent.Volatile

/**
 * A plugin's commands on Minestom, through Minestom's own command API: one Minestom `Command` per
 * root, under its name and aliases, with one greedy argument that hands the whole line to the
 * [CommandDispatcher] and answers completions with its suggestions. So clients get our
 * suggestions but no argument hints, as on Bukkit and Sponge.
 *
 * Minestom can take a command away, so [sync] makes the server's commands the dispatcher's: a root
 * a reload turned off is unregistered, one it turned on is registered, and every player online is
 * sent their new command tree. A label another plugin or the program already has stays theirs,
 * with a warning: Minestom has no namespaces, so there's no `/<plugin>:<label>` to fall back on.
 * A root is in a player's tree only when they have its permission.
 *
 * Commands run where Minestom runs them: a player's on their tick thread, as their packets are
 * read; the console's on the thread that hands Minestom the line.
 */
public class MinestomCommands internal constructor(
    private val permissions: MinestomPermissions,
    private val log: Log,
) : CommandRegistrar {

    /** What sources are told after a command; set it when the plugin's translations are loaded ([CommandFeedback.of]). */
    @Volatile
    public var feedback: CommandFeedback = CommandFeedback.ENGLISH

    @Volatile
    private var dispatcher: CommandDispatcher? = null

    // The roots registered with Minestom, by name, each with the labels it was registered under.
    private val registered = LinkedHashMap<String, Pair<Command, List<String>>>()

    override fun sync(dispatcher: CommandDispatcher): List<String> = synchronized(this) {
        this.dispatcher = dispatcher
        val manager = MinecraftServer.getCommandManager()
        val warnings = ArrayList<String>()
        val roots = dispatcher.tree.roots.associateBy { it.name }
        var changed = false
        // A root that's gone, or whose labels changed, is taken away first, so its labels are free.
        for ((name, entry) in registered.entries.toList()) {
            val root = roots[name]
            if (root == null || labels(root) != entry.second) {
                manager.unregister(entry.first)
                registered.remove(name)
                changed = true
            }
        }
        for (root in dispatcher.tree.roots) {
            if (root.name in registered) continue
            val free = labels(root).filter { label ->
                val taken = manager.commandExists(label)
                if (taken) warnings += "/$label is another command's on this server, so it stays theirs"
                !taken
            }
            if (free.isEmpty()) continue
            val command = bridge(root.name, free)
            manager.register(command)
            registered[root.name] = command to labels(root)
            changed = true
        }
        if (changed) onlinePlayers().forEach(Player::refreshCommands)
        warnings
    }

    override fun clear(): Unit = synchronized(this) {
        dispatcher = null
        if (runningServer() == null) return
        val manager = MinecraftServer.getCommandManager()
        for ((command, _) in registered.values) manager.unregister(command)
        val had = registered.isNotEmpty()
        registered.clear()
        if (had) onlinePlayers().forEach(Player::refreshCommands)
    }

    private fun labels(root: CommandNode): List<String> = (listOf(root.name) + root.aliases).map { it.lowercase() }.distinct()

    /** Our view of a Minestom command sender, for code that runs commands its own way. */
    public fun source(sender: CommandSender): CommandSource = MinestomCommandSource(sender, permissions)

    private fun bridge(rootName: String, labels: List<String>): Command {
        val command = Command(labels.first(), *labels.drop(1).toTypedArray())
        // In a player's tree only with the root's permission; a command typed runs whatever the
        // tree says, so our dispatcher's refusal is the answer, as everywhere.
        command.setCondition { sender, typed ->
            if (typed != null) return@setCondition true
            val node = dispatcher?.tree?.roots?.firstOrNull { it.name == rootName }?.permission?.node ?: return@setCondition true
            permissions.has(sender, node)
        }
        command.setDefaultExecutor { sender, context -> run(sender, context) }
        val rest = ArgumentType.StringArray("arguments")
        rest.setSuggestionCallback { sender, context, suggestion ->
            val now = dispatcher ?: return@setSuggestionCallback
            for (entry in now.suggest(source(sender), completionLine(context.input))) suggestion.addEntry(SuggestionEntry(entry))
        }
        command.addSyntax({ sender, context -> run(sender, context) }, rest)
        return command
    }

    private fun run(sender: CommandSender, context: CommandContext) {
        val source = source(sender)
        val now = dispatcher
        if (now == null) {
            source.reply(Component.text("Unknown command: /${context.commandName}"))
            return
        }
        val result = now.dispatch(source, line(context.input))
        feedback.message(result, source)?.let(source::reply)
    }

    internal companion object {
        /** The line the dispatcher reads: what was typed, without the slash, the label first. */
        fun line(input: String): String = input.removePrefix("/").trim()

        /**
         * The line the dispatcher completes. Minestom adds a NUL to a line that ends in a space,
         * so its parser reaches the next argument (`/pay ` arrives as `pay \u0000`); taken off
         * again, the dispatcher completes that argument from nothing, and its suggestions replace
         * the last word, as Minestom's suggestion starts after the line's last space.
         */
        fun completionLine(input: String): String = input.removePrefix("/").removeSuffix("\u0000")
    }
}

/** A Minestom command sender as the core's [CommandSource]. */
internal class MinestomCommandSource(
    private val sender: CommandSender,
    private val permissions: MinestomPermissions,
) : CommandSource {
    private val playerSender = sender as? Player

    override val name: String get() = playerSender?.username ?: if (sender is ConsoleSender) "CONSOLE" else sender.javaClass.simpleName

    override val player: PlayerRef? get() = playerSender?.ref

    override fun hasPermission(node: String): Boolean = permissions.has(sender, node)

    override fun reply(message: Component) {
        sender.sendMessage(MinestomRenderer.draw(message))
    }
}
