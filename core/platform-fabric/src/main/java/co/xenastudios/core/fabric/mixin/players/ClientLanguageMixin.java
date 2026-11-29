package co.xenastudios.core.fabric.mixin.players;

import co.xenastudios.core.fabric.ClientLanguages;
import net.minecraft.network.protocol.game.ServerboundClientInformationPacket;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Minecraft 1.20.1 only (the build leaves it out of newer lines, which keep the language): the
 * client's options packet, as the player takes its options, gives the core the client's
 * language ({@link ClientLanguages}). On the server thread, where the packet is handled.
 */
@Mixin(ServerPlayer.class)
public abstract class ClientLanguageMixin {
    @Inject(method = "updateOptions", at = @At("HEAD"))
    private void xena$options(ServerboundClientInformationPacket packet, CallbackInfo ci) {
        ClientLanguages.received((ServerPlayer) (Object) this, packet.language());
    }
}
