package co.xenastudios.core.fabric;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Each player's client language on Minecraft 1.20.1, which reads it from the client's options
 * packet and keeps nothing of it (1.20.2 keeps it, in ClientInformation): the players mixin
 * ({@code mixin.players.ClientLanguageMixin}, in {@code <id>-players.mixins.json}) records it
 * here as the packet arrives, and {@link FabricLanguages} reads it. Weak, so a player who left
 * isn't kept. The family's player cache listens, so the language is the cache's before the next
 * packet (a command, a chat line) is handled.
 */
public final class ClientLanguages {
    private static final Map<ServerPlayer, String> LANGUAGES = Collections.synchronizedMap(new WeakHashMap<>());
    private static final List<Consumer<ServerPlayer>> LISTENERS = new CopyOnWriteArrayList<>();

    private ClientLanguages() {
    }

    /** The client of {@code player} says it's in {@code locale}, such as {@code pt_br}. */
    public static void received(ServerPlayer player, String locale) {
        LANGUAGES.put(player, locale);
        for (Consumer<ServerPlayer> listener : LISTENERS) listener.accept(player);
    }

    /** Calls {@code listener} with each player whose client says its language, on the server thread. */
    public static void listen(Consumer<ServerPlayer> listener) {
        LISTENERS.add(listener);
    }

    /** The client language of {@code player} as last received, or {@code null} before their client said. */
    public static String of(ServerPlayer player) {
        return LANGUAGES.get(player);
    }
}
