package dev.ferno.visual.mixin;

import dev.ferno.visual.SlotLock;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.screen.slot.SlotActionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lock slot: Q над закрытым слотом в инвентаре не выкидывает */
@Mixin(ClientPlayerInteractionManager.class)
public class InteractionManagerMixin {
    @Inject(method = "clickSlot", at = @At("HEAD"), cancellable = true)
    private void ferno$locked(int syncId, int slotId, int button, SlotActionType action, PlayerEntity player,
                              CallbackInfo info) {
        if (SlotLock.blocksClick(slotId, action, player)) info.cancel();
    }
}
