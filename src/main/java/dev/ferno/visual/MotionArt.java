package dev.ferno.visual;

/** Расчёты для частиц и анимаций. Без кода Майнкрафта */
public final class MotionArt {
    /** 0..1: быстро в начале и мягко в конце */
    public static float ease(float x) {
        float left = 1 - Math.max(0, Math.min(1, x));
        return 1 - left * left * left;
    }

    /**
     * Плавно проходит через ключевые точки {время, значение}. Время точек растёт от 0 до 1.
     * Если движение идёт дальше в ту же сторону, в точке оно не останавливается. Останавливается
     * только там, где разворачивается или стоит на месте, и за ключевые значения не вылетает
     */
    public static float keys(float t, float... pairs) {
        if (t <= pairs[0]) return pairs[1];
        for (int i = 2; i < pairs.length; i += 2) {
            if (t <= pairs[i]) {
                float width = pairs[i] - pairs[i - 2];
                float x = (t - pairs[i - 2]) / width;
                float y0 = pairs[i - 1], y1 = pairs[i + 1];
                float m0 = slope(pairs, i - 2) * width, m1 = slope(pairs, i) * width;
                float x2 = x * x, x3 = x2 * x;
                return (2 * x3 - 3 * x2 + 1) * y0 + (x3 - 2 * x2 + x) * m0
                        + (-2 * x3 + 3 * x2) * y1 + (x3 - x2) * m1;
            }
        }
        return pairs[pairs.length - 1];
    }

    /** Скорость в ключевой точке с номером at в массиве */
    private static float slope(float[] p, int at) {
        if (at < 2 || at + 2 >= p.length) return 0;
        float before = (p[at + 1] - p[at - 1]) / (p[at] - p[at - 2]);
        float after = (p[at + 3] - p[at + 1]) / (p[at + 2] - p[at]);
        if (before * after <= 0) return 0;
        return 2 * before * after / (before + after);
    }

    /** Куда долетела капля за t секунд: возвращает x, y, z. Ниже пола не падает и там замирает */
    public static double[] fall(double x, double y, double z, double vx, double vy, double vz, double gravity,
                                double floor, double t) {
        double height = y + vy * t - gravity * t * t / 2;
        double flown = t;
        if (height < floor && gravity > 0) {
            // время касания пола: после него капля лежит на месте
            double root = vy * vy + 2 * gravity * Math.max(0, y - floor);
            flown = (vy + Math.sqrt(root)) / gravity;
            height = floor;
        }
        return new double[]{x + vx * flown, height, z + vz * flown};
    }
}
