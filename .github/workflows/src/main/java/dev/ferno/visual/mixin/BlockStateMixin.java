package dev.ferno.visual.mixin;

import dev.ferno.visual.Features;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.TallPlantBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** NoRender: верхняя половина высокой травы */
@Mixin(AbstractBlock.AbstractBlockState.class)
public class BlockStateMixin {
    @Inject(method = "getRenderType", at = @At("HEAD"), cancellable = true)
    private void ferno$grass(CallbackInfoReturnable<BlockRenderType> cir) {
        if (!Features.hideGrass()) return;
        if ((Object) this instanceof BlockState state
                && (state.isOf(Blocks.TALL_GRASS) || state.isOf(Blocks.LARGE_FERN))
                && state.get(TallPlantBlock.HALF) == DoubleBlockHalf.UPPER) {
            cir.setReturnValue(BlockRenderType.INVISIBLE);
        }
    }
}
