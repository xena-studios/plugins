package co.xenastudios.core.neoforge.mixin;

import co.xenastudios.core.neoforge.world.WorldPoints;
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
    private void xena$start(LevelAccessor level, BlockPos pos, BlockState state, Direction direction, FluidState fluid, CallbackInfo ci) {
        if (WorldPoints.fluid((FlowingFluid) (Object) this, level, pos, direction, fluid) == WorldPoints.STOP) ci.cancel();
    }

    @Inject(method = "spreadTo", at = @At("RETURN"))
    private void xena$end(LevelAccessor level, BlockPos pos, BlockState state, Direction direction, FluidState fluid, CallbackInfo ci) {
        WorldPoints.pop();
    }
}
