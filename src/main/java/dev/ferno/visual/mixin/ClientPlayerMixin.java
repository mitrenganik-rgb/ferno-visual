package dev.ferno.visual.mixin;

import dev.ferno.visual.SlotLock;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lock slot: Q не выкидывает предмет из закрытого слота */
@Mixin(ClientPlayerEntity.class)
public class ClientPlayerMixin {
    @Inject(method = "dropSelectedItem", at = @At("HEAD"), cancellable = true)
    private void ferno$locked(boolean entireStack, CallbackInfoReturnable<Boolean> info) {
        ClientPlayerEntity self = (ClientPlayerEntity) (Object) this;
        if (SlotLock.blocksDrop(self.getInventory().getSelectedSlot())) info.setReturnValue(false);
    }
}
