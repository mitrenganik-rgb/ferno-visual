package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

/**
 * Замки на слотах: предмет из такого слота нельзя выкинуть или случайно переложить.
 * Номера слотов: 0..8 панель, 9..35 инвентарь, 36..39 броня (ботинки..шлем), 40 левая рука
 */
public final class SlotLock {
    private static long lastWarning;

    public static boolean locked(int index) {
        return index >= 0 && index <= 40 && (Config.lockedSlots >>> index & 1L) != 0;
    }

    public static void toggle(int index) {
        if (index < 0 || index > 40) return;
        Config.lockedSlots ^= 1L << index;
        Config.save();
    }

    /** Работают ли замки прямо сейчас */
    public static boolean working() {
        Config.Module m = Config.Module.SLOTLOCK;
        return m.active() && (m.value("when") == 0 || Extras.inCombat());
    }

    /** Q в игре */
    public static boolean blocksDrop(int selected) {
        if (!working() || !locked(selected)) return false;
        warn();
        return true;
    }

    /** Любой щелчок в окне с предметами */
    public static boolean blocksClick(int slotId, int button, SlotActionType action, PlayerEntity player) {
        if (!working() || Config.lockedSlots == 0) return false;
        ScreenHandler handler = player.currentScreenHandler;
        boolean blocked = false;
        if (slotId >= 0 && slotId < handler.slots.size()) {
            Slot slot = handler.slots.get(slotId);
            if (slot.inventory instanceof PlayerInventory && locked(slot.getIndex())) blocked = true;
        }
        // цифра или F меняют предмет под мышкой со слотом панели или левой руки
        if (action == SlotActionType.SWAP && locked(button)) blocked = true;
        // двойной щелчок собирает одинаковые предметы со всех слотов, в том числе с закрытых
        if (action == SlotActionType.PICKUP_ALL && !handler.getCursorStack().isEmpty()) {
            for (Slot slot : handler.slots) {
                if (slot.inventory instanceof PlayerInventory && locked(slot.getIndex()) && slot.hasStack()
                        && ItemStack.areItemsAndComponentsEqual(slot.getStack(), handler.getCursorStack())) {
                    blocked = true;
                }
            }
        }
        if (blocked) warn();
        return blocked;
    }

    private static void warn() {
        long now = System.currentTimeMillis();
        if (now - lastWarning < 700) return;
        lastWarning = now;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) mc.player.sendMessage(Draw.styled("FERNO • Слот закрыт на замок"), true);
    }

    /** Маленький замочек в углу слота 16x16 */
    public static void icon(DrawContext c, int x, int y) {
        int gold = 0xFFFFC23D;
        c.fill(x, y, x + 16, y + 16, 0x30FFC23D);
        c.fill(x + 10, y - 1, x + 15, y, gold);
        c.fill(x + 10, y, x + 11, y + 3, gold);
        c.fill(x + 14, y, x + 15, y + 3, gold);
        Draw.round(c, x + 9, y + 2, 7, 6, 2, gold);
        c.fill(x + 12, y + 4, x + 13, y + 6, 0xFF5A3A00);
    }
}
