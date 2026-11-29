package dev.ferno.visual;

import net.minecraft.client.gui.DrawContext;

/** Уведомление в watermark: какую функцию только что включили или выключили */
public final class Toasts {
    private static final long SHOW = 2200, MORPH = 220;
    private static final int WHITE = 0xFFFFFFFF;

    private static boolean[] last;
    private static Config.Module module;
    private static boolean turnedOn;
    private static long start;
    /** Пока одна плашка на экране, следующая появляется без повторного раскрытия */
    private static boolean chained;

    /** Каждый кадр сравниваем с прошлым: так ловится и меню, и bind, и крестик, и авто-выключение */
    public static void update() {
        Config.Module[] all = Config.Module.values();
        if (last == null) {
            last = new boolean[all.length];
            for (Config.Module m : all) last[m.ordinal()] = m.enabled;
            return;
        }
        for (Config.Module m : all) {
            if (last[m.ordinal()] == m.enabled) continue;
            last[m.ordinal()] = m.enabled;
            // эти включаются сами, когда открываешь их настройки
            if (m == Config.Module.AUTOSWAP) continue;
            long now = System.currentTimeMillis();
            chained = module != null && now - start < SHOW - MORPH;
            module = m;
            turnedOn = m.enabled;
            start = now;
        }
    }

    public static boolean showing() {
        return module != null && System.currentTimeMillis() - start < SHOW;
    }

    public static Config.Module current() {
        return module;
    }

    /** 0 это обычный watermark, 1 это полностью раскрытое уведомление */
    public static float open() {
        long passed = System.currentTimeMillis() - start;
        float in = chained ? 1 : Math.min(1f, passed / (float) MORPH);
        float out = Math.min(1f, Math.max(0f, (SHOW - passed) / (float) MORPH));
        float t = Math.min(in, out);
        return t * t * (3 - 2 * t);
    }

    private static String status() {
        if (!turnedOn) return "Выключен";
        return module.blockedReason() == null ? "Включен" : "Здесь не работает";
    }

    public static int width() {
        return 9 + 23 + 8 + Draw.width(module.title) + 9 + Draw.width(status()) + 14 + 5;
    }

    /** Переключатель, название и капсула со статусом. alpha от 0 до 1 */
    public static void content(DrawContext c, int x, int y, float alpha) {
        int a = (int) (255 * alpha);
        if (a < 8) return;
        boolean works = turnedOn && module.blockedReason() == null;
        int accent = !turnedOn ? 0xFF8C8F98 : works ? Config.accent() : 0xFFFFA33D;

        // ручка переключателя переезжает на новое место
        float slide = Math.min(1f, (System.currentTimeMillis() - start) / 280f);
        slide = slide * slide * (3 - 2 * slide);
        float knob = turnedOn ? slide : 1 - slide;
        int sx = x + 9, sy = y + 5;
        Draw.round(c, sx, sy, 23, 13, 6, turnedOn ? Draw.alpha(accent, a) : Draw.alpha(0x000000, a * 140 / 255));
        Draw.circle(c, sx + 2 + Math.round(10 * knob), sy + 2, 9,
                Draw.alpha(turnedOn ? 0xFFFFFF : 0x8C8F98, a));

        int tx = sx + 23 + 8;
        // два прохода со сдвигом дают жирное название
        Draw.text(c, module.title, tx, y + 7, Draw.alpha(WHITE, a));
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(0.45f, 0f);
        Draw.text(c, module.title, tx, y + 7, Draw.alpha(WHITE, a));
        c.getMatrices().popMatrix();

        int cx = tx + Draw.width(module.title) + 9;
        int cw = Draw.width(status()) + 14;
        Draw.round(c, cx, y + 4, cw, 16, 8, Draw.alpha(accent, a * (turnedOn ? 62 : 38) / 255));
        int textColor = turnedOn ? Draw.mix(accent, 0xFFFFFF, 0.35f) : 0xA9ACB6;
        Draw.text(c, status(), cx + 7, y + 7, Draw.alpha(textColor, a));
    }
}
