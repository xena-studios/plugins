@file:JvmName("MinestomRefs")

package co.xenastudios.core.minestom

import co.xenastudios.core.api.Location
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.WorldRef
import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.core.common.command.CommandSource
import co.xenastudios.core.common.command.OnlinePlayers
import co.xenastudios.core.common.i18n.Delivery
import net.kyori.adventure.text.Component
import net.minestom.server.MinecraftServer
import net.minestom.server.ServerProcess
import net.minestom.server.entity.Player
import net.minestom.server.instance.Instance
import net.minestom.server.network.ConnectionManager
import net.minestom.server.tag.Tag
import net.minestom.server.thread.MinestomThread
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.util.Locale
import kotlin.uuid.toJavaUuid

// Between Minestom's players, instances and places and the core's references to them, which
// shared code and every API use (DECISIONS.md, "The platform layer").

/** The player's reference: by UUID, as everywhere. */
public val Player.ref: PlayerRef get() = uuid.toPlayerRef()

/**
 * The instance's reference, its world to the plugins: the name the server's program gave it
 * ([MinestomWorlds.name]), else its UUID, which Minestom makes anew each time an instance is
 * made, so a place in an unnamed instance (a home, a warp) is only good until the server stops.
 */
public val Instance.ref: WorldRef get() = WorldRef.of(getTag(MinestomWorlds.NAME) ?: uuid.toString())

/** Where the player is, and which way they face. */
public val Player.location: Location
    get() {
        val position = position
        // A player is in an instance from their first spawn on, which is when plugins first see them.
        val world = instance?.ref ?: WorldRef.of("")
        return Location(world, position.x(), position.y(), position.z(), position.yaw(), position.pitch())
    }

/** Naming Minestom's instances for the plugins, which know worlds by name. */
public object MinestomWorlds {
    /** The tag an instance's name is kept in, `xena:world`. */
    @JvmField
    public val NAME: Tag<String> = Tag.String("xena:world")

    /**
     * Names [instance] [name] for every Xena plugin, such as `lobby`: places in it (homes,
     * warps, spawn) are kept by that name and found again after a restart, in the instance the
     * program names the same. Name each instance once, as the program makes it.
     */
    @JvmStatic
    public fun name(instance: Instance, name: String) {
        require(name.isNotBlank()) { "an instance's name can't be blank" }
        instance.setTag(NAME, name)
    }

    /** The instance [world] names, if it's registered. */
    @JvmStatic
    public fun find(world: WorldRef): Instance? = runningServer()?.let { MinecraftServer.getInstanceManager().instances.firstOrNull { it.ref == world } }
}

/** The player [player] names, if they're online. */
public fun onlinePlayer(player: PlayerRef): Player? =
    if (runningServer() == null) null else MinecraftServer.getConnectionManager().getOnlinePlayerByUuid(player.uuid.toJavaUuid())

/**
 * The players online, or none before the server is set up. Always through this, never
 * `ConnectionManager.getOnlinePlayers()` itself: it returns a `Collection` on the 1.21.11 builds
 * and a `Set` on 26.x, so a call compiled against one doesn't link on the other. It's found once,
 * by name (xena.minestom-library's checkApiNewest catches a direct call).
 */
public fun onlinePlayers(): Collection<Player> {
    if (runningServer() == null) return emptyList()
    @Suppress("UNCHECKED_CAST")
    return ONLINE_PLAYERS.invoke(MinecraftServer.getConnectionManager()) as Collection<Player>
}

private val ONLINE_PLAYERS: MethodHandle = ConnectionManager::class.java.methods
    .first { it.name == "getOnlinePlayers" && it.parameterCount == 0 }
    .let(MethodHandles.publicLookup()::unreflect)

/** Minestom's server process, once the program has set it up (`MinecraftServer.init()`); `null` before. */
internal fun runningServer(): ServerProcess? = MinecraftServer.process()

/**
 * Whether this is one of the threads that own the server's state: Minestom's tick scheduler, which
 * runs scheduled tasks before each tick, and its tick threads, which tick instances and players and
 * process their packets (commands, chat) while the scheduler waits for them.
 */
internal fun onServerThread(): Boolean = Thread.currentThread() is MinestomThread

/**
 * The players online, for the core's player arguments: found by name in any case, and listed
 * for completion.
 */
public class MinestomOnlinePlayers internal constructor() : OnlinePlayers {
    override fun find(name: String, viewer: CommandSource): PlayerRef? =
        onlinePlayers().firstOrNull { it.username.equals(name, ignoreCase = true) }?.ref

    override fun names(viewer: CommandSource): List<String> = onlinePlayers().map { it.username }
}

/** Each player's language, from the settings their client sends, as Minecraft writes it: `pt_br`. */
public object MinestomLanguages {
    /** [player]'s client locale. */
    @JvmStatic
    public fun clientLocale(player: Player): String = locale(player.locale)

    /** [locale] as Minecraft writes it: `pt_br`. */
    @JvmStatic
    public fun locale(locale: Locale): String = locale.toString().lowercase(Locale.ROOT)
}

/**
 * Sends drawn messages ([co.xenastudios.core.common.i18n.MessageDrawer]) to a player by
 * reference, or to the console for `null`. Minestom queues a player's packets from any thread, so
 * they're sent at once. A player who's gone by then gets nothing.
 */
public class MinestomDelivery internal constructor() : Delivery<Component> {
    override fun deliver(viewer: PlayerRef?, text: Component) {
        if (viewer == null) {
            if (runningServer() != null) MinecraftServer.getCommandManager().consoleSender.sendMessage(text)
            return
        }
        onlinePlayer(viewer)?.sendMessage(text)
    }
}
