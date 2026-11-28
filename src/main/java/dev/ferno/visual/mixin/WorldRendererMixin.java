package dev.ferno.visual.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.ferno.visual.Features;
import dev.ferno.visual.WorldFx;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.FrameGraphBuilder;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.world.debug.gizmo.GizmoCollectorImpl;
import net.minecraft.world.debug.gizmo.GizmoDrawing;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Рисуем свои фигуры в мире каждый кадр и убираем осадки */
@Mixin(WorldRenderer.class)
public class WorldRendererMixin {
    @Shadow
    @Final
    private GizmoCollectorImpl gizmoCollector;

    @Unique
    private static boolean ferno$reported;

    @Inject(method = "collectGizmos", at = @At("HEAD"))
    private void ferno$draw(CallbackInfo ci) {
        try (var scope = GizmoDrawing.using(gizmoCollector)) {
            WorldFx.render(MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(true));
        } catch (Exception e) {
            if (!ferno$reported) {
                ferno$reported = true;
                System.err.println("[FERNO] Ошибка отрисовки в мире: " + e);
            }
        }
    }

    @Inject(method = "renderWeather", at = @At("HEAD"), cancellable = true)
    private void ferno$weather(FrameGraphBuilder builder, GpuBufferSlice fog, CallbackInfo ci) {
        if (Features.noRender("weather")) ci.cancel();
    }
}
