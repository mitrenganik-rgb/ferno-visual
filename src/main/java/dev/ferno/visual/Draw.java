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
    public static final Identifier LOGO = Identifier.of("fernovisual", "textures/logo.png");
    private static final Style FONT = Style.EMPTY.withFont(
            new StyleSpriteSource.Font(Identifier.of("fernovisual", "ui")));

    /** Текст нашим шрифтом вместо майнкрафтовского */
    public static MutableText styled(String s) {
        return Text.literal(s).setStyle(FONT);
    }

    public static int width(String s) {
        return MinecraftClient.getInstance().textRenderer.getWidth(styled(s));
    }

    public static void text(DrawContext c, String s, int x, int y, int color) {
        c.drawText(MinecraftClient.getInstance().textRenderer, styled(s), x, y, color, false);
    }

    public static String trim(String s, int max) {
        while (!s.isEmpty() && width(s) > max) s = s.substring(0, s.offsetByCodePoints(s.length(), -1));
        return s;
    }

    /** Тот же цвет с другой прозрачностью (0..255) */
    public static int alpha(int color, int a) {
        return (Math.max(0, Math.min(255, a)) << 24) | (color & 0xFFFFFF);
    }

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
