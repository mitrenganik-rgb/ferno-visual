package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;

/** FrameSync: пока игра не нужна (окно свёрнуто, меню), кадры ограничены; вернулся и FPS прежний */
public final class FrameSync {
    private static int saved = -1;

    public static void tick(MinecraftClient mc) {
        if (mc.options == null) return;
        Config.Module m = Config.Module.FRAMESYNC;
        boolean limit = false;
        if (m.active()) {
            if (m.flag("unfocus") && !mc.isWindowFocused()) limit = true;
            if (m.flag("menus") && mc.world != null && mc.currentScreen != null && mc.isWindowFocused()) limit = true;
        }
        Integer now = mc.options.getMaxFps().getValue();
        if (limit) {
            int cap = m.value("limit");
            if (saved < 0) saved = now;
            if (now != cap) mc.options.getMaxFps().setValue(cap);
        } else {
            restore(mc);
        }
    }

    public static void restore(MinecraftClient mc) {
        if (saved >= 0 && mc.options != null) {
            mc.options.getMaxFps().setValue(saved);
            saved = -1;
        }
    }
}
