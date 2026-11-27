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
        HIT("Эффект удара", Tab.EFFECTS),
        FIRE("Огненные частицы", Tab.EFFECTS),
        CROSSHAIR("Свой прицел", Tab.EFFECTS),
        WATERMARK("Водяной знак", Tab.HUD),
        INFO("FPS и CPS", Tab.HUD),
        KEYS("Клавиши", Tab.HUD),
        LIST("Список функций", Tab.HUD),
        CLOCK("Часы", Tab.HUD);

        public final String title;
        public final Tab tab;
        public boolean enabled = true;

        Module(String title, Tab tab) {
            this.title = title;
            this.tab = tab;
        }
    }

    public enum Tab {
        HOME("Главная"), EFFECTS("Эффекты"), HUD("HUD"), SETTINGS("Настройки");

        public final String title;

        Tab(String title) {
            this.title = title;
        }
    }

    public static final int[] COLORS = {0xFFFF5A1F, 0xFFF48FB1, 0xFF38D5FF, 0xFFA66BFF, 0xFFFFC23D};
    public static int color = 0;

    public static int accent() {
        return COLORS[color];
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("fernovisual.properties");
    }

    public static void load() {
        if (!Files.exists(file())) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(file())) {
            p.load(in);
        } catch (IOException | IllegalArgumentException e) {
            return;
        }
        for (Module m : Module.values()) m.enabled = Boolean.parseBoolean(p.getProperty(m.name(), "true"));
        try {
            color = Math.floorMod(Integer.parseInt(p.getProperty("color", "0")), COLORS.length);
        } catch (NumberFormatException e) {
            color = 0;
        }
    }

    public static void save() {
        Properties p = new Properties();
        for (Module m : Module.values()) p.setProperty(m.name(), String.valueOf(m.enabled));
        p.setProperty("color", String.valueOf(color));
        try (OutputStream out = Files.newOutputStream(file())) {
            p.store(out, "FERNO VISUAL");
        } catch (IOException e) {
            System.err.println("[FERNO] Не удалось сохранить настройки: " + e.getMessage());
        }
    }
}
