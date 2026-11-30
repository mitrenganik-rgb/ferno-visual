package dev.ferno.visual;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Что предложить, пока пишешь команду .friend. Без кода Майнкрафта */
public final class ChatSuggest {
    /** text: что окажется в чате после выбора, hint: пояснение справа */
    public record Line(String text, String hint) {
    }

    public static final int MAX = 6;

    public static List<Line> find(String typed, List<String> online, List<String> friends, String self) {
        List<Line> found = new ArrayList<>();
        String low = typed.toLowerCase(Locale.ROOT);
        if (low.length() < 2 || !low.startsWith(".")) return found;
        int space = low.indexOf(' ');
        if (space < 0) {
            if (".friend".startsWith(low)) found.add(new Line(".friend ", "друзья"));
            return found;
        }
        if (!low.substring(0, space).equals(".friend")) return found;
        String rest = low.substring(space + 1);
        int second = rest.indexOf(' ');
        if (second < 0) {
            String[][] actions = {{"add", "добавить друга"}, {"delete", "удалить друга"}, {"list", "список друзей"}};
            for (String[] action : actions) {
                if (!action[0].startsWith(rest)) continue;
                String full = ".friend " + action[0] + (action[0].equals("list") ? "" : " ");
                if (!full.equals(low)) found.add(new Line(full, action[1]));
            }
            return found;
        }
        String action = rest.substring(0, second);
        String start = rest.substring(second + 1);
        boolean add = action.equals("add");
        if (!add && !action.equals("delete")) return found;
        for (String name : add ? online : friends) {
            String small = name.toLowerCase(Locale.ROOT);
            if (!small.startsWith(start) || small.equals(start) || !Names.valid(name)) continue;
            if (add && (name.equalsIgnoreCase(self)
                    || friends.stream().anyMatch(f -> f.equalsIgnoreCase(name)))) continue;
            found.add(new Line(".friend " + action + " " + name, add ? "в игре" : "друг"));
            if (found.size() == MAX) break;
        }
        return found;
    }
}
