package dev.ferno.visual;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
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
    private static final int SETTINGS_HEIGHT = 262;
    private static Config.Tab tab = Config.Tab.VISUAL;

    private String search = "";
    private boolean searchFocused;
    private int scroll;
    private float scale = 1;
    private int left, top;
    private int slider = -1;      // какой ползунок тянем
    private int pendingScale;     // размер меню применяется, когда отпустишь ползунок
    private boolean profileOpen;
    private long profileSince;

    public FernoScreen() {
        super(Text.literal("FERNO VISUAL"));
    }

    @Override
    protected void init() {
        layout();
    }

    private void layout() {
        float fit = Math.min((width - 8) / (float) W, (height - 8) / (float) H);
        scale = Math.max(0.4f, Math.min(Config.menuScale / 100f, fit));
        left = Math.round((width - W * scale) / 2);
        top = Math.round((height - H * scale) / 2);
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

    private static int cardWidth() {
        return (W - SIDE - 24) / 2;
    }

    private static int cardX(int i) {
        return SIDE + 8 + (i % 2) * (cardWidth() + 8);
    }

    private int cardY(int i) {
        return 42 + (i / 2) * 36 - scroll;
    }

    private int maxScroll() {
        if (settingsOpen()) return Math.max(0, SETTINGS_HEIGHT - (H - 58));
        return Math.max(0, (visible().size() + 1) / 2 * 36 - (H - 48));
    }

    private static String version() {
        return FabricLoader.getInstance().getModContainer("fernovisual")
                .map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?");
    }

    private int panel(int extra) {
        return Draw.alpha(0x202329, Math.min(255, Config.menuOpacity * 255 / 100 + extra));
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

        c.getMatrices().pushMatrix();
        c.getMatrices().translate((float) left, (float) top);
        c.getMatrices().scale(scale, scale);

        Draw.round(c, 0, 0, W, H, 14, panel(0));
        c.fill(SIDE, 8, SIDE + 1, H - 8, 0x30FFFFFF);

        // Логотип и название
        Draw.logo(c, 8, 8, 24);
        Draw.text(c, "FERNO", 36, 9, WHITE);
        Draw.text(c, "VISUAL", 36, 20, Config.accent());

        // Разделы
        int i = 0;
        for (Config.Tab t : Config.Tab.values()) {
            int y = 44 + i++ * 23;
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
        } else {
            renderModules(c);
        }
        c.getMatrices().popMatrix();

        if (profileOpen) renderProfile(c);
    }

    private void renderModules(DrawContext c) {
        List<Config.Module> list = visible();
        if (list.isEmpty()) Draw.text(c, "Ничего не найдено", SIDE + 10, 48, GRAY);
        c.enableScissor(SIDE + 1, 39, W, H - 6);
        for (int k = 0; k < list.size(); k++) {
            Config.Module m = list.get(k);
            int x = cardX(k), y = cardY(k), cw = cardWidth();
            Draw.round(c, x, y, cw, 30, 9, m.enabled ? 0x38FFFFFF : 0x18FFFFFF);
            Draw.text(c, Draw.trim(m.title, cw - 40), x + 8, y + 10, WHITE);
            Draw.round(c, x + cw - 29, y + 8, 23, 13, 6, m.enabled ? Config.accent() : 0x90000000);
            Draw.round(c, x + cw - (m.enabled ? 17 : 27), y + 10, 9, 9, 4, m.enabled ? WHITE : DIM);
        }
        c.disableScissor();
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
            if (k == Config.color) Draw.round(c, cx - 2, row(16), 22, 22, 11, WHITE);
            Draw.round(c, cx, row(18), 18, 18, 9, Config.COLORS[k]);
        }
        drawSlider(c, 0, "Размер меню: " + pendingScale + "%", (pendingScale - 70) / 60f, 46);
        drawSlider(c, 1, "Прозрачность фона: " + (100 - Config.menuOpacity) + "%",
                (100 - Config.menuOpacity) / 70f, 76);

        Draw.text(c, "Low HP", x, row(110), Config.accent());
        drawSlider(c, 2, "Яркость свечения: " + Config.lowHpOpacity + "%", (Config.lowHpOpacity - 10) / 90f, 124);
        drawSlider(c, 3, "Включать при сердцах: " + Config.lowHpHearts, (Config.lowHpHearts - 1) / 9f, 154);
        button(c, x, row(186), 145, "Пульсация: " + (Config.lowHpPulse ? "вкл" : "выкл"));
        button(c, x + 152, row(186), 145, "Цвет: " + (Config.lowHpAccent ? "клиента" : "красный"));

        Draw.text(c, "HUD: открой чат (T) и тяни мышкой", x, row(214), GRAY);
        button(c, x, row(230), 297, "Сбросить позиции HUD");
        Draw.text(c, "Список прокручивается колёсиком", x, row(250), DIM);
        c.disableScissor();

        Draw.text(c, "FERNO VISUAL v" + version() + "  •  Minecraft 1.21.11", x, H - 15, DIM);
    }

    private void drawSlider(DrawContext c, int id, String label, float value, int y) {
        int x = SIDE + 10;
        Draw.text(c, label, x, row(y), WHITE);
        Draw.round(c, x, row(y + 16), 297, 4, 2, 0x60000000);
        int filled = Math.round(297 * Math.max(0, Math.min(1, value)));
        if (filled > 0) Draw.round(c, x, row(y + 16), filled, 4, 2, Config.accent());
        Draw.round(c, x + filled - 5, row(y + 13), 10, 10, 5, WHITE);
    }

    private void button(DrawContext c, int x, int y, int w, String label) {
        Draw.round(c, x, y, w, 18, 7, 0x30FFFFFF);
        Draw.text(c, label, x + (w - Draw.width(label)) / 2, y + 4, WHITE);
    }

    private void moveSlider(double mx) {
        double v = Math.max(0, Math.min(1, (mx - SIDE - 10) / 297.0));
        if (slider == 0) pendingScale = 70 + (int) Math.round(v * 60);
        if (slider == 1) Config.menuOpacity = 100 - (int) Math.round(v * 70);
        if (slider == 2) Config.lowHpOpacity = 10 + (int) Math.round(v * 90);
        if (slider == 3) Config.lowHpHearts = 1 + (int) Math.round(v * 9);
        if (slider >= 2) Hud.previewUntil = System.currentTimeMillis() + 1500;
    }

    private void avatar(DrawContext c, int x, int y, int size) {
        Draw.round(c, x, y, size, size, size / 2, Config.accent());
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
        Draw.round(c, 40, 30, 50, 50, 25, WHITE);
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
        if (click.button() != 0) return super.mouseClicked(click, doubled);
        double mx = localX(click.x()), my = localY(click.y());

        if (profileOpen) {
            double px = (click.x() - profileX()) / scale;
            if (inside(px, my, 0, 0, 130, H)) {
                if (inside(px, my, 104, 2, 24, 24)) profileOpen = false;
                return true;
            }
        }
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
            if (inside(mx, my, 7, 44 + i++ * 23, SIDE - 14, 20)) {
                tab = t;
                search = "";
                scroll = 0;
                return true;
            }
        }
        if (settingsOpen()) {
            if (inside(mx, my, SIDE, 39, W - SIDE, H - 59)) clickSettings(mx, my);
            return true;
        }
        if (inside(mx, my, SIDE, 39, W - SIDE, H - 45)) {
            List<Config.Module> list = visible();
            for (int k = 0; k < list.size(); k++) {
                if (inside(mx, my, cardX(k), cardY(k), cardWidth(), 30)) {
                    list.get(k).enabled = !list.get(k).enabled;
                    Config.save();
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
        int[] sliders = {46, 76, 124, 154};
        for (int k = 0; k < sliders.length; k++) {
            if (inside(mx, my, x - 6, row(sliders[k] + 10), 309, 16)) {
                slider = k;
                moveSlider(mx);
                return;
            }
        }
        if (inside(mx, my, x, row(186), 145, 18)) Config.lowHpPulse = !Config.lowHpPulse;
        else if (inside(mx, my, x + 152, row(186), 145, 18)) Config.lowHpAccent = !Config.lowHpAccent;
        else if (inside(mx, my, x, row(230), 297, 18)) {
            for (Config.Element e : Config.Element.values()) e.x = e.y = -1;
        } else return;
        Hud.previewUntil = System.currentTimeMillis() + 1500;
        Config.save();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) (vertical * 18)));
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        int code = input.codepoint();
        if (searchFocused && code >= 32 && code != 127 && search.length() < 24) {
            search += Character.toString(code);
            scroll = 0;
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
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
