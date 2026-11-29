package co.xenastudios.core.hytale

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.event.Event
import co.xenastudios.core.api.event.EventType

// What the server tells a plugin, as events on the core's bus ([HytalePlatform.events]), fired
// from Hytale's own events. The same types and ids as platform-fabric's and platform-sponge's,
// so shared code that listens by id hears them all.

/** A player joined: fired on the thread of the world they joined, once they're in it. */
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

/** A player left, or was disconnected: fired on the thread Hytale disconnects them on, while they're still listed. */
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

/** The server finished booting: every plugin has started and worlds are loaded. */
public class ServerStartedEvent : Event {
    public companion object {
        @JvmField
        public val TYPE: EventType<ServerStartedEvent> = EventType.of("core:server_started")
    }
}

/**
 * The server is stopping, or the plugin is being unloaded: the last moment players are still
 * connected (Hytale's shutdown, before it disconnects them) and the plugin's work can still run.
 */
public class ServerStoppingEvent : Event {
    public companion object {
        @JvmField
        public val TYPE: EventType<ServerStoppingEvent> = EventType.of("core:server_stopping")
    }
}
