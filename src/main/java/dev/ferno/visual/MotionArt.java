package dev.ferno.visual;

/** Расчёты для частиц и анимаций. Без кода Майнкрафта */
public final class MotionArt {
    /** 0..1: быстро в начале и мягко в конце */
    public static float ease(float x) {
        float left = 1 - Math.max(0, Math.min(1, x));
        return 1 - left * left * left;
    }

    /** Плавно переходит через ключевые точки {время, значение}. Время точек растёт от 0 до 1 */
    public static float keys(float t, float... pairs) {
        if (t <= pairs[0]) return pairs[1];
        for (int i = 2; i < pairs.length; i += 2) {
            if (t <= pairs[i]) {
                float part = (t - pairs[i - 2]) / (pairs[i] - pairs[i - 2]);
                part = part * part * (3 - 2 * part);
                return pairs[i - 1] + (pairs[i + 1] - pairs[i - 1]) * part;
            }
        }
        return pairs[pairs.length - 1];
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
