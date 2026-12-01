package dev.ferno.visual.mixin;

import dev.ferno.visual.Pets;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Питомец не мешает бить, ставить блоки и не толкается */
@Mixin(LivingEntity.class)
public class PetMixin {
    @Inject(method = "canHit", at = @At("HEAD"), cancellable = true)
    private void ferno$noHit(CallbackInfoReturnable<Boolean> info) {
        if (((LivingEntity) (Object) this).getId() == Pets.ID) info.setReturnValue(false);
    }

    @Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
    private void ferno$noPush(CallbackInfoReturnable<Boolean> info) {
        if (((LivingEntity) (Object) this).getId() == Pets.ID) info.setReturnValue(false);
    }
}
