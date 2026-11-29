package co.xenastudios.core.neoforge.mixin;

import co.xenastudios.core.common.world.SpawnReason;
import co.xenastudios.core.neoforge.world.WorldPoints;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A thrown egg landing: a chick that hatches spawns for {@link SpawnReason#EGG}. */
//? if projectile_packages {
@Mixin(net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEgg.class)
//?} else
//@Mixin(net.minecraft.world.entity.projectile.ThrownEgg.class)
public abstract class EggMixin {
    @Inject(method = "onHit", at = @At("HEAD"))
    private void xena$start(CallbackInfo ci) {
        WorldPoints.reason(SpawnReason.EGG);
    }

    @Inject(method = "onHit", at = @At("RETURN"))
    private void xena$end(CallbackInfo ci) {
        WorldPoints.pop();
    }
}
