package dev.ferno.visual;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Стеклянное меню: панель слева, переключатели в две колонки */
public class FernoScreen extends Screen {
    private static Config.Tab tab = Config.Tab.HOME;
    private String search = "";
    private int scroll;
    private int left, top, w, h, side;

    public FernoScreen() {
        super(Text.literal("FERNO VISUAL"));
    }

    @Override
    protected void init() {
        w = Math.min(430, width - 16);
        h = Math.min(260, height - 16);
        side = Math.min(112, w / 3);
        left = (width - w) / 2;
        top = (height - h) / 2;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private List<Config.Module> visible() {
        List<Config.Module> list = new ArrayList<>();
        String q = search.toLowerCase(Locale.ROOT);
        for (Config.Module m : Config.Module.values()) {
            boolean inTab = !q.isEmpty() || tab == Config.Tab.HOME || m.tab == tab;
            if (inTab && m.title.toLowerCase(Locale.ROOT).contains(q)) list.add(m);
        }
        return list;
    }

    private boolean settingsOpen() {
        return tab == Config.Tab.SETTINGS && search.isEmpty();
    }

    private int cardWidth() {
        return (w - side - 24) / 2;
    }

    private int cardX(int i) {
        return left + side + 8 + (i % 2) * (cardWidth() + 8);
    }

    private int cardY(int i) {
        return top + 42 + (i / 2) * 34 - scroll;
    }

    private int maxScroll() {
        return Math.max(0, (visible().size() + 1) / 2 * 34 - (h - 48));
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        Draw.round(c, left, top, w, h, 12, 0xD0202329);
        c.fill(left + side, top + 6, left + side + 1, top + h - 6, 0x30FFFFFF);

        // Логотип и название
        Draw.logo(c, left + 8, top + 8, 22);
        c.drawTextWithShadow(textRenderer, "FERNO", left + 34, top + 10, 0xFFFFFFFF);
        c.drawTextWithShadow(textRenderer, "VISUAL", left + 34, top + 20, Config.accent());

        // Разделы
        int i = 0;
        for (Config.Tab t : Config.Tab.values()) {
            int y = top + 44 + i++ * 24;
            if (t == tab) {
                Draw.round(c, left + 7, y, side - 14, 20, 6, 0x30FFFFFF);
                c.fill(left + 4, y + 4, left + 6, y + 16, Config.accent());
            }
            c.drawTextWithShadow(textRenderer, t.title, left + 14, y + 6, t == tab ? 0xFFFFFFFF : 0xFFAAADB5);
        }

        // Профиль снизу
        if (h > 180) {
            String name = textRenderer.trimToWidth(client.getSession().getUsername(), side - 16);
            c.drawTextWithShadow(textRenderer, name, left + 8, top + h - 26, 0xFFFFFFFF);
            c.drawTextWithShadow(textRenderer, "FERNO user", left + 8, top + h - 15, 0xFF8C8F98);
        }

        // Заголовок и поиск
        String title = search.isEmpty() ? tab.title : "Поиск";
        c.drawTextWithShadow(textRenderer, title, left + side + 10, top + 15, 0xFFFFFFFF);
        int searchWidth = Math.min(130, w - side - 80);
        int searchX = left + w - searchWidth - 8;
        Draw.round(c, searchX, top + 9, searchWidth, 20, 10, 0x25FFFFFF);
        String shown = search.isEmpty() ? "Поиск..." : textRenderer.trimToWidth(search + "_", searchWidth - 16);
        c.drawTextWithShadow(textRenderer, shown, searchX + 8, top + 15, search.isEmpty() ? 0xFF8C8F98 : 0xFFFFFFFF);
        c.fill(left + side + 1, top + 36, left + w - 1, top + 37, 0x30FFFFFF);

        if (settingsOpen()) {
            c.drawTextWithShadow(textRenderer, "Цвет клиента", left + side + 10, top + 50, 0xFFFFFFFF);
            for (int k = 0; k < Config.COLORS.length; k++) {
                int x = left + side + 10 + k * 28;
                if (k == Config.color) Draw.round(c, x - 2, top + 64, 24, 24, 12, 0xFFFFFFFF);
                Draw.round(c, x, top + 66, 20, 20, 10, Config.COLORS[k]);
            }
            return;
        }

        List<Config.Module> list = visible();
        if (list.isEmpty()) {
            c.drawTextWithShadow(textRenderer, "Ничего не найдено", left + side + 10, top + 48, 0xFFAAADB5);
        }
        c.enableScissor(left + side + 1, top + 39, left + w, top + h - 6);
        for (int k = 0; k < list.size(); k++) {
            Config.Module m = list.get(k);
            int x = cardX(k), y = cardY(k), cw = cardWidth();
            Draw.round(c, x, y, cw, 29, 8, m.enabled ? 0x38FFFFFF : 0x18FFFFFF);
            List<net.minecraft.text.OrderedText> lines = textRenderer.wrapLines(Text.literal(m.title), cw - 38);
            int textY = y + 15 - Math.min(2, lines.size()) * 5;
            for (int line = 0; line < Math.min(2, lines.size()); line++) {
                c.drawTextWithShadow(textRenderer, lines.get(line), x + 7, textY + line * 10 + 1, 0xFFFFFFFF);
            }
            Draw.round(c, x + cw - 28, y + 8, 23, 13, 6, m.enabled ? Config.accent() : 0x90000000);
            Draw.round(c, x + cw - (m.enabled ? 16 : 26), y + 10, 9, 9, 4, m.enabled ? 0xFFFFFFFF : 0xFF8C8F98);
        }
        c.disableScissor();
    }

    private static boolean inside(double mx, double my, int x, int y, int width, int height) {
        return mx >= x && mx < x + width && my >= y && my < y + height;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return super.mouseClicked(click, doubled);
        double mx = click.x(), my = click.y();

        int i = 0;
        for (Config.Tab t : Config.Tab.values()) {
            if (inside(mx, my, left + 7, top + 44 + i++ * 24, side - 14, 20)) {
                tab = t;
                search = "";
                scroll = 0;
                return true;
            }
        }
        if (settingsOpen()) {
            for (int k = 0; k < Config.COLORS.length; k++) {
                if (inside(mx, my, left + side + 10 + k * 28, top + 66, 20, 20)) {
                    Config.color = k;
                    Config.save();
                    return true;
                }
            }
        } else if (inside(mx, my, left + side, top + 39, w - side, h - 45)) {
            List<Config.Module> list = visible();
            for (int k = 0; k < list.size(); k++) {
                if (inside(mx, my, cardX(k), cardY(k), cardWidth(), 29)) {
                    list.get(k).enabled = !list.get(k).enabled;
                    Config.save();
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) (vertical * 17)));
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        int code = input.codepoint();
        if (code >= 32 && code != 127 && search.length() < 24) {
            search += Character.toString(code);
            scroll = 0;
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
            search = search.substring(0, search.offsetByCodePoints(search.length(), -1));
            scroll = 0;
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }
}
