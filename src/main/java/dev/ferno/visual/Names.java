package dev.ferno.visual;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Поиск ника внутри строки с рангом и значками. Обычный Java-код без Minecraft */
public final class Names {
    private static boolean part(char ch) {
        return Character.isLetterOrDigit(ch) || ch == '_';
    }

    /** Где в тексте стоят эти ники отдельным словом: пары {начало, конец} */
    public static List<int[]> find(String text, Iterable<String> names) {
        List<int[]> found = new ArrayList<>();
        String low = text.toLowerCase(Locale.ROOT);
        if (low.length() != text.length()) return found;
        for (String name : names) {
            String n = name.toLowerCase(Locale.ROOT);
            if (n.isEmpty()) continue;
            for (int at = low.indexOf(n); at >= 0; at = low.indexOf(n, at + 1)) {
                int end = at + n.length();
                if ((at == 0 || !part(low.charAt(at - 1))) && (end == low.length() || !part(low.charAt(end)))) {
                    found.add(new int[]{at, end});
                }
            }
        }
        return found;
    }

    /** Ник игрока: буквы, цифры и подчёркивание */
    public static boolean valid(String name) {
        if (name.isEmpty() || name.length() > 16) return false;
        for (int i = 0; i < name.length(); i++) if (!part(name.charAt(i))) return false;
        return true;
    }
}
