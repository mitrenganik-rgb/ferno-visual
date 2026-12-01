package dev.ferno.visual;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.world.level.storage.LevelSummary;
import org.lwjgl.glfw.GLFW;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Главное меню: приветствие, экран блокировки с часами, круглые кнопки и список миров.
 * Всё нарисовано на «листе» высотой 360, поэтому выглядит одинаково при любом размере интерфейса.
 */
public class FernoMenu extends Screen {
    /** Если выбрали обычное меню, до перезапуска игры его не заменяем */
    public static boolean showVanilla;

    private enum Page { HELLO, LOCK, HOME, WORLDS }

    private static final String[] FILES = {"lake", "snowman", "fog", "sunset", "night", "ferno"};
    private static final String[] NAMES = {"Озеро", "Снеговик", "Туман", "Закат", "Ночь", "FERNO", "Свои"};
    public static final int OWN = 6;
    private static final String[] ICONS = {"single", "multi", "account", "settings", "clock", "quit"};
    private static final String[] LABELS = {"Одиночная", "Сетевая игра", "Аккаунт", "Настройки", "Часы", "Выход"};
    private static final String[] CLOCK_FONTS = {"Обычный", "Тонкий", "Круглый", "Книжный", "Моно"};
    private static final int PANEL_Y = 214, PANEL_W = 190, PANEL_H = 124;
    private boolean clockPanel;
    private int dragging;
    private static final int WHITE = 0xFFFFFF, SOFT = 0xC9CCD6;
    private static final long MOVE = 420;
    private static final int CARD_W = 82, CARD_H = 54, STEP_X = 98, STEP_Y = 84, CARDS_TOP = 78;

    // приветствие и блокировка бывают один раз за запуск игры
    private static boolean greeted, unlocked;

    private Page page = unlocked ? Page.HOME : greeted ? Page.LOCK : Page.HELLO;
    private long since;
    private Worlds worlds;
    private String search = "";
    private int scroll;
    private boolean palette, account;
    private final float[] grow = new float[ICONS.length];
    private long lastFrame;

    // размер «листа» и сколько пикселей интерфейса в одной его единице
    private float k = 1;
    private int w = 640;
    private static final int H = 360;

    public FernoMenu() {
        super(Text.literal("FERNO VISUAL"));
    }

    @Override
    protected void init() {
        k = height / (float) H;
        w = Math.round(width / k);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) {
        // фон рисуем сами в render
    }

    private static Path custom() {
        return FabricLoader.getInstance().getConfigDir().resolve("fernovisual-wallpaper.png");
    }

    private void go(Page next) {
        page = next;
        since = System.currentTimeMillis();
        palette = false;
        account = false;
        clockPanel = false;
        if (next == Page.LOCK) greeted = true;
        if (next == Page.HOME) {
            greeted = true;
            unlocked = true;
        }
        if (next == Page.WORLDS) {
            worlds = new Worlds(client);
            search = "";
            scroll = 0;
        }
    }

    private static float ease(float x) {
        x = Math.max(0, Math.min(1, x));
        return 1 - (1 - x) * (1 - x) * (1 - x);
    }

    private static int color(int rgb, float alpha) {
        return Draw.alpha(rgb, Math.round(255 * Math.max(0, Math.min(1, alpha))));
    }

    private static boolean inside(double mx, double my, double x, double y, double bw, double bh) {
        return mx >= x && mx < x + bw && my >= y && my < y + bh;
    }

