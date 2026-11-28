package dev.ferno.visual.mixin;

import dev.ferno.visual.Features;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Totem effect: сервер присылает сигнал 35, когда у кого-то срабатывает тотем */
@Mixin(ClientPlayNetworkHandler.class)
public class TotemMixin {
    @Inject(method = "onEntityStatus", at = @At("TAIL"))
    private void ferno$totem(EntityStatusS2CPacket packet, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (packet.getStatus() != 35 || mc.world == null) return;
        Entity entity = packet.getEntity(mc.world);
        if (entity != null) Features.onTotem(entity);
    }
}
