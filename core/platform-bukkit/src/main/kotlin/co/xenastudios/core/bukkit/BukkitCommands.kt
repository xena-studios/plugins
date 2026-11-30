package co.xenastudios.core.bukkit

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.bukkit.modern.paperCommands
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
 * instead (`PaperCommands`), so players get each command's whole tree, its argument names and our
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
) : CommandRegistrar, java.util.function.Function<CommandSender, CommandSource>, java.util.function.Supplier<CommandFeedback> {

    /** What sources are told after a command; set it when the plugin's translations are loaded. */
    @Volatile
    public var feedback: CommandFeedback = CommandFeedback.ENGLISH

    // Where the roots go: Paper's Brigadier where the server has it (create), else the command
    // map, made as it's first used, so a server loads one path's classes, not both.
    private var backend: CommandRegistrar? = null

    private fun backend(): CommandRegistrar = synchronized(this) {
        backend ?: CommandMapCommands(this, plugin, log, map, known, refresh).also { backend = it }
    }

    override fun sync(dispatcher: CommandDispatcher): List<String> = backend().sync(dispatcher)

    override fun clear() {
        backend().clear()
    }

    /** Our view of [sender]: for the core's Paper path, which can't see [Source]. */
    override fun apply(sender: CommandSender): CommandSource = Source(sender)

    /** [feedback]: for the core's Paper path. */
    override fun get(): CommandFeedback = feedback

    /** Who ran a command, as the dispatcher sees them. */
    internal inner class Source(private val sender: CommandSender) : CommandSource {
        override val name: String get() = sender.name
        override val player: PlayerRef? = (sender as? Player)?.ref

        override fun hasPermission(node: String): Boolean = sender.hasPermission(node)

        override fun reply(message: Component) {
            text.send(sender, message)
        }
    }

    internal companion object {
        /** The registrar on [server]'s command map, or why it can't be reached. */
        fun create(plugin: Plugin, server: Server, text: BukkitText, log: Log, refreshes: Boolean): BukkitCommands {
            val map = commandMap(server)
            val known = knownCommands(map)
            val commands = BukkitCommands(plugin, text, log, map, known, if (refreshes) refresher(server) else null)
            if (paperBrigadier()) commands.backend = paperCommands(plugin, log, commands, commands, known)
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
