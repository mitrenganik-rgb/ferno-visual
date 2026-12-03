package dev.ferno.visual.mixin;

import dev.ferno.visual.Config;
import dev.ferno.visual.Nametags;
import net.minecraft.client.render.Camera;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Camera tweaks: соотношение сторон */
@Mixin(GameRenderer.class)
public class GameRendererMixin {
    /** Nametags: запоминаем настоящий угол обзора кадра, с бегом и зельями */
    @Inject(method = "getFov", at = @At("RETURN"), require = 0)
    private void ferno$fov(Camera camera, float tickProgress, boolean changing, CallbackInfoReturnable<Float> cir) {
        Nametags.fov = cir.getReturnValue();
    }

    @Inject(method = "getBasicProjectionMatrix", at = @At("RETURN"))
    private void ferno$aspect(float fov, CallbackInfoReturnable<Matrix4f> cir) {
        Config.Module m = Config.Module.CAMERA;
        int choice = m.value("aspect");
        if (!m.active() || choice == 0) return;
        float[] ratios = {0f, 4f / 3f, 5f / 4f, 16f / 10f, 1f, 21f / 9f};
        var window = MinecraftClient.getInstance().getWindow();
        float real = window.getFramebufferWidth() / (float) Math.max(1, window.getFramebufferHeight());
        cir.getReturnValue().scaleLocal(real / ratios[choice], 1f, 1f);
    }
}
