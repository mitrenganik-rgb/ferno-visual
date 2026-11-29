package dev.ferno.visual;

/**
 * Рисунок Jump circles: из каких кусочков он состоит. Здесь нет кода Майнкрафта,
 * всё рисуется вокруг точки 0,0,0, высота это y
 */
public final class CircleArt {
    /** Куда складывать кусочки */
    public interface Sink {
        /** Четыре угла: x, y, z подряд */
        void quad(double[] corners, int color);

        void line(double x1, double y1, double z1, double x2, double y2, double z2, int color, float width);

        void point(double x, double y, double z, int color, float size);
    }

    private static final double TAU = Math.PI * 2;

    /**
     * @param style  0 круг, 1 лотос, 2 иней
     * @param time   прошедшая часть жизни круга от 0 до 1
     * @param radius полный радиус в блоках
     * @param base   цвет 0xRRGGBB
     */
    public static void draw(Sink out, int style, double time, double radius, int base) {
        double t = Math.max(0, Math.min(1, time));
        double fade = Math.min(1, (1 - t) * 2.4);
        // раскрывается быстро и чуть пружинит
        double x = Math.min(1, t * 2.4) - 1;
        double grow = 1 + 2.2 * x * x * x + 1.2 * x * x;
        double r = radius * Math.max(0.02, grow);
        if (style == 0) circle(out, t, r, base, fade);
        else if (style == 1) lotus(out, t, r, base, fade, Math.max(0, Math.min(1, grow)));
        else frost(out, t, r, base, fade, Math.max(0, Math.min(1, grow)));
    }

    // ───── общие детали ─────

    private static int color(int rgb, double alpha) {
        return ((int) Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
    }

    private static int mix(int a, int b, double part) {
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int one = a >> shift & 255, two = b >> shift & 255;
            result |= (int) Math.round(one + (two - one) * Math.max(0, Math.min(1, part))) << shift;
        }
        return result;
    }

