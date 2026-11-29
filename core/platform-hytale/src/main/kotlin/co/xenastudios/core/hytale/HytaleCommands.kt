package co.xenastudios.core.hytale

import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.core.common.command.CommandDispatcher
import co.xenastudios.core.common.command.CommandFeedback
import co.xenastudios.core.common.command.CommandNode
import co.xenastudios.core.common.command.CommandRegistrar
import co.xenastudios.core.common.command.CommandSource
import co.xenastudios.core.common.platform.Log
import co.xenastudios.core.common.scheduler.Scheduler
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.text.Component
import com.hypixel.hytale.server.core.command.system.AbstractCommand
import com.hypixel.hytale.server.core.command.system.CommandContext
import com.hypixel.hytale.server.core.command.system.CommandRegistration
import com.hypixel.hytale.server.core.command.system.CommandSender
import com.hypixel.hytale.server.core.console.ConsoleSender
import com.hypixel.hytale.server.core.plugin.JavaPlugin
import java.util.concurrent.CompletableFuture
import kotlin.concurrent.Volatile
import co.xenastudios.core.api.PlayerRef as CorePlayerRef

/**
 * A plugin's commands on Hytale, through our own small bridge, as on Sponge: one Hytale command
 * per root, with the root's aliases, that takes any words after it and hands the whole line to
 * the [CommandDispatcher]. Hytale's own argument parsing, hints and completion aren't used, so
 * players get our replies, usage lines and errors, but no completions yet.
 *
 * Each command is registered through the plugin's command registry, which Hytale takes away
 * when the plugin shuts down, and a reload's [sync] adds the roots it turned on and takes away
 * the ones it turned off, as Bukkit's command map would. Hytale gives every command a
 * permission of its own; ours ask for none (`requireNoPermission`), since the dispatcher checks
 * each node's own permission, with the plugin's defaults ([HytalePermissions]).
 *
 * Hytale runs commands on a pool, off every world's thread. A player's command is dispatched on
 * the thread of the world they're in ([Where.On]), as on Folia, and the console's on the plugin's
 * global thread.
 */
public class HytaleCommands internal constructor(
    private val plugin: JavaPlugin,
    private val permissions: HytalePermissions,
    private val scheduler: Scheduler,
    private val log: Log,
) : CommandRegistrar {

    /** What sources are told after a command; set it when the plugin's translations are loaded ([CommandFeedback.of]). */
    @Volatile
    public var feedback: CommandFeedback = CommandFeedback.ENGLISH

    @Volatile
    private var dispatcher: CommandDispatcher? = null

    // Each root registered with Hytale, by name, with the labels it was registered under.
    private val registered = LinkedHashMap<String, Pair<List<String>, CommandRegistration>>()

    override fun sync(dispatcher: CommandDispatcher): List<String> = synchronized(this) {
        this.dispatcher = dispatcher
        val warnings = ArrayList<String>()
        val roots = dispatcher.tree.roots.associateBy { it.name }
        // Roots turned off, or whose labels changed, go first, so a label can move between roots.
        for ((name, entry) in registered.entries.toList()) {
            if (roots[name]?.let(::labels) != entry.first) {
                entry.second.unregister()
                registered.remove(name)
            }
        }
        for (root in dispatcher.tree.roots) {
            if (root.name in registered) continue
            try {
                val registration = plugin.commandRegistry.registerCommand(RawCommand(root))
                if (registration == null) warnings += "/${root.name} couldn't be registered" else registered[root.name] = labels(root) to registration
            } catch (e: Exception) {
                warnings += "/${root.name} couldn't be registered: ${e.message}"
            }
        }
        warnings
    }

    override fun clear(): Unit = synchronized(this) {
        dispatcher = null
        for ((_, entry) in registered) entry.second.unregister()
        registered.clear()
    }

    private fun labels(root: CommandNode): List<String> = listOf(root.name) + root.aliases

    /** Our view of a Hytale command sender, for code that runs commands its own way. */
    public fun source(sender: CommandSender): CommandSource = HytaleCommandSource(sender, permissions)

    /** Runs [line] as [source]'s command, now, on this thread: the dispatcher's work, then its feedback. */
    internal fun dispatch(source: CommandSource, line: String) {
        val now = dispatcher
        if (now == null) {
            source.reply(Component.text("Unknown command: /${line.substringBefore(' ')}"))
            return
        }
        val result = now.dispatch(source, line)
        feedback.message(result, source)?.let(source::reply)
    }

    private inner class RawCommand(root: CommandNode) : AbstractCommand(root.name, root.description) {
        init {
            setAllowsExtraArguments(true)
            requireNoPermission()
            if (root.aliases.isNotEmpty()) addAliases(*root.aliases.toTypedArray())
        }

        override fun execute(context: CommandContext): CompletableFuture<Void> {
            val sender = context.sender()
            val source = source(sender)
            val line = line(context.inputString)
            val done = CompletableFuture<Void>()
            val player = source.player
            val where = if (player == null) Where.Global else Where.on(player)
            scheduler.run(where, retired = { done.complete(null) }) {
                try {
                    dispatch(source, line)
                } catch (e: Exception) {
                    log.error("/$line failed", e)
                } finally {
                    done.complete(null)
                }
            }
            return done
        }
    }

    internal companion object {
        /** The line the dispatcher reads, from what Hytale hands a command: the label and what was typed after it, without a `/`. */
        fun line(input: String): String = input.trim().removePrefix("/")
    }
}

/** A Hytale command sender as the core's [CommandSource]: a player, or the console. */
internal class HytaleCommandSource(
    private val sender: CommandSender,
    private val permissions: HytalePermissions,
) : CommandSource {
    private val console = sender is ConsoleSender

    override val name: String get() = if (console) "CONSOLE" else sender.username

    override val player: CorePlayerRef? = if (console) null else sender.uuid?.toPlayerRef()

    override fun hasPermission(node: String): Boolean = if (console) permissions.console(node) else permissions.has(sender.uuid, node)

    override fun reply(message: Component) {
        sender.sendMessage(HytaleRenderer.draw(message))
    }
}
