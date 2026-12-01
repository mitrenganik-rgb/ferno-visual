package dev.ferno.visual;

import dev.ferno.visual.mixin.MinecraftClientAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Items;

/** Быстрый бросок пузырьков опыта, пока держишь ПКМ. Только в одиночной игре */
public final class FastExp {
    public static void tick(MinecraftClient mc) {
        Config.Module m = Config.Module.FASTEXP;
        if (!m.active() || mc.player == null || mc.currentScreen != null || !mc.options.useKey.isPressed()) return;
        if (!mc.player.getMainHandStack().isOf(Items.EXPERIENCE_BOTTLE)
                && !mc.player.getOffHandStack().isOf(Items.EXPERIENCE_BOTTLE)) return;
        MinecraftClientAccessor access = (MinecraftClientAccessor) mc;
        int pause = m.value("pause");
        if (access.ferno$useCooldown() > pause) access.ferno$setUseCooldown(pause);
    }
}
