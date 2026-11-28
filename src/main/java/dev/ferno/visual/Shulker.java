package dev.ferno.visual;

import dev.ferno.visual.mixin.HandledScreenAccessor;
import net.minecraft.block.Block;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.collection.DefaultedList;

/** Shulker preview: содержимое шалкера, на который навёл мышку */
public final class Shulker {
    public static void render(Screen screen, DrawContext c, int mouseX, int mouseY) {
        if (!Config.Module.SHULKER.active() || !(screen instanceof HandledScreen<?>)) return;
        Slot slot = ((HandledScreenAccessor) screen).ferno$focused();
        if (slot == null || !slot.hasStack()) return;
        ItemStack box = slot.getStack();
        if (!(Block.getBlockFromItem(box.getItem()) instanceof ShulkerBoxBlock)) return;
        ContainerComponent inside = box.get(DataComponentTypes.CONTAINER);
        if (inside == null) return;
        DefaultedList<ItemStack> items = DefaultedList.ofSize(27, ItemStack.EMPTY);
        inside.copyTo(items);

        int w = 9 * 18 + 8, h = 3 * 18 + 24;
        // подсказка игры открывается справа от мышки, поэтому мы слева или сверху
        int x = mouseX - w - 8;
        int y = mouseY - h / 2;
        if (x < 4) {
            x = Math.max(4, (screen.width - w) / 2);
            y = 4;
        }
        y = Math.max(4, Math.min(screen.height - h - 4, y));
        Draw.round(c, x, y, w, h, 8, 0xF015171D);
        Draw.text(c, Draw.trim(box.getName().getString(), w - 14), x + 7, y + 4, Config.accent());
        for (int i = 0; i < 27; i++) {
            int ix = x + 4 + (i % 9) * 18, iy = y + 18 + (i / 9) * 18;
            c.fill(ix, iy, ix + 17, iy + 17, 0x30FFFFFF);
            ItemStack stack = items.get(i);
            if (stack.isEmpty()) continue;
            c.drawItem(stack, ix, iy);
            c.drawStackOverlay(MinecraftClient.getInstance().textRenderer, stack, ix, iy);
        }
    }
}
