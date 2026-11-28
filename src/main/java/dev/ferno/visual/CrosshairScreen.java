package dev.ferno.visual;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Рисовалка прицела: поле 15 на 15 */
public class CrosshairScreen extends Screen {
    private static final int CELL = 11, GRID = 15 * CELL, W = 300, H = 210;
    private static final String[] PRESETS = {"Крест", "Точка", "Круг", "Очистить", "Готово"};

    public CrosshairScreen() {
        super(Text.literal("Crosshair"));
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H) / 2;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private void paint(double mx, double my, boolean value) {
        int gx = (int) Math.floor((mx - left() - 12) / CELL);
        int gy = (int) Math.floor((my - top() - 30) / CELL);
        if (gx >= 0 && gx < 15 && gy >= 0 && gy < 15) Config.crosshair[gy * 15 + gx] = value;
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        long window = GLFW.glfwGetCurrentContext();
        if (GLFW.glfwGetMouseButton(window, 0) == GLFW.GLFW_PRESS) paint(mouseX, mouseY, true);
        else if (GLFW.glfwGetMouseButton(window, 1) == GLFW.GLFW_PRESS) paint(mouseX, mouseY, false);

        int x = left(), y = top();
        Draw.round(c, x, y, W, H, 14, 0xF0202329);
        Draw.text(c, "Нарисуй прицел", x + 12, y + 9, 0xFFFFFFFF);
        int color = Config.tint(Config.Module.CROSSHAIR.value("color"));
        for (int i = 0; i < 225; i++) {
            int cx = x + 12 + (i % 15) * CELL, cy = y + 30 + (i / 15) * CELL;
            boolean middle = i % 15 == 7 || i / 15 == 7;
            c.fill(cx, cy, cx + CELL - 1, cy + CELL - 1,
                    Config.crosshair[i] ? color : middle ? 0x38FFFFFF : 0x1CFFFFFF);
        }
        Draw.text(c, "ЛКМ рисует, ПКМ стирает", x + 12, y + H - 14, 0xFFAAADB5);
        for (int k = 0; k < PRESETS.length; k++) {
            Draw.round(c, x + GRID + 26, y + 30 + k * 24, 96, 19, 7,
                    k == 4 ? Config.accent() : 0x30FFFFFF);
            Draw.center(c, PRESETS[k], x + GRID + 74, y + 35 + k * 24, 0xFFFFFFFF);
        }
        // как будет выглядеть в игре
        int size = Config.Module.CROSSHAIR.value("size");
        Draw.round(c, x + GRID + 46, y + 152, 56, 48, 8, 0x60000000);
        int ox = x + GRID + 74 - 15 * size / 2, oy = y + 176 - 15 * size / 2;
        for (int i = 0; i < 225; i++) {
            if (Config.crosshair[i]) {
                c.fill(ox + (i % 15) * size, oy + (i / 15) * size,
                        ox + (i % 15) * size + size, oy + (i / 15) * size + size, color);
            }
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        int x = left(), y = top();
        for (int k = 0; k < PRESETS.length; k++) {
            if (click.x() >= x + GRID + 26 && click.x() < x + GRID + 122
                    && click.y() >= y + 30 + k * 24 && click.y() < y + 49 + k * 24) {
                if (k == 4) {
                    close();
                    return true;
                }
                if (k == 0) {
                    Config.defaultCrosshair();
                } else {
                    java.util.Arrays.fill(Config.crosshair, false);
                    for (int i = 0; i < 225; i++) {
                        double d = Math.hypot(i % 15 - 7, i / 15 - 7);
                        if (k == 1) Config.crosshair[i] = d < 1.2;
                        if (k == 2) Config.crosshair[i] = Math.abs(d - 5) < 0.55 || d == 0;
                    }
                }
                return true;
            }
        }
        return true;
    }

    @Override
    public void close() {
        client.setScreen(new FernoScreen());
    }

    @Override
    public void removed() {
        Config.save();
        super.removed();
    }
}
