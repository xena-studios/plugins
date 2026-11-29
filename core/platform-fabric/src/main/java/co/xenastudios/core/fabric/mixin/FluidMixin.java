package co.xenastudios.core.fabric.mixin;

import co.xenastudios.core.fabric.world.WorldPoints;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Water or lava spreading into a block: its flow and what it destroys are the fluid's, heard
 * before anything drops, so a listener can stop the spread.
 */
@Mixin(FlowingFluid.class)
public abstract class FluidMixin {
    @Inject(method = "spreadTo", at = @At("HEAD"), cancellable = true)
    private void xena$start(LevelAccessor level, BlockPos pos, BlockState state, Direction direction, FluidState fluid, CallbackInfo ci,
                            @Share("xena") LocalBooleanRef pushed) {
        if (WorldPoints.heard == 0) return;
        int said = WorldPoints.fluid((FlowingFluid) (Object) this, level, pos, direction, fluid);
        if (said == WorldPoints.STOP) ci.cancel();
        else pushed.set(said == WorldPoints.PUSHED);
    }

    @Inject(method = "spreadTo", at = @At("RETURN"))
    private void xena$end(LevelAccessor level, BlockPos pos, BlockState state, Direction direction, FluidState fluid, CallbackInfo ci,
                          @Share("xena") LocalBooleanRef pushed) {
        if (pushed.get()) WorldPoints.pop();
    }
}
