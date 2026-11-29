package co.xenastudios.core.neoforge.mixin;

import co.xenastudios.core.common.world.SpawnReason;
import co.xenastudios.core.neoforge.world.WorldPoints;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A dispenser putting something out. What spawns meanwhile spawns for {@link SpawnReason#DISPENSER}. */
@Mixin(net.minecraft.world.level.block.DispenserBlock.class)
public abstract class DispenserMixin {
    @Inject(method = "dispenseFrom", at = @At("HEAD"))
    private void xena$start(CallbackInfo ci) {
        WorldPoints.reason(SpawnReason.DISPENSER);
    }

    @Inject(method = "dispenseFrom", at = @At("RETURN"))
    private void xena$end(CallbackInfo ci) {
        WorldPoints.pop();
    }
}
