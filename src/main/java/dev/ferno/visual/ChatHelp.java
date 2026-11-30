package dev.ferno.visual;

import dev.ferno.visual.mixin.ChatScreenAccessor;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.network.PlayerListEntry;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.List;

/** Список подсказок над чатом: Tab подставляет первую строчку */
public final class ChatHelp {
    private static List<ChatSuggest.Line> suggestions(ChatScreen chat) {
        TextFieldWidget field = ((ChatScreenAccessor) chat).ferno$field();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (field == null || mc.player == null) return List.of();
        String typed = field.getText();
        if (!typed.startsWith(".")) return List.of();
        List<String> online = new ArrayList<>();
        if (mc.getNetworkHandler() != null) {
            for (PlayerListEntry entry : mc.getNetworkHandler().getPlayerList()) {
                online.add(entry.getProfile().name());
            }
        }
        online.sort(String.CASE_INSENSITIVE_ORDER);
        return ChatSuggest.find(typed, online, Friends.names(), mc.player.getName().getString());
    }

    public static void attach(ChatScreen chat) {
        ScreenEvents.afterRender(chat).register((screen, context, mouseX, mouseY, delta) -> render(chat, context));
        ScreenKeyboardEvents.allowKeyPress(chat).register((screen, input) -> {
            if (input.key() != GLFW.GLFW_KEY_TAB) return true;
            List<ChatSuggest.Line> lines = suggestions(chat);
            if (lines.isEmpty()) return true;
            ((ChatScreenAccessor) chat).ferno$field().setText(lines.get(0).text());
            return false;
        });
    }

    private static void render(ChatScreen chat, DrawContext c) {
        List<ChatSuggest.Line> lines = suggestions(chat);
        if (lines.isEmpty()) return;
        int width = 120;
        for (ChatSuggest.Line line : lines) {
            width = Math.max(width, Draw.width(line.text()) + Draw.width(line.hint()) + 28);
        }
        int height = lines.size() * 13 + 18;
        int y = chat.height - 18 - height;
        c.createNewRootLayer();
        Draw.round(c, 3, y, width, height, 7, 0xE815171D);
        for (int i = 0; i < lines.size(); i++) {
            int row = y + 4 + i * 13;
            if (i == 0) Draw.round(c, 6, row - 2, width - 6, 13, 4, Draw.alpha(Config.accent(), 90));
            Draw.text(c, lines.get(i).text(), 10, row, 0xFFFFFFFF);
            Draw.text(c, lines.get(i).hint(), width - 5 - Draw.width(lines.get(i).hint()), row, 0xFFAAADB5);
        }
        Draw.text(c, "Tab: подставить первое", 10, y + height - 12, 0xFF8C8F98);
    }
}
