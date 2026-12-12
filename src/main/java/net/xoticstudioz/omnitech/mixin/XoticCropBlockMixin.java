package net.xoticstudioz.omnitech.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.xoticstudioz.omnitech.data.NaturalCropTrackerData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CropBlock.class)
public abstract class XoticCropBlockMixin {

    @Inject(method = "randomTick", at = @At("HEAD"))
    private void xotic$enterNaturalRandomTick(BlockState state, ServerLevel level, BlockPos pos,
                                              RandomSource random, CallbackInfo ci) {
        NaturalCropTrackerData.IS_NATURAL_RANDOM_TICK.set(Boolean.TRUE);
    }

    @Inject(method = "randomTick", at = @At("RETURN"))
    private void xotic$exitNaturalRandomTick(BlockState state, ServerLevel level, BlockPos pos,
                                             RandomSource random, CallbackInfo ci) {
        NaturalCropTrackerData.IS_NATURAL_RANDOM_TICK.set(Boolean.FALSE);
    }

    @Inject(method = "performBonemeal", at = @At("HEAD"))
    private void xotic$flagBonemealGrowth(ServerLevel level, RandomSource random, BlockPos pos,
                                          BlockState state, CallbackInfo ci) {
        NaturalCropTrackerData.get(level).markBoosted(level, pos);
    }
}
