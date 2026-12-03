package dev.ferno.visual;

import dev.ferno.visual.mixin.HandledScreenAccessor;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.Click;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.ShulkerBoxScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Сортировка инвентаря и сундуков: кнопка над окном, меню с сохранёнными сортировками и плюсик для новой */
public final class Sorter {
    public static final String[] MODES = {"По названию", "По типу", "По количеству", "По id предмета"};

    public record Rule(String name, int mode, boolean reverse) {
    }

    private static final List<Rule> rules = new ArrayList<>();
    private static boolean loaded;
    private static boolean open;
    private static boolean creating;
    private static int newMode;
    private static boolean newReverse;
    private static String note = "";
    private static long noteUntil;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("fernovisual-sorts.txt");
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        try {
            if (Files.exists(file())) {
                for (String line : Files.readAllLines(file())) {
                    String[] p = line.split("\\|");
                    if (p.length == 3) {
                        int mode = Math.max(0, Math.min(MODES.length - 1, Integer.parseInt(p[1].trim())));
                        rules.add(new Rule(p[0], mode, p[2].trim().equals("1")));
                    }
                }
            }
        } catch (IOException | RuntimeException ignored) {
            rules.clear();
        }
        if (rules.isEmpty()) {
            rules.add(new Rule("По типу", 1, false));
            rules.add(new Rule("А—Я", 0, false));
            rules.add(new Rule("Больше сверху", 2, true));
            save();
        }
    }

    private static void save() {
        List<String> lines = new ArrayList<>();
        for (Rule r : rules) lines.add(r.name().replace("|", "/") + "|" + r.mode() + "|" + (r.reverse() ? 1 : 0));
        try {
            Files.write(file(), lines);
        } catch (IOException ignored) {
        }
    }

    /** Слоты, которые сортируем в этом окне. Пусто: сюда кнопку не ставим */
    private static List<Slot> targets(Screen screen) {
        List<Slot> out = new ArrayList<>();
        if (!(screen instanceof HandledScreen<?>)) return out;
        ScreenHandler handler = ((HandledScreenAccessor) screen).ferno$handler();
        boolean chest = handler instanceof GenericContainerScreenHandler || handler instanceof ShulkerBoxScreenHandler;
        boolean own = handler instanceof PlayerScreenHandler;
        if (!chest && !own) return out;
        for (Slot slot : handler.slots) {
            boolean mine = slot.inventory instanceof PlayerInventory;
            if (chest && !mine) {
                out.add(slot);
            } else if (own && mine && slot.getIndex() >= 9 && slot.getIndex() <= 35) {
                if (!(Config.Module.SLOTLOCK.active() && SlotLock.locked(slot.getIndex()))) out.add(slot);
            }
        }
        return out;
    }

    private static int bx(Screen s) {
        return ((HandledScreenAccessor) s).ferno$x();
    }

    private static int by(Screen s) {
        return ((HandledScreenAccessor) s).ferno$y() - 17;
    }

    private static final int BW = 84, BH = 14;

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static int menuX(Screen s) {
        return bx(s);
    }

    private static int menuY(Screen s) {
        return by(s) + BH + 3;
    }

    private static final int MW = 150, ROW = 16;

    private static int menuH() {
        return creating ? 84 : 24 + rules.size() * ROW;
    }

    public static void render(Screen screen, DrawContext c, int mx, int my) {
        if (!Config.Module.SORTING.active() || targets(screen).isEmpty()) return;
        load();
        c.createNewRootLayer();
        int x = bx(screen), y = by(screen);
        boolean hot = inside(mx, my, x, y, BW, BH);
        Draw.round(c, x, y, BW, BH, 5, hot || open ? 0xF2FFFFFF : 0xE6E4E7EF);
        Draw.text(c, "Сортировка", x + 10, y + 3, 0xFF14161B);
        if (System.currentTimeMillis() < noteUntil) Draw.text(c, note, x + BW + 6, y + 3, 0xFFE4E7EF);
        if (!open) return;

        int px = menuX(screen), py = menuY(screen);
        Draw.round(c, px, py, MW, menuH(), 6, 0xF4F3F4F8);
        if (!creating) {
            Draw.text(c, "Выбери сортировку", px + 8, py + 6, 0xFF14161B);
            for (int i = 0; i < rules.size(); i++) {
                int ry = py + 20 + i * ROW;
                boolean over = inside(mx, my, px + 4, ry, MW - 8, ROW - 2);
                if (over) Draw.round(c, px + 4, ry, MW - 8, ROW - 2, 4, 0xFFDADDE6);
                Rule r = rules.get(i);
                Draw.text(c, r.name(), px + 9, ry + 3, 0xFF14161B);
                Draw.text(c, "×", px + MW - 16, ry + 3, 0xFF7B8090);
            }
            int ay = py + 20 + rules.size() * ROW;
            boolean over = inside(mx, my, px + 4, ay - 2, MW - 8, ROW - 2);
            if (over) Draw.round(c, px + 4, ay - 2, MW - 8, ROW - 2, 4, 0xFFDADDE6);
            Draw.text(c, "+  Новая сортировка", px + 9, ay + 1, 0xFF14161B);
        } else {
            Draw.text(c, "Новая сортировка", px + 8, py + 6, 0xFF14161B);
            boolean over = inside(mx, my, px + 4, py + 20, MW - 8, ROW - 2);
            Draw.round(c, px + 4, py + 20, MW - 8, ROW - 2, 4, over ? 0xFFDADDE6 : 0xFFE9EBF1);
            Draw.text(c, "Порядок: " + MODES[newMode], px + 9, py + 23, 0xFF14161B);
            over = inside(mx, my, px + 4, py + 38, MW - 8, ROW - 2);
            Draw.round(c, px + 4, py + 38, MW - 8, ROW - 2, 4, over ? 0xFFDADDE6 : 0xFFE9EBF1);
            Draw.text(c, newReverse ? "Наоборот: да" : "Наоборот: нет", px + 9, py + 41, 0xFF14161B);
            over = inside(mx, my, px + 4, py + 60, 70, ROW - 2);
            Draw.round(c, px + 4, py + 60, 70, ROW - 2, 4, over ? 0xFF2A2D36 : 0xFF14161B);
            Draw.text(c, "Сохранить", px + 12, py + 63, 0xFFFFFFFF);
            over = inside(mx, my, px + 80, py + 60, 66, ROW - 2);
            Draw.round(c, px + 80, py + 60, 66, ROW - 2, 4, over ? 0xFFDADDE6 : 0xFFE9EBF1);
            Draw.text(c, "Отмена", px + 92, py + 63, 0xFF14161B);
        }
    }

    /** true: клик забрал мод */
    public static boolean click(Screen screen, Click click) {
        if (!Config.Module.SORTING.active() || targets(screen).isEmpty()) return false;
        load();
        double mx = click.x(), my = click.y();
        int x = bx(screen), y = by(screen);
        if (inside(mx, my, x, y, BW, BH)) {
            if (click.button() == 0) {
                open = !open;
                creating = false;
            }
            return true;
        }
        if (!open) return false;
        int px = menuX(screen), py = menuY(screen);
        if (!inside(mx, my, px, py, MW, menuH())) {
            open = false;
            creating = false;
            return false;
        }
        if (click.button() != 0) return true;
        if (!creating) {
            for (int i = 0; i < rules.size(); i++) {
                int ry = py + 20 + i * ROW;
                if (!inside(mx, my, px + 4, ry, MW - 8, ROW - 2)) continue;
                if (mx >= px + MW - 22) {
                    rules.remove(i);
                    save();
                } else {
                    Rule r = rules.get(i);
                    int moved = sort(screen, r);
                    say(moved < 0 ? "Не вышло" : "Готово: " + r.name());
                    open = false;
                }
                return true;
            }
            int ay = py + 20 + rules.size() * ROW;
            if (inside(mx, my, px + 4, ay - 2, MW - 8, ROW - 2)) {
                creating = true;
                newMode = 0;
                newReverse = false;
            }
        } else if (inside(mx, my, px + 4, py + 20, MW - 8, ROW - 2)) {
            newMode = (newMode + 1) % MODES.length;
        } else if (inside(mx, my, px + 4, py + 38, MW - 8, ROW - 2)) {
            newReverse = !newReverse;
        } else if (inside(mx, my, px + 4, py + 60, 70, ROW - 2)) {
            String name = MODES[newMode] + (newReverse ? " ↓" : "") + " " + (rules.size() + 1);
            rules.add(new Rule(name, newMode, newReverse));
            save();
            creating = false;
        } else if (inside(mx, my, px + 80, py + 60, 66, ROW - 2)) {
            creating = false;
        }
        return true;
    }

    private static void say(String text) {
        note = text;
        noteUntil = System.currentTimeMillis() + 2500;
    }

    public static void closed() {
        open = false;
        creating = false;
    }

    // ---- сама сортировка

    private static int category(ItemStack s) {
        String id = Registries.ITEM.getId(s.getItem()).getPath();
        if (id.endsWith("sword") || id.endsWith("axe") || id.endsWith("pickaxe") || id.endsWith("shovel")
                || id.endsWith("hoe") || id.equals("bow") || id.equals("crossbow") || id.equals("trident")
                || id.equals("mace") || id.equals("shield")) return 0;
        if (id.endsWith("helmet") || id.endsWith("chestplate") || id.endsWith("leggings") || id.endsWith("boots")
                || id.equals("elytra") || id.equals("totem_of_undying")) return 1;
        if (s.getItem() instanceof BlockItem) return 3;
        return 2;
    }

    private static String idOf(ItemStack s) {
        return Registries.ITEM.getId(s.getItem()).getPath();
    }

    private static Comparator<ItemStack> order(Rule r) {
        Comparator<ItemStack> by = switch (r.mode()) {
            case 1 -> Comparator.<ItemStack>comparingInt(Sorter::category)
                    .thenComparing(Sorter::idOf).thenComparingInt(s -> -s.getCount());
            case 2 -> Comparator.<ItemStack>comparingInt(s -> -s.getCount()).thenComparing(Sorter::idOf);
            case 3 -> Comparator.comparing(Sorter::idOf);
            default -> Comparator.<ItemStack, String>comparing(s -> s.getName().getString().toLowerCase())
                    .thenComparingInt(s -> -s.getCount());
        };
        return r.reverse() ? by.reversed() : by;
    }

    private static void click(MinecraftClient mc, ScreenHandler handler, Slot slot) {
        mc.interactionManager.clickSlot(handler.syncId, slot.id, 0, SlotActionType.PICKUP, mc.player);
    }

    /** Возвращает число кликов или -1, если сортировать нельзя */
    private static int sort(Screen screen, Rule rule) {
        MinecraftClient mc = MinecraftClient.getInstance();
        List<Slot> slots = targets(screen);
        ScreenHandler handler = ((HandledScreenAccessor) screen).ferno$handler();
        if (mc.player == null || mc.interactionManager == null || slots.isEmpty()
                || !handler.getCursorStack().isEmpty()) return -1;
        int n = slots.size(), clicks = 0;
        ItemStack[] sim = new ItemStack[n];
        for (int i = 0; i < n; i++) sim[i] = slots.get(i).getStack().copy();

        // 1) склеиваем одинаковые стопки
        for (int i = 0; i < n; i++) {
            if (sim[i].isEmpty() || sim[i].getCount() >= sim[i].getMaxCount()) continue;
            for (int j = i + 1; j < n && sim[i].getCount() < sim[i].getMaxCount(); j++) {
                if (sim[j].isEmpty() || !ItemStack.areItemsAndComponentsEqual(sim[i], sim[j])) continue;
                int take = Math.min(sim[i].getMaxCount() - sim[i].getCount(), sim[j].getCount());
                click(mc, handler, slots.get(j));
                click(mc, handler, slots.get(i));
                clicks += 2;
                sim[i].setCount(sim[i].getCount() + take);
                sim[j].setCount(sim[j].getCount() - take);
                if (sim[j].getCount() > 0) {
                    click(mc, handler, slots.get(j));
                    clicks++;
                }
            }
        }

        // 2) расставляем в нужном порядке
        List<ItemStack> want = new ArrayList<>();
        for (ItemStack s : sim) if (!s.isEmpty() && s.getCount() > 0) want.add(s);
        want.sort(order(rule));
        for (int i = 0; i < n; i++) {
            if (i >= want.size()) break;
            ItemStack target = want.get(i);
            if (sim[i] == target) continue;
            int j = -1;
            for (int k = i + 1; k < n; k++) {
                if (sim[k] == target) {
                    j = k;
                    break;
                }
            }
            if (j < 0) continue;
            boolean emptyHere = sim[i].isEmpty() || sim[i].getCount() <= 0;
            click(mc, handler, slots.get(j));
            click(mc, handler, slots.get(i));
            clicks += 2;
            if (!emptyHere) {
                click(mc, handler, slots.get(j));
                clicks++;
            }
            ItemStack t = sim[i];
            sim[i] = sim[j];
            sim[j] = t;
        }
        return clicks;
    }
}
