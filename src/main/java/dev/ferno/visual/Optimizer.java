package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.entity.decoration.painting.PaintingEntity;
import net.minecraft.particle.ParticlesMode;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/** Оптимизация: настройки графики для FPS и скрытие далёких мелочей. При выключении всё возвращает */
public final class Optimizer {
    public static void tick(MinecraftClient mc) {
        Config.Module m = Config.Module.OPTIMIZE;
        boolean applied = !Config.savedVideo.isEmpty();
        String wanted = m.enabled ? signature() : "";
        if (applied == m.enabled && (!applied || Config.savedVideo.startsWith(wanted + ";"))) return;

        if (applied) restore(mc.options);
        Config.savedVideo = m.enabled ? wanted + ";" + apply(mc.options) : "";
        mc.options.write();
        Config.save();
    }

    /** Меняется, когда меняешь настройки функции: тогда применяем заново */
    private static String signature() {
        Config.Module m = Config.Module.OPTIMIZE;
        return "v2:" + m.value("level") + m.value("particles") + m.value("effects") + m.value("world")
                + m.value("distance") + m.value("vsync");
    }

    private static String apply(GameOptions o) {
        Config.Module m = Config.Module.OPTIMIZE;
        boolean max = m.value("level") == 1;
        StringBuilder saved = new StringBuilder();
        if (m.flag("particles")) {
            change(saved, "particles", o.getParticles(),
                    old -> max ? ParticlesMode.MINIMAL : old == ParticlesMode.ALL ? ParticlesMode.DECREASED : old,
                    Enum::name);
        }
        if (m.flag("effects")) {
            change(saved, "shadows", o.getEntityShadows(), old -> false, String::valueOf);
            change(saved, "clouds", o.getCloudRenderMode(), old -> CloudRenderMode.OFF, Enum::name);
            change(saved, "blur", o.getMenuBackgroundBlurriness(), old -> 0, String::valueOf);
        }
        if (m.flag("world")) {
            change(saved, "biome", o.getBiomeBlendRadius(), old -> 0, String::valueOf);
            change(saved, "transparency", o.getImprovedTransparency(), old -> false, String::valueOf);
            change(saved, "fade", o.getChunkFade(), old -> 0.0, String::valueOf);
            if (max) {
                change(saved, "ao", o.getAo(), old -> false, String::valueOf);
                change(saved, "leaves", o.getCutoutLeaves(), old -> false, String::valueOf);
            }
        }
        if (m.flag("distance")) {
            change(saved, "view", o.getViewDistance(), old -> Math.min(old, max ? 6 : 10), String::valueOf);
            change(saved, "simulation", o.getSimulationDistance(), old -> Math.min(old, max ? 5 : 8),
                    String::valueOf);
            change(saved, "entities", o.getEntityDistanceScaling(), old -> Math.min(old, max ? 0.5 : 0.75),
                    String::valueOf);
        }
        if (m.flag("vsync")) {
            change(saved, "vsync", o.getEnableVsync(), old -> false, String::valueOf);
            // 260 в игре значит «без ограничения»
            change(saved, "fps", o.getMaxFps(), old -> 260, String::valueOf);
        }
        return saved.toString();
    }

    private static <T> void change(StringBuilder saved, String key, SimpleOption<T> option, UnaryOperator<T> next,
                                   Function<T, String> text) {
        T old = option.getValue();
        saved.append(key).append('=').append(text.apply(old)).append(';');
        T value = next.apply(old);
        if (!value.equals(old)) option.setValue(value);
    }

    private static void restore(GameOptions o) {
        String[] parts = Config.savedVideo.split(";");
        // так настройки записывала версия 1.6.0: тени; облака; смешивание; дальность существ
        if (!Config.savedVideo.startsWith("v2:") && parts.length >= 4) {
            parts = new String[]{"", "shadows=" + parts[0], "clouds=" + parts[1], "biome=" + parts[2],
                    "entities=" + parts[3]};
        }
        Map<String, String> old = new LinkedHashMap<>();
        for (String part : parts) {
            int at = part.indexOf('=');
            if (at > 0) old.put(part.substring(0, at), part.substring(at + 1));
        }
        back(old, "particles", o.getParticles(), ParticlesMode::valueOf);
        back(old, "shadows", o.getEntityShadows(), Boolean::valueOf);
        back(old, "clouds", o.getCloudRenderMode(), CloudRenderMode::valueOf);
        back(old, "blur", o.getMenuBackgroundBlurriness(), Integer::valueOf);
        back(old, "biome", o.getBiomeBlendRadius(), Integer::valueOf);
        back(old, "transparency", o.getImprovedTransparency(), Boolean::valueOf);
        back(old, "fade", o.getChunkFade(), Double::valueOf);
        back(old, "ao", o.getAo(), Boolean::valueOf);
        back(old, "leaves", o.getCutoutLeaves(), Boolean::valueOf);
        back(old, "view", o.getViewDistance(), Integer::valueOf);
        back(old, "simulation", o.getSimulationDistance(), Integer::valueOf);
        back(old, "entities", o.getEntityDistanceScaling(), Double::valueOf);
        back(old, "vsync", o.getEnableVsync(), Boolean::valueOf);
        back(old, "fps", o.getMaxFps(), Integer::valueOf);
    }

    private static <T> void back(Map<String, String> old, String key, SimpleOption<T> option,
                                 Function<String, T> parse) {
        String text = old.get(key);
        if (text == null) return;
        try {
            option.setValue(parse.apply(text));
        } catch (IllegalArgumentException e) {
            System.err.println("[FERNO] Не удалось вернуть настройку графики " + key);
        }
    }

    /**
     * Прятать ли мелочь вдалеке: выпавшие вещи, шарики опыта, стойки, рамки и картины.
     * Игроков, мобов и стойки с надписями не трогаем
     */
    public static boolean hides(Entity entity, double cameraX, double cameraY, double cameraZ) {
        Config.Module m = Config.Module.OPTIMIZE;
        if (!m.enabled || !m.flag("cull")) return false;
        boolean small = entity instanceof ItemEntity || entity instanceof ExperienceOrbEntity
                || entity instanceof ArmorStandEntity || entity instanceof ItemFrameEntity
                || entity instanceof PaintingEntity;
        if (!small || entity.hasCustomName()) return false;
        double range = m.value("range");
        return entity.squaredDistanceTo(cameraX, cameraY, cameraZ) > range * range;
    }
}
