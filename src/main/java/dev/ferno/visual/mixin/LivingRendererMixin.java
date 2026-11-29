package dev.ferno.visual.mixin;

import dev.ferno.visual.Emotes;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Вращение и прыжки всей фигуры во время анимации */
@Mixin(LivingEntityRenderer.class)
public class LivingRendererMixin {
    @Inject(method = "setupTransforms", at = @At("TAIL"))
    private void ferno$emote(LivingEntityRenderState state, MatrixStack matrices, float bodyYaw,
                             float baseHeight, CallbackInfo info) {
        Emotes.transform(state, matrices);
    }
}
