package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import java.util.List;

/**
 * Вкладка Config в меню. x, y, w это место под заголовком,
 * все координаты считаются внутри меню
 */
public final class ConfigTab {
    private static final int WHITE = 0xFFFFFFFF, GRAY = 0xFFAAADB5, DIM = 0xFF8C8F98;
    private static final int ROW = 30, LIST_TOP = 58;

    public String name = "";
    public boolean typing;
    private String message = "";
    private long messageAt;
    private String deleting;

    private void say(String text) {
        message = text;
        messageAt = System.currentTimeMillis();
    }

    public int height() {
        return LIST_TOP + Math.max(1, Profiles.names().size()) * ROW;
    }

    private static void button(DrawContext c, int x, int y, int w, String label, int color) {
        Draw.round(c, x, y, w, 18, 7, color);
        Draw.center(c, label, x + w / 2, y + 4, WHITE);
    }

    public void render(DrawContext c, int x, int y) {
        Draw.round(c, x, y, 190, 18, 7, typing ? 0x45FFFFFF : 0x25FFFFFF);
        String shown = name.isEmpty() && !typing ? "Название конфига..." : Draw.trim(name, 170) + (typing ? "|" : "");
        Draw.text(c, shown, x + 8, y + 4, name.isEmpty() ? DIM : WHITE);
        button(c, x + 196, y, 101, "Сохранить", Draw.alpha(Config.accent(), 200));
        button(c, x, y + 24, 297, "Вставить код друга (сначала скопируй его)", 0x30FFFFFF);

        boolean fresh = System.currentTimeMillis() - messageAt < 3500;
        Draw.text(c, fresh ? message : "Мои конфиги", x, y + 46, fresh ? Config.accent() : GRAY);
        List<String> names = Profiles.names();
        if (names.isEmpty()) Draw.text(c, "Пока нет. Нажми «Сохранить»", x, y + LIST_TOP + 6, DIM);
        for (int i = 0; i < names.size(); i++) {
            int row = y + LIST_TOP + i * ROW;
            String n = names.get(i);
            Draw.round(c, x, row, 297, 26, 8, 0x1CFFFFFF);
            Draw.text(c, Draw.trim(n, 100), x + 8, row + 8, WHITE);
            button(c, x + 114, row + 4, 62, "Загрузить", 0x38FFFFFF);
            button(c, x + 180, row + 4, 62, "Код", 0x38FFFFFF);
            button(c, x + 246, row + 4, 46, n.equals(deleting) ? "Точно?" : "Удал.", 0x55B33A3A);
        }
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    public void click(MinecraftClient mc, double mx, double my, int x, int y) {
        typing = in(mx, my, x, y, 190, 18);
        String confirm = deleting;
        deleting = null;
        if (typing) return;
        if (in(mx, my, x + 196, y, 101, 18)) {
            String saved = Profiles.put(name, Config.export());
            say(saved == null ? "Слишком много конфигов, удали лишний" : "Сохранено: " + saved);
            name = "";
            return;
        }
        if (in(mx, my, x, y + 24, 297, 18)) {
            String code = mc.keyboard.getClipboard();
            if (!Config.apply(code)) {
                say("В буфере нет правильного кода FV-...");
                return;
            }
            String saved = Profiles.put(!name.isBlank() ? name : ConfigCode.nameOf(code) != null ? ConfigCode.nameOf(code) : "От друга", code.replaceAll("\\s+", ""));
            say(saved == null ? "Код применён" : "Применён и сохранён: " + saved);
            name = "";
            return;
        }
        List<String> names = Profiles.names();
        for (int i = 0; i < names.size(); i++) {
            int row = y + LIST_TOP + i * ROW;
            String n = names.get(i);
            if (in(mx, my, x + 114, row + 4, 62, 18)) {
                say(Config.apply(Profiles.code(n)) ? "Загружен: " + n : "Этот конфиг испорчен");
            } else if (in(mx, my, x + 180, row + 4, 62, 18)) {
                mc.keyboard.setClipboard(ConfigCode.named(Profiles.code(n), n));
                say("Код скопирован. Отправь его другу");
            } else if (in(mx, my, x + 246, row + 4, 46, 18)) {
                if (n.equals(confirm)) Profiles.remove(n);
                else deleting = n;
            }
        }
    }
}