    // ───── рисование ─────

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        // пока игра показывает свою загрузку, приветствие не начинаем
        if (since == 0) {
            if (page == Page.HELLO && client.getOverlay() != null) {
                wallpaper(c);
                return;
            }
            since = System.currentTimeMillis();
        }
        long now = System.currentTimeMillis();
        long time = now - since;
        float frame = Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        wallpaper(c);
        double mx = mouseX / k, my = mouseY / k;
        c.getMatrices().pushMatrix();
        c.getMatrices().scale(k, k);
        particles(c, now);
        switch (page) {
            case HELLO -> hello(c, time);
            case LOCK -> lock(c, time);
            case HOME -> home(c, time, mx, my, frame);
            case WORLDS -> worldList(c, time, mx, my);
        }
        if (page == Page.HOME) corners(c, mx, my);
        c.getMatrices().popMatrix();
    }

    private void wallpaper(DrawContext c) {
        Tex.Sprite own = Config.wallpaper == OWN ? Tex.userImage(custom()) : null;
        // заполняем весь экран, лишнее по краям обрезается
        float ratio = own != null ? own.w() / (float) own.h() : 16f / 9f;
        int pw = width, ph = Math.round(width / ratio);
        if (ph < height) {
            ph = height;
            pw = Math.round(height * ratio);
        }
        c.fill(0, 0, width, height, 0xFF101218);
        if (own != null) Draw.whole(c, own, (width - pw) / 2, (height - ph) / 2, pw, ph, 0xFFFFFFFF);
        else Draw.image(c, "textures/wall/" + FILES[Config.wallpaper >= OWN ? 0 : Config.wallpaper] + ".png",
                (width - pw) / 2, (height - ph) / 2, pw, ph);
    }

    /** Редкие медленные пылинки. Их всего 24, на FPS не влияют */
    private void particles(DrawContext c, long now) {
        for (int i = 0; i < 24; i++) {
            double life = (now / (9000.0 + i % 5 * 1700) + i * 0.381) % 1.0;
            int x = (int) ((i * 97.3 + Math.sin(now / 2600.0 + i) * 14) % w);
            int y = (int) (H - life * (H + 20));
            c.getMatrices().pushMatrix();
            c.getMatrices().translate((float) x, (float) y);
            Draw.circle(c, 0, 0, 1 + i % 2, color(WHITE, (float) (0.5 * Math.sin(Math.PI * life))));
            c.getMatrices().popMatrix();
        }
    }

    /** «Здравствуйте, ник»: буквы проявляются слева направо и ждут нажатия */
    private void hello(DrawContext c, long time) {
        String text = "Здравствуйте, " + client.getSession().getUsername();
        float size = Math.min(0.55f, (w - 40) / Math.max(1f, MenuText.width(text, 1)));
        float x = w / 2f - MenuText.width(text, size) / 2;
        float reveal = (time - 150) / 950f * (text.length() + 6);
        float rise = 5 * (1 - ease(time / 700f));
        for (int i = 0; i < text.length(); i++) {
            float shown = Math.max(0, Math.min(1, (reveal - i) / 6f));
            MenuText.large(c, text.substring(i, i + 1), x + MenuText.width(text.substring(0, i), size),
                    H * 0.47f + rise, size, color(WHITE, shown));
        }
        float hint = ease((time - 1200) / 500f);
        float breathe = 0.7f + 0.3f * (float) Math.sin(System.currentTimeMillis() / 520.0);
        MenuText.small(c, "Нажмите, чтобы продолжить", w / 2f, 334, 0.85f, color(WHITE, hint * breathe));
    }

    private static String date() {
        String s = LocalDateTime.now().format(
                DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag("ru")));
        return s.substring(0, 1).toUpperCase(Locale.forLanguageTag("ru")) + s.substring(1);
    }

    private static String clock() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
    }

    private static String modVersion() {
        return FabricLoader.getInstance().getModContainer("fernovisual")
                .map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?");
    }

    /** Дата и часы. part: 0 на экране блокировки по центру, 1 уехали наверх */
    private void time(DrawContext c, float part, float alpha) {
        float cx = w / 2f;
        float dateY = 139 + (24 - 139) * part;
        float clockY = 168 + (52 - 168) * part;
        float custom = Config.clockSize / 100f;
        float size = (0.95f + (0.82f - 0.95f) * part) * custom;
        // большие часы растут вниз, чтобы не наехать на дату
        clockY += 13 * (custom - 1);
        int tint = Config.CLOCK_COLORS[Config.clockColor];
        float seen = alpha * Config.clockAlpha / 100f;
        // у тёмных часов тень светлая
        int shadow = Config.clockColor == 1 ? WHITE : 0x000000;
        MenuText.small(c, date(), cx + 0.6f, dateY + 0.7f, 1.0f - 0.1f * part, color(shadow, seen * 0.4f));
        MenuText.small(c, date(), cx, dateY, 1.0f - 0.1f * part, color(tint, seen));
        // лёгкая тень, чтобы часы читались на светлых обоях
        String font = "clock" + Config.clockFont;
        MenuText.largeCenter(c, font, clock(), cx + 0.8f, clockY + 1f, size, color(shadow, seen * 0.25f));
        MenuText.largeCenter(c, font, clock(), cx, clockY, size, color(tint, seen));
    }

    private void lock(DrawContext c, long time) {
        float in = ease(time / 450f);
        time(c, 0, in);
        float cx = w / 2f;
        String name = "FERNO VISUAL";
        int nameWidth = Draw.width(name) + 13;
        Draw.image(c, "textures/logo.png", Math.round(cx - nameWidth / 2f), 187, 10, 10, color(WHITE, in));
        MenuText.small(c, name, cx + 6.5f, 188, 1, color(WHITE, in));
        MenuText.small(c, "v" + modVersion() + "  •  1.21.11", cx, 200, 0.75f, color(SOFT, in * 0.85f));

        float breathe = 0.7f + 0.3f * (float) Math.sin(System.currentTimeMillis() / 520.0);
        MenuText.small(c, "Нажмите, чтобы разблокировать", cx, 334, 0.85f, color(WHITE, in * breathe));
        Draw.round(c, Math.round(cx) - 38, 348, 76, 3, 1, color(WHITE, in * 0.65f));
    }

    private int buttonX(int i) {
        return w / 2 - 95 + i * 38;
    }

    private void home(DrawContext c, long time, double mx, double my, float frame) {
        float part = ease(time / (float) MOVE);
        // размытый след, пока часы едут наверх
        if (part < 0.98f) {
            time(c, Math.max(0, part - 0.12f), 0.18f * (1 - part));
            time(c, Math.max(0, part - 0.06f), 0.30f * (1 - part));
        }
        time(c, part, 1);

        for (int i = 0; i < ICONS.length; i++) {
            float pop = ease((time - 90 - i * 45) / 300f);
            if (pop <= 0) continue;
            boolean hover = !palette && !account && !clockPanel && inside(mx, my, buttonX(i) - 15, 162, 30, 30);
            grow[i] += ((hover ? 1 : 0) - grow[i]) * Math.min(1, frame * 14);
            c.getMatrices().pushMatrix();
            c.getMatrices().translate((float) buttonX(i), 177f + 9 * (1 - pop));
            float s = (0.55f + 0.45f * pop) * (1 + 0.14f * grow[i]);
            c.getMatrices().scale(s, s);
            Draw.circle(c, -13, -13, 26, color(0x10131C, pop * (0.34f + 0.2f * grow[i])));
            Draw.circle(c, -12, -12, 24, color(WHITE, pop * (0.06f + 0.14f * grow[i])));
            Draw.image(c, "textures/gui/menu/" + ICONS[i] + ".png", -6, -6, 12, 12, color(0xEAF4FF, pop));
            c.getMatrices().popMatrix();
            MenuText.small(c, LABELS[i], buttonX(i), 195 + 3 * (1 - grow[i]), 0.78f, color(WHITE, grow[i]));
        }

        Draw.round(c, w / 2 - 38, 350, 76, 3, 1, color(WHITE, 0.9f));
        if (clockPanel) clockPanel(c, mx, my);
    }

    // ───── настройка часов ─────

    private int panelX() {
        return w / 2 - PANEL_W / 2;
    }

    private void clockPanel(DrawContext c, double mx, double my) {
        if (dragging != 0 && !Draw.mouseDown()) {
            dragging = 0;
            Config.save();
        }
        if (dragging != 0) slide(mx);
        int x = panelX(), y = PANEL_Y;
        Draw.round(c, x, y, PANEL_W, PANEL_H, 12, 0xE015171D);
        Draw.text(c, "Часы", x + 10, y + 7, 0xFFFFFFFF);
        for (int i = 0; i < CLOCK_FONTS.length; i++) {
            int bx = x + 10 + i * 34;
            Draw.round(c, bx, y + 20, 32, 24, 6, i == Config.clockFont ? Draw.alpha(Config.accent(), 220) : 0x22FFFFFF);
            MenuText.largeCenter(c, "clock" + i, "12", bx + 16, y + 29, 0.34f, 0xFFFFFFFF);
            MenuText.small(c, CLOCK_FONTS[i], bx + 16, y + 36, 0.55f, 0xFFD0D3DC);
        }
        slider(c, x, y + 50, "Прозрачность", Config.clockAlpha, 20, 100);
        slider(c, x, y + 68, "Размер", Config.clockSize, 60, 150);
        Draw.text(c, "Цвет", x + 10, y + 88, 0xFFD0D3DC);
        for (int i = 0; i < Config.CLOCK_COLORS.length; i++) {
            int cx = x + 10 + i * 17, cy = y + 102;
            if (i == Config.clockColor) Draw.circle(c, cx - 2, cy - 2, 17, Draw.alpha(Config.accent(), 255));
            Draw.circle(c, cx, cy, 13, 0xFF000000 | Config.CLOCK_COLORS[i]);
        }
    }

    private void slider(DrawContext c, int x, int y, String name, int value, int min, int max) {
        Draw.text(c, name, x + 10, y + 1, 0xFFD0D3DC);
        Draw.round(c, x + 84, y + 4, 70, 4, 2, 0x40FFFFFF);
        int filled = Math.round(70f * (value - min) / (max - min));
        if (filled > 0) Draw.round(c, x + 84, y + 4, filled, 4, 2, Draw.alpha(Config.accent(), 255));
        Draw.circle(c, x + 80 + filled, y + 2, 8, 0xFFFFFFFF);
        Draw.text(c, value + "%", x + 160, y + 1, 0xFFFFFFFF);
    }

    private void slide(double mx) {
        double part = Math.max(0, Math.min(1, (mx - panelX() - 84) / 70));
        if (dragging == 1) Config.clockAlpha = 20 + (int) Math.round(part * 80);
        else Config.clockSize = 60 + (int) Math.round(part * 90);
    }

    private void clickClockPanel(double mx, double my) {
        int x = panelX(), y = PANEL_Y;
        if (!inside(mx, my, x, y, PANEL_W, PANEL_H)) {
            clockPanel = false;
            return;
        }
        for (int i = 0; i < CLOCK_FONTS.length; i++) {
            if (inside(mx, my, x + 10 + i * 34, y + 20, 32, 24)) Config.clockFont = i;
        }
        if (inside(mx, my, x + 78, y + 49, 82, 14)) dragging = 1;
        if (inside(mx, my, x + 78, y + 67, 82, 14)) dragging = 2;
        if (dragging != 0) slide(mx);
        for (int i = 0; i < Config.CLOCK_COLORS.length; i++) {
            if (inside(mx, my, x + 9 + i * 17, y + 100, 16, 17)) Config.clockColor = i;
        }
        Config.save();
    }

    // ───── уголки: обои, обычное меню, окно аккаунта ─────

    private void corners(DrawContext c, double mx, double my) {
        boolean vanilla = inside(mx, my, 6, H - 18, 74, 13);
        MenuText.small(c, "Обычное меню", 43, H - 15, 0.75f, color(WHITE, vanilla ? 1 : 0.55f));
        boolean walls = palette || inside(mx, my, w - 56, H - 18, 50, 13);
        MenuText.small(c, "Обои", w - 30, H - 15, 0.75f, color(WHITE, walls ? 1 : 0.55f));

        if (palette) {
            int x = w - 196, y = H - 24 - paletteHeight();
            Draw.round(c, x, y, 188, paletteHeight(), 10, 0xEE15171D);
            Draw.text(c, "Обои главного меню", x + 10, y + 8, 0xFFFFFFFF);
            for (int i = 0; i < NAMES.length; i++) {
                int tx = x + 10 + (i % 2) * 88, ty = y + 24 + (i / 2) * 50;
                if (i == Config.wallpaper) Draw.round(c, tx - 2, ty - 2, 84, 46, 4, Config.accent());
                if (i < OWN) Draw.image(c, "textures/wall/" + FILES[i] + ".png", tx, ty, 80, 42);
                else c.fill(tx, ty, tx + 80, ty + 42, 0xFF2A2D36);
                Draw.text(c, NAMES[i], tx + 4, ty + 30, 0xFFFFFFFF);
            }
            MenuText.small(c, "Свои: config/fernovisual-wallpaper.png", x + 94, y + paletteHeight() - 14,
                    0.75f, 0xFFB9BCC4);
        }
        if (account) {
            int x = w / 2 - 80;
            Draw.round(c, x, 214, 160, 52, 12, 0xD015171D);
            MenuText.small(c, Draw.trim(client.getSession().getUsername(), 148), w / 2f, 224, 1.2f, 0xFFFFFFFF);
            MenuText.small(c, "FERNO VISUAL v" + modVersion(), w / 2f, 244, 0.8f, 0xFFB9BCC4);
        }
    }

    private int paletteHeight() {
        return 24 + (NAMES.length + 1) / 2 * 50 + 18;
    }

    // ───── список миров ─────

    private List<LevelSummary> found() {
        List<LevelSummary> all = worlds.list();
        if (all == null) return null;
        List<LevelSummary> result = new ArrayList<>();
        String q = search.toLowerCase(Locale.ROOT);
        for (LevelSummary world : all) {
            if (world.getDisplayName().toLowerCase(Locale.ROOT).contains(q)) result.add(world);
        }
        return result;
    }

    private int columns() {
        return Math.max(1, (w - 20) / STEP_X);
    }

    private int cardX(int i) {
        int row = columns() * STEP_X;
        return (w - row) / 2 + (i % columns()) * STEP_X + (STEP_X - CARD_W) / 2;
    }

    private int cardY(int i) {
        return CARDS_TOP + (i / columns()) * STEP_Y - scroll;
    }

    private int maxScroll() {
        List<LevelSummary> list = found();
        if (list == null) return 0;
        int rows = (list.size() + columns()) / columns();
        return Math.max(0, rows * STEP_Y - (H - CARDS_TOP - 26));
    }

    private void worldList(DrawContext c, long time, double mx, double my) {
        float in = ease(time / 320f);
        c.fill(0, 0, w + 2, H, color(0x0A0710, 0.52f * in));
        float cx = w / 2f;
        MenuText.largeCenter(c, "Одиночная игра", cx, 28, 0.44f, color(WHITE, in));
        MenuText.small(c, "ПКМ по миру: изменить или удалить", cx, 40, 0.75f, color(SOFT, in * 0.8f));
        Draw.round(c, w / 2 - 80, 51, 160, 15, 5, color(WHITE, in * 0.14f));
        boolean blink = System.currentTimeMillis() / 500 % 2 == 0;
        String shown = search.isEmpty() ? "Поиск..." : Draw.trim(search, 150) + (blink ? "|" : "");
        Draw.text(c, shown, w / 2 - 74, 54, color(search.isEmpty() ? SOFT : WHITE, Math.max(0.05f, in * 0.8f)));

        List<LevelSummary> list = found();
        if (list == null) {
            MenuText.small(c, worlds.failed ? "Не получилось прочитать миры. Нажми «Обычный список»"
                    : "Загружаю миры...", cx, 150, 1, color(WHITE, in));
        } else {
            scroll = Math.min(scroll, maxScroll());
            c.enableScissor(0, 70, w, H - 22);
            for (int i = 0; i <= list.size(); i++) {
                int x = cardX(i), y = cardY(i) + Math.round(14 * (1 - ease((time - Math.min(i, 8) * 40) / 320f)));
                if (y > H || y + STEP_Y < 70) continue;
                boolean hover = my >= 70 && my < H - 22 && inside(mx, my, x, cardY(i), CARD_W, CARD_H);
                card(c, x, y, i == list.size() ? null : list.get(i), hover, in);
            }
            c.disableScissor();
        }
        boolean back = inside(mx, my, 6, H - 18, 50, 13);
        MenuText.small(c, "‹ Назад", 30, H - 15, 0.8f, color(WHITE, back ? 1 : 0.65f));
        boolean old = inside(mx, my, w - 96, H - 18, 90, 13);
        MenuText.small(c, "Обычный список", w - 50, H - 15, 0.8f, color(WHITE, old ? 1 : 0.55f));
    }

    /** Карточка мира. world == null это кнопка «Новый мир» */
    private void card(DrawContext c, int x, int y, LevelSummary world, boolean hover, float in) {
        if (hover) {
            x -= 1;
            y -= 2;
        }
        int bw = CARD_W + (hover ? 2 : 0), bh = CARD_H + (hover ? 1 : 0);
        Draw.round(c, x - 1, y - 1, bw + 2, bh + 2, 15, color(WHITE, in * (hover ? 0.75f : 0.22f)));
        if (world == null) {
            Draw.round(c, x, y, bw, bh, 14, color(0x4A3B55, in * 0.62f));
            Draw.round(c, x + bw / 2 - 8, y + bh / 2 - 7, 16, 14, 4, color(0xDCEBFF, in * 0.9f));
            c.fill(x + bw / 2 - 4, y + bh / 2 - 1, x + bw / 2 + 4, y + bh / 2 + 1, color(0x394255, in));
            c.fill(x + bw / 2 - 1, y + bh / 2 - 4, x + bw / 2 + 1, y + bh / 2 + 4, color(0x394255, in));
            MenuText.small(c, "Новый мир", x + bw / 2f, y + bh + 6, 0.85f, color(WHITE, in));
            return;
        }
        Tex.Sprite icon = Tex.card(world.getIconPath(), CARD_W * 4, CARD_H * 4, 14 * 4);
        if (icon != null) Draw.whole(c, icon, x, y, bw, bh, color(WHITE, in));
        else {
            Draw.round(c, x, y, bw, bh, 14, color(0x2C3A4F, in * 0.9f));
            Draw.image(c, "textures/logo.png", x + bw / 2 - 12, y + bh / 2 - 12, 24, 24, color(WHITE, in * 0.7f));
        }
        MenuText.small(c, Draw.trim(world.getDisplayName(), 100), x + bw / 2f, y + bh + 6, 0.85f, color(WHITE, in));
        MenuText.small(c, mode(world), x + bw / 2f, y + bh + 16, 0.65f, color(SOFT, in * 0.8f));
    }

    private static String mode(LevelSummary world) {
        if (world.isHardcore()) return "Хардкор";
        return switch (world.getGameMode().getId()) {
            case "creative" -> "Творческий режим";
            case "adventure" -> "Режим приключения";
            case "spectator" -> "Режим наблюдателя";
            default -> "Режим выживания";
        };
    }

    // ───── мышь и клавиатура ─────

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (since == 0) return true;
        double mx = click.x() / k, my = click.y() / k;
        switch (page) {
            case HELLO -> go(Page.LOCK);
            case LOCK -> go(Page.HOME);
            case HOME -> {
                if (click.button() == 0) clickHome(mx, my);
            }
            case WORLDS -> clickWorlds(mx, my, click.button());
        }
        return true;
    }

    private void clickHome(double mx, double my) {
        if (clockPanel) {
            clickClockPanel(mx, my);
            return;
        }
        if (inside(mx, my, w - 56, H - 18, 50, 13)) {
            palette = !palette;
            account = false;
            return;
        }
        if (palette) {
            int x = w - 196, y = H - 24 - paletteHeight();
            for (int i = 0; i < NAMES.length; i++) {
                if (inside(mx, my, x + 10 + (i % 2) * 88, y + 24 + (i / 2) * 50, 80, 42)) {
                    Config.wallpaper = i;
                    if (i == OWN) Tex.reloadUser(custom());
                    Config.save();
                    return;
                }
            }
            if (!inside(mx, my, x, y, 188, paletteHeight())) palette = false;
            return;
        }
        if (account) {
            account = false;
            return;
        }
        if (inside(mx, my, 6, H - 18, 74, 13)) {
            showVanilla = true;
            client.setScreen(new TitleScreen(false));
            return;
        }
        for (int i = 0; i < ICONS.length; i++) {
            if (!inside(mx, my, buttonX(i) - 15, 162, 30, 30)) continue;
            switch (i) {
                case 0 -> go(Page.WORLDS);
                case 1 -> client.setScreen(new MultiplayerScreen(this));
                case 2 -> account = true;
                case 3 -> client.setScreen(new OptionsScreen(this, client.options));
                case 4 -> clockPanel = true;
                default -> client.scheduleStop();
            }
            return;
        }
    }

    private void clickWorlds(double mx, double my, int button) {
        if (inside(mx, my, 6, H - 18, 50, 13)) {
            go(Page.HOME);
            return;
        }
        if (inside(mx, my, w - 96, H - 18, 90, 13)) {
            client.setScreen(new SelectWorldScreen(this));
            return;
        }
        List<LevelSummary> list = found();
        if (list == null || my < 70 || my >= H - 22) return;
        for (int i = 0; i <= list.size(); i++) {
            if (!inside(mx, my, cardX(i), cardY(i), CARD_W, CARD_H)) continue;
            if (i == list.size()) {
                if (button == 0) CreateWorldScreen.show(client, () -> client.setScreen(this));
                return;
            }
            LevelSummary world = list.get(i);
            // изменить, удалить и непростые миры: обычным окном игры, так надёжнее
            if (button != 0 || !world.isSelectable()) client.setScreen(new SelectWorldScreen(this));
            else client.createIntegratedServerLoader().start(world.getName(), () -> client.setScreen(this));
            return;
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (page == Page.WORLDS) scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) (vertical * 24)));
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        int code = input.codepoint();
        if (page == Page.WORLDS && code >= 32 && code != 127 && search.length() < 32) {
            search += Character.toString(code);
            scroll = 0;
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (page == Page.HELLO) go(Page.LOCK);
        else if (page == Page.LOCK) go(Page.HOME);
        else if (page == Page.WORLDS) {
            if (key == GLFW.GLFW_KEY_ESCAPE) go(Page.HOME);
            else if (key == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
                search = search.substring(0, search.offsetByCodePoints(search.length(), -1));
                scroll = 0;
            }
        } else if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (palette || account || clockPanel) {
                palette = false;
                account = false;
                clockPanel = false;
            } else {
                go(Page.LOCK);
            }
        } else {
            return super.keyPressed(input);
        }
        return true;
    }
}
