package dev.ferno.visual;

import java.util.Locale;

/** Какой это предмет сервера, по его названию. Обычный Java-код без Minecraft */
public final class ItemNames {
    /** id настройки с клавишей, название для игрока */
    public static final String[][] KINDS = {
            {"trap", "Трапка"}, {"pearl", "Перл"}, {"plast", "Пласт"}, {"snow", "Снежок"},
            {"tornado", "Огненный смерч"}, {"dust", "Явная пыль"}, {"disor", "Дезориентация"},
            {"wind", "Заряд ветра"}};

    /** Насколько название подходит: 0 не тот предмет */
    public static boolean matches(String kind, String rawName) {
        String name = rawName.replaceAll("§.", "").toLowerCase(Locale.ROOT).replace('-', ' ').replace('ё', 'е');
        return switch (kind) {
            case "trap" -> name.contains("трапка");
            case "pearl" -> name.contains("перл") || name.contains("эндер жемчуг")
                    || name.contains("жемчуг края") || name.contains("ender pearl");
            // «пластинка» и «пластина» это другие предметы
            case "plast" -> name.matches("(?s).*(?<!\\p{L})пласт(?!\\p{L}).*");
            case "snow" -> name.contains("снежок") || name.contains("снежный ком") || name.equals("snowball");
            case "tornado" -> name.contains("огненный смерч");
            case "dust" -> name.contains("явная пыль");
            case "disor" -> name.contains("дезориентац");
            case "wind" -> name.contains("заряд ветра") || name.equals("wind charge");
            default -> false;
        };
    }
}