    private static double[] corners(double[] a, double[] b, double[] c, double[] d) {
        return new double[]{a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]};
    }

    private static double[] at(double angle, double radius, double y) {
        return new double[]{Math.cos(angle) * radius, y, Math.sin(angle) * radius};
    }

    private static void band(Sink out, double inner, double outer, double y, int color, int parts) {
        for (int i = 0; i < parts; i++) {
            double a = TAU * i / parts, b = TAU * (i + 1) / parts;
            out.quad(corners(at(a, inner, y), at(a, outer, y), at(b, outer, y), at(b, inner, y)), color);
        }
    }

    /** Свечение на земле: чем ближе к краю, тем ярче */
    private static void glow(Sink out, double r, int rgb, double strength) {
        for (int i = 0; i < 9; i++) {
            double from = i / 9.0, to = (i + 1) / 9.0;
            band(out, r * from, r * to, 0.004, color(rgb, strength * (0.12 + Math.pow(to, 3.2))), 36);
        }
        for (int i = 0; i < 4; i++) {
            band(out, r * (1 + i * 0.055), r * (1 + (i + 1) * 0.055), 0.004,
                    color(rgb, strength * 0.62 * Math.pow(1 - i / 4.0, 2)), 36);
        }
    }

    /** Яркая окружность с мягким ореолом */
    private static void neon(Sink out, double r, double y, int rgb, double alpha, float width) {
        for (int i = 0; i < 48; i++) {
            double[] a = at(TAU * i / 48, r, y), b = at(TAU * (i + 1) / 48, r, y);
            out.line(a[0], a[1], a[2], b[0], b[1], b[2], color(rgb, alpha * 0.28), width * 3);
            out.line(a[0], a[1], a[2], b[0], b[1], b[2], color(mix(rgb, 0xFFFFFF, 0.55), alpha), width);
        }
    }

    /** Стенка света, которая растёт вверх от края и тает */
    private static void wall(Sink out, double r, double height, int rgb, double alpha) {
        int slices = 6;
        for (int s = 0; s < slices; s++) {
            double low = height * s / slices, high = height * (s + 1) / slices;
            int shade = color(rgb, alpha * Math.pow(1 - s / (double) slices, 1.8));
            for (int i = 0; i < 36; i++) {
                double a = TAU * i / 36, b = TAU * (i + 1) / 36;
                out.quad(corners(at(a, r, low), at(b, r, low), at(b, r, high), at(a, r, high)), shade);
            }
        }
    }

    private static double noise(int i, int salt) {
        double v = Math.sin(i * 127.1 + salt * 311.7) * 43758.5453;
        return v - Math.floor(v);
    }

    /** Искры, которые взлетают и кружатся */
    private static void sparks(Sink out, double t, double r, int rgb, double fade, int count, double rise) {
        for (int i = 0; i < count; i++) {
            double life = Math.min(1, t * (0.8 + noise(i, 3) * 0.8));
            double angle = noise(i, 1) * TAU + t * (1.2 + noise(i, 4) * 2);
            double far = r * (0.25 + 0.85 * noise(i, 2));
            double[] p = at(angle, far, 0.05 + life * rise * (0.3 + noise(i, 5)));
            double shine = 255 * fade * (0.55 + 0.45 * Math.sin(t * 38 + i * 2.7));
            out.point(p[0], p[1], p[2], color(rgb, shine * 0.35), 9f);
            out.point(p[0], p[1], p[2], color(mix(rgb, 0xFFFFFF, 0.75), shine), 3.5f);
        }
    }

    // ───── круг ─────

    private static void circle(Sink out, double t, double r, int base, double fade) {
        int hot = mix(base, 0xFFFFFF, 0.5);
        glow(out, r, base, 150 * fade);
        wall(out, r, 0.55 * Math.sin(Math.PI * Math.min(1, t * 1.15)) + 0.05, base, 150 * fade);
        neon(out, r, 0.02, base, 255 * fade, 3.5f);
        neon(out, r * 0.74, 0.02, base, 190 * fade, 2f);
        // деления между двумя кольцами крутятся
        for (int i = 0; i < 24; i++) {
            double a = TAU * i / 24 + t * 2.6;
            double length = i % 3 == 0 ? 0.92 : 0.84;
            double[] p = at(a, r * 0.78, 0.02), q = at(a, r * length, 0.02);
            out.line(p[0], p[1], p[2], q[0], q[1], q[2], color(hot, 220 * fade), 2.5f);
        }
        // три кометы с хвостами бегут по кругу
        for (int k = 0; k < 3; k++) {
            double head = -t * 7 + TAU * k / 3;
            for (int i = 0; i < 18; i++) {
                double a = head + i * 0.075, b = head + (i + 1) * 0.075;
                double power = 1 - i / 18.0;
                double wide = r * 0.075 * power;
                out.quad(corners(at(a, r * 0.57 - wide, 0.03), at(a, r * 0.57 + wide, 0.03),
                        at(b, r * 0.57 + wide, 0.03), at(b, r * 0.57 - wide, 0.03)),
                        color(mix(base, 0xFFFFFF, power * 0.7), 235 * power * fade));
            }
        }
        // второе кольцо отрывается и взлетает
        neon(out, r * (1 - 0.35 * t), 0.05 + t * 1.15, base, 200 * fade * (1 - t), 2.5f);
        sparks(out, t, r, base, fade, 26, 1.3);
    }

    // ───── лотос ─────

    private static void lotus(Sink out, double t, double r, int base, double fade, double open) {
        glow(out, r * 1.08, base, 105 * fade);
        neon(out, r * 1.12, 0.015, base, 170 * fade, 2f);
        double turn = t * 0.9;
        // от внешнего слоя к внутреннему: каждый следующий короче и поднят выше
        layer(out, 12, turn, r * 0.18, r * 1.04, 0.012, 0.10 + 0.10 * open, 0.98,
                mix(base, 0x2A0060, 0.30), base, fade * 0.88);
        layer(out, 9, -turn * 0.8 + 0.2, r * 0.12, r * 0.78, 0.03, 0.30 * open, 1.0,
                base, mix(base, 0xFFFFFF, 0.38), fade * 0.92);
        layer(out, 6, turn * 1.5, r * 0.07, r * 0.50, 0.05, 0.40 * open, 1.05,
                mix(base, 0xFFFFFF, 0.35), mix(base, 0xFFFFFF, 0.78), fade);
        // тычинки в середине
        for (int i = 0; i < 12; i++) {
            double a = TAU * i / 12 - turn * 2;
            double[] foot = at(a, r * 0.04, 0.05), tip = at(a, r * 0.17, 0.05 + 0.22 * open);
            out.line(foot[0], foot[1], foot[2], tip[0], tip[1], tip[2], color(0xFFE27A, 235 * fade), 2f);
            out.point(tip[0], tip[1], tip[2], color(0xFFF6C0, 255 * fade), 5f);
        }
        band(out, 0, r * 0.075, 0.07, color(0xFFD65C, 235 * fade), 18);
        // оторвавшиеся лепестки кружат над цветком
        for (int i = 0; i < 9; i++) {
            double a = noise(i, 9) * TAU + t * 2.4;
            double far = r * (0.55 + 0.65 * noise(i, 10));
            double high = 0.08 + t * (0.5 + noise(i, 11));
            double[] c = at(a, far, high);
            double size = r * 0.09, swing = a * 3 + t * 9;
            double[] front = {c[0] + Math.cos(swing) * size, high + 0.02, c[2] + Math.sin(swing) * size};
            double[] back = {c[0] - Math.cos(swing) * size, high - 0.02, c[2] - Math.sin(swing) * size};
            double[] left = {c[0] - Math.sin(swing) * size * 0.45, high + 0.03, c[2] + Math.cos(swing) * size * 0.45};
            double[] right = {c[0] + Math.sin(swing) * size * 0.45, high + 0.03, c[2] - Math.cos(swing) * size * 0.45};
            out.quad(corners(front, left, back, right), color(mix(base, 0xFFFFFF, 0.5), 215 * fade));
        }
        sparks(out, t, r, base, fade, 18, 1.0);
    }

    private static void layer(Sink out, int count, double turn, double from, double to, double y, double lift,
                              double wide, int inner, int outer, double fade) {
        int steps = 8;
        double half = Math.PI / count * wide;
        for (int i = 0; i < count; i++) {
            double angle = turn + TAU * i / count;
            double[][] left = new double[steps + 1][], right = new double[steps + 1][], middle = new double[steps + 1][];
            for (int s = 0; s <= steps; s++) {
                double u = s / (double) steps;
                // узкий у основания, широкий в середине, острый кончик
                double w = half * Math.pow(Math.sin(Math.PI * Math.min(1, u * 0.86 + 0.07)), 0.8) * (1 - Math.pow(u, 5));
                double far = from + (to - from) * u;
                double up = y + lift * u * u;
                left[s] = at(angle - w, far, up);
                right[s] = at(angle + w, far, up);
                // серединка чуть ниже краёв, лепесток получается чашечкой
                middle[s] = at(angle, far, up - 0.025 * Math.sin(Math.PI * u));
            }
            for (int s = 0; s < steps; s++) {
                double u = (s + 0.5) / steps;
                int fill = mix(inner, outer, u);
                out.quad(corners(left[s], middle[s], middle[s + 1], left[s + 1]),
                        color(fill, (95 + 100 * u) * fade));
                out.quad(corners(middle[s], right[s], right[s + 1], middle[s + 1]),
                        color(mix(fill, 0xFFFFFF, 0.18), (95 + 100 * u) * fade));
                edge(out, left[s], left[s + 1], mix(outer, 0xFFFFFF, 0.6), 255 * fade, 2.2f);
                edge(out, right[s], right[s + 1], mix(outer, 0xFFFFFF, 0.6), 255 * fade, 2.2f);
                if (s < steps - 2) edge(out, middle[s], middle[s + 1], 0xFFFFFF, 120 * fade, 1.2f);
            }
        }
    }

    private static void edge(Sink out, double[] a, double[] b, int rgb, double alpha, float width) {
        out.line(a[0], a[1], a[2], b[0], b[1], b[2], color(rgb, alpha), width);
    }

    // ───── иней ─────

    private static void frost(Sink out, double t, double r, int base, double fade, double open) {
        int ice = mix(base, 0xFFFFFF, 0.55);
        glow(out, r * 1.05, base, 120 * fade);
        double turn = t * 0.5;
        neon(out, r * 1.12, 0.015, base, 160 * fade, 2f);
        // два шестиугольника
        for (int i = 0; i < 6; i++) {
            double a = turn + TAU * i / 6, b = turn + TAU * (i + 1) / 6;
            edge(out, at(a, r * 0.52, 0.025), at(b, r * 0.52, 0.025), ice, 235 * fade, 3f);
            edge(out, at(a + TAU / 12, r * 0.30, 0.025), at(b + TAU / 12, r * 0.30, 0.025), ice, 200 * fade, 2f);
            out.quad(corners(at(0, 0, 0.018), at(a, r * 0.30, 0.018), at((a + b) / 2, r * 0.27, 0.018),
                    at(b, r * 0.30, 0.018)), color(ice, 90 * fade));
        }
        for (int i = 0; i < 6; i++) {
            double angle = turn + TAU * i / 6;
            blade(out, 0, 0, angle, r, r * 0.075, ice, fade);
            for (double where : new double[]{0.40, 0.62, 0.80}) {
                double[] root = at(angle, r * where, 0);
                double length = r * 0.42 * (1.08 - where);
                for (int side = -1; side <= 1; side += 2) {
                    blade(out, root[0], root[2], angle + side * Math.PI / 3.4, length, r * 0.034, ice, fade);
                }
            }
            // ледяные шипы вырастают на концах и между лучами
            spike(out, at(angle, r * 0.93, 0), r * 0.085, 0.62 * open, base, fade);
            spike(out, at(angle + TAU / 12, r * 0.74, 0), r * 0.065, 0.36 * open, base, fade);
            spike(out, at(angle + TAU / 12 + 0.17, r * 0.82, 0), r * 0.04, 0.2 * open, base, fade);
        }
        spike(out, new double[]{0, 0, 0}, r * 0.07, 0.26 * open, base, fade);
        // маленькие снежинки взлетают
        for (int i = 0; i < 14; i++) {
            double[] c = at(noise(i, 21) * TAU + t * 1.3, r * (0.2 + noise(i, 22)),
                    0.1 + t * (0.4 + noise(i, 23)));
            double size = 0.045 + 0.04 * noise(i, 24);
            for (int k = 0; k < 3; k++) {
                double a = Math.PI * k / 3 + t * 4;
                double dx = Math.cos(a) * size, dy = Math.sin(a) * size;
                out.line(c[0] - dx, c[1] - dy, c[2], c[0] + dx, c[1] + dy, c[2], color(0xFFFFFF, 220 * fade), 1.6f);
            }
        }
        sparks(out, t, r, base, fade, 20, 0.9);
    }

    /** Плоский луч в форме кристалла со светлой жилкой */
    private static void blade(Sink out, double x, double z, double angle, double length, double half, int rgb,
                              double fade) {
        double dx = Math.cos(angle), dz = Math.sin(angle);
        double[] from = {x, 0.03, z};
        double[] left = {x + dx * length * 0.62 - dz * half, 0.03, z + dz * length * 0.62 + dx * half};
        double[] tip = {x + dx * length, 0.03, z + dz * length};
        double[] right = {x + dx * length * 0.62 + dz * half, 0.03, z + dz * length * 0.62 - dx * half};
        double[] spine = {x + dx * length * 0.62, 0.045, z + dz * length * 0.62};
        out.quad(corners(from, left, tip, spine), color(rgb, 205 * fade));
        out.quad(corners(from, spine, tip, right), color(mix(rgb, 0x4FA8FF, 0.35), 205 * fade));
        edge(out, from, left, 0xFFFFFF, 230 * fade, 1.6f);
        edge(out, left, tip, 0xFFFFFF, 230 * fade, 1.6f);
        edge(out, tip, right, 0xFFFFFF, 230 * fade, 1.6f);
        edge(out, right, from, 0xFFFFFF, 230 * fade, 1.6f);
        edge(out, from, tip, 0xFFFFFF, 160 * fade, 1.2f);
    }

    /** Объёмный ледяной кристалл: четыре грани разной яркости */
    private static void spike(Sink out, double[] foot, double half, double height, int base, double fade) {
        if (height < 0.02) return;
        double[] top = {foot[0] * 1.04, height, foot[2] * 1.04};
        double[][] side = new double[4][];
        for (int i = 0; i < 4; i++) {
            double a = TAU * i / 4 + 0.5;
            side[i] = new double[]{foot[0] + Math.cos(a) * half, 0.02, foot[2] + Math.sin(a) * half};
        }
        double[] shade = {0.75, 0.45, 0.15, 0.55};
        for (int i = 0; i < 4; i++) {
            double[] next = side[(i + 1) % 4];
            out.quad(corners(side[i], next, top, top), color(mix(base, 0xFFFFFF, shade[i]), 175 * fade));
            edge(out, side[i], top, 0xFFFFFF, 235 * fade, 1.6f);
        }
        out.point(top[0], top[1], top[2], color(0xFFFFFF, 220 * fade), 4.5f);
    }
}
