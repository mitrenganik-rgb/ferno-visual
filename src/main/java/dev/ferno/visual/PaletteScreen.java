package dev.ferno.visual;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Палитра для Armor color: квадрат оттенка, полоса цветов и готовые образцы */
public class PaletteScreen extends Screen {
    private static final int W = 210, H = 210, SQUARE_W = 178, SQUARE_H = 92, STEP = 2;
    private static final int WHITE = 0xFFFFFFFF, GRAY = 0xFFAAADB5;
    private static final int[] SWATCHES = {0xFFFFFF, 0x9A9DA6, 0x101014, 0xFF2A2A, 0xFF8A12, 0xFFE21C,
            0x3DFF72, 0x38D5FF, 0x2D5BFF, 0x8A5CFF, 0xFF5FB0};

    private float hue, saturation, brightness;
    private int dragging; // 0 ничего, 1 квадрат, 2 полоса цветов

    public PaletteScreen() {
        super(Text.literal("Armor color"));
        pick(Config.armorRgb);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private void pick(int rgb) {
        float[] hsb = java.awt.Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
        hue = hsb[0];
        saturation = hsb[1];
        brightness = hsb[2];
    }

    private static int rgb(float h, float s, float b) {
        return java.awt.Color.HSBtoRGB(h, s, b) & 0xFFFFFF;
    }

    private void apply(int color) {
        Config.armorRgb = color;
        // выбрал в палитре, значит нужен свой цвет
        Config.Module.ARMORCOLOR.get("color").value = 9;
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H) / 2;
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        drag(mouseX, mouseY);
        int x = left(), y = top(), sx = x + 16, sy = y + 24;
        Draw.round(c, x, y, W, H, 12, 0xF215171D);
        Draw.center(c, "Цвет брони", x + W / 2, y + 8, WHITE);

        // слева направо насыщенность, сверху вниз темнее
        for (int i = 0; i < SQUARE_W; i += STEP) {
            int upper = 0xFF000000 | rgb(hue, i / (float) (SQUARE_W - STEP), 1f);
            c.fillGradient(sx + i, sy, sx + i + STEP, sy + SQUARE_H, upper, 0xFF000000);
        }
        int cx = sx + Math.round(saturation * (SQUARE_W - 1));
        int cy = sy + Math.round((1 - brightness) * (SQUARE_H - 1));
        Draw.circle(c, cx - 4, cy - 4, 9, WHITE);
        Draw.circle(c, cx - 3, cy - 3, 7, 0xFF000000 | Config.armorRgb);

        int barY = sy + SQUARE_H + 8;
        for (int i = 0; i < SQUARE_W; i += STEP) {
            c.fill(sx + i, barY, sx + i + STEP, barY + 10, 0xFF000000 | rgb(i / (float) SQUARE_W, 1f, 1f));
        }
        int mark = sx + Math.round(hue * (SQUARE_W - 3));
        c.fill(mark - 1, barY - 2, mark + 4, barY + 12, WHITE);
        c.fill(mark, barY - 1, mark + 3, barY + 11, 0xFF000000 | rgb(hue, 1f, 1f));

        int rowY = barY + 18;
        for (int i = 0; i < SWATCHES.length; i++) {
            int px = sx + i * 16 + 1;
            boolean chosen = Config.armorRgb == SWATCHES[i];
            Draw.circle(c, px, rowY, 14, chosen ? WHITE : 0x60FFFFFF);
            Draw.circle(c, px + 2, rowY + 2, 10, 0xFF000000 | SWATCHES[i]);
        }

        Draw.round(c, sx, rowY + 22, 20, 18, 5, 0xFF000000 | Config.armorRgb);
        Draw.text(c, String.format("#%06X", Config.armorRgb), sx + 26, rowY + 26, GRAY);
        Draw.round(c, sx + SQUARE_W - 80, rowY + 22, 80, 18, 7, Draw.alpha(Config.accent(), 190));
        Draw.center(c, "Готово", sx + SQUARE_W - 40, rowY + 26, WHITE);
    }

    private void drag(double mx, double my) {
        if (dragging == 0) return;
        if (!Draw.mouseDown()) {
            dragging = 0;
            Config.save();
            return;
        }
        float px = (float) Math.max(0, Math.min(1, (mx - left() - 16) / (SQUARE_W - 1)));
        if (dragging == 1) {
            saturation = px;
            brightness = 1 - (float) Math.max(0, Math.min(1, (my - top() - 24) / (SQUARE_H - 1)));
        } else {
            hue = Math.min(0.999f, px);
        }
        apply(rgb(hue, saturation, brightness));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return true;
        double mx = click.x(), my = click.y();
        int sx = left() + 16, sy = top() + 24, barY = sy + SQUARE_H + 8, rowY = barY + 18;
        if (mx >= sx && mx < sx + SQUARE_W && my >= sy && my < sy + SQUARE_H) {
            dragging = 1;
            drag(mx, my);
        } else if (mx >= sx && mx < sx + SQUARE_W && my >= barY - 2 && my < barY + 12) {
            dragging = 2;
            drag(mx, my);
        } else if (my >= rowY && my < rowY + 14) {
            int i = (int) Math.floor((mx - sx) / 16);
            if (i >= 0 && i < SWATCHES.length) {
                pick(SWATCHES[i]);
                apply(SWATCHES[i]);
                Config.save();
            }
        } else if (mx >= sx + SQUARE_W - 80 && mx < sx + SQUARE_W && my >= rowY + 22 && my < rowY + 40) {
            back();
        }
        return true;
    }

    private void back() {
        Config.save();
        client.setScreen(new FernoScreen());
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            back();
            return true;
        }
        return super.keyPressed(input);
    }
}
