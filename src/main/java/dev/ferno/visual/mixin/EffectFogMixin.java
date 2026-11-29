package dev.ferno.visual.mixin;

import dev.ferno.visual.Features;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.render.fog.StatusEffectFogModifier;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** NoRender: туман от слепоты и темноты */
// shouldApply объявлен только в общем родителе слепоты и темноты
@Mixin(StatusEffectFogModifier.class)
public class EffectFogMixin {
    @Inject(method = "shouldApply", at = @At("HEAD"), cancellable = true)
    private void ferno$clear(CameraSubmersionType submersion, Entity camera, CallbackInfoReturnable<Boolean> info) {
        if (Features.hideBadEffects()) info.setReturnValue(false);
    }
}
