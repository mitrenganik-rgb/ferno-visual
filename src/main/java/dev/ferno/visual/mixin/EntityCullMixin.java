package dev.ferno.visual.mixin;

import dev.ferno.visual.Optimizer;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Оптимизация: не рисуем мелочь вдалеке */
@Mixin(EntityRenderManager.class)
public class EntityCullMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void ferno$cull(Entity entity, Frustum frustum, double x, double y, double z,
                            CallbackInfoReturnable<Boolean> info) {
        if (Optimizer.hides(entity, x, y, z)) info.setReturnValue(false);
    }
}
