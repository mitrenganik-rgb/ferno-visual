package dev.ferno.visual;

import dev.ferno.visual.mixin.HandledScreenAccessor;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Auc Helper: отмечает самые дешёвые лоты на открытой странице. Сам ничего не нажимает и не покупает */
public final class AucHelper {
    private record Lot(Slot slot, String name, double total, double each) {
    }

    private static final int[] MARKS = {0xFF3DFF72, 0xFFFFE03D, 0xFFFF9A2E}; // 1, 2 и 3 место

    private static boolean auction(Screen screen) {
        String title = screen.getTitle().getString().toLowerCase(Locale.ROOT);
        return title.contains("аукцион") || title.contains("auction") || title.contains("поиск")
                || title.contains("маркет") || title.contains("market");
    }

    public static void render(Screen screen, DrawContext c) {
        Config.Module m = Config.Module.AUCHELPER;
        if (!m.active() || !(screen instanceof HandledScreen<?>)) return;
        if (m.flag("titles") && !auction(screen)) return;
        HandledScreenAccessor window = (HandledScreenAccessor) screen;

        List<Lot> lots = new ArrayList<>();
        for (Slot slot : window.ferno$handler().slots) {
            if (slot.inventory instanceof PlayerInventory || !slot.hasStack()) continue; // свой инвентарь не лоты
            ItemStack stack = slot.getStack();
            LoreComponent lore = stack.get(DataComponentTypes.LORE);
            if (lore == null) continue;
            List<String> lines = new ArrayList<>();
            for (Text line : lore.lines()) lines.add(line.getString());
            Prices.Price price = Prices.find(lines);
            if (price == null) continue;
            int count = Math.max(1, stack.getCount());
            double total = price.unit() ? price.value() * count : price.value();
            lots.add(new Lot(slot, stack.getName().getString(), total, total / count));
        }
        if (lots.isEmpty()) return;

        boolean perItem = m.value("compare") == 0;
        lots.sort(Comparator.comparingDouble((Lot l) -> perItem ? l.each() : l.total()));

        int left = window.ferno$x(), top = window.ferno$y();
        int marks = Math.min(m.flag("top") ? 3 : 1, lots.size());
        for (int i = marks - 1; i >= 0; i--) {
            int x = left + lots.get(i).slot().x, y = top + lots.get(i).slot().y;
            frame(c, x - 1, y - 1, MARKS[i]);
            if (i == 0) c.fill(x, y, x + 16, y + 16, 0x403DFF72);
        }

        Lot best = lots.get(0);
        String first = "Дешевле всего: " + Draw.trim(best.name(), 130);
        String second = "Лот: " + Prices.format(best.total()) + "   За 1 шт: "
                + Prices.format(Math.round(best.each() * 100) / 100.0);
        int w = Math.max(Draw.width(first), Draw.width(second)) + 16;
        int x = Math.max(4, (screen.width - w) / 2);
        int y = Math.max(2, top - 32);
        Draw.round(c, x, y, w, 29, 8, 0xF015171D);
        Draw.text(c, first, x + 8, y + 3, MARKS[0]);
        Draw.text(c, second, x + 8, y + 15, 0xFFFFFFFF);
    }

    private static void frame(DrawContext c, int x, int y, int color) {
        c.fill(x, y, x + 18, y + 1, color);
        c.fill(x, y + 17, x + 18, y + 18, color);
        c.fill(x, y + 1, x + 1, y + 17, color);
        c.fill(x + 17, y + 1, x + 18, y + 17, color);
    }
}
