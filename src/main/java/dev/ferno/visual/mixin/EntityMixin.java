package dev.ferno.visual.mixin;

import dev.ferno.visual.Config;
import dev.ferno.visual.Features;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class EntityMixin {
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
    private void ferno$freeLook(double dx, double dy, CallbackInfo ci) {
        if (Features.freeLook && (Object) this == MinecraftClient.getInstance().player) {
            Features.lookYaw += (float) dx * 0.15f;
            Features.lookPitch = Math.max(-90f, Math.min(90f, Features.lookPitch + (float) dy * 0.15f));
            ci.cancel();
        }
    }

    /** See invisible: невидимые видны полупрозрачными. Только в одиночной игре */
    @Inject(method = "isInvisibleTo", at = @At("HEAD"), cancellable = true)
    private void ferno$seeInvisible(PlayerEntity viewer, CallbackInfoReturnable<Boolean> info) {
        if (Config.Module.SEEINVIS.active() && viewer == MinecraftClient.getInstance().player) {
            info.setReturnValue(false);
        }
    }
}
