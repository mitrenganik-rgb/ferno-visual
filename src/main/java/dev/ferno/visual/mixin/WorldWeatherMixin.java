package dev.ferno.visual.mixin;

import dev.ferno.visual.Config;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Weather: своя погода только на твоём экране. 0 ясно, 1 дождь, 2 гроза, 3 снег */
@Mixin(World.class)
public class WorldWeatherMixin {
    @Inject(method = "getRainGradient", at = @At("HEAD"), cancellable = true)
    private void ferno$rain(float tickDelta, CallbackInfoReturnable<Float> info) {
        if ((Object) this instanceof ClientWorld && Config.Module.WEATHER.active()) {
            info.setReturnValue(Config.Module.WEATHER.value("type") == 0 ? 0f : 1f);
        }
    }

    @Inject(method = "getThunderGradient", at = @At("HEAD"), cancellable = true)
    private void ferno$thunder(float tickDelta, CallbackInfoReturnable<Float> info) {
        if ((Object) this instanceof ClientWorld && Config.Module.WEATHER.active()) {
            info.setReturnValue(Config.Module.WEATHER.value("type") == 2 ? 1f : 0f);
        }
    }
}
