package dev.ferno.visual.mixin;

import dev.ferno.visual.Anims;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Animations: рамка выбранного слота в обычном хотбаре едет плавно */
@Mixin(InGameHud.class)
public class HotbarSelectionMixin {
    // вторая картинка в renderHotbar это рамка выбранного слота
    @ModifyArg(method = "renderHotbar", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V",
            ordinal = 1), index = 2)
    private int ferno$slide(int x) {
        return Math.round(Anims.slide(x));
    }
}
