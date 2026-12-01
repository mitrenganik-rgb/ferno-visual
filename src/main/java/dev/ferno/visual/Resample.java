package dev.ferno.visual;

/**
 * Качественное изменение размера картинки: при уменьшении каждый пиксель берёт ровно свою
 * долю исходных, при увеличении плавная кубическая кривая. Без кода Майнкрафта
 */
public final class Resample {
    /** Какие пиксели источника и с каким весом дают один пиксель результата */
    private record Taps(int[] first, float[][] weights) {
    }

    private static Taps taps(int from, int to) {
        int[] first = new int[to];
        float[][] weights = new float[to][];
        double step = from / (double) to;
        for (int i = 0; i < to; i++) {
            if (step > 1) {
                double a = i * step, b = Math.min(from, (i + 1) * step);
                int start = (int) a, end = Math.min(from, (int) Math.ceil(b));
                float[] w = new float[Math.max(1, end - start)];
                for (int k = 0; k < w.length; k++) {
                    w[k] = (float) ((Math.min(b, start + k + 1) - Math.max(a, start + k)) / (b - a));
                }
                first[i] = start;
                weights[i] = w;
            } else {
                double center = (i + 0.5) * step - 0.5;
                int base = (int) Math.floor(center);
                float t = (float) (center - base);
                first[i] = base - 1;
                weights[i] = new float[]{
                        t * (-0.5f + t * (1 - 0.5f * t)), 1 + t * t * (-2.5f + 1.5f * t),
                        t * (0.5f + t * (2 - 1.5f * t)), t * t * (-0.5f + 0.5f * t)};
            }
        }
        return new Taps(first, weights);
    }

    /** src: пиксели ARGB по строкам. Возвращает картинку w на h */
    public static int[][] resize(int[][] src, int w, int h) {
        int sh = src.length, sw = src[0].length;
        if (sw == w && sh == h) return src;
        Taps across = taps(sw, w), down = taps(sh, h);
        // сначала по ширине; цвет умножен на прозрачность, чтобы края не темнели
        float[][] mid = new float[sh][w * 4];
        for (int y = 0; y < sh; y++) {
            for (int x = 0; x < w; x++) {
                float a = 0, r = 0, g = 0, b = 0;
                float[] weights = across.weights()[x];
                for (int k = 0; k < weights.length; k++) {
                    int c = src[y][Math.max(0, Math.min(sw - 1, across.first()[x] + k))];
                    float alpha = (c >>> 24) * weights[k];
                    a += alpha;
                    r += (c >> 16 & 255) * alpha;
                    g += (c >> 8 & 255) * alpha;
                    b += (c & 255) * alpha;
                }
                mid[y][x * 4] = a;
                mid[y][x * 4 + 1] = r;
                mid[y][x * 4 + 2] = g;
                mid[y][x * 4 + 3] = b;
            }
        }
        int[][] out = new int[h][w];
        float[] sum = new float[w * 4];
        for (int y = 0; y < h; y++) {
            java.util.Arrays.fill(sum, 0);
            float[] weights = down.weights()[y];
            for (int k = 0; k < weights.length; k++) {
                float[] row = mid[Math.max(0, Math.min(sh - 1, down.first()[y] + k))];
                for (int i = 0; i < sum.length; i++) sum[i] += row[i] * weights[k];
            }
            for (int x = 0; x < w; x++) {
                float a = sum[x * 4];
                if (a < 0.5f) continue;
                out[y][x] = clamp(a) << 24 | clamp(sum[x * 4 + 1] / a) << 16 | clamp(sum[x * 4 + 2] / a) << 8
                        | clamp(sum[x * 4 + 3] / a);
            }
        }
        return out;
    }

    private static int clamp(float v) {
        return Math.max(0, Math.min(255, Math.round(v)));
    }
}
