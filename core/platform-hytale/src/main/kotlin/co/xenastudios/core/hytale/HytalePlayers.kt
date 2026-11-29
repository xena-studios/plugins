@file:JvmName("HytaleRefs")

package co.xenastudios.core.hytale

import co.xenastudios.core.api.Location
import co.xenastudios.core.api.WorldRef
import co.xenastudios.core.api.javaUuid
import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.core.common.command.CommandSource
import co.xenastudios.core.common.command.OnlinePlayers
import co.xenastudios.core.common.i18n.Delivery
import com.hypixel.hytale.server.core.Message
import com.hypixel.hytale.server.core.console.ConsoleSender
import com.hypixel.hytale.server.core.universe.Universe
import com.hypixel.hytale.server.core.universe.world.World
import java.util.Locale
import kotlin.uuid.Uuid
import kotlin.uuid.toJavaUuid
import co.xenastudios.core.api.PlayerRef as CorePlayerRef
import com.hypixel.hytale.server.core.universe.PlayerRef as HytalePlayer

// Between Hytale's players and worlds and the core's references to them, which shared code and
// every API use (DECISIONS.md, "The platform layer").

/** The player's reference: by UUID, as everywhere. */
public val HytalePlayer.ref: CorePlayerRef get() = uuid.toPlayerRef()

/** The world's reference: its name, such as `default`. */
public val World.ref: WorldRef get() = WorldRef.of(name)

/**
 * Where the player is, and which way they face: Hytale's rotation is in radians, the core's in
 * degrees, as Minecraft's. `null` while they're between worlds.
 */
public val HytalePlayer.location: Location?
    get() {
        val world = worldUuid?.let { universe()?.getWorld(it) } ?: return null
        val transform = transform
        val position = transform.position
        val rotation = transform.rotation
        return Location(world.ref, position.x, position.y, position.z, Math.toDegrees(rotation.yaw().toDouble()).toFloat(), Math.toDegrees(rotation.pitch().toDouble()).toFloat())
    }

/** The universe, once Hytale has made it; `null` before. */
internal fun universe(): Universe? = Universe.get()

/** The player [player] names, if they're online. */
public fun Universe.player(player: CorePlayerRef): HytalePlayer? = getPlayer(player.javaUuid)

/** The world [world] names, if it's loaded. */
public fun Universe.world(world: WorldRef): World? = getWorld(world.name)

/** Hytale's worlds, as [HytaleScheduler] hands work to them. */
internal object UniverseWorlds : HytaleWorlds {
    override fun named(name: String): HytaleWorlds.WorldThread? = universe()?.getWorld(name)?.takeIf { it.isAlive }?.let(::thread)

    override fun of(entity: Uuid): HytaleWorlds.WorldThread? {
        val player = universe()?.getPlayer(entity.toJavaUuid()) ?: return null
        val world = player.worldUuid?.let { universe()?.getWorld(it) } ?: return null
        return thread(world)
    }

    override fun inAnyWorld(): Boolean = universe()?.worlds?.values?.any { it.isInThread } == true

    private fun thread(world: World) = object : HytaleWorlds.WorldThread {
        override fun execute(work: Runnable) = world.execute(work)

        override val isCurrent: Boolean get() = world.isInThread
    }
}

/**
 * The players online, for the core's player arguments: found by name in any case, and listed for
 * completion.
 */
public class HytaleOnlinePlayers internal constructor() : OnlinePlayers {
    override fun find(name: String, viewer: CommandSource): CorePlayerRef? =
        universe()?.players?.firstOrNull { it.username.equals(name, ignoreCase = true) }?.ref

    override fun names(viewer: CommandSource): List<String> = universe()?.players?.map { it.username } ?: emptyList()
}

/** Each player's language, from their client, as Minecraft writes it (the core's form): `pt_br`. */
public object HytaleLanguages {
    /** [player]'s client language, or `null` if their client hasn't said. */
    public fun clientLocale(player: HytalePlayer): String? = player.language.takeIf { it.isNotBlank() }?.let(::locale)

    /** Hytale's language tag (`pt-BR`) as Minecraft writes it: `pt_br`. */
    public fun locale(tag: String): String = tag.replace('-', '_').lowercase(Locale.ROOT)
}

/**
 * Sends drawn messages ([co.xenastudios.core.common.i18n.MessageDrawer]) to a player by reference,
 * or to the console for `null`, from any thread: Hytale sends a message as a packet on the
 * player's connection. A player who's gone by then gets nothing.
 */
public class HytaleDelivery internal constructor() : Delivery<Message> {
    override fun deliver(viewer: CorePlayerRef?, text: Message) {
        if (viewer == null) ConsoleSender.INSTANCE.sendMessage(text) else universe()?.player(viewer)?.sendMessage(text)
    }
}
