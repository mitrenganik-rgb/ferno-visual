package dev.ferno.visual;

import net.minecraft.client.gui.DrawContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Кулдауны и серверные уведомления сверху как плашка с таймером: «Телепорт 12s» и полоска.
 * Читаем сообщения сервера из чата и из строки над хотбаром, ищем слова про кд и число секунд
 */
public final class Notices {
    private static final String[] WORDS = {"кд", "кулдаун", "перезаряд", "подожд", "cooldown", "wait",
            "нельзя использовать", "не так быстро"};
    /** Эти слова считаем кулдауном, только если рядом есть число секунд */
    private static final String[] WEAK = {"осталось", "через"};
    private static final Pattern SECONDS = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*(?:сек|с\\b|s\\b|sec|second)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern MINUTES = Pattern.compile("(\\d+)\\s*(?:мин|m\\b|min)", Pattern.CASE_INSENSITIVE);
    private static final Pattern COLON = Pattern.compile("(?:кд|cooldown|осталось)\\D{0,6}(\\d+)", Pattern.CASE_INSENSITIVE);

    private record Plate(String title, long start, long end, long seen) {}

    private static final List<Plate> plates = new ArrayList<>();

    /** Из сообщения сервера. true, если это было уведомление про кулдаун */
    public static boolean message(String raw) {
        if (!Config.Module.NOTICES.active() || raw == null) return false;
        String text = raw.replaceAll("§.", "").replaceAll("\\s+", " ").trim();
        String lower = text.toLowerCase(Locale.ROOT);
        boolean cooldown = false;
        for (String word : WORDS) {
            if (lower.contains(word)) {
                cooldown = true;
                break;
            }
        }
        double seconds = 0;
        Matcher m = SECONDS.matcher(lower);
        if (m.find()) seconds = Double.parseDouble(m.group(1).replace(',', '.'));
        if (!cooldown && seconds > 0) {
            for (String word : WEAK) if (lower.contains(word)) cooldown = true;
        }
        if (!cooldown || text.length() > 140 || text.length() < 3) return false;
        Matcher mm = MINUTES.matcher(lower);
        if (mm.find()) seconds += Integer.parseInt(mm.group(1)) * 60;
        if (seconds <= 0) {
            Matcher c = COLON.matcher(lower);
            if (c.find()) seconds = Integer.parseInt(c.group(1));
        }
        if (seconds <= 0) seconds = 3;
        if (seconds > 3600) return false;
        long now = System.currentTimeMillis();
        String title = title(text);
        // тот же кулдаун, который сервер пишет каждую секунду, обновляем, а не плодим плашки
        for (int i = 0; i < plates.size(); i++) {
            Plate p = plates.get(i);
            if (p.title().equals(title)) {
                plates.set(i, new Plate(title, p.start(), now + (long) (seconds * 1000), now));
                return true;
            }
        }
        if (plates.size() >= 3) plates.remove(0);
        plates.add(new Plate(title, now, now + (long) (seconds * 1000), now));
        return true;
    }

    /** Короткий заголовок: текст без чисел и лишних слов, не длиннее 24 знаков */
    private static String title(String text) {
        String t = text.replaceAll("\\d+(?:[.,]\\d+)?\\s*(?:сек\\S*|с\\b|s\\b|мин\\S*)?", "").replaceAll("[\\[\\]()«»]", "")
                .replaceAll("\\s+", " ").replaceAll("^[\\s:\\-–—|]+|[\\s:\\-–—|]+$", "").trim();
        if (t.isEmpty()) t = "Кулдаун";
        if (t.length() > 26) t = t.substring(0, 25) + "…";
        return t;
    }

    public static void render(DrawContext c, int width) {
        if (!Config.Module.NOTICES.active() || plates.isEmpty()) return;
        long now = System.currentTimeMillis();
        plates.removeIf(p -> now >= p.end());
        int y = 36;
        for (Plate p : plates) {
            double left = (p.end() - now) / 1000.0;
            double total = Math.max(1, (p.end() - p.start()) / 1000.0);
            String time = left >= 10 ? String.valueOf((int) Math.ceil(left)) + "s" : String.format(Locale.ROOT, "%.1fs", left);
            int w = Math.max(120, Draw.width(p.title()) + Draw.width(time) + 36);
            int x = (width - w) / 2;
            Draw.round(c, x - 1, y - 1, w + 2, 34, 12, 0x30FFFFFF);
            Draw.round(c, x, y, w, 32, 11, 0xEA23252D);
            Draw.text(c, p.title(), x + 12, y + 6, 0xFFFFFFFF);
            Draw.text(c, time, x + w - 12 - Draw.width(time), y + 6, 0xFFD6DAE4);
            int bar = w - 24;
            Draw.round(c, x + 12, y + 22, bar, 4, 2, 0x40FFFFFF);
            int fill = (int) Math.max(3, Math.min(bar, bar * Math.min(1, left / total)));
            Draw.round(c, x + 12, y + 22, fill, 4, 2, 0xFFFFFFFF);
            y += 38;
        }
    }
}
