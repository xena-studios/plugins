package co.xenastudios.core.neoforge.mixin;

import co.xenastudios.core.neoforge.world.WorldPoints;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Explosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
//? if server_explosion {
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//?} else {
/*import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

/**
 * An explosion destroying blocks: what it destroys is the explosion's, or the player's who lit
 * it. From 1.21.2 that's {@code ServerExplosion.explode}; before, {@code Explosion.finalizeExplosion}.
 * The blocks in its list are heard before any of them goes, and those a listener stops come out
 * of the list, so they stay with nothing dropped.
 */
//? if server_explosion {
@Mixin(net.minecraft.world.level.ServerExplosion.class)
//?} else
//@Mixin(Explosion.class)
public abstract class ExplosionMixin {
    //? if server_explosion {
    @Inject(method = "explode", at = @At("HEAD"))
    private void xena$start(CallbackInfoReturnable<Integer> ci) {
        Explosion self = (Explosion) (Object) this;
        WorldPoints.explosion(self.getDirectSourceEntity(), self.getIndirectSourceEntity());
    }

    @Inject(method = "calculateExplodedPositions", at = @At("RETURN"), cancellable = true)
    private void xena$blocks(CallbackInfoReturnable<List<BlockPos>> cir) {
        if (WorldPoints.heard == 0) return;
        List<BlockPos> blocks = cir.getReturnValue();
        List<BlockPos> kept = WorldPoints.exploding(((net.minecraft.world.level.ServerExplosion) (Object) this).level(), blocks);
        if (kept != blocks) cir.setReturnValue(kept);
    }
    //?} else {
    /*@Shadow @Final private Level level;

    @Inject(method = "finalizeExplosion", at = @At("HEAD"))
    private void xena$start(boolean particles, CallbackInfo ci) {
        Explosion self = (Explosion) (Object) this;
        WorldPoints.explosion(self.getDirectSourceEntity(), self.getIndirectSourceEntity());
        if (WorldPoints.heard == 0) return;
        List<BlockPos> blocks = self.getToBlow();
        List<BlockPos> kept = WorldPoints.exploding(level, blocks);
        if (kept != blocks) {
            blocks.clear();
            blocks.addAll(kept);
        }
    }
    *///?}

    //? if server_explosion {
    @Inject(method = "explode", at = @At("RETURN"))
    private void xena$end(CallbackInfoReturnable<Integer> ci) {
    //?} else {
    /*@Inject(method = "finalizeExplosion", at = @At("RETURN"))
    private void xena$end(boolean particles, CallbackInfo ci) {
    *///?}
        WorldPoints.pop();
    }
}
