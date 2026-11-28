package dev.ferno.visual.mixin;

import dev.ferno.visual.Features;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.WeatherRendering;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticlesMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** NoRender: брызги и звук дождя */
@Mixin(WeatherRendering.class)
public class WeatherRenderingMixin {
    @Inject(method = "addParticlesAndSound", at = @At("HEAD"), cancellable = true)
    private void ferno$rain(ClientWorld world, Camera camera, int ticks, ParticlesMode mode, int radius,
                            CallbackInfo ci) {
        if (Features.noRender("weather")) ci.cancel();
    }
}
