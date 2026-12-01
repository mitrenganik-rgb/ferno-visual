package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;

/** Клавиша достаёт нужный предмет в руку. Кидает и использует его только сам игрок */
public final class ServerHelper {
    private static final boolean[] held = new boolean[ItemNames.KINDS.length];
    private static long last;

    public static void tick(MinecraftClient mc) {
        Config.Module m = Config.Module.SERVERHELPER;
        for (int i = 0; i < ItemNames.KINDS.length; i++) {
            int code = m.value(ItemNames.KINDS[i][0]);
            boolean down = code != 0 && Keys.down(code);
            boolean pressed = down && !held[i];
            held[i] = down;
            if (!pressed || !m.enabled || mc.currentScreen != null || mc.player == null) continue;
            if (!m.active()) {
                say(mc, "Server Helper на FunTime выключен: свап предметов там в списке запретов");
                continue;
            }
            take(mc, ItemNames.KINDS[i][0], ItemNames.KINDS[i][1]);
        }
    }

    private static boolean is(ItemStack stack, String kind) {
        if (stack.isEmpty()) return false;
        if (kind.equals("pearl") && stack.isOf(Items.ENDER_PEARL)) return true;
        if (kind.equals("snow") && stack.isOf(Items.SNOWBALL)) return true;
        if (kind.equals("wind") && stack.isOf(Items.WIND_CHARGE)) return true;
        return ItemNames.matches(kind, stack.getName().getString());
    }

    /** Из хотбара выбирает слот, из инвентаря меняет местами с тем, что в руке. Одно нажатие, одно действие */
    private static void take(MinecraftClient mc, String kind, String title) {
        ClientPlayerEntity p = mc.player;
        long now = System.currentTimeMillis();
        if (now - last < 100 || mc.interactionManager == null || p.currentScreenHandler != p.playerScreenHandler) {
            return;
        }
        for (int i = 0; i < 36; i++) {
            if (!is(p.getInventory().getStack(i), kind)) continue;
            last = now;
            if (i < 9) {
                p.getInventory().setSelectedSlot(i);
            } else {
                mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, i,
                        p.getInventory().getSelectedSlot(), SlotActionType.SWAP, p);
            }
            say(mc, "В руке: " + title);
            return;
        }
        say(mc, "Нет в инвентаре: " + title);
    }

    private static void say(MinecraftClient mc, String text) {
        mc.player.sendMessage(Draw.styled("FERNO • " + text), true);
    }
}
