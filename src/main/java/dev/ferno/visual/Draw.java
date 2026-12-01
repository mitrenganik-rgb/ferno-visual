package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public final class Draw {
    private static final Style FONT = Style.EMPTY.withFont(
            new StyleSpriteSource.Font(Identifier.of("fernovisual", "ui")));

    /** Текст нашим шрифтом вместо майнкрафтовского */
    public static MutableText styled(String s) {
        return Text.literal(s).setStyle(FONT);
    }

    public static int width(String s) {
        return MinecraftClient.getInstance().textRenderer.getWidth(styled(s));
    }

    /** Пока рисуется HUD, всё чуть прозрачнее: подложки сильнее, текст совсем немного */
    private static float panelFade = 1, textFade = 1;

    public static void hudFade(boolean on) {
        panelFade = on ? 0.82f : 1;
        textFade = on ? 0.93f : 1;
    }

    private static int faded(int color, float part) {
        return part == 1 ? color : (Math.round((color >>> 24) * part) << 24) | (color & 0xFFFFFF);
    }

    public static void text(DrawContext c, String s, int x, int y, int color) {
        color = faded(color, textFade);
        c.drawText(MinecraftClient.getInstance().textRenderer, styled(s), x, y, color, false);
    }

    public static void center(DrawContext c, String s, int cx, int y, int color) {
        text(c, s, cx - width(s) / 2, y, color);
    }

    public static String trim(String s, int max) {
        while (!s.isEmpty() && width(s) > max) s = s.substring(0, s.offsetByCodePoints(s.length(), -1));
        return s;
    }

    /** Тот же цвет с другой прозрачностью (0..255) */
    public static int alpha(int color, int a) {
        return (Math.max(0, Math.min(255, a)) << 24) | (color & 0xFFFFFF);
    }

    /** Сколько настоящих пикселей экрана в одной единице интерфейса */
    private static float density(DrawContext c) {
        // длина первого столбца матрицы: масштаб остаётся верным и при повороте
        return MinecraftClient.getInstance().getWindow().getScaleFactor()
                * (float) Math.hypot(c.getMatrices().m00(), c.getMatrices().m01());
    }

    private static void sprite(DrawContext c, Tex.Sprite s, int x, int y, int w, int h,
                               int u, int v, int rw, int rh, int color) {
        c.drawTexture(RenderPipelines.GUI_TEXTURED, s.id(), x, y, (float) u, (float) v, w, h, rw, rh, s.w(), s.h(), color);
    }

    /** Прямоугольник с гладкими скруглёнными углами */
    public static void round(DrawContext c, int x, int y, int w, int h, int r, int color) {
        color = faded(color, panelFade);
        r = Math.min(r, Math.min(w, h) / 2);
        if (r <= 0) {
            c.fill(x, y, x + w, y + h, color);
            return;
        }
        int half = Math.max(2, Math.min(256, Math.round(r * density(c))));
        Tex.Sprite s = Tex.circle(half * 2);
        sprite(c, s, x, y, r, r, 0, 0, half, half, color);
        sprite(c, s, x + w - r, y, r, r, half, 0, half, half, color);
        sprite(c, s, x, y + h - r, r, r, 0, half, half, half, color);
        sprite(c, s, x + w - r, y + h - r, r, r, half, half, half, half, color);
        if (w > 2 * r) {
            c.fill(x + r, y, x + w - r, y + r, color);
            c.fill(x + r, y + h - r, x + w - r, y + h, color);
        }
        if (h > 2 * r) c.fill(x, y + r, x + w, y + h - r, color);
    }

    /** Гладкий круг диаметром d */
    public static void circle(DrawContext c, int x, int y, int d, int color) {
        color = faded(color, panelFade);
        int px = Math.max(2, Math.min(512, Math.round(d * density(c))));
        sprite(c, Tex.circle(px), x, y, d, d, 0, 0, px, px, color);
    }

    /** Картинка из мода, растянутая в прямоугольник без лесенок */
    public static void image(DrawContext c, String path, int x, int y, int w, int h) {
        float k = density(c);
        Tex.Sprite s = Tex.image(path, Math.max(1, Math.min(4096, Math.round(w * k))),
                Math.max(1, Math.min(4096, Math.round(h * k))));
        if (s != null) sprite(c, s, x, y, w, h, 0, 0, s.w(), s.h(), 0xFFFFFFFF);
    }

    /** То же самое, но с прозрачностью или оттенком */
    public static void image(DrawContext c, String path, int x, int y, int w, int h, int color) {
        float k = density(c);
        Tex.Sprite s = Tex.image(path, Math.max(1, Math.min(4096, Math.round(w * k))),
                Math.max(1, Math.min(4096, Math.round(h * k))));
        if (s != null) sprite(c, s, x, y, w, h, 0, 0, s.w(), s.h(), color);
    }

    /** Смешивает два цвета: part = 0 даёт первый, 1 второй. Результат без прозрачности */
    public static int mix(int first, int second, float part) {
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = first >> shift & 255, b = second >> shift & 255;
            result |= Math.round(a + (b - a) * part) << shift;
        }
        return result;
    }

    public static void whole(DrawContext c, Tex.Sprite s, int x, int y, int w, int h, int color) {
        sprite(c, s, x, y, w, h, 0, 0, s.w(), s.h(), color);
    }

    public static void polygon(DrawContext c, String name, float[][] pts, int x, int y, int w, int h, int color) {
        float k = density(c);
        Tex.Sprite s = Tex.polygon(name, pts, Math.max(1, Math.min(512, Math.round(w * k))),
                Math.max(1, Math.min(512, Math.round(h * k))));
        whole(c, s, x, y, w, h, color);
    }

    public static void logo(DrawContext c, int x, int y, int size) {
        image(c, "textures/logo.png", x, y, size, size);
    }

    /** Переключатель-таблетка 23x13 */
    public static void pill(DrawContext c, int x, int y, boolean on) {
        round(c, x, y, 23, 13, 6, on ? Config.accent() : 0x90000000);
        circle(c, on ? x + 12 : x + 2, y + 2, 9, on ? 0xFFFFFFFF : 0xFF8C8F98);
    }

    // Мышь читаем напрямую через GLFW: окно игры является текущим в потоке отрисовки
    public static boolean mouseDown() {
        return GLFW.glfwGetMouseButton(GLFW.glfwGetCurrentContext(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
    }

    /** Позиция мыши в координатах интерфейса */
    public static int[] mouse(DrawContext c) {
        long window = GLFW.glfwGetCurrentContext();
        double[] x = new double[1], y = new double[1];
        int[] w = new int[1], h = new int[1];
        GLFW.glfwGetCursorPos(window, x, y);
        GLFW.glfwGetWindowSize(window, w, h);
        return new int[]{
                (int) (x[0] * c.getScaledWindowWidth() / Math.max(1, w[0])),
                (int) (y[0] * c.getScaledWindowHeight() / Math.max(1, h[0]))};
    }
}
