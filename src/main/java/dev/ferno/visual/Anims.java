package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;

/** Animations: плавный чат, таб и хотбар */
public final class Anims {
    private static long chatAt, tabAt;
    private static boolean tabWasOpen;
    private static float selection = -1;
    private static long selectionAt;

    private static boolean on(String what) {
        return Config.Module.ANIMATIONS.active() && Config.Module.ANIMATIONS.flag(what);
    }

    public static void newMessage() {
        // если сообщения идут подряд, не дёргаем чат на каждом
        if (System.currentTimeMillis() - chatAt > 150) chatAt = System.currentTimeMillis();
    }

    /** На сколько пикселей чат сейчас сдвинут вниз */
    public static float chatShift() {
        if (!on("chat")) return 0;
        return 12 * (1 - MotionArt.ease((System.currentTimeMillis() - chatAt) / 220f));
    }

    /** На сколько пикселей таб сейчас сдвинут вверх. Вызывается каждый кадр */
    public static float tabShift() {
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean open = mc.options.playerListKey.isPressed();
        if (open && !tabWasOpen) tabAt = System.currentTimeMillis();
        tabWasOpen = open;
        if (!on("tab")) return 0;
        return 45 * (1 - MotionArt.ease((System.currentTimeMillis() - tabAt) / 240f));
    }

    /** Где сейчас рамка выбранного слота: плавно догоняет target (в пикселях) */
    public static float slide(float target) {
        long now = System.currentTimeMillis();
        float frame = Math.min(0.1f, (now - selectionAt) / 1000f);
        selectionAt = now;
        if (!on("hotbar") || selection < 0 || Math.abs(target - selection) > 400) selection = target;
        else selection += (target - selection) * (1 - (float) Math.exp(-22 * frame));
        return selection;
    }
}
