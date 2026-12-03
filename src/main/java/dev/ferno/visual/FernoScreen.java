package dev.ferno.visual;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Стеклянное меню: панель слева, переключатели в две колонки */
public class FernoScreen extends Screen {
    private static final int W = 430, H = 270, SIDE = 112;
    private static final int WHITE = 0xFFFFFFFF, GRAY = 0xFFAAADB5, DIM = 0xFF8C8F98;
    private static final int SETTINGS_HEIGHT = 276;
    private static final int PANEL_W = 164, PANEL_GAP = 6;
    private static Config.Tab tab = Config.Tab.VISUAL;

    private String search = "";
    private final ConfigTab configs = new ConfigTab();
    /** Когда меню открыли: первые доли секунды оно плавно выезжает */
    private final long born = System.currentTimeMillis();
    private boolean searchFocused;
    private int scroll;
    private float scale = 1;
    private int left, top;
    private int slider = -1;      // какой ползунок тянем
    private int pendingScale;     // размер меню применяется, когда отпустишь ползунок
    private int barDragging;      // тянем полосу прокрутки: 1 список, 2 панель справа
    private int barGrab;          // за какое место ползунка взялись
    private boolean profileOpen;
    private long profileSince;

    // панель настроек функции справа
    private Config.Module opened;
    private int panelScroll;
    private Setting dragging;
    private Setting keyCapture;
    private boolean binding;       // ждём клавишу для bind
    private boolean menuCapture;   // ждём новую клавишу открытия меню
    private int pendingBind;       // выбрана, ждём Enter

    public FernoScreen() {
        super(Text.literal("FERNO VISUAL"));
    }

    @Override
    protected void init() {
        layout();
    }

