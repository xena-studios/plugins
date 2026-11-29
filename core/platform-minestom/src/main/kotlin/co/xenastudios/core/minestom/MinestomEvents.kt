package co.xenastudios.core.minestom

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.event.Event
import co.xenastudios.core.api.event.EventType

// What the server tells a plugin, as events on the core's bus ([MinestomPlatform.events]), fired
// from Minestom's own events. The same types and ids as platform-sponge's and platform-fabric's,
// so shared code that listens by id hears them all.

/** A player finished joining: they've spawned in an instance and can be sent messages. Fired on their tick thread. */
public class PlayerJoinEvent(
    /** Who joined. */
    public val player: PlayerRef,
    /** Their name. */
    public val name: String,
) : Event {
    public companion object {
        @JvmField
        public val TYPE: EventType<PlayerJoinEvent> = EventType.of("core:player_join")
    }
}

/** A player left, or was disconnected. Fired as they go, while they're still online. */
public class PlayerQuitEvent(
    /** Who left. */
    public val player: PlayerRef,
    /** Their name. */
    public val name: String,
) : Event {
    public companion object {
        @JvmField
        public val TYPE: EventType<PlayerQuitEvent> = EventType.of("core:player_quit")
    }
}

/** The server finished starting: it's ticking, and the first tick is running. */
public class ServerStartedEvent : Event {
    public companion object {
        @JvmField
        public val TYPE: EventType<ServerStartedEvent> = EventType.of("core:server_started")
    }
}

/** The server is stopping, or the plugin is ([MinestomPlatform.stop]): the last moment players can still be touched. */
public class ServerStoppingEvent : Event {
    public companion object {
        @JvmField
        public val TYPE: EventType<ServerStoppingEvent> = EventType.of("core:server_stopping")
    }
}
