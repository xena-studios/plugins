package co.xenastudios.core.neoforge.mixin;

import co.xenastudios.core.common.world.SpawnReason;
import co.xenastudios.core.neoforge.world.WorldPoints;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The summon command. What spawns meanwhile spawns for {@link SpawnReason#COMMAND}. */
@Mixin(net.minecraft.server.commands.SummonCommand.class)
public abstract class SummonMixin {
    @Inject(method = "createEntity", at = @At("HEAD"))
    private static void xena$start(CallbackInfoReturnable<?> ci) {
        WorldPoints.reason(SpawnReason.COMMAND);
    }

    @Inject(method = "createEntity", at = @At("RETURN"))
    private static void xena$end(CallbackInfoReturnable<?> ci) {
        WorldPoints.pop();
    }
}
