package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.item.ItemStack;
import net.minecraft.item.equipment.EquipmentAssetKeys;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Identifier;
import java.util.HashMap;
import java.util.Map;

/** Цвет брони. Пока игра рисует чью-то броню, здесь лежит нужный цвет */
public final class Tints {
    private static int armor;
    private static final Map<String, RegistryKey<?>> keys = new HashMap<>();

    public static void begin(Object state, ItemStack stack) {
        armor = 0;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || !(state instanceof PlayerEntityRenderState player)) return;
        // износ брони противника важнее обычной покраски
        if (Config.Module.ENEMYARMOR.active() && player.id != mc.player.getId() && mc.world != null
                && stack.isDamageable() && stack.getMaxDamage() > 0) {
            var other = mc.world.getEntityById(player.id);
            if (other != null && !Friends.is(other.getName().getString())) {
                armor = EnemyArmor.of((stack.getMaxDamage() - stack.getDamage())
                        / (float) stack.getMaxDamage());
                if (armor != 0) return;
            }
        }
        Config.Module m = Config.Module.ARMORCOLOR;
        if (!m.active()) return;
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

    /** Светлая копия той же брони: рисунок обычный, а любой цвет виден таким, какой он есть */
    public static RegistryKey<?> asset(RegistryKey<?> original, ItemStack stack) {
        if (armor == 0) return original;
        Identifier id = original.getValue();
        // у брони с сервера часто своя модель: тогда рисунок берём по самому предмету,
        // чтобы на других игроках была такая же пиксельная броня, а не плоская заливка
        String material = id.getNamespace().equals("minecraft") && ArmorTextures.ready(id.getPath())
                ? id.getPath() : ArmorMaterialName.of(Registries.ITEM.getId(stack.getItem()).getPath());
        String name = ArmorTextures.ready(material) ? "tint_" + material : "tint";
        return keys.computeIfAbsent(name,
                n -> RegistryKey.of(EquipmentAssetKeys.REGISTRY_KEY, Identifier.of("fernovisual", n)));
    }

    public static void end() {
        armor = 0;
    }

    public static int armor() {
        return armor;
    }
}
