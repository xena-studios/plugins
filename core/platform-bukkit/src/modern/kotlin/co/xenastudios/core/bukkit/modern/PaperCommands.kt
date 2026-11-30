package co.xenastudios.core.bukkit.modern

import co.xenastudios.core.common.command.CommandDispatcher
import co.xenastudios.core.common.command.CommandFeedback
import co.xenastudios.core.common.command.CommandRegistrar
import co.xenastudios.core.common.command.CommandSource
import co.xenastudios.core.common.platform.Log
import co.xenastudios.core.jvm.command.BrigadierTree
import com.mojang.brigadier.tree.CommandNode
import io.papermc.paper.command.brigadier.CommandSourceStack
import io.papermc.paper.command.brigadier.Commands
import io.papermc.paper.plugin.lifecycle.event.handler.LifecycleEventHandler
import io.papermc.paper.plugin.lifecycle.event.registrar.ReloadableRegistrarEvent
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents
import com.mojang.brigadier.StringReader
import com.mojang.brigadier.arguments.ArgumentType
import com.mojang.brigadier.arguments.StringArgumentType
import io.papermc.paper.command.brigadier.argument.CustomArgumentType
import org.bukkit.command.Command
import org.bukkit.command.CommandSender
import org.bukkit.command.PluginIdentifiableCommand
import org.bukkit.plugin.Plugin
import java.util.function.BiPredicate
import java.util.function.Function
import java.util.function.Supplier
import com.mojang.brigadier.CommandDispatcher as BrigadierDispatcher

/**
 * Paper's path, or `null` (the command map's) where Paper no longer takes the plugin's handler: a
 * plugin that starts after its enable (xLimbo, on the first world load). Main calls this rather
 * than [PaperCommands]' constructor, since it can't see the Paper types that class is.
 */
internal fun paperCommands(
    plugin: Plugin,
    log: Log,
    source: Function<CommandSender, CommandSource>,
    feedback: Supplier<CommandFeedback>,
    known: MutableMap<String, Command>,
): CommandRegistrar? = PaperCommands(plugin, log, source, feedback, known).takeIf { it.listening }

/**
 * A plugin's commands on Paper's Brigadier, from the Paper versions with its commands lifecycle
 * event (1.20.6 on): each root of the tree, under its name, aliases and `<plugin>:<name>`, as a
 * node [BrigadierTree] builds, so players get the whole tree, its argument names and our
 * suggestions, as on Fabric and NeoForge, where a Bukkit command is one `<args>` to them.
 * Running one hands the line to the [CommandDispatcher], as everywhere.
 *
 * Paper's event comes as the server builds its commands, once every plugin is enabled, and again
 * on `/minecraft:reload`, each time with a fresh dispatcher; a plugin's own reload changes its
 * commands later. Either way the same happens (as on Fabric): this plugin's nodes come off the
 * dispatcher Paper last gave, the ones wanted go on, and players are sent their commands. A
 * label leaves it through [known], the command map's view of it, which on Paper forwards to the
 * dispatcher in use. The server's own command of a name (vanilla `/gamemode`, `/clear`) gives
 * way to ours and comes back when ours goes; another plugin's keeps its name, and ours is
 * `/<plugin>:<name>`.
 *
 * Made only once the server is found to have the lifecycle API (BukkitCommands), so no other
 * server loads it. One object for every callback, Paper's and the tree's: a plugin's metaspace
 * is budgeted (decisions/2026-11-25-a-lighter-core.md).
 */
