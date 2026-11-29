package co.xenastudios.xvanish.neoforge.mixin;

import co.xenastudios.xvanish.neoforge.VanishHooks;
import java.util.function.Function;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
//? if client_information
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The two moments NeoForge has no event for, which Fabric API's do the same way: a player being
 * placed in the world (before their join message is broadcast; Fabric's INIT), and a system message
 * broadcast to every player (join, quit, death and advancement messages; Fabric's ALLOW_GAME_MESSAGE).
 */
@Mixin(PlayerList.class)
public abstract class PlayerListMixin {
    // 1.20.2 added the login's cookie to it (Forge 1.20.1 has none).
    @Inject(method = "placeNewPlayer", at = @At("HEAD"))
    //? if client_information {
    private void xvanish$placing(Connection connection, ServerPlayer player, CommonListenerCookie cookie, CallbackInfo info) {
    //?} else
    //private void xvanish$placing(Connection connection, ServerPlayer player, CallbackInfo info) {
        VanishHooks.placing(player);
    }

    @Inject(method = "broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Ljava/util/function/Function;Z)V", at = @At("HEAD"), cancellable = true)
    private void xvanish$message(Component message, Function<ServerPlayer, Component> each, boolean overlay, CallbackInfo info) {
        if (!VanishHooks.allow(message)) info.cancel();
    }
}
