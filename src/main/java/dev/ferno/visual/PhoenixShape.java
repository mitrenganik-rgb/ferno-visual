package dev.ferno.visual;

/** Форма и цвет крыла феникса. Без кода Майнкрафта */
public final class PhoenixShape {
    public static final int SPAN = 18, BANDS = 4;

    /**
     * Точка крыла. u от 0 (у спины) до 1 (кончик), v от 0 (верхний край) до 1 (кончики перьев),
     * flap это фаза взмаха. Возвращает: наружу, вверх, назад
     */
    public static double[] point(double u, double v, double flap) {
        // верхний край выгнут дугой и у кончика плавно опускается
        double lead = 0.46 * Math.sin(u * Math.PI * 0.80) - 0.30 * u * u * u * u;
        double chord = (0.20 + 0.50 * Math.sin(Math.PI * (0.10 + 0.66 * u))) * (1 - 0.90 * Math.pow(u, 5));
        double up = lead - chord * v;
        // перья по нижнему краю: каждое второе заметно длиннее, к кончику крыла они свисают
        if (v > 0.999) {
            long tooth = Math.round(u * SPAN);
            if (tooth % 2 == 1) up -= 0.08 + 0.14 * Math.sin(Math.PI * Math.min(1, u * 0.92));
        }
        double wave = Math.sin(flap - u * 1.5);
        up += 0.30 * Math.pow(u, 1.5) * wave;
        // к кончику крыло загибается назад, при взмахе сильнее
        double back = u * u * (0.34 + 0.20 * Math.cos(flap - u * 1.5)) + 0.07 * v;
        return new double[]{0.08 + 1.38 * u, up, back};
    }

    /** Цвет куска: сверху тёмно-красный, к перьям оранжевый, на кончиках жёлтый */
    public static int color(double u, double v) {
        int low = mix(0xE83A0A, 0xFFC02A, Math.min(1, u * 1.2));
        int top = mix(0x520604, 0xD8300A, u * u);
        int middle = mix(0xB5140A, 0xFF7A10, u * u);
        if (v < 0.5) return mix(top, middle, v * 2);
        return mix(middle, low, (v - 0.5) * 2);
    }

    private static int mix(int a, int b, double part) {
        int out = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int from = a >> shift & 255, to = b >> shift & 255;
            out |= (int) Math.round(from + (to - from) * part) << shift;
        }
        return out;
    }
}
