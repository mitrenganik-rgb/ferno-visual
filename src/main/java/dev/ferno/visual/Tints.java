package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;

/** Цвет брони на тебе. Пока игра рисует твою броню, здесь лежит нужный цвет */
public final class Tints {
    private static int armor;

    public static void begin(Object state) {
        armor = 0;
        Config.Module m = Config.Module.ARMORCOLOR;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!m.active() || mc.player == null || !(state instanceof PlayerEntityRenderState player)
                || player.id != mc.player.getId()) {
            return;
        }
        int choice = m.value("color");
        if (choice == 8) {
            // радуга
            armor = 0xFF000000 | java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 4000) / 4000f, 0.8f, 1f);
        } else {
            armor = 0xFF000000 | Config.tint(choice);
        }
    }

    public static void end() {
        armor = 0;
    }

    public static int armor() {
        return armor;
    }
}
