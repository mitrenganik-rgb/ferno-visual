package dev.ferno.visual;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Выбор слотов, которые надо закрыть на замок: щёлкаешь по клеткам */
public class LockScreen extends Screen {
    private static final int W = 232, H = 176, CELL = 22;
    private static final int WHITE = 0xFFFFFFFF, GRAY = 0xFFAAADB5;

    public LockScreen() {
        super(Text.literal("Lock slot"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H) / 2;
    }

    /** x и y клетки для слота с номером 0..40 */
    private int[] cell(int index) {
        int x = left() + 17, y = top();
        if (index < 9) return new int[]{x + index * CELL, y + 124};
        if (index < 36) return new int[]{x + (index - 9) % 9 * CELL, y + 52 + (index - 9) / 9 * CELL};
        if (index < 40) return new int[]{x + (39 - index) * CELL, y + 26};
        return new int[]{x + 5 * CELL, y + 26};
    }

    private ItemStack stack(int index) {
        if (client.player == null) return ItemStack.EMPTY;
        if (index < 36) return client.player.getInventory().getStack(index);
        EquipmentSlot[] slots = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST,
                EquipmentSlot.HEAD, EquipmentSlot.OFFHAND};
        return client.player.getEquippedStack(slots[index - 36]);
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        int x = left(), y = top();
        Draw.round(c, x, y, W, H, 12, 0xF215171D);
        Draw.center(c, "Щёлкни по слотам, чтобы закрыть", x + W / 2, y + 8, WHITE);
        Draw.text(c, "броня и левая рука", x + 17 + 6 * CELL + 2, y + 31, GRAY);
        for (int i = 0; i <= 40; i++) {
            int[] p = cell(i);
            boolean hover = mouseX >= p[0] && mouseX < p[0] + 20 && mouseY >= p[1] && mouseY < p[1] + 20;
            if (SlotLock.locked(i)) Draw.round(c, p[0] - 1, p[1] - 1, 22, 22, 5, Config.accent());
            Draw.round(c, p[0], p[1], 20, 20, 4, hover ? 0xFF3A3F4C : 0xFF262933);
            ItemStack item = stack(i);
            if (!item.isEmpty()) c.drawItem(item, p[0] + 2, p[1] + 2);
        }
        c.createNewRootLayer(); // замки рисуем поверх предметов
        for (int i = 0; i <= 40; i++) {
            if (SlotLock.locked(i)) SlotLock.icon(c, cell(i)[0] + 2, cell(i)[1] + 2);
        }
        Draw.round(c, x + 17, y + 150, 94, 18, 7, 0x30FFFFFF);
        Draw.center(c, "Снять все", x + 64, y + 154, WHITE);
        Draw.round(c, x + W - 111, y + 150, 94, 18, 7, Draw.alpha(Config.accent(), 190));
        Draw.center(c, "Готово", x + W - 64, y + 154, WHITE);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return true;
        double mx = click.x(), my = click.y();
        for (int i = 0; i <= 40; i++) {
            int[] p = cell(i);
            if (mx >= p[0] && mx < p[0] + 20 && my >= p[1] && my < p[1] + 20) {
                SlotLock.toggle(i);
                return true;
            }
        }
        if (my >= top() + 150 && my < top() + 168) {
            if (mx >= left() + 17 && mx < left() + 111) {
                Config.lockedSlots = 0;
                Config.save();
            } else if (mx >= left() + W - 111 && mx < left() + W - 17) {
                client.setScreen(new FernoScreen());
            }
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            client.setScreen(new FernoScreen());
            return true;
        }
        return super.keyPressed(input);
    }
}
