package dev.ferno.visual;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import java.nio.file.Path;

/** Главное меню FERNO VISUAL с выбором обоев */
public class FernoMenu extends Screen {
    /** Если выбрали обычное меню, до перезапуска игры его не заменяем */
    public static boolean showVanilla;

    private static final String[] FILES = {"fog", "sunset", "night", "ferno"};
    private static final String[] NAMES = {"Туман", "Закат", "Ночь", "FERNO", "Свои"};
    private static final int WHITE = 0xFFFFFFFF, GRAY = 0xFFB9BCC4;

    private boolean palette;

    // интро показывается один раз за запуск игры
    private static final long INTRO = 2800, FADE = 600;
    private static long introStart;
    private static boolean introDone;

    public FernoMenu() {
        super(Text.literal("FERNO VISUAL"));
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    private static Path custom() {
        return FabricLoader.getInstance().getConfigDir().resolve("fernovisual-wallpaper.png");
    }

    private int top() {
        return Math.max(4, height / 2 - 100);
    }

    // кнопки: x, y, ширина, высота
    private int[] button(int k) {
        int x = width / 2 - 100, y = top() + 104;
        if (k < 3) return new int[]{x, y + k * 27, 200, 22};
        return new int[]{x + (k - 3) * 102, y + 81, 98, 22};
    }

    private static boolean inside(double mx, double my, int[] b) {
        return mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3];
    }

