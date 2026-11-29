package dev.ferno.visual;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Достаёт цену из описания лота. Обычный Java-код без Minecraft */
public final class Prices {
    /** value: само число; unit: true, если это цена за одну штуку */
    public record Price(double value, boolean unit) {
    }

    private static final Pattern NUMBER = Pattern.compile(
            "(\\d+(?:[ \\u00a0\\u202f,.']\\d+)*)\\s*(?:(кк|kk|млрд|млн|тыс|к|k|м|m|b)(?![a-zа-яё]))?");
    private static final Pattern PER_ONE = Pattern.compile(
            "за\\s*(?:1(?!\\d)\\s*)?(?:шт(?:уку|ука|\\.)?|ед(?:иницу|\\.)?)|за\\s*1(?![\\d ,.]*\\d)\\.?|(?:per|for)\\s*(?:1\\s*)?(?:item|unit)|\\beach\\b");

    /** Из всех строк описания берём цену всего лота, а если её нет, то цену за штуку */
    public static Price find(List<String> lines) {
        Price unit = null;
        for (boolean keywordsOnly : new boolean[]{true, false}) {
            for (String raw : lines) {
                String line = raw.replaceAll("§.", "").toLowerCase(Locale.ROOT);
                // серверы часто подменяют русские буквы похожими латинскими
                String russian = line.replace('a', 'а').replace('e', 'е').replace('o', 'о').replace('c', 'с');
                boolean keyword = russian.contains("цена") || russian.contains("стоимост") || line.contains("price");
                if (keywordsOnly ? !keyword : !(line.contains("$") || line.contains("монет"))) continue;
                Matcher each = PER_ONE.matcher(russian);
                boolean perOne = each.find();
                // убираем "за 1 шт", чтобы единицу не принять за цену
                String rest = perOne ? line.substring(0, each.start()) + " " + line.substring(each.end()) : line;
                double value = lastNumber(rest);
                if (value < 0) continue;
                if (!perOne) return new Price(value, false);
                if (unit == null) unit = new Price(value, true);
            }
            if (unit != null) return unit;
        }
        return null;
    }

    private static double lastNumber(String text) {
        Matcher m = NUMBER.matcher(text);
        double result = -1;
        while (m.find()) {
            String digits = m.group(1).replaceAll("[ \\u00a0\\u202f']", "");
            String suffix = m.group(2);
            // "1.5к" и "12.50" это дроби, а "1,000" и "1.000.000" это разделители тысяч
            boolean fraction = digits.matches("\\d+[.,]\\d{1,2}")
                    || (suffix != null && digits.matches("\\d+[.,]\\d+"));
            String plain = fraction ? digits.replace(',', '.') : digits.replaceAll("[.,]", "");
            try {
                double value = Double.parseDouble(plain);
                if (suffix != null) {
                    value *= switch (suffix) {
                        case "к", "k", "тыс" -> 1e3;
                        case "кк", "kk", "м", "m", "млн" -> 1e6;
                        default -> 1e9;
                    };
                }
                result = value;
            } catch (NumberFormatException ignored) {
                // не число, идём дальше
            }
        }
        return result;
    }

    /** 1250000 превращает в "1 250 000" */
    public static String format(double value) {
        String text = value == Math.floor(value)
                ? String.format(Locale.US, "%,.0f", value) : String.format(Locale.US, "%,.2f", value);
        return text.replace(',', ' ');
    }
}
