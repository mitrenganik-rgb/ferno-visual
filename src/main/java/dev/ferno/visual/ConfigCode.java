package dev.ferno.visual;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.CRC32;
import java.util.zip.Inflater;

/**
 * Превращает настройки в короткий код для друга и обратно. Без кода Майнкрафта.
 * Вместо названия настройки в коде лежит его 3-байтовый отпечаток, поэтому код маленький.
 * Старые длинные коды FERNO1- тоже читаются
 */
public final class ConfigCode {
    private static final String HEAD = "F2-";
    private static final String NAMED = "FV-";
    private static final String OLD = "FERNO1-";
    private static final int LIMIT = 100_000;
    private static final String CROSSHAIR = "crosshair";
    private static final int CELLS = 225;
    /** Что за значение записано: целое число, да/нет, доля от 0 до 1, рисунок прицела */
    private static final int NUMBER = 0, BOOL = 1, FRACTION = 2, PICTURE = 3;

    static int mark(String key) {
        int hash = 0x811C9DC5;
        for (byte b : key.getBytes(StandardCharsets.UTF_8)) hash = (hash ^ (b & 255)) * 0x01000193;
        return (hash >>> 24 ^ hash) & 0xFFFFFF;
    }

    public static String encode(Map<String, String> values) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new TreeMap<>(values).forEach((key, value) -> {
            if (key.equals("ferno")) return;
            int mark = mark(key);
            out.write(mark >> 16);
            out.write(mark >> 8);
            out.write(mark);
            if (key.equals(CROSSHAIR)) {
                number(out, PICTURE);
                byte[] cells = new byte[(CELLS + 7) / 8];
                for (int i = 0; i < CELLS && i < value.length(); i++) {
                    if (value.charAt(i) == '1') cells[i / 8] |= (byte) (1 << i % 8);
                }
                out.write(cells, 0, cells.length);
            } else if (value.equals("true") || value.equals("false")) {
                number(out, (value.equals("true") ? 4 : 0) | BOOL);
            } else if (value.indexOf('.') >= 0) {
                number(out, (long) Math.round(Float.parseFloat(value) * 1000) << 2 | FRACTION);
            } else {
                long n = Long.parseLong(value);
                // отрицательные числа записываем так же коротко, как положительные
                number(out, ((n << 1) ^ (n >> 63)) << 2 | NUMBER);
            }
        });
        int check = check(out.toByteArray(), out.size());
        out.write(check >> 8);
        out.write(check);
        return HEAD + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
    }

    /** Код вида FV-Имя~данные. Пробелы в имени заменяются на «_», чтобы код не ломался при пересылке */
    public static String named(String code, String name) {
        String clean = code.replaceAll("\\s+", "");
        String body;
        if (clean.startsWith(NAMED)) body = clean.substring(clean.indexOf('~') + 1);
        else if (clean.startsWith(HEAD)) body = clean.substring(HEAD.length());
        else return code;
        String safe = name.trim().replaceAll("\\s+", "_").replace("~", "");
        if (safe.length() > 24) safe = safe.substring(0, 24);
        return NAMED + safe + "~" + body;
    }

    /** Имя конфига из кода FV-Имя~данные или null */
    public static String nameOf(String code) {
        if (code == null) return null;
        String clean = code.replaceAll("\\s+", "");
        int tilde = clean.indexOf('~');
        if (!clean.startsWith(NAMED) || tilde <= NAMED.length()) return null;
        return clean.substring(NAMED.length(), tilde).replace('_', ' ');
    }

    private static int check(byte[] data, int length) {
        CRC32 crc = new CRC32();
        crc.update(data, 0, length);
        return (int) (crc.getValue() & 0xFFFF);
    }

    private static void number(ByteArrayOutputStream out, long n) {
        while (n > 127) {
            out.write((int) (n & 127) | 128);
            n >>>= 7;
        }
        out.write((int) n);
    }

    /** null, если это не наш код или он испорчен. known: все названия настроек, которые знает мод */
    public static Map<String, String> decode(String code, Collection<String> known) {
        if (code == null) return null;
        // при пересылке в код могли попасть пробелы и переносы строк
        String clean = code.replaceAll("\\s+", "");
        if (clean.length() > LIMIT) return null;
        if (clean.startsWith(OLD)) return old(clean.substring(OLD.length()));
        if (clean.startsWith(NAMED)) {
            int tilde = clean.indexOf('~');
            if (tilde < 0) return null;
            clean = HEAD + clean.substring(tilde + 1);
        }
        if (!clean.startsWith(HEAD)) return null;
        try {
            byte[] data = Base64.getUrlDecoder().decode(clean.substring(HEAD.length()));
            int end = data.length - 2;
            if (end < 0 || check(data, end) != ((data[end] & 255) << 8 | data[end + 1] & 255)) return null;
            Map<Integer, String> names = new HashMap<>();
            for (String key : known) names.put(mark(key), key);
            Map<String, String> values = new LinkedHashMap<>();
            values.put("ferno", "1");
            int[] at = {0};
            while (at[0] < end) {
                int mark = (data[at[0]++] & 255) << 16 | (data[at[0]++] & 255) << 8 | data[at[0]++] & 255;
                long packed = 0;
                for (int shift = 0; ; shift += 7) {
                    int b = data[at[0]++];
                    packed |= (long) (b & 127) << shift;
                    if ((b & 128) == 0) break;
                    if (shift > 56) return null;
                }
                String value;
                int kind = (int) (packed & 3);
                long rest = packed >>> 2;
                if (kind == PICTURE) {
                    StringBuilder cells = new StringBuilder();
                    for (int i = 0; i < CELLS; i++) cells.append((data[at[0] + i / 8] >> i % 8 & 1) == 1 ? '1' : '0');
                    at[0] += (CELLS + 7) / 8;
                    value = cells.toString();
                } else if (kind == BOOL) {
                    value = String.valueOf(rest == 1);
                } else if (kind == FRACTION) {
                    value = String.valueOf(rest / 1000f);
                } else {
                    value = String.valueOf((rest >>> 1) ^ -(rest & 1));
                }
                // настройку из другой версии мода просто пропускаем
                String key = names.get(mark);
                if (key != null) values.put(key, value);
            }
            return at[0] == end ? values : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static Map<String, String> old(String body) {
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(Base64.getUrlDecoder().decode(body));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] part = new byte[1024];
            while (!inflater.finished()) {
                int read = inflater.inflate(part);
                if (read == 0 || out.size() > LIMIT) return null;
                out.write(part, 0, read);
            }
            Map<String, String> values = new LinkedHashMap<>();
            for (String line : out.toString(StandardCharsets.UTF_8).split("\n")) {
                int at = line.indexOf('=');
                if (at > 0) values.put(line.substring(0, at), line.substring(at + 1));
            }
            return values.containsKey("ferno") ? values : null;
        } catch (Exception e) {
            return null;
        } finally {
            inflater.end();
        }
    }
}
