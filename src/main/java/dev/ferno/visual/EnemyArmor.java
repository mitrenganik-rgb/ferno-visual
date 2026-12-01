package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/**
 * Armor durability: прочность брони того, на кого ты смотришь или кого недавно бил.
 * Берём только то, что сервер сам прислал твоей игре
 */
public final class EnemyArmor {
    private static PlayerEntity shown;
    private static long seenAt;

    private static PlayerEntity target(MinecraftClient mc) {
        Entity looked = mc.targetedEntity;
        if (looked instanceof PlayerEntity player && !player.isInvisible()) {
            shown = player;
            seenAt = System.currentTimeMillis();
        } else if (Features.lastTarget() instanceof PlayerEntity player && !player.isInvisible()) {
            shown = player;
            seenAt = System.currentTimeMillis();
        }
        if (shown != null && (System.currentTimeMillis() - seenAt > 3000 || shown.isRemoved()
                || !shown.isAlive() || shown.isInvisible() || shown.getEntityWorld() != mc.world)) shown = null;
        return shown;
    }

    public static void render(DrawContext c, MinecraftClient mc, int width, int height) {
        PlayerEntity player = target(mc);
        boolean sample = player == null && Hud.editing(mc);
        if (player == null && !sample) return;
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        net.minecraft.item.Item[] examples = {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE,
                Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS};
        String name = sample ? "Противник" : player.getName().getString();
        int w = 132;
        int[] p = Hud.place(c, Config.Element.ENEMYARMOR, w, 52, width / 2 + 70, height / 2 + 24);
        Draw.round(c, p[0], p[1], w, 52, 8, 0xC8171922);
        Draw.text(c, Draw.trim(name, w - 12), p[0] + 6, p[1] + 3, 0xFFFFFFFF);
        for (int i = 0; i < 4; i++) {
            ItemStack stack = sample ? new ItemStack(examples[i]) : player.getEquippedStack(slots[i]);
            int x = p[0] + 4 + i * 32;
            Draw.round(c, x, p[1] + 16, 28, 32, 5, 0x20FFFFFF);
            if (stack.isEmpty()) {
                Draw.center(c, "нет", x + 14, p[1] + 27, 0xFF7B7F8A);
                continue;
            }
            c.drawItem(stack, x + 6, p[1] + 18);
            if (!stack.isDamageable() || stack.getMaxDamage() <= 0) continue;
            float part = (stack.getMaxDamage() - stack.getDamage()) / (float) stack.getMaxDamage();
            int color = part > 0.5f ? 0xFF4ADE80 : part > 0.2f ? 0xFFFFC23D : 0xFFFF4444;
            Draw.center(c, Math.round(part * 100) + "%", x + 14, p[1] + 36, color);
        }
    }
}
