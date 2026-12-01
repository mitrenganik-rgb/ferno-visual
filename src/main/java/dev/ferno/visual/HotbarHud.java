package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;

/** Красивый хотбар на месте обычного: тот же размер, поэтому здоровье и еда стоят как раньше */
public final class HotbarHud {
    private static final int BACK = 0xB814161E, CELL = 0x26FFFFFF;

    public static boolean replaces(MinecraftClient mc) {
        return Config.Module.HOTBAR.active() && mc.player != null && !mc.player.isSpectator();
    }

    public static void render(DrawContext c, MinecraftClient mc) {
        int width = c.getScaledWindowWidth(), height = c.getScaledWindowHeight();
        int x = width / 2 - 91, y = height - 22;
        Draw.round(c, x, y, 182, 21, 7, BACK);
        Draw.round(c, x + 8, y + 20, 166, 1, 0, Draw.alpha(Config.accent(), 150));
        for (int i = 0; i < 9; i++) Draw.round(c, x + 2 + i * 20, y + 2, 18, 17, 5, CELL);
        int chosen = mc.player.getInventory().getSelectedSlot();
        int at = Math.round(Anims.slide(x + 1 + chosen * 20));
        Draw.round(c, at - 1, y - 1, 22, 23, 7, Draw.alpha(Config.accent(), 255));
        Draw.round(c, at + 1, y + 1, 18, 19, 5, 0xF0262935);
        for (int i = 0; i < 9; i++) {
            item(c, mc, mc.player.getInventory().getStack(i), x + 3 + i * 20, y + 3);
        }
        ItemStack other = mc.player.getOffHandStack();
        if (!other.isEmpty()) {
            // левая рука рисуется с противоположной стороны от главной
            int side = mc.player.getMainArm() == Arm.RIGHT ? x - 27 : x + 186;
            Draw.round(c, side, y, 23, 21, 7, BACK);
            item(c, mc, other, side + 4, y + 3);
        }
    }

    private static void item(DrawContext c, MinecraftClient mc, ItemStack stack, int x, int y) {
        if (stack.isEmpty()) return;
        c.drawItem(stack, x, y);
        // количество, полоска прочности и перезарядка
        c.drawStackOverlay(mc.textRenderer, stack, x, y);
    }
}
