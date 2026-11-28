package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class Hud {
    private static final int BG = 0x90000000;
    private static final int WHITE = 0xFFFFFFFF;
    private static final ArrayDeque<Long> clicks = new ArrayDeque<>();
    private static boolean attackWasDown;

    /** Пока время не вышло, показываем пример Low HP (при настройке) */
    public static long previewUntil;

    // x, y, ширина, высота каждого элемента на экране
    private static final Map<Config.Element, int[]> boxes = new EnumMap<>(Config.Element.class);
    private static Config.Element dragged;
    private static int grabX, grabY;
    private static boolean mouseWasDown;

    public static void render(DrawContext c, RenderTickCounter tick) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        int width = c.getScaledWindowWidth();
        int height = c.getScaledWindowHeight();
        boxes.clear();

        lowHp(c, mc, width, height);

        if (Config.Module.WATERMARK.active()) {
            String text = "FERNO VISUAL";
            if (Config.Module.WATERMARK.flag("nick")) text += " | " + mc.getSession().getUsername();
            if (Config.Module.WATERMARK.flag("fps")) text += " | " + mc.getCurrentFps() + " FPS";
            int w = Draw.width(text) + 32;
            int[] p = place(c, Config.Element.WATERMARK, w, 20, 6, 6);
            Draw.round(c, p[0], p[1], w, 20, 7, BG);
            Draw.logo(c, p[0] + 4, p[1] + 2, 16);
            Draw.text(c, text, p[0] + 25, p[1] + 5, WHITE);
        }

        // CPS: считаем нажатия кнопки атаки
        long now = System.currentTimeMillis();
        boolean down = mc.options.attackKey.isPressed();
        if (down && !attackWasDown && mc.currentScreen == null) clicks.add(now);
        attackWasDown = down;
        while (!clicks.isEmpty() && now - clicks.peekFirst() > 1000) clicks.removeFirst();

        if (Config.Module.INFO.active()) {
            String text = "FPS: " + mc.getCurrentFps() + "   CPS: " + clicks.size();
            int w = Draw.width(text) + 12;
            int[] p = place(c, Config.Element.INFO, w, 18, 6, 30);
            Draw.round(c, p[0], p[1], w, 18, 6, BG);
            Draw.text(c, text, p[0] + 6, p[1] + 4, WHITE);
        }

        if (Config.Module.LIST.active()) {
            Config.Module[] on = Arrays.stream(Config.Module.values()).filter(Config.Module::active)
                    .sorted(Comparator.comparingInt((Config.Module m) -> Draw.width(m.title)).reversed())
                    .toArray(Config.Module[]::new);
            int w = (on.length == 0 ? 40 : Draw.width(on[0].title)) + 10;
            int h = Math.max(12, on.length * 12);
            int[] p = place(c, Config.Element.LIST, w, h, width - w - 2, 6);
            boolean rightSide = p[0] + w / 2 > width / 2;
            int rowY = p[1];
            for (Config.Module m : on) {
                int rw = Draw.width(m.title) + 8;
                int rx = rightSide ? p[0] + w - 2 - rw : p[0] + 2;
                c.fill(rx, rowY, rx + rw, rowY + 12, BG);
                int bar = rightSide ? rx + rw : rx - 2;
                c.fill(bar, rowY, bar + 2, rowY + 12, Config.accent());
                Draw.text(c, m.title, rx + 4, rowY + 1, WHITE);
                rowY += 12;
            }
        }

        if (Config.Module.KEYS.active()) {
            int[] p = place(c, Config.Element.KEYS, 64, 64, 6, height / 2 - 20);
            int x = p[0], y = p[1];
            key(c, "W", mc.options.forwardKey, x + 22, y, 20);
            key(c, "A", mc.options.leftKey, x, y + 22, 20);
            key(c, "S", mc.options.backKey, x + 22, y + 22, 20);
            key(c, "D", mc.options.rightKey, x + 44, y + 22, 20);
            key(c, "ЛКМ", mc.options.attackKey, x, y + 44, 31);
            key(c, "ПКМ", mc.options.useKey, x + 33, y + 44, 31);
        }

        if (Config.Module.CLOCK.active()) {
            String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
            int w = Draw.width(time) + 12;
            int[] p = place(c, Config.Element.CLOCK, w, 18, width - w - 4, height - 36);
            Draw.round(c, p[0], p[1], w, 18, 6, BG);
            Draw.text(c, time, p[0] + 6, p[1] + 4, WHITE);
        }

        if (Config.Module.ARMOR.active()) armor(c, mc, width, height);
        if (Config.Module.TOTEMS.active()) totems(c, mc, width, height);
        if (Config.Module.COOLDOWNS.active()) cooldowns(c, mc, width, height);
        if (Config.Module.HEALING.active()) healing(c, mc, width, height);
        if (Config.Module.FTHELPER.active()) ftHelper(c, mc, width, height);
        if (Config.Module.PLAYERNEAR.active()) playerNear(c, mc, width, height);

        drag(c, mc, width, height);
    }

    /** Пока открыт чат, показываем пустые элементы, чтобы их можно было перетащить */
    private static boolean editing(MinecraftClient mc) {
        return mc.currentScreen instanceof ChatScreen;
    }

    private static void armor(DrawContext c, MinecraftClient mc, int width, int height) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        boolean vertical = Config.Module.ARMOR.flag("vertical");
        boolean percent = Config.Module.ARMOR.flag("percent");
        boolean any = false;
        for (EquipmentSlot slot : slots) any |= !mc.player.getEquippedStack(slot).isEmpty();
        if (!any && !editing(mc)) return;
        int cell = 34;
        int w = vertical ? 60 : cell * 4 + 4;
        int h = vertical ? 4 * 19 + 4 : 32;
        int[] p = place(c, Config.Element.ARMOR, w, h, width / 2 + 100, height - h - 4);
        Draw.round(c, p[0], p[1], w, h, 8, BG);
        for (int i = 0; i < 4; i++) {
            ItemStack stack = mc.player.getEquippedStack(slots[i]);
            int x = vertical ? p[0] + 4 : p[0] + 2 + i * cell;
            int y = vertical ? p[1] + 3 + i * 19 : p[1] + 2;
            if (stack.isEmpty()) continue;
            c.drawItem(stack, vertical ? x : x + 9, y);
            if (!stack.isDamageable() || stack.getMaxDamage() <= 0) continue;
            int left = stack.getMaxDamage() - stack.getDamage();
            float part = left / (float) stack.getMaxDamage();
            int color = part > 0.5f ? 0xFF4ADE80 : part > 0.2f ? 0xFFFFC23D : 0xFFFF4444;
            String label = percent ? Math.round(part * 100) + "%" : String.valueOf(left);
            if (vertical) Draw.text(c, label, x + 20, y + 3, color);
            else Draw.center(c, label, x + cell / 2, y + 18, color);
        }
    }

    private static int count(MinecraftClient mc, Item item) {
        int total = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isOf(item)) total += stack.getCount();
        }
        ItemStack off = mc.player.getOffHandStack();
        if (off.isOf(item)) total += off.getCount();
        return total;
    }

    private static void totems(DrawContext c, MinecraftClient mc, int width, int height) {
        int n = count(mc, Items.TOTEM_OF_UNDYING);
        if (n == 0 && !Config.Module.TOTEMS.flag("zero") && !editing(mc)) return;
        int[] p = place(c, Config.Element.TOTEMS, 44, 22, width / 2 - 144, height - 26);
        Draw.round(c, p[0], p[1], 44, 22, 8, BG);
        c.drawItem(new ItemStack(Items.TOTEM_OF_UNDYING), p[0] + 4, p[1] + 3);
        Draw.text(c, "x" + n, p[0] + 23, p[1] + 6, n == 0 ? 0xFFFF4444 : WHITE);
    }

    private static void cooldowns(DrawContext c, MinecraftClient mc, int width, int height) {
        var manager = mc.player.getItemCooldownManager();
        List<ItemStack> list = new ArrayList<>();
        Set<Item> seen = new HashSet<>();
        for (int i = 0; i <= 36 && list.size() < 6; i++) {
            ItemStack stack = i == 36 ? mc.player.getOffHandStack() : mc.player.getInventory().getStack(i);
            if (!stack.isEmpty() && manager.isCoolingDown(stack) && seen.add(stack.getItem())) list.add(stack);
        }
        if (list.isEmpty() && !editing(mc)) return;
        int w = 124, h = 18 + Math.max(1, list.size()) * 19;
        int[] p = place(c, Config.Element.COOLDOWNS, w, h, width - w - 4, height / 2);
        Draw.round(c, p[0], p[1], w, h, 8, BG);
        Draw.text(c, "Cooldowns", p[0] + 7, p[1] + 4, Config.accent());
        int y = p[1] + 17;
        for (ItemStack stack : list) {
            float left = manager.getCooldownProgress(stack, 0f);
            c.drawItem(stack, p[0] + 5, y);
            Draw.text(c, Draw.trim(stack.getName().getString(), w - 32), p[0] + 26, y, WHITE);
            c.fill(p[0] + 26, y + 13, p[0] + w - 7, y + 15, 0x60FFFFFF);
            c.fill(p[0] + 26, y + 13, p[0] + 26 + Math.round((w - 33) * left), y + 15, Config.accent());
            y += 19;
        }
    }

    private static void healing(DrawContext c, MinecraftClient mc, int width, int height) {
        boolean low = !mc.player.isCreative() && !mc.player.isSpectator() && mc.player.getHealth() > 0
                && mc.player.getHealth() <= Config.Module.HEALING.value("hearts") * 2;
        if (!low && !editing(mc)) return;
        ItemStack found = ItemStack.EMPTY;
        int slot = -1;
        Item[] order = {Items.ENCHANTED_GOLDEN_APPLE, Items.GOLDEN_APPLE, Items.SPLASH_POTION, Items.POTION};
        search:
        for (Item item : order) {
            for (int i = 0; i < 36; i++) {
                ItemStack stack = mc.player.getInventory().getStack(i);
                if (stack.isOf(item) && (item == Items.ENCHANTED_GOLDEN_APPLE || item == Items.GOLDEN_APPLE
                        || isHealing(stack))) {
                    found = stack;
                    slot = i;
                    break search;
                }
            }
        }
        String text = slot < 0 ? "Мало HP! Лечилок не найдено"
                : "Мало HP! " + (slot < 9 ? "Слот " + (slot + 1) : "Лежит в инвентаре") + ": x" + found.getCount();
        int w = Draw.width(text) + 34;
        int[] p = place(c, Config.Element.HEALING, w, 24, (width - w) / 2, height / 2 + 24);
        Draw.round(c, p[0], p[1], w, 24, 9, 0xB0400808);
        if (slot >= 0) c.drawItem(found, p[0] + 6, p[1] + 4);
        Draw.text(c, text, p[0] + 27, p[1] + 7, WHITE);
    }

    /** Лечащее зелье узнаём по названию: так работают и серверные зелья */
    private static boolean isHealing(ItemStack stack) {
        String name = stack.getName().getString().toLowerCase(Locale.ROOT);
        return name.contains("heal") || name.contains("лечен") || name.contains("исцел");
    }

    /** Предметы FunTime, которые узнаём по названию */
    private static final String[] FT_ITEMS = {"дезориентац", "явная пыль", "трапка", "пласт",
            "божья аура", "снежок заморозк", "огненный смерч"};

    public static boolean isFtItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String name = stack.getName().getString().toLowerCase(Locale.ROOT);
        for (String key : FT_ITEMS) if (name.contains(key)) return true;
        return false;
    }

    private static void ftHelper(DrawContext c, MinecraftClient mc, int width, int height) {
        List<ItemStack> list = new ArrayList<>();
        for (int i = 0; i < 36 && list.size() < 6; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (isFtItem(stack)) list.add(stack);
        }
        if (list.isEmpty() && !editing(mc)) return;
        int w = 150, h = 18 + Math.max(1, list.size()) * 18;
        int[] p = place(c, Config.Element.FTHELPER, w, h, 6, height / 2 + 52);
        Draw.round(c, p[0], p[1], w, h, 8, BG);
        Draw.text(c, "FT Helper", p[0] + 7, p[1] + 4, Config.accent());
        int y = p[1] + 17;
        for (ItemStack stack : list) {
            c.drawItem(stack, p[0] + 5, y);
            int index = -1;
            for (int i = 0; i < 9; i++) if (mc.player.getInventory().getStack(i) == stack) index = i;
            String where = index < 0 ? "инв" : String.valueOf(index + 1);
            Draw.text(c, Draw.trim(stack.getName().getString(), w - 52), p[0] + 26, y + 3, WHITE);
            Draw.text(c, where, p[0] + w - 7 - Draw.width(where), y + 3, 0xFFAAADB5);
            y += 18;
        }
    }

    /** Только те, кого ты правда видишь: без невидимок и без тех, кто за стеной */
    private static void playerNear(DrawContext c, MinecraftClient mc, int width, int height) {
        int range = Config.Module.PLAYERNEAR.value("range");
        List<AbstractClientPlayerEntity> near = new ArrayList<>();
        for (AbstractClientPlayerEntity other : mc.world.getPlayers()) {
            if (other != mc.player && other != Features.bot() && !other.isInvisible() && !other.isSpectator()
                    && mc.player.distanceTo(other) <= range && mc.player.canSee(other)) {
                near.add(other);
            }
        }
        if (near.isEmpty() && !editing(mc)) return;
        near.sort(Comparator.comparingDouble(p -> mc.player.distanceTo(p)));
        int rows = Math.max(1, Math.min(6, near.size()));
        int w = 130, h = 18 + rows * 12;
        int[] p = place(c, Config.Element.PLAYERNEAR, w, h, width - w - 4, height / 2 - h - 6);
        Draw.round(c, p[0], p[1], w, h, 8, BG);
        Draw.text(c, "Player near", p[0] + 7, p[1] + 4, Config.accent());
        for (int i = 0; i < Math.min(6, near.size()); i++) {
            String distance = Math.round(mc.player.distanceTo(near.get(i))) + " м";
            int y = p[1] + 17 + i * 12;
            Draw.text(c, Draw.trim(near.get(i).getName().getString(), w - 50), p[0] + 7, y, WHITE);
            Draw.text(c, distance, p[0] + w - 7 - Draw.width(distance), y, 0xFFAAADB5);
        }
    }

    private static int[] place(DrawContext c, Config.Element e, int w, int h, int defX, int defY) {
        int maxX = Math.max(0, c.getScaledWindowWidth() - w);
        int maxY = Math.max(0, c.getScaledWindowHeight() - h);
        int x = e.x < 0 ? defX : Math.round(e.x * maxX);
        int y = e.y < 0 ? defY : Math.round(e.y * maxY);
        x = Math.max(0, Math.min(maxX, x));
        y = Math.max(0, Math.min(maxY, y));
        boxes.put(e, new int[]{x, y, w, h});
        return new int[]{x, y};
    }

    /** Перетаскивание HUD мышкой, пока открыт чат */
    private static void drag(DrawContext c, MinecraftClient mc, int width, int height) {
        if (!(mc.currentScreen instanceof ChatScreen)) {
            if (dragged != null) Config.save();
            dragged = null;
            mouseWasDown = false;
            return;
        }
        int[] m = Draw.mouse(c);
        boolean down = Draw.mouseDown();
        if (down && !mouseWasDown) {
            for (Map.Entry<Config.Element, int[]> entry : boxes.entrySet()) {
                int[] b = entry.getValue();
                if (m[0] >= b[0] && m[0] < b[0] + b[2] && m[1] >= b[1] && m[1] < b[1] + b[3]) {
                    dragged = entry.getKey();
                    grabX = m[0] - b[0];
                    grabY = m[1] - b[1];
                }
            }
        }
        if (down && dragged != null && boxes.containsKey(dragged)) {
            int[] b = boxes.get(dragged);
            dragged.x = Math.max(0f, Math.min(1f, (m[0] - grabX) / (float) Math.max(1, width - b[2])));
            dragged.y = Math.max(0f, Math.min(1f, (m[1] - grabY) / (float) Math.max(1, height - b[3])));
        }
        if (!down && dragged != null) {
            dragged = null;
            Config.save();
        }
        mouseWasDown = down;
        for (int[] b : boxes.values()) {
            c.fill(b[0], b[1], b[0] + b[2], b[1] + 1, Config.accent());
            c.fill(b[0], b[1] + b[3] - 1, b[0] + b[2], b[1] + b[3], Config.accent());
            c.fill(b[0], b[1], b[0] + 1, b[1] + b[3], Config.accent());
            c.fill(b[0] + b[2] - 1, b[1], b[0] + b[2], b[1] + b[3], Config.accent());
        }
        String hint = "Перетаскивай HUD мышкой";
        Draw.text(c, hint, (width - Draw.width(hint)) / 2, height / 2 - 30, WHITE);
    }

    /** Свечение по краям экрана при низком здоровье */
    private static void lowHp(DrawContext c, MinecraftClient mc, int width, int height) {
        Config.Module m = Config.Module.LOWHP;
        boolean preview = System.currentTimeMillis() < previewUntil;
        boolean low = m.active()
                && !mc.player.isCreative() && !mc.player.isSpectator()
                && mc.player.getHealth() > 0 && mc.player.getHealth() <= m.value("hearts") * 2;
        if (!low && !preview) return;
        double pulse = m.flag("pulse") ? 0.75 + 0.25 * Math.sin(System.currentTimeMillis() / 160.0) : 1;
        int color = Config.tint(m.value("color"));
        int steps = 24;
        int size = Math.max(2, Math.min(width, height) / 90);
        for (int i = 0; i < steps; i++) {
            double fade = 1 - i / (double) steps;
            int shade = Draw.alpha(color, (int) (235 * m.value("bright") / 100.0 * fade * fade * pulse));
            int a = i * size, b = a + size;
            c.fill(a, a, width - a, b, shade);
            c.fill(a, height - b, width - a, height - a, shade);
            c.fill(a, b, b, height - b, shade);
            c.fill(width - b, b, width - a, height - b, shade);
        }
    }

    private static void key(DrawContext c, String label, KeyBinding bind, int x, int y, int w) {
        Draw.round(c, x, y, w, 20, 4, bind.isPressed() ? Config.accent() : BG);
        Draw.text(c, label, x + (w - Draw.width(label)) / 2, y + 5, WHITE);
    }

    public static void crosshair(DrawContext c) {
        if (MinecraftClient.getInstance().options.hudHidden) return;
        int cell = Config.Module.CROSSHAIR.value("size");
        int x0 = c.getScaledWindowWidth() / 2 - 15 * cell / 2;
        int y0 = c.getScaledWindowHeight() / 2 - 15 * cell / 2;
        int color = Config.tint(Config.Module.CROSSHAIR.value("color"));
        for (int i = 0; i < Config.crosshair.length; i++) {
            if (!Config.crosshair[i]) continue;
            int x = x0 + (i % 15) * cell, y = y0 + (i / 15) * cell;
            c.fill(x, y, x + cell, y + cell, color);
        }
    }
}
