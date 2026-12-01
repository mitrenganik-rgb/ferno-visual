package dev.ferno.visual;

import net.minecraft.client.gui.DrawContext;

/** Текст главного меню: крупный гладкий шрифт для часов и приветствия и мелкие подписи */
public final class MenuText {
    /** Высота заглавной буквы при размере 1 */
    private static final float CAP = 27.6f;

    private static boolean unseen(int color) {
        // почти прозрачный текст игра рисует непрозрачным, поэтому пропускаем
        return (color >>> 24) < 8;
    }

    /** Ширина крупной надписи при размере k */
    public static float width(String s, float k) {
        return width("title", s, k);
    }

    public static float width(String font, String s, float k) {
        return GlyphText.width(font, s, CAP * k);
    }

    /** Крупная надпись: x это левый край, cy это середина заглавных букв */
    public static void large(DrawContext c, String s, float x, float cy, float k, int color) {
        if (unseen(color)) return;
        GlyphText.draw(c, "title", s, x, cy, CAP * k, color);
    }

    public static void largeCenter(DrawContext c, String s, float cx, float cy, float k, int color) {
        large(c, s, cx - width(s, k) / 2, cy, k, color);
    }

    public static void largeCenter(DrawContext c, String font, String s, float cx, float cy, float k, int color) {
        if (unseen(color)) return;
        GlyphText.draw(c, font, s, cx - width(font, s, k) / 2, cy, CAP * k, color);
    }

    /** Обычный шрифт мода с центром по ширине и своим размером */
    public static void small(DrawContext c, String s, float cx, float y, float k, int color) {
        if (unseen(color)) return;
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(cx, y);
        c.getMatrices().scale(k, k);
        Draw.text(c, s, -Draw.width(s) / 2, 0, color);
        c.getMatrices().popMatrix();
    }
}
