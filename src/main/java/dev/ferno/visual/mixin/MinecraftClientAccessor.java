package dev.ferno.visual.mixin;

import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Пауза между использованиями предмета при зажатой ПКМ */
@Mixin(MinecraftClient.class)
public interface MinecraftClientAccessor {
    @Accessor("itemUseCooldown")
    int ferno$useCooldown();

    @Accessor("itemUseCooldown")
    void ferno$setUseCooldown(int ticks);
}
