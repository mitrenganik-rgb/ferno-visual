package dev.ferno.visual;

import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Сохранённые конфиги. Каждый это строчка «название TAB код» */
public final class Profiles {
    public static final int MAX = 30;
    private static LinkedHashMap<String, String> list;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("fernovisual-configs.txt");
    }

    private static Map<String, String> all() {
        if (list != null) return list;
        list = new LinkedHashMap<>();
        if (Files.exists(file())) {
            try {
                for (String line : Files.readAllLines(file(), StandardCharsets.UTF_8)) {
                    int tab = line.indexOf('\t');
                    if (tab > 0) list.put(line.substring(0, tab), line.substring(tab + 1));
                }
            } catch (IOException e) {
                System.err.println("[FERNO] Не прочитались конфиги: " + e.getMessage());
            }
        }
        return list;
    }

    public static List<String> names() {
        return new ArrayList<>(all().keySet());
    }

    public static String code(String name) {
        return all().get(name);
    }

    /** Пустое название заменяется на «Конфиг N». Одинаковое название перезаписывает старый */
    public static String put(String name, String code) {
        name = name.replace('\t', ' ').trim();
        for (int i = 1; name.isEmpty(); i++) {
            if (!all().containsKey("Конфиг " + i)) name = "Конфиг " + i;
        }
        if (!all().containsKey(name) && all().size() >= MAX) return null;
        all().put(name, code);
        write();
        return name;
    }

    public static void remove(String name) {
        all().remove(name);
        write();
    }

    private static void write() {
        List<String> lines = new ArrayList<>();
        all().forEach((name, code) -> lines.add(name + "\t" + code));
        try {
            Files.write(file(), lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("[FERNO] Не сохранились конфиги: " + e.getMessage());
        }
    }
}
