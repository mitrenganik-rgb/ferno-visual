package dev.ferno.visual.mixin;

import dev.ferno.visual.Features;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** NoRender: светящийся контур вокруг игроков и мобов, например от явной пыли */
@Mixin(MinecraftClient.class)
public class OutlineMixin {
    @Inject(method = "hasOutline", at = @At("HEAD"), cancellable = true)
    private void ferno$noGlow(Entity entity, CallbackInfoReturnable<Boolean> info) {
        if (entity instanceof LivingEntity && Features.noRender("glow")) info.setReturnValue(false);
    }
}
