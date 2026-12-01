package dev.ferno.visual;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Друзья: список, добавление по нику или из игроков на сервере и удаление */
public class FriendsScreen extends Screen {
    private static final int W = 430, H = 270;
    private static final int WHITE = 0xFFFFFFFF, DIM = 0xFF8C8F98, ONLINE = 0xFF000000 | Friends.GREEN;
    private static final int ROW = 30, TOP = 76, BOTTOM = H - 12, LEFT_W = 252, RIGHT_X = 272;

    private float scale = 1;
    private int left, top, scroll, serverScroll;
    private String typed = "", note = "";

    public FriendsScreen() {
        super(Text.literal("FERNO Друзья"));
    }

    @Override
    protected void init() {
        float fit = Math.min((width - 8) / (float) W, (height - 8) / (float) (H + ModelsButton.SPACE));
        scale = Math.max(0.4f, Math.min(Config.menuScale / 100f, fit));
        left = Math.round((width - W * scale) / 2);
        top = Math.round((height - (H - ModelsButton.SPACE) * scale) / 2);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** Ники игроков на сервере: все, кроме тебя */
    private List<String> online() {
        List<String> names = new ArrayList<>();
        if (client.getNetworkHandler() == null) return names;
        String self = client.getSession().getUsername();
        for (PlayerListEntry entry : client.getNetworkHandler().getPlayerList()) {
            String name = entry.getProfile().name();
            if (Names.valid(name) && !name.equalsIgnoreCase(self)) names.add(name);
        }
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    private static boolean has(List<String> names, String name) {
        for (String n : names) if (n.equalsIgnoreCase(name)) return true;
        return false;
    }

    /** Игроки на сервере, которых ещё нет в друзьях; если пишешь ник, только подходящие */
    private List<String> suggestions(List<String> online) {
        List<String> result = new ArrayList<>();
        String start = typed.toLowerCase(Locale.ROOT);
        for (String name : online) {
            if (!Friends.is(name) && name.toLowerCase(Locale.ROOT).startsWith(start)) result.add(name);
        }
        return result;
    }

    private static int visibleRows(int rowHeight) {
        return (BOTTOM - TOP) / rowHeight;
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        double mx = (mouseX - left) / scale, my = (mouseY - top) / scale;
        c.getMatrices().pushMatrix();
        c.getMatrices().translate((float) left, (float) top);
        c.getMatrices().scale(scale, scale);

        FriendsButton.render(c, W / 2, mx, my, true);
        Draw.round(c, 0, 0, W, H, 14, Draw.alpha(0x202329, Math.min(255, Config.menuOpacity * 255 / 100)));
        Draw.logo(c, 10, 8, 22);
        Draw.text(c, "Друзья", 40, 14, WHITE);
        List<String> online = online();
        List<String> friends = Friends.names();
        Draw.text(c, "всего: " + friends.size(), 90, 14, DIM);
        c.fill(1, 36, W - 1, 37, 0x30FFFFFF);

        // поле ника и кнопка
        Draw.round(c, 10, 46, LEFT_W - 72, 20, 8, 0x30FFFFFF);
        boolean blink = System.currentTimeMillis() / 500 % 2 == 0;
        Draw.text(c, typed.isEmpty() ? "Напиши ник друга..." : typed + (blink ? "|" : ""), 18, 51,
                typed.isEmpty() ? DIM : WHITE);
        boolean can = Names.valid(typed);
        int addX = 10 + LEFT_W - 66;
        Draw.round(c, addX, 46, 66, 20, 8, Draw.alpha(Config.accent(),
                !can ? 90 : inside(mx, my, addX, 46, 66, 20) ? 255 : 210));
        Draw.center(c, "Добавить", addX + 33, 51, WHITE);

        scroll = Math.max(0, Math.min(scroll, friends.size() - visibleRows(ROW)));
        if (friends.isEmpty()) {
            Draw.center(c, "Пока никого. Добавь друга по нику", 10 + LEFT_W / 2, 140, DIM);
        }
        for (int i = 0; i < visibleRows(ROW) && i + scroll < friends.size(); i++) {
            String name = friends.get(i + scroll);
            int y = TOP + i * ROW;
            Draw.round(c, 10, y, LEFT_W, ROW - 4, 9, inside(mx, my, 10, y, LEFT_W, ROW - 4) ? 0x30FFFFFF : 0x18FFFFFF);
            Draw.circle(c, 16, y + 3, 20, Draw.alpha(Config.accent(), 230));
            Draw.center(c, name.substring(0, 1).toUpperCase(Locale.ROOT), 26, y + 8, WHITE);
            boolean here = has(online, name);
            Draw.text(c, name, 44, y + 3, WHITE);
            Draw.text(c, here ? "на этом сервере" : "сейчас не здесь", 44, y + 14, here ? ONLINE : DIM);
            int x = 10 + LEFT_W - 26;
            boolean hover = inside(mx, my, x, y + 4, 18, 18);
            Draw.round(c, x, y + 4, 18, 18, 7, hover ? 0xE0E0483C : 0x28FFFFFF);
            Draw.center(c, "×", x + 9, y + 8, WHITE);
        }

        c.fill(RIGHT_X - 6, 46, RIGHT_X - 5, H - 12, 0x30FFFFFF);
        Draw.text(c, "Игроки здесь", RIGHT_X, 51, WHITE);
        List<String> found = suggestions(online);
        serverScroll = Math.max(0, Math.min(serverScroll, found.size() - visibleRows(22)));
        if (found.isEmpty()) Draw.text(c, "никого", RIGHT_X, TOP + 4, DIM);
        for (int i = 0; i < visibleRows(22) && i + serverScroll < found.size(); i++) {
            int y = TOP + i * 22;
            boolean hover = inside(mx, my, RIGHT_X, y, W - RIGHT_X - 10, 19);
            Draw.round(c, RIGHT_X, y, W - RIGHT_X - 10, 19, 7, hover ? 0x38FFFFFF : 0x14FFFFFF);
            Draw.text(c, Draw.trim(found.get(i + serverScroll), W - RIGHT_X - 36), RIGHT_X + 6, y + 5, WHITE);
            Draw.text(c, "+", W - 22, y + 5, ONLINE);
        }
        if (!note.isEmpty()) Draw.text(c, note, 10, H + 4, WHITE);
        c.getMatrices().popMatrix();
    }

    private void add(String name) {
        if (!Names.valid(name)) note = "Ник: латинские буквы, цифры и _";
        else if (!Friends.add(name)) note = name + " уже в друзьях";
        else {
            note = name + " теперь в друзьях";
            typed = "";
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return true;
        double mx = (click.x() - left) / scale, my = (click.y() - top) / scale;
        if (FriendsButton.hit(W / 2, mx, my)) {
            client.setScreen(new FernoScreen());
            return true;
        }
        if (inside(mx, my, 10 + LEFT_W - 66, 46, 66, 20)) add(typed);
        List<String> friends = Friends.names();
        for (int i = 0; i < visibleRows(ROW) && i + scroll < friends.size(); i++) {
            if (inside(mx, my, 10 + LEFT_W - 26, TOP + i * ROW + 4, 18, 18)) {
                String name = friends.get(i + scroll);
                Friends.remove(name);
                note = name + " удалён из друзей";
                return true;
            }
        }
        List<String> found = suggestions(online());
        for (int i = 0; i < visibleRows(22) && i + serverScroll < found.size(); i++) {
            if (inside(mx, my, RIGHT_X, TOP + i * 22, W - RIGHT_X - 10, 19)) {
                add(found.get(i + serverScroll));
                return true;
            }
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        int step = vertical > 0 ? -1 : 1;
        if ((mouseX - left) / scale >= RIGHT_X) serverScroll += step;
        else scroll += step;
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        int code = input.codepoint();
        if (typed.length() < 16 && (code < 128 && (Character.isLetterOrDigit(code) || code == '_'))) {
            typed += (char) code;
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (key == GLFW.GLFW_KEY_ESCAPE) client.setScreen(new FernoScreen());
        else if (key == GLFW.GLFW_KEY_RIGHT_SHIFT && typed.isEmpty()) close();
        else if (key == GLFW.GLFW_KEY_BACKSPACE && !typed.isEmpty()) typed = typed.substring(0, typed.length() - 1);
        else if (key == GLFW.GLFW_KEY_ENTER) add(typed);
        return true;
    }
}
