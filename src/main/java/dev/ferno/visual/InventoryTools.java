package dev.ferno.visual;

import dev.ferno.visual.mixin.HandledScreenAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

/** В окнах с предметами: замки, подсветка нового и прокрутка предметов */
public final class InventoryTools {
    private static boolean mouseWasDown;
    private static Slot dragLast;

    private static boolean shift() {
        return Keys.down(340) || Keys.down(344);
    }

    /** Клавиша замка над своим слотом. true: нажатие забрал мод */
    public static boolean key(Screen screen, KeyInput input) {
        Config.Module m = Config.Module.SLOTLOCK;
        if (!m.active() || !(screen instanceof HandledScreen<?>) || input.key() != m.value("key")) return false;
        Slot slot = ((HandledScreenAccessor) screen).ferno$focused();
        if (slot == null || !(slot.inventory instanceof PlayerInventory)) return false;
        SlotLock.toggle(slot.getIndex());
        return true;
    }

    /** Item scroller: Shift + колесо над слотом перекладывает одну стопку за один щелчок колеса */
    public static boolean scroll(Screen screen, double amount) {
        if (!Config.Module.SCROLLER.active() || !Config.Module.SCROLLER.flag("wheel") || amount == 0
                || !shift() || !(screen instanceof HandledScreen<?>)) {
            return false;
        }
        Slot slot = ((HandledScreenAccessor) screen).ferno$focused();
        if (slot == null || !slot.hasStack()) return false;
        move((HandledScreenAccessor) screen, slot);
        return true;
    }

    private static void move(HandledScreenAccessor window, Slot slot) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ScreenHandler handler = window.ferno$handler();
        if (mc.player == null || mc.interactionManager == null || !handler.getCursorStack().isEmpty()) return;
        mc.interactionManager.clickSlot(handler.syncId, slot.id, 0, SlotActionType.QUICK_MOVE, mc.player);
    }

    public static void render(Screen screen, DrawContext c) {
        if (!(screen instanceof HandledScreen<?>)) return;
        HandledScreenAccessor window = (HandledScreenAccessor) screen;

        // Shift + зажатая левая кнопка: перекладывает каждый слот, на который наводишь
        boolean down = Draw.mouseDown();
        if (Config.Module.SCROLLER.active() && Config.Module.SCROLLER.flag("drag") && down && shift()) {
            Slot focused = window.ferno$focused();
            // первый слот игра перекладывает сама
            if (mouseWasDown && focused != null && focused != dragLast && focused.hasStack()) move(window, focused);
            dragLast = focused;
        } else {
            dragLast = null;
        }
        mouseWasDown = down;

        int left = window.ferno$x(), top = window.ferno$y();
        boolean layer = false;
        for (Slot slot : window.ferno$handler().slots) {
            if (!(slot.inventory instanceof PlayerInventory)) continue;
            float fresh = Extras.highlight(slot.getIndex());
            boolean locked = Config.Module.SLOTLOCK.active() && SlotLock.locked(slot.getIndex());
            if (fresh <= 0 && !locked) continue;
            if (!layer) {
                c.createNewRootLayer();
                layer = true;
            }
            if (fresh > 0) Extras.glow(c, left + slot.x, top + slot.y, 0x3DFF72, fresh);
            if (locked) SlotLock.icon(c, left + slot.x, top + slot.y);
        }
    }
}
