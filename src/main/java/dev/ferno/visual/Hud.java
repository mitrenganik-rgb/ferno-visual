package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderTickCounter;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Comparator;

public final class Hud {
    private static final int BG = 0x90000000;
    private static final int WHITE = 0xFFFFFFFF;
    private static final ArrayDeque<Long> clicks = new ArrayDeque<>();
    private static boolean attackWasDown;

    public static void render(DrawContext c, RenderTickCounter tick) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        TextRenderer font = mc.textRenderer;
        int width = c.getScaledWindowWidth();
        int height = c.getScaledWindowHeight();
        int y = 6;

        if (Config.Module.WATERMARK.enabled) {
            String text = "FERNO VISUAL | " + mc.getSession().getUsername();
            Draw.round(c, 6, y, font.getWidth(text) + 28, 20, 6, BG);
            Draw.logo(c, 9, y + 2, 16);
            c.drawTextWithShadow(font, text, 29, y + 6, WHITE);
            y += 24;
        }

        // CPS: считаем нажатия кнопки атаки
        long now = System.currentTimeMillis();
        boolean down = mc.options.attackKey.isPressed();
        if (down && !attackWasDown && mc.currentScreen == null) clicks.add(now);
        attackWasDown = down;
        while (!clicks.isEmpty() && now - clicks.peekFirst() > 1000) clicks.removeFirst();

        if (Config.Module.INFO.enabled) {
            String text = "FPS: " + mc.getCurrentFps() + "   CPS: " + clicks.size();
            Draw.round(c, 6, y, font.getWidth(text) + 12, 18, 6, BG);
            c.drawTextWithShadow(font, text, 12, y + 5, WHITE);
        }

        if (Config.Module.LIST.enabled) {
            Config.Module[] on = Arrays.stream(Config.Module.values()).filter(m -> m.enabled)
                    .sorted(Comparator.comparingInt((Config.Module m) -> font.getWidth(m.title)).reversed())
                    .toArray(Config.Module[]::new);
            int rowY = 6;
            for (Config.Module m : on) {
                int w = font.getWidth(m.title) + 8;
                c.fill(width - w - 3, rowY, width - 3, rowY + 12, BG);
                c.fill(width - 3, rowY, width - 1, rowY + 12, Config.accent());
                c.drawTextWithShadow(font, m.title, width - w + 1, rowY + 2, WHITE);
                rowY += 12;
            }
        }

        if (Config.Module.KEYS.enabled) {
            int top = height / 2 - 20;
            key(c, font, "W", mc.options.forwardKey, 28, top, 20);
            key(c, font, "A", mc.options.leftKey, 6, top + 22, 20);
            key(c, font, "S", mc.options.backKey, 28, top + 22, 20);
            key(c, font, "D", mc.options.rightKey, 50, top + 22, 20);
            key(c, font, "ЛКМ", mc.options.attackKey, 6, top + 44, 31);
            key(c, font, "ПКМ", mc.options.useKey, 39, top + 44, 31);
        }

        if (Config.Module.CLOCK.enabled) {
            String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
            int w = font.getWidth(time) + 12;
            Draw.round(c, width - w - 4, height - 22, w, 18, 6, BG);
            c.drawTextWithShadow(font, time, width - w + 2, height - 17, WHITE);
        }
    }

    private static void key(DrawContext c, TextRenderer font, String label, KeyBinding bind, int x, int y, int w) {
        Draw.round(c, x, y, w, 20, 4, bind.isPressed() ? Config.accent() : BG);
        c.drawTextWithShadow(font, label, x + (w - font.getWidth(label)) / 2, y + 6, WHITE);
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
