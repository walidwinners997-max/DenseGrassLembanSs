package com.lembanss.densegrass.mixin;

import com.lembanss.densegrass.config.DenseGrassConfig;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockState.class)
public abstract class HideVanillaGrassMixin {
    @Inject(method = "getRenderType", at = @At("HEAD"), cancellable = true)
    private void hideVanillaGrass(CallbackInfoReturnable<BlockRenderType> cir) {
        if (DenseGrassConfig.INSTANCE.enabled && DenseGrassConfig.INSTANCE.hideVanillaGrass) {
            BlockState self = (BlockState) (Object) this;
            if (self.isOf(Blocks.SHORT_GRASS) || self.isOf(Blocks.TALL_GRASS) || self.isOf(Blocks.FERN) || self.isOf(Blocks.LARGE_FERN)) {
                cir.setReturnValue(BlockRenderType.INVISIBLE);
            }
        }
    }
}