internal class PaperCommands(
    private val plugin: Plugin,
    private val log: Log,
    /** Our view of whoever ran a command. */
    private val source: Function<CommandSender, CommandSource>,
    /** What a source is told after a command, read on every run. */
    feedback: Supplier<CommandFeedback>,
    /** The command map's labels, which on Paper are a view of Brigadier's. */
    private val known: MutableMap<String, Command>,
) : CommandRegistrar,
    LifecycleEventHandler<ReloadableRegistrarEvent<Commands>>,
    CustomArgumentType<String, String>,
    Function<CommandSourceStack, CommandSource>,
    Supplier<CommandDispatcher>,
    BiPredicate<CommandSourceStack, String> {

    private val prefix = plugin.name.lowercase()

    @Volatile
    private var dispatcher: CommandDispatcher? = null

    // The dispatcher Paper's last commands event gave, once it has: the server's.
    private var brigadier: BrigadierDispatcher<CommandSourceStack>? = null

    // The nodes this plugin put on it, by label (`pay`, `xsample:pay`).
    private val registered = LinkedHashMap<String, CommandNode<CommandSourceStack>>()

    // The server's own commands ours took a label from, to give back when ours goes.
    private val displaced = LinkedHashMap<String, CommandNode<CommandSourceStack>>()

    private val tree = BrigadierTree(wrap = this, dispatcher = this, feedback = feedback, word = this, permits = this)

    /** Whether Paper took the handler for its commands event: else the command map's path is used. */
    val listening: Boolean = try {
        plugin.lifecycleManager.registerEventHandler(LifecycleEvents.COMMANDS, this)
        true
    } catch (e: IllegalStateException) {
        // Paper takes handlers only while a plugin enables (xLimbo starts on the first world
        // load); Bukkit's commands work the same.
        log.info("${plugin.name}'s commands are Bukkit commands: it started after Paper takes command handlers (${e.message})")
        false
    } catch (e: Exception) {
        log.warn("Couldn't register ${plugin.name}'s commands with Paper's Brigadier, so they're Bukkit commands: $e")
        false
    }

    // Paper's commands event, at startup and on /minecraft:reload: a fresh dispatcher, with the
    // server's commands afresh and none of ours.
    override fun run(event: ReloadableRegistrarEvent<Commands>) {
        synchronized(this) {
            brigadier = event.registrar().dispatcher
            registered.clear()
            displaced.clear()
            dispatcher?.let { d -> register(d).forEach(log::warn) }
        }
    }

    // The tree's callbacks: a source as ours, the dispatcher in use, a permission check.
    override fun apply(stack: CommandSourceStack): CommandSource = source.apply(stack.sender)

    override fun get(): CommandDispatcher = dispatcher ?: error("The plugin's commands ran after it was disabled")

    override fun test(stack: CommandSourceStack, permission: String): Boolean = stack.sender.hasPermission(permission)

    // The type of an argument but a command's last: a word to the client, any word to the
    // server, so `@a` reaches our parser as it did through the command map.
    override fun parse(reader: StringReader): String {
        val start = reader.cursor
        while (reader.canRead() && reader.peek() != ' ') reader.skip()
        return reader.string.substring(start, reader.cursor)
    }

    override fun getNativeType(): ArgumentType<String> = StringArgumentType.word()

    override fun sync(dispatcher: CommandDispatcher): List<String> = synchronized(this) {
        this.dispatcher = dispatcher
        // Before Paper's commands event there's nothing to change: the event registers them.
        if (brigadier == null) return emptyList()
        unregister()
        val warnings = register(dispatcher)
        try {
            for (player in plugin.server.onlinePlayers) player.updateCommands()
        } catch (e: Exception) {
            // Commands still run; clients see the old list until they rejoin.
            warnings += "Couldn't send players the new commands: ${e.cause ?: e}"
        }
        warnings
    }

    override fun clear() {
        synchronized(this) {
            dispatcher = null
            unregister()
        }
    }

    // Puts the wanted roots on Paper's dispatcher, under each name and `<plugin>:<name>`.
    private fun register(wanted: CommandDispatcher): MutableList<String> {
        val live = brigadier ?: return ArrayList()
        val warnings = ArrayList<String>()
        for (node in wanted.tree.roots) {
            for (label in listOf(node.name) + node.aliases) {
                for (name in listOf("$prefix:$label", label)) {
                    val existing = live.root.getChild(name)
                    if (existing != null && known[name].let { it != null && it !is PluginIdentifiableCommand }) {
                        // The server's own command gives way to ours, and comes back when ours goes.
                        displaced.putIfAbsent(name, existing)
                        known.remove(name)
                    } else if (existing != null) {
                        if (name == label) warnings += "/$label is another plugin's, so ${plugin.name}'s is /$prefix:$label"
                        continue
                    }
                    val built = tree.build(node, name)
                    live.root.addChild(built)
                    registered[name] = built
                }
            }
        }
        return warnings
    }

    private fun unregister() {
        val live = brigadier ?: return
        for ((name, node) in registered) {
            if (live.root.getChild(name) === node) known.remove(name)
        }
        registered.clear()
        // The server's commands come back; register puts ours over the ones still wanted.
        for ((name, node) in displaced) {
            if (live.root.getChild(name) == null) live.root.addChild(node)
        }
        displaced.clear()
    }
}
