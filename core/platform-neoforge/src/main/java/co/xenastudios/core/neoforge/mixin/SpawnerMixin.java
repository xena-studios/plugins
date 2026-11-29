package co.xenastudios.core.neoforge.mixin;

import co.xenastudios.core.common.world.SpawnReason;
import co.xenastudios.core.neoforge.world.WorldPoints;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A mob spawner's tick. What spawns meanwhile spawns for {@link SpawnReason#SPAWNER}. */
@Mixin(net.minecraft.world.level.BaseSpawner.class)
public abstract class SpawnerMixin {
    @Inject(method = "serverTick", at = @At("HEAD"))
    private void xena$start(CallbackInfo ci) {
        WorldPoints.reason(SpawnReason.SPAWNER);
    }

    @Inject(method = "serverTick", at = @At("RETURN"))
    private void xena$end(CallbackInfo ci) {
        WorldPoints.pop();
    }
}
