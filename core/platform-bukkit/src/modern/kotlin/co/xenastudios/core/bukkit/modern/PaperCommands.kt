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
import org.bukkit.command.CommandSender
import org.bukkit.plugin.Plugin
import com.mojang.brigadier.CommandDispatcher as BrigadierDispatcher

/**
 * A plugin's commands on Paper's Brigadier, from the Paper versions with its commands lifecycle
 * event (1.20.6 on): each root of the tree, under its name, aliases and `<plugin>:<name>`, as a
 * node [BrigadierTree] builds, so players get the whole tree, its argument names and our
 * suggestions, as on Fabric and NeoForge, where a Bukkit command is one `<args>` to them.
 * Running one hands the line to the [CommandDispatcher], as everywhere.
 *
 * Paper calls [Handler] with its registrar as the server builds its commands, once every plugin is
 * enabled, and again on `/minecraft:reload`, each time with its dispatcher afresh; the roots are
 * registered then, Paper's way (a plugin's command takes its name from Minecraft's own, and
 * another plugin's keeps it). A plugin's own reload changes commands after that, which Paper's
 * registrar no longer takes, so [sync] changes the dispatcher Paper gave in place (as Fabric's
 * registrar does) and sends players their new commands. [remove] takes a label off it: the
 * command map's own view of it, which on Paper forwards to the same dispatcher.
 *
 * Made only once the server is found to have the lifecycle API (BukkitCommands), so no other
 * server loads it.
 */
internal class PaperCommands(
    private val plugin: Plugin,
    private val log: Log,
    /** Our view of whoever ran a command. */
    private val source: (CommandSender) -> CommandSource,
    /** What a source is told after a command, read on every run. */
    feedback: () -> CommandFeedback,
    /** Takes a label off the server's commands (the command map's forwarding view of them). */
    private val remove: (String) -> Unit,
    /** Whether a label is the server's own command (vanilla `/gamemode`, Bukkit's `/version`), not another plugin's. */
    private val servers: (String) -> Boolean,
) : CommandRegistrar {

    private val prefix = plugin.name.lowercase()

    @Volatile
    private var dispatcher: CommandDispatcher? = null

    // The dispatcher Paper's last commands event gave, once it has: the server's.
    private var brigadier: BrigadierDispatcher<CommandSourceStack>? = null

    // The nodes this plugin put on it, by label (`pay`, `xsample:pay`).
    private val registered = LinkedHashMap<String, CommandNode<CommandSourceStack>>()

    // The server's own commands ours took a label from, to give back when ours goes.
    private val displaced = LinkedHashMap<String, CommandNode<CommandSourceStack>>()

    private val tree = BrigadierTree<CommandSourceStack>(
        wrap = { source(it.sender) },
        dispatcher = { dispatcher ?: error("The plugin's commands ran after it was disabled") },
        feedback = feedback,
    )

    /** Asks Paper for its commands event; throws where the plugin can't register for it any more. */
    fun listen() {
        plugin.lifecycleManager.registerEventHandler(LifecycleEvents.COMMANDS, Handler())
    }

    // Startup and /minecraft:reload: a fresh dispatcher, with Minecraft's and the plugins' commands.
    // Its own class: main sees PaperCommands, and Paper's types mustn't be among its supertypes.
    private inner class Handler : LifecycleEventHandler<ReloadableRegistrarEvent<Commands>> {
        override fun run(event: ReloadableRegistrarEvent<Commands>) = registerAll(event.registrar())
    }

    private fun registerAll(commands: Commands) {
        synchronized(this) {
            brigadier = commands.dispatcher
            registered.clear()
            // A fresh dispatcher has the server's commands afresh.
            displaced.clear()
            val wanted = dispatcher ?: return
            val root = commands.dispatcher.root
            for (node in wanted.tree.roots) {
                for (label in listOf(node.name) + node.aliases) {
                    // Paper's registrar puts a plugin's command over Minecraft's: kept, to give back.
                    root.getChild(label)?.let { if (servers(label)) displaced.putIfAbsent(label, it) }
                    val got = commands.register(tree.build(node, label), node.description, emptyList())
                    if (label !in got) log.warn("/$label is another plugin's, so ${plugin.name}'s is /$prefix:$label")
                    for (name in got) root.getChild(name)?.let { registered[name] = it }
                }
            }
        }
    }

    override fun sync(dispatcher: CommandDispatcher): List<String> = synchronized(this) {
        this.dispatcher = dispatcher
        // Before Paper's commands event the roots are registered in it, with Paper's registrar.
        val live = brigadier ?: return emptyList()
        unregister(live)
        val warnings = ArrayList<String>()
        for (node in dispatcher.tree.roots) {
            for (label in listOf(node.name) + node.aliases) {
                for (name in listOf("$prefix:$label", label)) {
                    val existing = live.root.getChild(name)
                    if (existing != null && servers(name)) {
                        // The server's own command of a name gives way to ours, and comes back when ours goes.
                        displaced.putIfAbsent(name, existing)
                        remove(name)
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
        refreshClients()
        warnings
    }

    override fun clear() {
        synchronized(this) {
            dispatcher = null
            brigadier?.let(::unregister)
        }
    }

    private fun unregister(live: BrigadierDispatcher<CommandSourceStack>) {
        for ((name, node) in registered) {
            if (live.root.getChild(name) === node) remove(name)
        }
        registered.clear()
        // The server's commands come back; sync registers ours again over the ones still wanted.
        for ((name, node) in displaced) {
            if (live.root.getChild(name) == null) live.root.addChild(node)
        }
        displaced.clear()
    }

    private fun refreshClients() {
        try {
            for (player in plugin.server.onlinePlayers) player.updateCommands()
        } catch (e: Exception) {
            // Commands still run; clients see the old list until they rejoin.
            log.warn("Couldn't send players the new commands: ${e.cause ?: e}")
        }
    }
}
