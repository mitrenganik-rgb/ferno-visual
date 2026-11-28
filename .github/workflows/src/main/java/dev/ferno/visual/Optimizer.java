package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;

/** Лёгкие настройки графики. При выключении возвращает прежние */
public final class Optimizer {
    public static void tick(MinecraftClient mc) {
        boolean applied = !Config.savedVideo.isEmpty();
        if (Config.Module.OPTIMIZE.enabled == applied) return;

        if (Config.Module.OPTIMIZE.enabled) {
            Config.savedVideo = mc.options.getEntityShadows().getValue() + ";"
                    + mc.options.getCloudRenderMode().getValue().name() + ";"
                    + mc.options.getBiomeBlendRadius().getValue() + ";"
                    + mc.options.getEntityDistanceScaling().getValue();
            mc.options.getEntityShadows().setValue(false);
            mc.options.getCloudRenderMode().setValue(CloudRenderMode.OFF);
            mc.options.getBiomeBlendRadius().setValue(0);
            mc.options.getEntityDistanceScaling().setValue(Math.min(0.75, mc.options.getEntityDistanceScaling().getValue()));
        } else {
            try {
                String[] old = Config.savedVideo.split(";");
                mc.options.getEntityShadows().setValue(Boolean.parseBoolean(old[0]));
                mc.options.getCloudRenderMode().setValue(CloudRenderMode.valueOf(old[1]));
                mc.options.getBiomeBlendRadius().setValue(Integer.parseInt(old[2]));
                mc.options.getEntityDistanceScaling().setValue(Double.parseDouble(old[3]));
            } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
                System.err.println("[FERNO] Не удалось вернуть настройки графики");
            }
            Config.savedVideo = "";
        }
        mc.options.write();
        Config.save();
    }
}
