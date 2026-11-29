package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.item.equipment.EquipmentAssetKeys;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Identifier;

/** Цвет брони. Пока игра рисует чью-то броню, здесь лежит нужный цвет */
public final class Tints {
    private static int armor;
    private static RegistryKey<?> white;

    public static void begin(Object state) {
        armor = 0;
        Config.Module m = Config.Module.ARMORCOLOR;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!m.active() || mc.player == null || !(state instanceof PlayerEntityRenderState player)) return;
        // яркая броня у соперников это уже подсветка, на FunTime она запрещена
        if (player.id != mc.player.getId() && (!m.flag("others") || Config.onFuntime())) return;
        int choice = m.value("color");
        if (choice == 8) {
            // радуга
            armor = 0xFF000000 | java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 4000) / 4000f, 0.8f, 1f);
        } else if (choice == 9) {
            armor = 0xFF000000 | Config.armorRgb;
        } else {
            armor = 0xFF000000 | Config.tint(choice);
        }
    }

    /** Белая заготовка брони: поверх неё любой цвет виден таким, какой он есть */
    public static RegistryKey<?> asset(RegistryKey<?> original) {
        if (armor == 0) return original;
        if (white == null) {
            white = RegistryKey.of(EquipmentAssetKeys.REGISTRY_KEY, Identifier.of("fernovisual", "tint"));
        }
        return white;
    }

    public static void end() {
        armor = 0;
    }

    public static int armor() {
        return armor;
    }
}
