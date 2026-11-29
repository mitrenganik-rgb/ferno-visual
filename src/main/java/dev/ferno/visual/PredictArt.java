package dev.ferno.visual;

/** Как выглядят линия Predictions и отметка на её конце. Без кода Майнкрафта */
public final class PredictArt {
    private static final double TAU = Math.PI * 2;

    private static int color(int rgb, double alpha) {
        return ((int) Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
    }

    private static int whiten(int rgb, double part) {
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = rgb >> shift & 255;
            result |= (int) Math.round(a + (255 - a) * part) << shift;
        }
        return result;
    }

    /**
     * Светящаяся линия по точкам. Не доходит до последней точки на расстояние gap, как это
     * видно из глаз eye, чтобы аккуратно упереться в край отметки
     */
    public static void line(CircleArt.Sink out, double[][] points, double[] eye, double gap, int rgb, float width) {
        double[] end = points[points.length - 1];
        int count = 1;
        double[][] cut = new double[points.length][];
        cut[0] = points[0];
        for (int i = 1; i < points.length; i++) {
            if (seen(eye, points[i], end) > gap) {
                cut[count++] = points[i];
                continue;
            }
            // этот отрезок входит в отметку: обрываем ровно на её краю
            double[] from = points[i - 1];
            if (seen(eye, from, end) > gap) {
                double low = 0, high = 1;
                for (int step = 0; step < 24; step++) {
                    double middle = (low + high) / 2;
                    if (seen(eye, between(from, points[i], middle), end) > gap) low = middle;
                    else high = middle;
                }
                cut[count++] = between(from, points[i], low);
            }
            break;
        }
        // сначала всё свечение, потом вся сердцевина: так на стыках не видно пятен
        for (int i = 1; i < count; i++) segment(out, cut[i - 1], cut[i], color(rgb, 55), width * 2.8f);
        for (int i = 1; i < count; i++) segment(out, cut[i - 1], cut[i], color(whiten(rgb, 0.12), 255), width);
    }

    private static void segment(CircleArt.Sink out, double[] a, double[] b, int color, float width) {
        out.line(a[0], a[1], a[2], b[0], b[1], b[2], color, width);
    }

    /** Насколько точка далека от конца на экране: переносим её на ту же дальность от глаз */
    private static double seen(double[] eye, double[] point, double[] end) {
        double near = distance(eye, point);
        if (near < 1e-6) return distance(point, end);
        return distance(between(eye, point, distance(eye, end) / near), end);
    }

    private static double distance(double[] a, double[] b) {
        double x = a[0] - b[0], y = a[1] - b[1], z = a[2] - b[2];
        return Math.sqrt(x * x + y * y + z * z);
    }

    private static double[] between(double[] a, double[] b, double part) {
        return new double[]{a[0] + (b[0] - a[0]) * part, a[1] + (b[1] - a[1]) * part,
                a[2] + (b[2] - a[2]) * part};
    }

    /** Точка на плоскости отметки */
    private static double[] at(double[] c, double[] u, double[] v, double angle, double radius) {
        double a = Math.cos(angle) * radius, b = Math.sin(angle) * radius;
        return new double[]{c[0] + u[0] * a + v[0] * b, c[1] + u[1] * a + v[1] * b, c[2] + u[2] * a + v[2] * b};
    }

    private static void band(CircleArt.Sink out, double[] c, double[] u, double[] v, double inner, double outer,
                             double from, double to, int parts, int color) {
        for (int i = 0; i < parts; i++) {
            double a = from + (to - from) * i / parts, b = from + (to - from) * (i + 1) / parts;
            double[] p = at(c, u, v, a, inner), q = at(c, u, v, a, outer);
            double[] r = at(c, u, v, b, outer), s = at(c, u, v, b, inner);
            out.quad(new double[]{p[0], p[1], p[2], q[0], q[1], q[2], r[0], r[1], r[2], s[0], s[1], s[2]}, color);
        }
    }

    /**
     * Отметка на конце линии в плоскости с осями u и v: мягкое свечение, крутящиеся дуги и точка.
     * На игроке (target) добавляются четыре стрелки, смотрящие в центр
     */
    public static void marker(CircleArt.Sink out, double[] c, double[] u, double[] v, double radius, int rgb,
                              double time, boolean target) {
        for (int i = 0; i < 6; i++) {
            band(out, c, u, v, radius * i / 6, radius * (i + 1) / 6, 0, TAU, 32, color(rgb, 8 + i * 11));
        }
        for (int i = 0; i < 3; i++) {
            band(out, c, u, v, radius * (1 + i * 0.09), radius * (1.09 + i * 0.09), 0, TAU, 32,
                    color(rgb, 62 - i * 21));
        }
        band(out, c, u, v, radius * 0.91, radius * 1.0, 0, TAU, 48, color(whiten(rgb, 0.18), 255));
        // три дуги внутри крутятся
        for (int i = 0; i < 3; i++) {
            double start = time * 2.4 + TAU * i / 3;
            band(out, c, u, v, radius * 0.56, radius * 0.65, start, start + TAU / 5, 10,
                    color(whiten(rgb, 0.55), 235));
        }
        if (target) {
            double pulse = 0.08 * Math.sin(time * 7);
            for (int i = 0; i < 4; i++) {
                double a = -time * 1.3 + TAU * i / 4;
                double[] tip = at(c, u, v, a, radius * (1.18 + pulse));
                double[] left = at(c, u, v, a - 0.17, radius * (1.62 + pulse));
                double[] notch = at(c, u, v, a, radius * (1.47 + pulse));
                double[] right = at(c, u, v, a + 0.17, radius * (1.62 + pulse));
                out.quad(new double[]{tip[0], tip[1], tip[2], left[0], left[1], left[2], notch[0], notch[1],
                        notch[2], right[0], right[1], right[2]}, color(whiten(rgb, 0.1), 250));
            }
        }
        band(out, c, u, v, 0, radius * 0.17, 0, TAU, 20, color(rgb, 255));
        band(out, c, u, v, 0, radius * 0.095, 0, TAU, 16, 0xFFFFFFFF);
    }
}
