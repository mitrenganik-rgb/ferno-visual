package dev.ferno.visual.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import dev.ferno.visual.Config;
import net.minecraft.client.render.LightmapTextureManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Full bright: заливаем таблицу освещения белым, поэтому нет синевы ночью */
@Mixin(LightmapTextureManager.class)
public class LightmapMixin {
    @Shadow
    @Final
    private GpuTexture glTexture;

    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private void ferno$fullBright(float tickProgress, CallbackInfo ci) {
        if (Config.Module.FULLBRIGHT.active()) {
            RenderSystem.getDevice().createCommandEncoder().clearColorTexture(glTexture, 0xFFFFFFFF);
            ci.cancel();
        }
    }
}
