package dev.ferno.visual;

import java.util.Locale;

/** Узнаёт по тексту сервера, что идёт бой. Без Майнкрафта, чтобы можно было проверить отдельно */
public final class CombatText {
    private static final String[] BAR = {"pvp", "пвп", "режим боя", "режиме боя", "режиме pvp", "в бою", "до конца боя", "combat"};
    private static final String[] CHAT = {"режим боя", "режиме боя", "режим pvp", "режиме pvp", "pvp режим",
            "pvp-режим", "режим пвп", "режиме пвп", "пвп режим", "пвп-режим", "вы вступили в бой", "вы в бою",
            "вы начали бой", "вас атаковал", "in combat", "combat tag"};
    private static final String[] OVER = {"вышли из", "вышел из", "окончен", "закончен", "закончил", "завершен",
            "завершён", "больше не", "можете выйти", "no longer"};

    static boolean bar(String text) {
        String s = text.toLowerCase(Locale.ROOT);
        return has(s, BAR) && !has(s, OVER);
    }

    static boolean starts(String text) {
        String s = text.toLowerCase(Locale.ROOT);
        return has(s, CHAT) && !has(s, OVER);
    }

    private static boolean has(String text, String[] words) {
        for (String word : words) if (text.contains(word)) return true;
        return false;
    }
}
