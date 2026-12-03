package dev.ferno.visual.mixin;

import dev.ferno.visual.Nametags;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nametags: родной ник игры над игроком убираем, вместо него наша плашка */
@Mixin(EntityRenderer.class)
public class NameLabelMixin {
    @Inject(method = "updateRenderState", at = @At("TAIL"), require = 0)
    private void ferno$ownLabel(Entity entity, EntityRenderState state, float tickProgress, CallbackInfo info) {
        if (Nametags.replaces(entity)) state.displayName = null;
    }
}
