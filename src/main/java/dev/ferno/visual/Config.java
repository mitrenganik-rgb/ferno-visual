package dev.ferno.visual;

import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Функции мода и сохранение настроек в config/fernovisual.properties */
public final class Config {
    public enum Module {
        HIT("Эффект удара", Tab.VISUAL, true),
        FIRE("Огненные частицы", Tab.VISUAL, true),
        CROSSHAIR("Свой прицел", Tab.VISUAL, true),
        LOWHP("Low HP", Tab.VISUAL, true),
        WATERMARK("Водяной знак", Tab.HUD, true),
        INFO("FPS и CPS", Tab.HUD, true),
        KEYS("Клавиши", Tab.HUD, true),
        LIST("Список функций", Tab.HUD, true),
        CLOCK("Часы", Tab.HUD, true),
        PREDICT("Predictions", Tab.OTHER, false),
        OPTIMIZE("Оптимизация", Tab.OTHER, false),
        AUTOSPRINT("AutoSprint", Tab.MOVEMENT, false);

        public final String title;
        public final Tab tab;
        public final boolean byDefault;
        public boolean enabled;

        Module(String title, Tab tab, boolean byDefault) {
            this.title = title;
            this.tab = tab;
            this.byDefault = byDefault;
            this.enabled = byDefault;
        }
    }

    public enum Tab {
        VISUAL("Visual"), HUD("HUD"), MOVEMENT("Movement"), OTHER("Прочее"), SETTINGS("Настройки");

        public final String title;

        Tab(String title) {
            this.title = title;
        }
    }

    /** Перетаскиваемые части HUD. Позиция хранится долей экрана; -1 значит место по умолчанию */
    public enum Element {
        WATERMARK, INFO, LIST, KEYS, CLOCK;

        public float x = -1;
        public float y = -1;
    }

    public static final int[] COLORS = {
            0xFFFF5A1F, 0xFFFF3B3B, 0xFFFF2D75, 0xFFF48FB1, 0xFFD946EF, 0xFFA66BFF,
            0xFF6366F1, 0xFF3B82F6, 0xFF38D5FF, 0xFF2DD4BF, 0xFF4ADE80, 0xFFFFC23D};

    public static int color = 0;
    public static int menuScale = 100;     // 70..130 %
    public static int menuOpacity = 82;    // 30..100 %
    public static int lowHpOpacity = 55;   // 10..100 %
    public static int lowHpHearts = 4;     // 1..10 сердец
    public static boolean lowHpPulse = true;
    public static boolean lowHpAccent = false;

    /** Настройки графики до включения оптимизации, чтобы вернуть их обратно */
    public static String savedVideo = "";

    public static int accent() {
        return COLORS[color];
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("fernovisual.properties");
    }

    private static int number(Properties p, String key, int def, int min, int max) {
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(p.getProperty(key, String.valueOf(def)))));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static float fraction(Properties p, String key) {
        try {
            float v = Float.parseFloat(p.getProperty(key, "-1"));
            return v >= 0 && v <= 1 ? v : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static void load() {
        if (!Files.exists(file())) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(file())) {
            p.load(in);
        } catch (IOException | IllegalArgumentException e) {
            return;
        }
        for (Module m : Module.values()) {
            m.enabled = Boolean.parseBoolean(p.getProperty(m.name(), String.valueOf(m.byDefault)));
        }
        for (Element e : Element.values()) {
            e.x = fraction(p, "hud." + e.name() + ".x");
            e.y = fraction(p, "hud." + e.name() + ".y");
        }
        color = number(p, "color", 0, 0, COLORS.length - 1);
        // В версии 1.0.0 было 5 цветов в другом порядке
        if (!p.containsKey("menuScale")) {
            int[] old = {0, 3, 8, 5, 11};
            color = old[Math.min(color, 4)];
        }
        menuScale = number(p, "menuScale", 100, 70, 130);
        menuOpacity = number(p, "menuOpacity", 82, 30, 100);
        lowHpOpacity = number(p, "lowHpOpacity", 55, 10, 100);
        lowHpHearts = number(p, "lowHpHearts", 4, 1, 10);
        lowHpPulse = Boolean.parseBoolean(p.getProperty("lowHpPulse", "true"));
        lowHpAccent = Boolean.parseBoolean(p.getProperty("lowHpAccent", "false"));
        savedVideo = p.getProperty("savedVideo", "");
    }

    public static void save() {
        Properties p = new Properties();
        for (Module m : Module.values()) p.setProperty(m.name(), String.valueOf(m.enabled));
        for (Element e : Element.values()) {
            p.setProperty("hud." + e.name() + ".x", String.valueOf(e.x));
            p.setProperty("hud." + e.name() + ".y", String.valueOf(e.y));
        }
        p.setProperty("color", String.valueOf(color));
        p.setProperty("menuScale", String.valueOf(menuScale));
        p.setProperty("menuOpacity", String.valueOf(menuOpacity));
        p.setProperty("lowHpOpacity", String.valueOf(lowHpOpacity));
        p.setProperty("lowHpHearts", String.valueOf(lowHpHearts));
        p.setProperty("lowHpPulse", String.valueOf(lowHpPulse));
        p.setProperty("lowHpAccent", String.valueOf(lowHpAccent));
        p.setProperty("savedVideo", savedVideo);
        try (OutputStream out = Files.newOutputStream(file())) {
            p.store(out, "FERNO VISUAL");
        } catch (IOException e) {
            System.err.println("[FERNO] Не удалось сохранить настройки: " + e.getMessage());
        }
    }
}
