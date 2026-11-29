package dev.ferno.visual;

import java.util.Arrays;

/** Делает картинку брони светлой чёрно-белой, сохраняя перепады яркости между пикселями */
public final class Whiten {
    static void apply(int[] pixels) {
        int[] light = new int[pixels.length];
        int count = 0;
        for (int pixel : pixels) {
            if (pixel >>> 24 != 0) light[count++] = brightness(pixel);
        }
        if (count == 0) return;
        Arrays.sort(light, 0, count);
        // самые тёмные и самые светлые 3% не считаем, чтобы одна точка не портила всё
        int low = light[count * 3 / 100], high = light[Math.min(count - 1, count * 97 / 100)];
        for (int i = 0; i < pixels.length; i++) {
            int alpha = pixels[i] >>> 24;
            if (alpha == 0) continue;
            double part = high == low ? 1 : (brightness(pixels[i]) - low) / (double) (high - low);
            int value = (int) Math.round(Math.max(90, Math.min(255, 125 + 130 * part)));
            pixels[i] = (alpha << 24) | value << 16 | value << 8 | value;
        }
    }

    private static int brightness(int pixel) {
        return ((pixel >> 16 & 255) * 30 + (pixel >> 8 & 255) * 59 + (pixel & 255) * 11) / 100;
    }
}
