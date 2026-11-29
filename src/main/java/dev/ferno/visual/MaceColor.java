package dev.ferno.visual;

/** Цвет булавы: 0 красный, около 0.65 оранжевый, дальше плавно к зелёному */
public final class MaceColor {
    static int at(float ready) {
        float t = Math.max(0f, Math.min(1f, ready));
        if (t >= 1f) return 0xFF2BFF5E;
        if (t < 0.65f) return blend(0xFF2020, 0xFF8A12, t / 0.65f);
        // оранжевый, жёлтый, салатовый
        if (t < 0.85f) return blend(0xFF8A12, 0xFFE21C, (t - 0.65f) / 0.2f);
        return blend(0xFFE21C, 0x8CFF3A, (t - 0.85f) / 0.15f);
    }

    private static int blend(int a, int b, float t) {
        return 0xFF000000 | Draw.mix(a, b, t);
    }
}
