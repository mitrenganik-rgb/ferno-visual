package dev.ferno.visual;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

public final class Draw {
    public static final Identifier LOGO = Identifier.of("fernovisual", "textures/logo.png");

    /** Прямоугольник со скруглёнными углами */
    public static void round(DrawContext c, int x, int y, int w, int h, int r, int color) {
        r = Math.min(r, Math.min(w, h) / 2);
        c.fill(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int cut = r - (int) Math.round(Math.sqrt(r * r - dy * dy));
            c.fill(x + cut, y + i, x + w - cut, y + i + 1, color);
            c.fill(x + cut, y + h - i - 1, x + w - cut, y + h - i, color);
        }
    }

    public static void logo(DrawContext c, int x, int y, int size) {
        c.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO, x, y, 0f, 0f, size, size, 128, 128, 128, 128);
    }
}
