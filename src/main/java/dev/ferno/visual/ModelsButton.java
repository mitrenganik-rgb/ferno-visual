package dev.ferno.visual;

import net.minecraft.client.gui.DrawContext;

/** Круглая кнопка с палитрой над меню: открывает меню моделек и возвращает обратно */
public final class ModelsButton {
    /** Сколько места кнопка занимает над меню */
    public static final int SPACE = 44;
    private static final int SIZE = 34, Y = -41;

    public static boolean hit(int center, double mx, double my) {
        return mx >= center - SIZE / 2 && mx < center + SIZE / 2 && my >= Y && my < Y + SIZE;
    }

    public static void render(DrawContext c, int center, double mx, double my, boolean opened) {
        boolean hover = hit(center, mx, my);
        int x = center - SIZE / 2;
        // цветная рамка, когда навёл мышку или меню моделей открыто
        if (hover || opened) Draw.round(c, x - 1, Y - 1, SIZE + 2, SIZE + 2, 12, Draw.alpha(Config.accent(), 230));
        Draw.round(c, x, Y, SIZE, SIZE, 11, 0xEE202329);
        int icon = hover ? 28 : 26;
        Draw.image(c, "textures/gui/palette.png", center - icon / 2, Y + (SIZE - icon) / 2, icon, icon);
        if (hover) {
            String hint = opened ? "Назад в меню" : "Модели";
            int w = Draw.width(hint) + 14;
            // подсказка слева, справа стоит кнопка друзей
            Draw.round(c, center - SIZE / 2 - 6 - w, Y + 9, w, 16, 7, 0xE015171D);
            Draw.text(c, hint, center - SIZE / 2 + 1 - w, Y + 12, 0xFFFFFFFF);
        }
    }
}
