package dev.ferno.visual.mixin;

import dev.ferno.visual.Features;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Свободный обзор: камера смотрит туда, куда крутишь мышь, а персонаж не поворачивается */
@Mixin(Camera.class)
public class CameraMixin {
    @ModifyArg(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/Camera;setRotation(FF)V"), index = 0)
    private float ferno$yaw(float yaw) {
        return Features.freeLook ? Features.lookYaw : yaw;
    }

    @ModifyArg(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/Camera;setRotation(FF)V"), index = 1)
    private float ferno$pitch(float pitch) {
        return Features.freeLook ? Features.lookPitch : pitch;
    }
}