    private void layout() {
        int total = W + (opened == null ? 0 : PANEL_GAP + PANEL_W);
        float fit = Math.min((width - 8) / (float) total, (height - 8) / (float) (H + ModelsButton.SPACE));
        scale = Math.max(0.4f, Math.min(Config.menuScale / 100f, fit));
        left = Math.round((width - total * scale) / 2);
        // меню чуть ниже середины: сверху кнопка моделей
        top = Math.round((height - (H - ModelsButton.SPACE) * scale) / 2);
        pendingScale = Config.menuScale;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    // перевод координат экрана в координаты меню
    private double localX(double x) {
        return (x - left) / scale;
    }

    private double localY(double y) {
        return (y - top) / scale;
    }

    private List<Config.Module> visible() {
        List<Config.Module> list = new ArrayList<>();
        String q = search.toLowerCase(Locale.ROOT);
        for (Config.Module m : Config.Module.values()) {
            boolean inTab = !q.isEmpty() || m.tab == tab;
            if (inTab && m.title.toLowerCase(Locale.ROOT).contains(q)) list.add(m);
        }
        return list;
    }

    private boolean settingsOpen() {
        return tab == Config.Tab.SETTINGS && search.isEmpty();
    }

    private boolean configOpen() {
        return tab == Config.Tab.CONFIG && search.isEmpty();
    }

    private boolean cosmeticOpen() {
        return tab == Config.Tab.COSMETIC && search.isEmpty();
    }

    private int columns() {
        return cosmeticOpen() ? 1 : 2;
    }

    private int cardWidth() {
        return cosmeticOpen() ? 156 : (W - SIDE - 24) / 2;
    }

    private int cardX(int i) {
        return SIDE + 8 + (i % columns()) * (cardWidth() + 8);
    }

    private int cardY(int i) {
        return 42 + (i / columns()) * 36 - scroll;
    }

    private int maxScroll() {
        if (settingsOpen()) return Math.max(0, SETTINGS_HEIGHT - (H - 58));
        if (configOpen()) return Math.max(0, configs.height() - (H - 52));
        return Math.max(0, (visible().size() + columns() - 1) / columns() * 36 - (H - 48));
    }

    private static String version() {
        return FabricLoader.getInstance().getModContainer("fernovisual")
                .map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?");
    }

    private int panel(int extra) {
        return Draw.alpha(0x2C2F38, Math.min(255, Config.menuOpacity * 255 / 100 + extra));
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        if (slider >= 0) {
            if (Draw.mouseDown()) {
                moveSlider(localX(mouseX));
            } else {
                slider = -1;
                Config.menuScale = pendingScale;
                Config.save();
                layout();
            }
        }
        if (dragging != null) {
            if (Draw.mouseDown()) {
                moveSetting(localX(mouseX));
            } else {
                dragging = null;
                Config.save();
            }
        }

        scroll = Math.min(scroll, maxScroll());
        if (barDragging != 0) {
            if (Draw.mouseDown() && (barDragging == 1 || opened != null)) {
                moveBar(localY(mouseY));
            } else {
                barDragging = 0;
            }
        }

        float left0 = Math.max(0, 1 - (System.currentTimeMillis() - born) / 240f);
        float away = left0 * left0 * left0;
        float zoom = scale * (1 - 0.1f * away);
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(left + W * (scale - zoom) / 2, top + H * (scale - zoom) / 2 + 14 * away);
        c.getMatrices().scale(zoom, zoom);

        ModelsButton.render(c, W / 2 - 21, localX(mouseX), localY(mouseY), false);
        FriendsButton.render(c, W / 2 + 21, localX(mouseX), localY(mouseY), false);
        Draw.round(c, 0, 0, W, H, 14, panel(0));
        c.fill(SIDE, 8, SIDE + 1, H - 8, 0x30FFFFFF);

        // Логотип и название
        Draw.logo(c, 8, 8, 24);
        Draw.text(c, "FERNO", 36, 9, WHITE);
        Draw.text(c, "VISUAL", 36, 20, Config.accent());

        // Разделы
        int i = 0;
        for (Config.Tab t : Config.Tab.values()) {
            int y = 42 + i++ * 22;
            if (t == tab) {
                Draw.round(c, 7, y, SIDE - 14, 20, 7, 0x30FFFFFF);
                c.fill(3, y + 4, 5, y + 16, Config.accent());
            }
            Draw.text(c, t.title, 14, y + 5, t == tab ? WHITE : GRAY);
        }

        // Уголок профиля: нажми, чтобы открыть
        c.fill(8, H - 40, SIDE - 8, H - 39, 0x30FFFFFF);
        double mx = localX(mouseX), my = localY(mouseY);
        if (profileOpen || inside(mx, my, 4, H - 36, SIDE - 8, 32)) {
            Draw.round(c, 4, H - 36, SIDE - 8, 32, 8, 0x25FFFFFF);
        }
        avatar(c, 9, H - 31, 22);
        Draw.text(c, Draw.trim(client.getSession().getUsername(), SIDE - 42), 36, H - 31, WHITE);
        Draw.text(c, "FERNO user", 36, H - 19, DIM);

        // Заголовок и поиск
        Draw.text(c, search.isEmpty() ? tab.title : "Поиск", SIDE + 10, 14, WHITE);
        Draw.round(c, W - 138, 9, 130, 20, 10, searchFocused ? 0x45FFFFFF : 0x25FFFFFF);
        String shown = search.isEmpty() && !searchFocused ? "Поиск..."
                : Draw.trim(search, 106) + (searchFocused ? "|" : "");
        Draw.text(c, shown, W - 128, 14, search.isEmpty() ? DIM : WHITE);
        c.fill(SIDE + 1, 36, W - 1, 37, 0x30FFFFFF);

        if (settingsOpen()) {
            renderSettings(c);
        } else if (configOpen()) {
            c.enableScissor(SIDE + 1, 39, W, H - 8);
            configs.render(c, SIDE + 10, 44 - scroll);
            c.disableScissor();
        } else {
            renderModules(c);
        }
        double hoverX = localX(mouseX), hoverY = localY(mouseY);
        drawBar(c, 1, hoverX, hoverY);
        if (opened != null) {
            renderOptions(c);
            drawBar(c, 2, hoverX, hoverY);
        }
        c.getMatrices().popMatrix();

        if (cosmeticOpen()) renderModel(c, mouseX, mouseY);

        if (profileOpen) renderProfile(c);
    }

    private void renderModules(DrawContext c) {
        List<Config.Module> list = visible();
        if (list.isEmpty()) Draw.text(c, "Ничего не найдено", SIDE + 10, 48, GRAY);
        c.enableScissor(SIDE + 1, 39, W, H - 16);
        for (int k = 0; k < list.size(); k++) {
            Config.Module m = list.get(k);
            int x = cardX(k), y = cardY(k), cw = cardWidth();
            if (m == opened) Draw.round(c, x - 1, y - 1, cw + 2, 32, 10, Draw.alpha(Config.accent(), 200));
            Draw.round(c, x, y, cw, 30, 9, m.enabled ? 0x38FFFFFF : 0x18FFFFFF);
            String reason = m.blockedReason();
            boolean blocked = reason != null;
            String small = blocked ? reason
                    : m.bind != 0 ? "bind: " + Keys.name(m.bind) : null;
            Draw.text(c, Draw.trim(m.title, cw - 40), x + 8, y + (small == null ? 10 : 4), WHITE);
            if (small != null) Draw.text(c, small, x + 8, y + 17, blocked ? 0xFFFF7766 : DIM);
            Draw.pill(c, x + cw - 29, y + 8, m.enabled);
        }
        c.disableScissor();
        Draw.text(c, "ЛКМ вкл/выкл  •  ПКМ настройки", SIDE + 10, H - 14, DIM);
    }

    // ───── полосы прокрутки: можно тянуть мышкой или щёлкнуть по дорожке ─────

    /** {x, верх дорожки, высота дорожки, высота ползунка, y ползунка, максимум прокрутки} или null */
    private int[] bar(int which) {
        if (which == 2 && opened == null) return null;
        int max = which == 1 ? maxScroll() : maxPanelScroll();
        if (max <= 0) return null;
        int x = which == 1 ? W - 6 : OPT_X + PANEL_W - 6;
        int from = which == 1 ? 42 : 30;
        int track = (which == 1 ? H - 20 : OPT_BOTTOM) - from;
        int thumb = Math.max(22, track * track / (track + max));
        int value = which == 1 ? scroll : Math.min(panelScroll, max);
        return new int[]{x, from, track, thumb, from + (track - thumb) * value / max, max};
    }

    private void drawBar(DrawContext c, int which, double mx, double my) {
        int[] b = bar(which);
        if (b == null) return;
        boolean hot = barDragging == which || barDragging == 0 && inside(mx, my, b[0] - 3, b[1], 10, b[2]);
        Draw.round(c, b[0], b[1], 4, b[2], 2, 0x30FFFFFF);
        Draw.round(c, hot ? b[0] - 1 : b[0], b[4], hot ? 6 : 4, b[3], hot ? 3 : 2,
                hot ? Config.accent() : Draw.alpha(Config.accent(), 190));
    }

    private boolean clickBar(int which, double mx, double my) {
        int[] b = bar(which);
        if (b == null || !inside(mx, my, b[0] - 3, b[1], 10, b[2])) return false;
        barDragging = which;
        // взялись за ползунок: держим то же место; щёлкнули мимо: ставим его серединой под мышку
        barGrab = my >= b[4] && my < b[4] + b[3] ? (int) my - b[4] : b[3] / 2;
        moveBar(my);
        return true;
    }

    private void moveBar(double my) {
        int[] b = bar(barDragging);
        if (b == null) return;
        double part = Math.max(0, Math.min(1, (my - barGrab - b[1]) / Math.max(1, b[2] - b[3])));
        int value = (int) Math.round(part * b[5]);
        if (barDragging == 1) scroll = value;
        else panelScroll = value;
    }

    // ───── панель настроек функции ─────

    private static final int OPT_X = W + PANEL_GAP;
    private static final int OPT_TOP = 46, OPT_BOTTOM = H - 44;

    private static int settingHeight(Setting s) {
        return switch (s.kind) {
            case SLIDER -> 28;
            case CHOICE, KEY -> 32;
            default -> 21;
        };
    }

    private int noteLines(Config.Module m) {
        return wrap(m.note, PANEL_W - 18).size();
    }

    private int maxPanelScroll() {
        int total = noteLines(opened) * 11 + 6;
        for (Setting s : opened.settings) total += settingHeight(s);
        return Math.max(0, total - (OPT_BOTTOM - 28));
    }

    private static List<String> wrap(String text, int max) {
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String word : text.split(" ")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && Draw.width(next) > max) {
                lines.add(line);
                line = word;
            } else {
                line = next;
            }
        }
        if (!line.isEmpty()) lines.add(line);
        return lines;
    }

    private void renderOptions(DrawContext c) {
        Draw.round(c, OPT_X, 0, PANEL_W, H, 14, panel(25));
        Draw.text(c, Draw.trim(opened.title, PANEL_W - 34), OPT_X + 10, 10, Config.accent());
        Draw.text(c, "×", OPT_X + PANEL_W - 16, 10, WHITE);
        c.fill(OPT_X + 8, 25, OPT_X + PANEL_W - 8, 26, 0x30FFFFFF);

        c.enableScissor(OPT_X, 28, OPT_X + PANEL_W, OPT_BOTTOM);
        int y = 30 - panelScroll;
        for (String line : wrap(opened.note, PANEL_W - 18)) {
            Draw.text(c, line, OPT_X + 10, y, DIM);
            y += 11;
        }
        y += 6;
        int x = OPT_X + 10, w = PANEL_W - 20;
        for (Setting s : opened.settings) {
            switch (s.kind) {
                case TOGGLE -> {
                    Draw.text(c, Draw.trim(s.title, w - 28), x, y + 3, WHITE);
                    Draw.pill(c, x + w - 23, y + 1, s.on());
                }
                case SLIDER -> {
                    Draw.text(c, s.title + ": " + s.value + s.suffix, x, y, WHITE);
                    Draw.round(c, x, y + 16, w, 4, 2, 0x60000000);
                    int filled = Math.round(w * (s.value - s.min) / (float) (s.max - s.min));
                    if (filled > 0) Draw.round(c, x, y + 16, filled, 4, 2, Config.accent());
                    Draw.circle(c, x + filled - 5, y + 13, 10, WHITE);
                }
                case CHOICE -> {
                    Draw.text(c, s.title, x, y, GRAY);
                    Draw.round(c, x, y + 12, w, 17, 7, 0x30FFFFFF);
                    Draw.text(c, "‹", x + 6, y + 15, WHITE);
                    Draw.center(c, s.options[s.value], x + w / 2, y + 15, WHITE);
                    Draw.text(c, "›", x + w - 10, y + 15, WHITE);
                }
                case KEY -> {
                    Draw.text(c, Draw.trim(s.title, w), x, y, GRAY);
                    Draw.round(c, x, y + 12, w, 17, 7, keyCapture == s ? Draw.alpha(Config.accent(), 150) : 0x30FFFFFF);
                    Draw.center(c, keyCapture == s ? "Нажми клавишу..." : Keys.name(s.value), x + w / 2, y + 15, WHITE);
                }
                case ACTION -> {
                    Draw.round(c, x, y, w, 17, 7, 0x40FFFFFF);
                    Draw.center(c, s.title, x + w / 2, y + 3, WHITE);
                }
            }
            y += settingHeight(s);
        }
        c.disableScissor();

        // bind внизу панели
        c.fill(OPT_X + 8, H - 40, OPT_X + PANEL_W - 8, H - 39, 0x30FFFFFF);
        String label;
        if (binding) {
            label = pendingBind == 0 ? "Нажми клавишу..." : Keys.name(pendingBind) + " → Enter";
        } else {
            label = opened.bind == 0 ? "bind" : "bind: " + Keys.name(opened.bind);
        }
        Draw.text(c, Draw.trim(label, PANEL_W - 62), x, H - 30, binding ? Config.accent() : WHITE);
        Draw.round(c, OPT_X + PANEL_W - 28, H - 34, 19, 18, 7, binding ? Config.accent() : 0x45FFFFFF);
        Draw.center(c, "+", OPT_X + PANEL_W - 18, H - 30, WHITE);
        if (opened.bind != 0 && !binding) {
            Draw.round(c, OPT_X + PANEL_W - 50, H - 34, 19, 18, 7, 0x25FFFFFF);
            Draw.center(c, "×", OPT_X + PANEL_W - 40, H - 30, GRAY);
        }
        Draw.text(c, binding ? "Esc отмена" : opened == Config.Module.AUTOSWAP ? "Кнопка делает свап"
                : opened == Config.Module.EMOTES ? "Кнопка открывает колесо" : "Кнопка вкл/выкл", x, H - 13, DIM);
    }

    private void open(Config.Module m) {
        opened = m == opened ? null : m;
        panelScroll = 0;
        binding = false;
        keyCapture = null;
        layout();
    }

    private void clickOptions(double mx, double my) {
        if (inside(mx, my, OPT_X + PANEL_W - 24, 4, 20, 20)) {
            open(opened);
            return;
        }
        if (inside(mx, my, OPT_X + PANEL_W - 28, H - 34, 19, 18)) {
            binding = true;
            pendingBind = 0;
            return;
        }
        if (opened.bind != 0 && inside(mx, my, OPT_X + PANEL_W - 50, H - 34, 19, 18)) {
            opened.bind = 0;
            Config.save();
            return;
        }
        if (my < 28 || my >= OPT_BOTTOM) return;
        int y = 30 - panelScroll + noteLines(opened) * 11 + 6;
        int x = OPT_X + 10, w = PANEL_W - 20;
        for (Setting s : opened.settings) {
            int h = settingHeight(s);
            if (inside(mx, my, x - 6, y, w + 12, h)) {
                switch (s.kind) {
                    case TOGGLE -> s.value = s.on() ? 0 : 1;
                    case SLIDER -> {
                        dragging = s;
                        moveSetting(mx);
                    }
                    case CHOICE -> {
                        int step = mx < x + w / 2.0 ? -1 : 1;
                        s.value = Math.floorMod(s.value + step, s.options.length);
                    }
                    case KEY -> keyCapture = s;
                    case ACTION -> action(s);
                }
                if (opened == Config.Module.LOWHP) Hud.previewUntil = System.currentTimeMillis() + 1500;
                Config.save();
                return;
            }
            y += h;
        }
    }

    private void action(Setting s) {
        if (opened == Config.Module.CROSSHAIR && s.id.equals("draw")) {
            client.setScreen(new CrosshairScreen());
        } else if (opened == Config.Module.ARMORCOLOR) {
            opened.enabled = true;
            client.setScreen(new PaletteScreen());
        } else if (opened == Config.Module.SLOTLOCK) {
            // выбирают слоты, значит замки нужны
            opened.enabled = true;
            client.setScreen(new LockScreen());
        } else if (opened == Config.Module.HAND) {
            for (Setting other : opened.settings) other.value = other.def;
        } else if (opened == Config.Module.TOTEMFX) {
            if (client.player != null) {
                Effects.totem(client.player);
                close(); // чтобы было видно; в 3-м лице (F5) виднее
            }
        } else if (opened == Config.Module.GRAFFITI) {
            Graffiti.clear();
        } else if (opened == Config.Module.FAKEPLAYER) {
            Features.moveBot();
        }
    }

    private void moveSetting(double mx) {
        double v = Math.max(0, Math.min(1, (mx - OPT_X - 10) / (PANEL_W - 20.0)));
        dragging.value = dragging.min + (int) Math.round(v * (dragging.max - dragging.min));
        if (opened == Config.Module.LOWHP) Hud.previewUntil = System.currentTimeMillis() + 1500;
    }

    // ───── вкладка Cosmetic: модель персонажа с крыльями ─────

    private int screenX(double x) {
        return (int) Math.round(left + x * scale);
    }

    private int screenY(double y) {
        return (int) Math.round(top + y * scale);
    }

    private void renderModel(DrawContext c, int mouseX, int mouseY) {
        int bx = SIDE + 174, by = 42, bw = W - bx - 8, bh = H - 60;
        int x1 = screenX(bx), y1 = screenY(by), x2 = screenX(bx + bw), y2 = screenY(by + bh);
        Draw.round(c, x1, y1, x2 - x1, y2 - y1, Math.round(10 * scale), 0x30000000);
        if (client.player == null) {
            Draw.center(c, "Модель видна в мире", (x1 + x2) / 2, (y1 + y2) / 2, GRAY);
            return;
        }
        int cx = (x1 + x2) / 2;
        int size = Math.max(10, Math.round(70 * scale));
        if (Config.Module.PHOENIX.enabled) {
            phoenixPreview(c, cx, (y1 + y2) / 2 - Math.round(size * 0.36f),
                    size * Config.Module.PHOENIX.value("size") / 100f);
        }
        if (Config.Module.WINGS.enabled) {
            int style = Config.Module.WINGS.value("style");
            int color = Config.tint(Config.Module.WINGS.value("color"));
            if (style == 1 && Config.Module.WINGS.value("color") == 0) color = 0xFFF4F6FF;
            float k = size * Config.Module.WINGS.value("size") / 100f;
            double flap = 0.88 + 0.12 * Math.sin(System.currentTimeMillis() / 330.0);
            int shoulder = (y1 + y2) / 2 - Math.round(size * 0.36f);
            float[][] shape = Shapes.WINGS[style];
            float minX = 0, maxX = 1.05f, minY = -0.46f, maxY = 0.62f;
            for (int side = -1; side <= 1; side += 2) {
                float[][] pts = new float[shape.length][];
                for (int i = 0; i < shape.length; i++) {
                    float u = (shape[i][0] - minX) / (maxX - minX);
                    pts[i] = new float[]{side < 0 ? 1 - u : u, (maxY - shape[i][1]) / (maxY - minY)};
                }
                int ww = Math.max(1, (int) Math.round((maxX - minX) * k * flap));
                int wh = Math.max(1, Math.round((maxY - minY) * k));
                Draw.polygon(c, Shapes.WING_NAMES[style] + side, pts, side < 0 ? cx - ww - 2 : cx + 2,
                        shoulder - Math.round(maxY * k), ww, wh, Draw.alpha(color, 225));
            }
        }
        InventoryScreen.drawEntity(c, x1, y1, x2, y2, size, 0.0625f, mouseX, mouseY, client.player);
        // плащ спереди не виден, поэтому показываем его отдельной картинкой
        if (Config.Module.CAPE.enabled) {
            int cw = Math.round(30 * scale), ch = Math.round(48 * scale);
            int px = x2 - cw - Math.round(6 * scale), py = y1 + Math.round(6 * scale);
            Draw.round(c, px - 2, py - 2, cw + 4, ch + 4, 4, Config.accent());
            Draw.image(c, "textures/gui/cape_" + Cape.FILES[Config.Module.CAPE.value("style")] + ".png",
                    px, py, cw, ch);
        }
        Draw.center(c, Config.Module.PATRIK.enabled ? "Питомец идёт за тобой" : "Предпросмотр", cx, y2 - 13, GRAY);
    }

    /** Крылья феникса за спиной модели: те же форма и цвета, что в игре */
    private void phoenixPreview(DrawContext c, int cx, int cy, float k) {
        double flap = System.currentTimeMillis() % 3_600_000 / 1000.0 * 3;
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < PhoenixShape.SPAN; i++) {
                for (int j = 0; j < PhoenixShape.BANDS; j++) {
                    int[][] at = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                    float[][] xy = new float[4][2];
                    float minX = 1e9f, maxX = -1e9f, minY = 1e9f, maxY = -1e9f;
                    for (int n = 0; n < 4; n++) {
                        double[] p = PhoenixShape.point(at[n][0] / (double) PhoenixShape.SPAN,
                                at[n][1] / (double) PhoenixShape.BANDS, flap);
                        xy[n][0] = (float) (cx + side * p[0] * k * 0.85);
                        xy[n][1] = (float) (cy - p[1] * k * 0.85);
                        minX = Math.min(minX, xy[n][0]);
                        maxX = Math.max(maxX, xy[n][0]);
                        minY = Math.min(minY, xy[n][1]);
                        maxY = Math.max(maxY, xy[n][1]);
                    }
                    int color = 0xFF000000 | PhoenixShape.color((i + 0.5) / PhoenixShape.SPAN,
                            (j + 0.5) / PhoenixShape.BANDS);
                    // кусок рисуем двумя точками прямоугольника: для маленького предпросмотра этого хватает
                    c.fill((int) Math.floor(minX), (int) Math.round((minY + (xy[0][1] + xy[1][1]) / 2) / 2),
                            (int) Math.ceil(maxX), (int) Math.round((maxY + (xy[2][1] + xy[3][1]) / 2) / 2), color);
                }
            }
        }
    }

    // строки настроек: y считается от начала прокручиваемой области
    private int row(int y) {
        return 42 + y - scroll;
    }

    private void renderSettings(DrawContext c) {
        int x = SIDE + 10;
        c.enableScissor(SIDE + 1, 39, W, H - 20);

        Draw.text(c, "Цвет клиента", x, row(2), WHITE);
        for (int k = 0; k < Config.COLORS.length; k++) {
            int cx = x + (k % 12) * 25;
            if (k == Config.color) Draw.circle(c, cx - 2, row(16), 22, WHITE);
            Draw.circle(c, cx, row(18), 18, Config.COLORS[k]);
        }
        drawSlider(c, 0, "Размер меню: " + pendingScale + "%", (pendingScale - 70) / 60f, 46);
        drawSlider(c, 1, "Прозрачность фона: " + (100 - Config.menuOpacity) + "%",
                (100 - Config.menuOpacity) / 70f, 76);

        button(c, x, row(110), 297, "Своё главное меню: " + (Config.customMenu ? "вкл" : "выкл"));
        Draw.text(c, "HUD: открой чат (T), тяни элемент или уголок", x, row(138), GRAY);
        button(c, x, row(154), 297, "Сбросить позиции и размеры HUD");
        button(c, x, row(180), 297, "Звуки включения функций: " + (Config.sounds ? "вкл" : "выкл"));
        drawSlider(c, 2, "Громкость звуков: " + Config.soundVolume + "%", (Config.soundVolume - 10) / 90f, 204);
        Draw.text(c, "Настройки функций: ПКМ по функции", x, row(230), DIM);
        button(c, x, row(248), 297, menuCapture ? "Нажми клавишу... (Esc: отмена)"
                : "Открытие меню визуалов: " + Keys.name(Config.menuKey));
        c.disableScissor();

        Draw.text(c, "FERNO VISUAL v" + version() + "  •  Minecraft 1.21.11", x, H - 15, DIM);
    }

    private void drawSlider(DrawContext c, int id, String label, float value, int y) {
        int x = SIDE + 10;
        Draw.text(c, label, x, row(y), WHITE);
        Draw.round(c, x, row(y + 16), 297, 4, 2, 0x60000000);
        int filled = Math.round(297 * Math.max(0, Math.min(1, value)));
        if (filled > 0) Draw.round(c, x, row(y + 16), filled, 4, 2, Config.accent());
        Draw.circle(c, x + filled - 5, row(y + 13), 10, WHITE);
    }

    private void button(DrawContext c, int x, int y, int w, String label) {
        Draw.round(c, x, y, w, 18, 7, 0x30FFFFFF);
        Draw.text(c, label, x + (w - Draw.width(label)) / 2, y + 4, WHITE);
    }

    private void moveSlider(double mx) {
        double v = Math.max(0, Math.min(1, (mx - SIDE - 10) / 297.0));
        if (slider == 0) pendingScale = 70 + (int) Math.round(v * 60);
        if (slider == 1) Config.menuOpacity = 100 - (int) Math.round(v * 70);
        if (slider == 2) Config.soundVolume = 10 + (int) Math.round(v * 90);
    }

    private void avatar(DrawContext c, int x, int y, int size) {
        Draw.circle(c, x, y, size, Config.accent());
        String name = client.getSession().getUsername();
        String letter = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT);
        Draw.text(c, letter, x + (size - Draw.width(letter)) / 2, y + size / 2 - 5, WHITE);
    }

    // Профиль выезжает слева от меню; если места нет, ложится поверх левой части
    private int profileX() {
        return Math.max(4, left - Math.round(136 * scale));
    }

    private void renderProfile(DrawContext c) {
        float progress = Math.min(1f, (System.currentTimeMillis() - profileSince) / 180f);
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(profileX() - (1 - progress) * 30, (float) top);
        c.getMatrices().scale(scale, scale);
        Draw.round(c, 0, 0, 130, H, 14, panel(40));
        Draw.text(c, "Профиль", 10, 10, GRAY);
        Draw.text(c, "×", 114, 10, WHITE);
        Draw.circle(c, 40, 30, 50, WHITE);
        avatar(c, 42, 32, 46);
        String name = Draw.trim(client.getSession().getUsername(), 114);
        Draw.text(c, name, (130 - Draw.width(name)) / 2, 88, Config.accent());
        Draw.round(c, 38, 103, 54, 16, 8, Draw.alpha(Config.accent(), 70));
        Draw.text(c, "FERNO", 65 - Draw.width("FERNO") / 2, 106, WHITE);

        if (client.player != null) {
            info(c, "Здоровье", (int) Math.ceil(client.player.getHealth()) + " / "
                    + (int) client.player.getMaxHealth(), 134);
            var handler = client.getNetworkHandler();
            var entry = handler == null ? null : handler.getPlayerListEntry(client.player.getUuid());
            info(c, "Пинг", entry == null ? "—" : entry.getLatency() + " мс", 158);
        }
        long on = java.util.Arrays.stream(Config.Module.values()).filter(m -> m.enabled).count();
        info(c, "Функций включено", on + " из " + Config.Module.values().length, 182);
        info(c, "Версия клиента", version(), 206);
        c.getMatrices().popMatrix();
    }

    private void info(DrawContext c, String label, String value, int y) {
        Draw.text(c, label, 10, y, DIM);
        Draw.text(c, value, 10, y + 11, WHITE);
    }

    private static boolean inside(double mx, double my, int x, int y, int width, int height) {
        return mx >= x && mx < x + width && my >= y && my < y + height;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        // ждём кнопку мыши для bind
        if (binding) {
            pendingBind = Keys.mouse(click.button());
            return true;
        }
        if (keyCapture != null) {
            keyCapture.value = Keys.mouse(click.button());
            keyCapture = null;
            Config.save();
            return true;
        }
        if (click.button() != 0 && click.button() != 1) return super.mouseClicked(click, doubled);
        boolean rightButton = click.button() == 1;
        double mx = localX(click.x()), my = localY(click.y());
        if (!rightButton && FriendsButton.hit(W / 2 + 21, mx, my)) {
            client.setScreen(new FriendsScreen());
            return true;
        }
        if (!rightButton && ModelsButton.hit(W / 2 - 21, mx, my)) {
            client.setScreen(new ModelsScreen());
            return true;
        }

        if (profileOpen) {
            double px = (click.x() - profileX()) / scale;
            if (inside(px, my, 0, 0, 130, H)) {
                if (inside(px, my, 104, 2, 24, 24)) profileOpen = false;
                return true;
            }
        }
        if (!rightButton && (clickBar(1, mx, my) || clickBar(2, mx, my))) return true;
        if (opened != null && inside(mx, my, OPT_X, 0, PANEL_W, H)) {
            if (!rightButton) clickOptions(mx, my);
            return true;
        }
        if (!rightButton) {
            if (inside(mx, my, 4, H - 36, SIDE - 8, 32)) {
                profileOpen = !profileOpen;
                profileSince = System.currentTimeMillis();
                return true;
            }
            profileOpen = false;

            searchFocused = inside(mx, my, W - 138, 9, 130, 20);
            if (searchFocused) return true;

            int i = 0;
            for (Config.Tab t : Config.Tab.values()) {
                if (inside(mx, my, 7, 42 + i++ * 22, SIDE - 14, 20)) {
                    tab = t;
                    search = "";
                    scroll = 0;
                    if (opened != null) open(opened);
                    return true;
                }
            }
        }
        if (configOpen()) {
            if (!rightButton && inside(mx, my, SIDE, 39, W - SIDE, H - 47)) {
                configs.click(client, mx, my, SIDE + 10, 44 - scroll);
            }
            return true;
        }
        if (settingsOpen()) {
            if (!rightButton && inside(mx, my, SIDE, 39, W - SIDE, H - 59)) clickSettings(mx, my);
            return true;
        }
        if (inside(mx, my, SIDE, 39, W - SIDE, H - 55)) {
            List<Config.Module> list = visible();
            for (int k = 0; k < list.size(); k++) {
                if (inside(mx, my, cardX(k), cardY(k), cardWidth(), 30)) {
                    Config.Module m = list.get(k);
                    if (rightButton) {
                        open(m);
                    } else {
                        m.enabled = !m.enabled;
                        Config.save();
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    private void clickSettings(double mx, double my) {
        int x = SIDE + 10;
        for (int k = 0; k < Config.COLORS.length; k++) {
            if (inside(mx, my, x + k * 25, row(18), 20, 20)) {
                Config.color = k;
                Config.save();
                return;
            }
        }
        int[] sliders = {46, 76, 204};
        for (int k = 0; k < sliders.length; k++) {
            if (inside(mx, my, x - 6, row(sliders[k] + 10), 309, 16)) {
                slider = k;
                moveSlider(mx);
                return;
            }
        }
        if (inside(mx, my, x, row(110), 297, 18)) {
            Config.customMenu = !Config.customMenu;
        } else if (inside(mx, my, x, row(180), 297, 18)) {
            Config.sounds = !Config.sounds;
            Sounds.play(client, true);
        } else if (inside(mx, my, x, row(248), 297, 18)) {
            menuCapture = true;
        } else if (inside(mx, my, x, row(154), 297, 18)) {
            for (Config.Element e : Config.Element.values()) {
                e.x = e.y = -1;
                e.scale = 1;
            }
        } else {
            return;
        }
        Config.save();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (opened != null && localX(mouseX) >= OPT_X) {
            panelScroll = Math.max(0, Math.min(maxPanelScroll(), panelScroll - (int) (vertical * 18)));
            return true;
        }
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) (vertical * 18)));
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        int code = input.codepoint();
        if (configOpen() && configs.typing && code >= 32 && code != 127 && configs.name.length() < 20) {
            configs.name += Character.toString(code);
            return true;
        }
        if (searchFocused && code >= 32 && code != 127 && search.length() < 24) {
            search += Character.toString(code);
            scroll = 0;
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (menuCapture) {
            // T занята чатом, E инвентарём: их брать не даём
            if (input.key() >= 32 && input.key() != GLFW.GLFW_KEY_ESCAPE && input.key() != 'T' && input.key() != 'E') {
                Config.menuKey = input.key();
                Config.save();
            }
            menuCapture = false;
            return true;
        }
        if (binding) {
            if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
                binding = false;
            } else if (input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER) {
                if (pendingBind != 0) {
                    opened.bind = pendingBind;
                    // у Auto swap кнопка делает свап, поэтому функцию сразу включаем
                    if (opened == Config.Module.AUTOSWAP || opened == Config.Module.EMOTES) opened.enabled = true;
                    Features.ignoreHeld(opened);
                    Config.save();
                }
                binding = false;
            } else if (input.key() != Config.menuKey && input.key() > 0) {
                pendingBind = input.key();
            }
            return true;
        }
        if (keyCapture != null) {
            if (input.key() == GLFW.GLFW_KEY_BACKSPACE || input.key() == GLFW.GLFW_KEY_DELETE) {
                keyCapture.value = 0;
                Config.save();
            } else if (input.key() != GLFW.GLFW_KEY_ESCAPE && input.key() > 0) {
                keyCapture.value = input.key();
                Config.save();
            }
            keyCapture = null;
            return true;
        }
        // если для меню выбрана буква, во время набора текста она просто печатается
        if (input.key() == Config.menuKey && (input.key() >= 256 || !searchFocused && !(configOpen() && configs.typing))) {
            close();
            return true;
        }
        if (configOpen() && configs.typing) {
            if (input.key() == GLFW.GLFW_KEY_BACKSPACE && !configs.name.isEmpty()) {
                configs.name = configs.name.substring(0, configs.name.offsetByCodePoints(configs.name.length(), -1));
            } else if (input.key() == GLFW.GLFW_KEY_ESCAPE || input.key() == GLFW.GLFW_KEY_ENTER) {
                configs.typing = false;
            }
            return true;
        }
        if (searchFocused) {
            if (input.key() == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
                search = search.substring(0, search.offsetByCodePoints(search.length(), -1));
                scroll = 0;
                return true;
            }
            if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
                searchFocused = false;
                return true;
            }
            return true;
        }
        // Клавиша чата (по умолчанию T): закрываем меню, и игра сама открывает чат
        if (client.options.chatKey.matchesKey(input)) {
            KeyBinding chat = client.options.chatKey;
            close();
            KeyBinding.onKeyPressed(KeyBindingHelper.getBoundKeyOf(chat));
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void removed() {
        Config.menuScale = pendingScale;
        Config.save();
        super.removed();
    }
}
