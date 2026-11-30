package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Текст главного меню: крупный шрифт без лесенок для часов и мелкие подписи */
public final class MenuText {
    private static final Style BIG = Style.EMPTY.withFont(
            new StyleSpriteSource.Font(Identifier.of("fernovisual", "big")));

    private static MutableText big(String s) {
        return Text.literal(s).setStyle(BIG);
    }

    private static boolean unseen(int color) {
        // почти прозрачный текст игра рисует непрозрачным, поэтому пропускаем
        return (color >>> 24) < 8;
    }

    /** Ширина крупной надписи при размере k */
    public static float width(String s, float k) {
        return MinecraftClient.getInstance().textRenderer.getWidth(big(s)) * k;
    }

    /** Крупная надпись: x это левый край, cy это середина заглавных букв */
    public static void large(DrawContext c, String s, float x, float cy, float k, int color) {
        if (unseen(color)) return;
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(x, cy);
        c.getMatrices().scale(k, k);
        c.drawText(MinecraftClient.getInstance().textRenderer, big(s), 0, 6, color, false);
        c.getMatrices().popMatrix();
    }

    public static void largeCenter(DrawContext c, String s, float cx, float cy, float k, int color) {
        large(c, s, cx - width(s, k) / 2, cy, k, color);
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
