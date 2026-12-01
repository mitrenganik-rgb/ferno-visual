package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import net.fabricmc.loader.api.FabricLoader;

/** Друзья: команды .friend в чате и зелёный ник в TAB и над головой */
public final class Friends {
    public static final int GREEN = 0x3DFF72;
    // ключ: ник маленькими буквами, значение: как написал игрок
    private static final Map<String, String> list = new TreeMap<>();

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("fernovisual-friends.txt");
    }

    public static void load() {
        if (!Files.exists(file())) return;
        try {
            for (String line : Files.readAllLines(file(), StandardCharsets.UTF_8)) {
                String name = line.trim();
                if (Names.valid(name)) list.put(name.toLowerCase(Locale.ROOT), name);
            }
        } catch (IOException e) {
            System.err.println("[FERNO] Не удалось прочитать друзей: " + e.getMessage());
        }
    }

    private static void save() {
        try {
            Files.write(file(), new ArrayList<>(list.values()), StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("[FERNO] Не удалось сохранить друзей: " + e.getMessage());
        }
    }

    public static List<String> names() {
        return new ArrayList<>(list.values());
    }

    public static boolean is(String name) {
        return list.containsKey(name.toLowerCase(Locale.ROOT));
    }

    /** false, если ник неправильный или уже есть */
    public static boolean add(String name) {
        if (!Names.valid(name) || is(name)) return false;
        list.put(name.toLowerCase(Locale.ROOT), name);
        save();
        return true;
    }

    public static void remove(String name) {
        if (list.remove(name.toLowerCase(Locale.ROOT)) != null) save();
    }

    /** Возвращает true, если это команда мода: тогда на сервер она не отправляется */
    public static boolean command(String message) {
        String[] words = message.trim().split("\\s+");
        String head = words[0].toLowerCase(Locale.ROOT);
        if (!head.equals(".friend") && !head.equals(".friends")) return false;
        String action = words.length > 1 ? words[1].toLowerCase(Locale.ROOT) : "help";
        String name = words.length > 2 ? words[2] : "";
        switch (action) {
            case "add" -> {
                if (!Names.valid(name)) say(plain("Напиши так: .friend add Ник", 0xFFFFFF));
                else if (is(name)) say(plain(name, GREEN).append(plain(" уже в друзьях", 0xFFFFFF)));
                else {
                    list.put(name.toLowerCase(Locale.ROOT), name);
                    save();
                    say(plain("+ ", GREEN).append(plain(name, GREEN)).append(plain(" теперь в друзьях", 0xFFFFFF)));
                }
            }
            case "delete", "del", "remove" -> {
                if (!Names.valid(name)) say(plain("Напиши так: .friend delete Ник", 0xFFFFFF));
                else {
                    String removed = list.remove(name.toLowerCase(Locale.ROOT));
                    if (removed == null) say(plain(name + " нет в друзьях", 0xFFFFFF));
                    else {
                        save();
                        say(plain("− ", 0xFF6B6B).append(plain(removed, 0xFF6B6B))
                                .append(plain(" удалён из друзей", 0xFFFFFF)));
                    }
                }
            }
            case "list" -> {
                if (list.isEmpty()) say(plain("Список друзей пуст", 0xFFFFFF));
                else say(plain("Друзья (" + list.size() + "): ", 0xFFFFFF)
                        .append(plain(String.join(", ", list.values()), GREEN)));
            }
            default -> say(plain(".friend add Ник  •  .friend delete Ник  •  .friend list", 0xFFFFFF));
        }
        return true;
    }

    private static MutableText plain(String text, int color) {
        return Draw.styled(text).styled(s -> s.withColor(color));
    }

    private static void say(Text text) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        mc.player.sendMessage(plain("FERNO » ", Config.accent() & 0xFFFFFF).append(text), false);
    }

    /** Красит ники друзей в зелёный, остальной текст (ранг, значки) оставляет как был */
    public static Text paint(Text original) {
        return paint(original, false);
    }

    /** Для чата: кроме цвета ставит звёздочку перед ником друга, чтобы его было сразу видно */
    public static Text chat(Text original) {
        return paint(original, true);
    }

    private static Text paint(Text original, boolean star) {
        if (original == null || list.isEmpty()) return original;
        // разбираем текст на буквы, запоминая стиль каждой; коды цвета § превращаем в стиль
        StringBuilder letters = new StringBuilder();
        List<Style> styles = new ArrayList<>();
        original.visit((style, piece) -> {
            Style current = style;
            for (int i = 0; i < piece.length(); i++) {
                char ch = piece.charAt(i);
                if (ch == '§' && i + 1 < piece.length()) {
                    current = legacy(current, style, piece.charAt(++i));
                    continue;
                }
                letters.append(ch);
                styles.add(current);
            }
            return Optional.empty();
        }, Style.EMPTY);

        List<int[]> found = Names.find(letters.toString(), list.values());
        if (found.isEmpty()) return original;
        for (int[] range : found) {
            for (int i = range[0]; i < range[1]; i++) styles.set(i, styles.get(i).withColor(GREEN));
        }
        MutableText result = Text.empty();
        java.util.Set<Integer> stars = new java.util.HashSet<>();
        if (star) for (int[] range : found) stars.add(range[0]);
        int start = 0;
        for (int i = 1; i <= letters.length(); i++) {
            if (i == letters.length() || stars.contains(i) || !styles.get(i).equals(styles.get(start))) {
                if (stars.contains(start)) result.append(Text.literal("★ ").setStyle(styles.get(start)));
                result.append(Text.literal(letters.substring(start, i)).setStyle(styles.get(start)));
                start = i;
            }
        }
        return result;
    }

    private static Style legacy(Style current, Style base, char code) {
        net.minecraft.util.Formatting format = net.minecraft.util.Formatting.byCode(code);
        if (format == null) return current;
        if (format == net.minecraft.util.Formatting.RESET) return base;
        return current.withExclusiveFormatting(format);
    }
}