    @Override
    public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) {
        // фон рисуем сами в render
    }

    private void wallpaper(DrawContext c) {
        Tex.Sprite own = Config.wallpaper == 4 ? Tex.userImage(custom()) : null;
        // заполняем весь экран, лишнее по краям обрезается
        float ratio = own != null ? own.w() / (float) own.h() : 16f / 9f;
        int w = width, h = Math.round(width / ratio);
        if (h < height) {
            h = height;
            w = Math.round(height * ratio);
        }
        c.fill(0, 0, width, height, 0xFF101218);
        if (own != null) Draw.whole(c, own, (width - w) / 2, (height - h) / 2, w, h, WHITE);
        else Draw.image(c, "textures/wall/" + FILES[Config.wallpaper == 4 ? 0 : Config.wallpaper] + ".png",
                (width - w) / 2, (height - h) / 2, w, h);
    }

    private boolean introBlocks() {
        return !introDone && (introStart == 0 || System.currentTimeMillis() - introStart < INTRO);
    }

    /** Пропустить интро: сразу переходим к плавному исчезновению */
    private void skipIntro() {
        introStart = System.currentTimeMillis() - INTRO;
    }

    private static float smooth(float x) {
        x = Math.max(0, Math.min(1, x));
        return 1 - (1 - x) * (1 - x) * (1 - x);
    }

    private static void fadeText(DrawContext c, String text, int x, int y, int color, float alpha) {
        int a = Math.round(255 * Math.max(0, Math.min(1, alpha)));
        if (a > 8) Draw.center(c, text, x, y, Draw.alpha(color, a));
    }

    /** time: миллисекунды от начала; solid: 1 интро полностью закрывает меню, 0 исчезло */
    private void intro(DrawContext c, long time, float solid) {
        int accent = Config.accent();
        int cx = width / 2, cy = height / 2 - 14;
        c.fill(0, 0, width, height, Draw.alpha(0x090A0E, Math.round(255 * solid)));

        // мягкое свечение за логотипом
        float glow = smooth(time / 900f) * (0.85f + 0.15f * (float) Math.sin(time / 260.0));
        for (int k = 5; k >= 1; k--) {
            int d = 56 + k * 26;
            Draw.circle(c, cx - d / 2, cy - d / 2, d, Draw.alpha(accent, Math.round(11 * glow * solid)));
        }
        // искры летят вверх
        for (int k = 0; k < 26; k++) {
            float life = (time / 1700f + k * 0.137f) % 1f;
            int x = cx + Math.round((float) Math.sin(k * 12.9) * (40 + k * 5));
            int y = cy + 80 - Math.round(life * 150);
            int a = Math.round(170 * (float) Math.sin(Math.PI * life) * solid * glow);
            Draw.circle(c, x, y, 2 + k % 2, Draw.alpha(accent, a));
        }

        float in = smooth(time / 700f);
        int size = Math.round(40 + 36 * in);
        Draw.image(c, "textures/logo.png", cx - size / 2, cy - size / 2, size, size,
                Draw.alpha(0xFFFFFF, Math.round(255 * in * solid)));

        // название появляется по буквам
        String title = "FERNO VISUAL";
        int letters = Math.max(0, Math.min(title.length(), (int) ((time - 500) / 65)));
        c.getMatrices().pushMatrix();
        c.getMatrices().translate((float) cx, cy + 48f);
        c.getMatrices().scale(1.6f, 1.6f);
        fadeText(c, title.substring(0, letters), 0, 0, 0xFFFFFF, solid);
        c.getMatrices().popMatrix();

        float load = Math.max(0, Math.min(1, (time - 300f) / (INTRO - 500)));
        load = load * load * (3 - 2 * load);
        int bw = 150, by = cy + 74;
        Draw.round(c, cx - bw / 2, by, bw, 4, 2, Draw.alpha(0xFFFFFF, Math.round(35 * solid)));
        if (load > 0.03f) {
            Draw.round(c, cx - bw / 2, by, Math.round(bw * load), 4, 2, Draw.alpha(accent, Math.round(255 * solid)));
        }
        fadeText(c, load >= 1 ? "Готово!" : "Загрузка " + Math.round(load * 100) + "%", cx, by + 10, 0xB9BCC4,
                solid * in);
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        // пока игра показывает свою загрузку, интро не начинаем
        if (!introDone && introStart == 0 && client.getOverlay() == null) introStart = System.currentTimeMillis();
        long time = introStart == 0 ? 0 : System.currentTimeMillis() - introStart;
        if (!introDone && time < INTRO) {
            intro(c, time, 1f);
            return;
        }
        menu(c, mouseX, mouseY);
        if (!introDone) {
            float left = 1 - (time - INTRO) / (float) FADE;
            if (left <= 0) {
                introDone = true;
            } else {
                c.createNewRootLayer();
                intro(c, time, left);
            }
        }
    }

    private void menu(DrawContext c, int mouseX, int mouseY) {
        wallpaper(c);
        int y = top();
        Draw.logo(c, width / 2 - 30, y, 60);
        String title = "Welcome you to FERNO VISUAL!";
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(width / 2f, y + 66f);
        c.getMatrices().scale(1.5f, 1.5f);
        Draw.center(c, title, 0, 0, WHITE);
        c.getMatrices().popMatrix();
        Draw.center(c, "How was your day? It's about to get better!", width / 2, y + 84, GRAY);

        String[] labels = {"Multiplayer game", "Singleplayer game", "Обычное меню", "Options", "Exit"};
        for (int k = 0; k < labels.length; k++) {
            int[] b = button(k);
            boolean hover = !palette && inside(mouseX, mouseY, b);
            Draw.round(c, b[0], b[1], b[2], b[3], 7, hover ? 0xC0343842 : 0x9015171D);
            if (hover) c.fill(b[0] + 8, b[1] + b[3] - 1, b[0] + b[2] - 8, b[1] + b[3], Config.accent());
            Draw.center(c, labels[k], b[0] + b[2] / 2, b[1] + 6, WHITE);
            Draw.circle(c, b[0] + b[2] - 13, b[1] + 8, 6, hover ? Config.accent() : 0x80FFFFFF);
        }
        Draw.text(c, "FERNO VISUAL  •  Minecraft 1.21.11", 6, height - 13, 0x90FFFFFF);

        // круглая иконка палитры
        int px = width - 32;
        Draw.circle(c, px, 8, 24, palette ? 0xE0343842 : 0xA015171D);
        Draw.circle(c, px + 5, 13, 14, WHITE);
        int[][] dots = {{8, 15, 0}, {13, 15, 1}, {15, 20, 2}, {8, 20, 3}};
        int[] paint = {0xFFFF5A1F, 0xFF38BDF8, 0xFF4ADE80, 0xFFD946EF};
        for (int[] d : dots) Draw.circle(c, px + d[0] - 1, d[1], 4, paint[d[2]]);

        if (palette) renderPalette(c);
    }

    private int paletteX() {
        return width - 196;
    }

    private void renderPalette(DrawContext c) {
        int x = paletteX(), y = 38;
        Draw.round(c, x, y, 188, 178, 10, 0xEE15171D);
        Draw.text(c, "Обои главного меню", x + 10, y + 8, WHITE);
        for (int k = 0; k < NAMES.length; k++) {
            int tx = x + 10 + (k % 2) * 88, ty = y + 24 + (k / 2) * 50;
            if (k == Config.wallpaper) Draw.round(c, tx - 2, ty - 2, 84, 46, 4, Config.accent());
            if (k < 4) Draw.image(c, "textures/wall/" + FILES[k] + ".png", tx, ty, 80, 42);
            else c.fill(tx, ty, tx + 80, ty + 42, 0xFF2A2D36);
            Draw.text(c, NAMES[k], tx + 4, ty + 30, WHITE);
        }
        Draw.text(c, "Свои: PNG-файл в папке config", x + 10, y + 150, GRAY);
        Draw.text(c, "fernovisual-wallpaper.png", x + 10, y + 162, GRAY);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (introBlocks()) {
            skipIntro();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (introBlocks()) {
            skipIntro();
            return true;
        }
        if (click.button() != 0) return super.mouseClicked(click, doubled);
        double mx = click.x(), my = click.y();
        if (inside(mx, my, new int[]{width - 32, 8, 24, 24})) {
            palette = !palette;
            return true;
        }
        if (palette) {
            int x = paletteX(), y = 38;
            for (int k = 0; k < NAMES.length; k++) {
                if (inside(mx, my, new int[]{x + 10 + (k % 2) * 88, y + 24 + (k / 2) * 50, 80, 42})) {
                    Config.wallpaper = k;
                    if (k == 4) Tex.reloadUser(custom());
                    Config.save();
                    return true;
                }
            }
            if (!inside(mx, my, new int[]{x, y, 188, 178})) palette = false;
            return true;
        }
        for (int k = 0; k < 5; k++) {
            if (!inside(mx, my, button(k))) continue;
            switch (k) {
                case 0 -> client.setScreen(new MultiplayerScreen(this));
                case 1 -> client.setScreen(new SelectWorldScreen(this));
                case 2 -> {
                    showVanilla = true;
                    client.setScreen(new TitleScreen(false));
                }
                case 3 -> client.setScreen(new OptionsScreen(this, client.options));
                default -> client.scheduleStop();
            }
            return true;
        }
        return super.mouseClicked(click, doubled);
    }
}
