package dev.ferno.visual.mixin;

import dev.ferno.visual.Config;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Item Physics: вещи не подпрыгивают и не крутятся, а лежат на земле */
@Mixin(ItemEntityRenderer.class)
public class ItemPhysicsMixin {
    @Unique
    private float ferno$age, ferno$offset;
    @Unique
    private boolean ferno$pushed;

    @Inject(method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
            at = @At("HEAD"), require = 0)
    private void ferno$lay(ItemEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue,
                           CameraRenderState camera, CallbackInfo info) {
        ferno$pushed = false;
        if (!Config.Module.ITEMPHYSICS.active()) return;
        boolean flat = !state.itemRenderState.isSideLit();
        ferno$age = state.age;
        ferno$offset = state.uniqueOffset;
        if (Config.Module.ITEMPHYSICS.flag("spin")) state.age = 0;
        state.uniqueOffset = 0;
        matrices.push();
        ferno$pushed = true;
        // поворот у каждой вещи свой, чтобы лежали не ровным рядом
        matrices.multiply(new Quaternionf().rotationY(ferno$offset * 6.2831855f));
        if (flat && Config.Module.ITEMPHYSICS.flag("flat")) {
            matrices.translate(0f, -0.14f, 0f);
            matrices.multiply(new Quaternionf().rotationX(1.5707964f));
        }
    }

    @Inject(method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
            at = @At("RETURN"), require = 0)
    private void ferno$done(ItemEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue,
                            CameraRenderState camera, CallbackInfo info) {
        if (!ferno$pushed) return;
        ferno$pushed = false;
        matrices.pop();
        state.age = ferno$age;
        state.uniqueOffset = ferno$offset;
    }
}
