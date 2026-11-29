package co.xenastudios.core.neoforge.mixin;

import co.xenastudios.core.common.world.SpawnReason;
import co.xenastudios.core.neoforge.world.WorldPoints;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Two animals breeding. What spawns meanwhile spawns for {@link SpawnReason#BREEDING}. */
@Mixin(net.minecraft.world.entity.animal.Animal.class)
public abstract class BreedingMixin {
    @Inject(method = "spawnChildFromBreeding", at = @At("HEAD"))
    private void xena$start(CallbackInfo ci) {
        WorldPoints.reason(SpawnReason.BREEDING);
    }

    @Inject(method = "spawnChildFromBreeding", at = @At("RETURN"))
    private void xena$end(CallbackInfo ci) {
        WorldPoints.pop();
    }
}
