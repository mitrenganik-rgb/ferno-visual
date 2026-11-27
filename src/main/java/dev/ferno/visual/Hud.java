package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderTickCounter;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.Map;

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

        if (Config.Module.WATERMARK.enabled) {
            String text = "FERNO VISUAL | " + mc.getSession().getUsername();
            int w = Draw.width(text) + 30;
            int[] p = place(c, Config.Element.WATERMARK, w, 20, 6, 6);
            Draw.round(c, p[0], p[1], w, 20, 6, BG);
            Draw.logo(c, p[0] + 3, p[1] + 2, 16);
            Draw.text(c, text, p[0] + 23, p[1] + 5, WHITE);
        }

        // CPS: считаем нажатия кнопки атаки
        long now = System.currentTimeMillis();
        boolean down = mc.options.attackKey.isPressed();
        if (down && !attackWasDown && mc.currentScreen == null) clicks.add(now);
        attackWasDown = down;
        while (!clicks.isEmpty() && now - clicks.peekFirst() > 1000) clicks.removeFirst();

        if (Config.Module.INFO.enabled) {
            String text = "FPS: " + mc.getCurrentFps() + "   CPS: " + clicks.size();
            int w = Draw.width(text) + 12;
            int[] p = place(c, Config.Element.INFO, w, 18, 6, 30);
            Draw.round(c, p[0], p[1], w, 18, 6, BG);
            Draw.text(c, text, p[0] + 6, p[1] + 4, WHITE);
        }

        if (Config.Module.LIST.enabled) {
            Config.Module[] on = Arrays.stream(Config.Module.values()).filter(m -> m.enabled)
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

        if (Config.Module.KEYS.enabled) {
            int[] p = place(c, Config.Element.KEYS, 64, 64, 6, height / 2 - 20);
            int x = p[0], y = p[1];
            key(c, "W", mc.options.forwardKey, x + 22, y, 20);
            key(c, "A", mc.options.leftKey, x, y + 22, 20);
            key(c, "S", mc.options.backKey, x + 22, y + 22, 20);
            key(c, "D", mc.options.rightKey, x + 44, y + 22, 20);
            key(c, "ЛКМ", mc.options.attackKey, x, y + 44, 31);
            key(c, "ПКМ", mc.options.useKey, x + 33, y + 44, 31);
        }

        if (Config.Module.CLOCK.enabled) {
            String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
            int w = Draw.width(time) + 12;
            int[] p = place(c, Config.Element.CLOCK, w, 18, width - w - 4, height - 36);
            Draw.round(c, p[0], p[1], w, 18, 6, BG);
            Draw.text(c, time, p[0] + 6, p[1] + 4, WHITE);
        }

        drag(c, mc, width, height);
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
        boolean preview = System.currentTimeMillis() < previewUntil;
        boolean low = Config.Module.LOWHP.enabled
                && !mc.player.isCreative() && !mc.player.isSpectator()
                && mc.player.getHealth() > 0 && mc.player.getHealth() <= Config.lowHpHearts * 2;
        if (!low && !preview) return;
        double pulse = Config.lowHpPulse ? 0.75 + 0.25 * Math.sin(System.currentTimeMillis() / 160.0) : 1;
        int color = Config.lowHpAccent ? Config.accent() : 0xFFFF1010;
        int steps = 24;
        int size = Math.max(2, Math.min(width, height) / 90);
        for (int i = 0; i < steps; i++) {
            double fade = 1 - i / (double) steps;
            int shade = Draw.alpha(color, (int) (235 * Config.lowHpOpacity / 100.0 * fade * fade * pulse));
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
        int x = c.getScaledWindowWidth() / 2;
        int y = c.getScaledWindowHeight() / 2;
        int color = Config.accent();
        c.fill(x - 6, y - 1, x - 2, y + 1, color);
        c.fill(x + 2, y - 1, x + 6, y + 1, color);
        c.fill(x - 1, y - 6, x + 1, y - 2, color);
        c.fill(x - 1, y + 2, x + 1, y + 6, color);
    }
}
