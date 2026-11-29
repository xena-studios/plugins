@file:JvmName("TestServer")

package co.xenastudios.core.minestom.server

import net.kyori.adventure.text.Component
import net.minestom.server.Auth
import net.minestom.server.MinecraftServer
import net.minestom.server.command.builder.Command
import net.minestom.server.command.builder.arguments.ArgumentType
import net.minestom.server.coordinate.Pos
import net.minestom.server.entity.GameMode
import net.minestom.server.entity.Player
import net.minestom.server.event.player.AsyncPlayerConfigurationEvent
import net.minestom.server.instance.block.Block
import org.slf4j.LoggerFactory
import java.io.File
import kotlin.system.exitProcess

// The Minestom server the boot tests run (scripts/boot-minestom.sh), as a server owner's program
// would be: Minestom set up, the world made, every Xena plugin started in a line, then the server
// started. Never released.
//
//   java -cp "lib/*:plugins/*" co.xenastudios.core.minestom.server.TestServer <port>
//
// - The world: one instance, a flat floor of stone up to y 40 (spawn at 0.5 41 0.5), named
//   "world" for the plugins (the `xena:world` tag, MinestomWorlds.name's, so places in it last).
// - Operators: the names in ops.json in the working folder (vanilla's file, which
//   scripts/boot-seeds/client seeds) get permission level 4, as vanilla's operators have.
// - The console: each line on standard input is a command, run as Minestom's console sender on
//   the next tick (as a player's runs on theirs); replies are logged. "Done" is logged on the first
//   tick, once the plugins' first-tick work has run. An unknown one logs "Unknown command".
// - Vanilla's commands the real clients' scenarios use, where no plugin took the name: /stop,
//   /tp <player> <x> <y> <z> (each may be ~ or ~<offset>) and /kill [player], operators only.
// - The plugins: every jar on the class path with a META-INF/xena/minestom-entry.txt names its
//   entry class, whose static start() is called, as a program would call XUtilitiesMinestom.start().

private val log = LoggerFactory.getLogger("TestServer")

/** Where each Xena library names its entry class (xena.minestom-library writes it). */
private const val ENTRY = "META-INF/xena/minestom-entry.txt"

private val WORLD_TAG = net.minestom.server.tag.Tag.String("xena:world")

fun main(args: Array<String>) {
    val port = args.firstOrNull()?.toIntOrNull() ?: 25565
    val server = MinecraftServer.init(Auth.Offline())
    val world = MinecraftServer.getInstanceManager().createInstanceContainer()
    // From the bottom of the instance's dimension (the overworld's, y -64): fillHeight keeps to each
    // unit. Not through unit.absoluteStart(), which returns a Point on the 1.21.11 builds and a
    // BlockVec on 26.x, so a call compiled against one doesn't link on the other.
    val bottom = world.cachedDimensionType.minY()
    world.setGenerator { unit -> unit.modifier().fillHeight(bottom, 41, Block.STONE) }
    world.setTag(WORLD_TAG, "world")
    val spawn = Pos(0.5, 41.0, 0.5)
    val operators = operators(File("ops.json"))
    MinecraftServer.getGlobalEventHandler().addListener(AsyncPlayerConfigurationEvent::class.java) { event ->
        val player = event.player
        event.spawningInstance = world
        player.respawnPoint = spawn
        player.gameMode = GameMode.SURVIVAL
        if (player.username.lowercase() in operators) player.permissionLevel = 4
    }
    MinecraftServer.getCommandManager().setUnknownCommandCallback { _, command -> log.info("Unknown command: $command") }

    // The plugins, each in a line, as a server's program starts them.
    val loader = Thread.currentThread().contextClassLoader
    val entries = loader.getResources(ENTRY).toList().map { url -> url.openStream().use { it.readBytes().decodeToString().trim() } }
    for (entry in entries) {
        log.info("Starting $entry")
        Class.forName(entry, true, loader).getMethod("start").invoke(null)
    }

    vanilla()
    server.start("0.0.0.0", port)
    // Once the server ticks, so the plugins' work scheduled for the first tick has run.
    MinecraftServer.getSchedulerManager().scheduleNextTick {
        log.info("Done: Minestom ${MinecraftServer.getBrandName()} on port $port with ${entries.size} Xena plugin(s)")
        console()
    }
}

// Reads commands from standard input until it ends; "stop" stops the server.
private fun console() {
    val console = MinecraftServer.getCommandManager().consoleSender
    val thread = Thread({
        while (true) {
            val line = readlnOrNull()?.trim() ?: break
            if (line.isEmpty()) continue
            // On the server's tick, as a player's command runs: Minestom's command map isn't safe
            // to read from this thread while a plugin's reload registers commands on the tick.
            MinecraftServer.getSchedulerManager().scheduleNextTick { MinecraftServer.getCommandManager().execute(console, line) }
        }
    }, "Console")
    thread.isDaemon = true
    thread.start()
}

private fun stop() {
    log.info("Stopping the server")
    MinecraftServer.stopCleanly()
    log.info("Stopped")
    exitProcess(0)
}

// Vanilla's commands the boot tests use, unless a plugin has the name.
private fun vanilla() {
    val manager = MinecraftServer.getCommandManager()
    fun register(command: Command) {
        if (command.names.none(manager::commandExists)) manager.register(command)
    }
    val operator = { sender: net.minestom.server.command.CommandSender, _: String? -> sender !is Player || sender.permissionLevel >= 2 }

    register(Command("stop").apply {
        setCondition(operator)
        // Off the thread that ran the command: stopping waits for Minestom's own threads.
        setDefaultExecutor { _, _ -> Thread(::stop, "Stopping").start() }
    })

    register(Command("tp").apply {
        setCondition(operator)
        val target = ArgumentType.Word("player")
        val x = ArgumentType.Word("x")
        val y = ArgumentType.Word("y")
        val z = ArgumentType.Word("z")
        addSyntax({ sender, context ->
            val player = MinecraftServer.getConnectionManager().getOnlinePlayerByUsername(context.get(target))
            if (player == null) {
                sender.sendMessage(Component.text("No player was found"))
                return@addSyntax
            }
            val at = player.position
            val to = Pos(coordinate(context.get(x), at.x()), coordinate(context.get(y), at.y()), coordinate(context.get(z), at.z()), at.yaw(), at.pitch())
            player.teleport(to).thenRun { sender.sendMessage(Component.text("Teleported ${player.username} to ${to.x()}, ${to.y()}, ${to.z()}")) }
        }, target, x, y, z)
    })

    register(Command("kill").apply {
        setCondition(operator)
        val target = ArgumentType.Word("player")
        setDefaultExecutor { sender, _ -> (sender as? Player)?.kill() }
        addSyntax({ sender, context ->
            val player = MinecraftServer.getConnectionManager().getOnlinePlayerByUsername(context.get(target))
            if (player == null) sender.sendMessage(Component.text("No player was found")) else player.kill()
        }, target)
    })
}

// "~", "~5" or "12.5", from [at].
private fun coordinate(text: String, at: Double): Double =
    if (text.startsWith("~")) at + (text.removePrefix("~").toDoubleOrNull() ?: 0.0) else text.toDouble()

// The names in vanilla's ops.json, lowercased: a list of { "uuid", "name", "level" }.
private fun operators(file: File): Set<String> {
    if (!file.isFile) return emptySet()
    return Regex(""""name"\s*:\s*"([^"]+)"""").findAll(file.readText()).map { it.groupValues[1].lowercase() }.toSet()
}
