package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** Мягкий звук при включении и выключении функции */
public final class Sounds {
    private static boolean[] last;
    private static long played;
    private static SoundEvent on, off;

    /** Каждый тик сравниваем с прошлым: так ловится меню, bind, крестик и авто-выключение */
    public static void tick(MinecraftClient mc) {
        Config.Module[] all = Config.Module.values();
        if (last == null) {
            last = new boolean[all.length];
            for (Config.Module m : all) last[m.ordinal()] = m.enabled;
            return;
        }
        int changed = 0;
        boolean turnedOn = false;
        for (Config.Module m : all) {
            if (last[m.ordinal()] == m.enabled) continue;
            last[m.ordinal()] = m.enabled;
            changed++;
            turnedOn = m.enabled;
        }
        // если поменялось сразу много функций (загрузили конфиг), звук всё равно один
        if (changed > 0) play(mc, changed > 1 || turnedOn);
    }

    public static void play(MinecraftClient mc, boolean enabled) {
        if (!Config.sounds || System.currentTimeMillis() - played < 60) return;
        played = System.currentTimeMillis();
        if (on == null) {
            on = SoundEvent.of(Identifier.of("fernovisual", "toggle_on"));
            off = SoundEvent.of(Identifier.of("fernovisual", "toggle_off"));
        }
        mc.getSoundManager().play(PositionedSoundInstance.ui(enabled ? on : off, 1f, Config.soundVolume / 100f));
    }
}
