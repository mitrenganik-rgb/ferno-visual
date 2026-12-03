package dev.ferno.visual;

/** Косметика из объёмных кусочков: шапки, сапоги и новогодние вещи. Без кода Майнкрафта */
public final class CosmeticArt {
    private static final double TAU = Math.PI * 2;
    public static final String[] HATS = {"Санта", "Колпак эльфа", "Цилиндр", "Корона", "Нимб", "Оленьи рога",
            "Ушки", "Клоун"};
    public static final String[] BOOTS = {"Санта", "Эльфийские", "Неоновые", "Огненные"};

    /** Место и поворот части тела: x вправо, y вверх, z вперёд */
    public record Frame(double[] o, double[] r, double[] u, double[] f) {
        public double[] at(double x, double y, double z) {
            return new double[]{o[0] + r[0] * x + u[0] * y + f[0] * z, o[1] + r[1] * x + u[1] * y + f[1] * z,
                    o[2] + r[2] * x + u[2] * y + f[2] * z};
        }
    }

    // ───── простые фигуры ─────

    private static int argb(int alpha, int rgb) {
        return (alpha << 24) | (rgb & 0xFFFFFF);
    }

    private static int light(int rgb, double k) {
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            result |= (int) Math.max(0, Math.min(255, (rgb >> shift & 255) * k)) << shift;
        }
        return result;
    }

    /** Грань с тенью: яркость зависит от того, куда она повёрнута */
    private static void face(CircleArt.Sink out, double[] a, double[] b, double[] c, double[] d, int rgb) {
        double ux = c[0] - a[0], uy = c[1] - a[1], uz = c[2] - a[2];
        double vx = d[0] - b[0], vy = d[1] - b[1], vz = d[2] - b[2];
        double nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
        double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
        double k = 0.85;
        if (length > 1e-9) k = 0.66 + 0.42 * Math.abs((nx * 0.35 + ny * 0.85 + nz * 0.4) / length);
        out.quad(new double[]{a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]},
                argb(255, light(rgb, k)));
    }

    static void box(CircleArt.Sink out, Frame f, double x0, double y0, double z0, double x1, double y1,
                            double z1, int rgb) {
        double[] a = f.at(x0, y0, z0), b = f.at(x1, y0, z0), c = f.at(x1, y1, z0), d = f.at(x0, y1, z0);
        double[] e = f.at(x0, y0, z1), g = f.at(x1, y0, z1), h = f.at(x1, y1, z1), i = f.at(x0, y1, z1);
        face(out, a, b, c, d, rgb);
        face(out, e, g, h, i, rgb);
        face(out, a, b, g, e, rgb);
        face(out, d, c, h, i, rgb);
        face(out, a, d, i, e, rgb);
        face(out, b, c, h, g, rgb);
    }

    /** Труба или конус от круга с центром a к кругу с центром b */
    private static void tube(CircleArt.Sink out, Frame f, double[] a, double ra, double[] b, double rb, int parts,
                             int rgb) {
        for (int i = 0; i < parts; i++) {
            double p = TAU * i / parts, q = TAU * (i + 1) / parts;
            face(out, f.at(a[0] + Math.cos(p) * ra, a[1], a[2] + Math.sin(p) * ra),
                    f.at(a[0] + Math.cos(q) * ra, a[1], a[2] + Math.sin(q) * ra),
                    f.at(b[0] + Math.cos(q) * rb, b[1], b[2] + Math.sin(q) * rb),
                    f.at(b[0] + Math.cos(p) * rb, b[1], b[2] + Math.sin(p) * rb), rgb);
        }
    }

    private static void ball(CircleArt.Sink out, Frame f, double x, double y, double z, double r, int rgb) {
        for (int row = 0; row < 6; row++) {
            double a = -Math.PI / 2 + Math.PI * row / 6, b = -Math.PI / 2 + Math.PI * (row + 1) / 6;
            tube(out, f, new double[]{x, y + Math.sin(a) * r, z}, Math.cos(a) * r,
                    new double[]{x, y + Math.sin(b) * r, z}, Math.cos(b) * r, 10, rgb);
        }
    }

    private static double[] p(double x, double y, double z) {
        return new double[]{x, y, z};
    }

    private static void line(CircleArt.Sink out, double[] a, double[] b, int color, float width) {
        out.line(a[0], a[1], a[2], b[0], b[1], b[2], color, width);
    }

    private static void spot(CircleArt.Sink out, double[] a, int color, float size) {
        out.point(a[0], a[1], a[2], color, size);
    }

    // ───── шапки. Начало координат в шее, макушка на высоте 0.47, голова шириной 0.47 ─────

    public static void hat(CircleArt.Sink out, Frame f, int style, double time) {
        switch (style) {
            case 0 -> santa(out, f, time);
            case 1 -> elf(out, f, time);
            case 2 -> topHat(out, f);
            case 3 -> crown(out, f, time);
            case 4 -> halo(out, f, time);
            case 5 -> antlers(out, f, time);
            case 7 -> clown(out, f, time);
            default -> ears(out, f);
        }
    }

    private static void santa(CircleArt.Sink out, Frame f, double time) {
        double swing = Math.sin(time * 2.2) * 0.025;
        tube(out, f, p(0, 0.41, 0), 0.315, p(0, 0.45, 0), 0.34, 16, 0xF6F7FA);
        tube(out, f, p(0, 0.45, 0), 0.34, p(0, 0.515, 0), 0.33, 16, 0xFFFFFF);
        tube(out, f, p(0, 0.515, 0), 0.33, p(0, 0.54, 0), 0.28, 16, 0xE9EBF0);
        tube(out, f, p(0, 0.53, 0), 0.285, p(0, 0.69, -0.04), 0.185, 14, 0xD7142A);
        tube(out, f, p(0, 0.69, -0.04), 0.185, p(swing * 0.5, 0.80, -0.17), 0.11, 12, 0xD7142A);
        tube(out, f, p(swing * 0.5, 0.80, -0.17), 0.11, p(swing, 0.76, -0.33), 0.062, 10, 0xC20F24);
        tube(out, f, p(swing, 0.76, -0.33), 0.062, p(swing * 1.6, 0.62, -0.41), 0.035, 8, 0xC20F24);
        ball(out, f, swing * 1.7, 0.57, -0.43, 0.085, 0xFFFFFF);
    }

    private static void elf(CircleArt.Sink out, Frame f, double time) {
        double swing = Math.sin(time * 2.6) * 0.03;
        tube(out, f, p(0, 0.42, 0), 0.33, p(0, 0.52, 0), 0.31, 16, 0xC81E2C);
        for (int i = 0; i < 10; i++) {
            double a = TAU * i / 10;
            double[] left = f.at(Math.cos(a - 0.3) * 0.325, 0.43, Math.sin(a - 0.3) * 0.325);
            double[] right = f.at(Math.cos(a + 0.3) * 0.325, 0.43, Math.sin(a + 0.3) * 0.325);
            double[] tip = f.at(Math.cos(a) * 0.36, 0.33, Math.sin(a) * 0.36);
            face(out, left, right, tip, tip, 0xC81E2C);
        }
        tube(out, f, p(0, 0.51, 0), 0.28, p(0.03, 0.72, -0.02), 0.16, 14, 0x1E8F3C);
        tube(out, f, p(0.03, 0.72, -0.02), 0.16, p(0.17 + swing, 0.88, -0.04), 0.075, 10, 0x1E8F3C);
        tube(out, f, p(0.17 + swing, 0.88, -0.04), 0.075, p(0.36 + swing * 2, 0.82, -0.05), 0.02, 8, 0x177532);
        ball(out, f, 0.38 + swing * 2, 0.79, -0.05, 0.055, 0xFFC928);
    }

    private static void topHat(CircleArt.Sink out, Frame f) {
        tube(out, f, p(0, 0.475, 0), 0.42, p(0, 0.505, 0), 0.42, 20, 0x17171C);
        tube(out, f, p(0, 0.505, 0), 0.0, p(0, 0.506, 0), 0.42, 20, 0x23232A);
        tube(out, f, p(0, 0.475, 0), 0.0, p(0, 0.474, 0), 0.42, 20, 0x101014);
        tube(out, f, p(0, 0.50, 0), 0.262, p(0, 0.59, 0), 0.256, 18, 0xB3132B);
        tube(out, f, p(0, 0.59, 0), 0.25, p(0, 0.91, 0), 0.275, 18, 0x1B1B21);
        tube(out, f, p(0, 0.91, 0), 0.275, p(0, 0.912, 0), 0.0, 18, 0x2C2C35);
        box(out, f, -0.045, 0.51, 0.255, 0.045, 0.58, 0.275, 0xE8B83A);
    }

    private static void crown(CircleArt.Sink out, Frame f, double time) {
        tube(out, f, p(0, 0.45, 0), 0.30, p(0, 0.55, 0), 0.31, 16, 0xF2B31E);
        tube(out, f, p(0, 0.45, 0), 0.312, p(0, 0.47, 0), 0.314, 16, 0xFFD958);
        int[] gems = {0xFF2440, 0x35B8FF, 0x41E070, 0xC060FF};
        for (int i = 0; i < 8; i++) {
            double a = TAU * i / 8 + Math.PI / 8;
            double[] left = f.at(Math.cos(a - TAU / 16) * 0.31, 0.55, Math.sin(a - TAU / 16) * 0.31);
            double[] right = f.at(Math.cos(a + TAU / 16) * 0.31, 0.55, Math.sin(a + TAU / 16) * 0.31);
            double[] tip = f.at(Math.cos(a) * 0.335, 0.70, Math.sin(a) * 0.335);
            face(out, left, right, tip, tip, 0xFFC52E);
            line(out, left, tip, 0xFFFFE48A, 1.6f);
            line(out, tip, right, 0xFFFFE48A, 1.6f);
            spot(out, tip, 0xFFFFF4BE, 5f);
            spot(out, f.at(Math.cos(a) * 0.325, 0.505, Math.sin(a) * 0.325), argb(255, gems[i % 4]), 6f);
        }
        // блеск, который бегает по короне
        double a = time * 2.4;
        spot(out, f.at(Math.cos(a) * 0.34, 0.60, Math.sin(a) * 0.34), 0xFFFFFFFF, 4f);
    }

    private static void halo(CircleArt.Sink out, Frame f, double time) {
        double y = 0.68 + Math.sin(time * 2.4) * 0.025;
        for (int i = 0; i < 32; i++) {
            double a = TAU * i / 32, b = TAU * (i + 1) / 32;
            out.quad(quad(f.at(Math.cos(a) * 0.20, y, Math.sin(a) * 0.20),
                    f.at(Math.cos(a) * 0.30, y, Math.sin(a) * 0.30),
                    f.at(Math.cos(b) * 0.30, y, Math.sin(b) * 0.30),
                    f.at(Math.cos(b) * 0.20, y, Math.sin(b) * 0.20)), 0xE6FFD94A);
            line(out, f.at(Math.cos(a) * 0.25, y, Math.sin(a) * 0.25),
                    f.at(Math.cos(b) * 0.25, y, Math.sin(b) * 0.25), 0x55FFE98A, 10f);
        }
        for (int i = 0; i < 6; i++) {
            double a = -time * 1.5 + TAU * i / 6;
            spot(out, f.at(Math.cos(a) * 0.31, y + Math.sin(time * 4 + i) * 0.04, Math.sin(a) * 0.31),
                    0xFFFFF7C8, 4f);
        }
    }

    private static double[] quad(double[] a, double[] b, double[] c, double[] d) {
        return new double[]{a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]};
    }

    /** Ветка из коротких брусочков */
    private static void branch(CircleArt.Sink out, Frame f, double[] from, double[] to, double half, int rgb) {
        tube(out, f, from, half, to, half * 0.7, 6, rgb);
    }

    private static void antlers(CircleArt.Sink out, Frame f, double time) {
        // ободок
        box(out, f, -0.25, 0.465, -0.03, 0.25, 0.495, 0.03, 0x3A2416);
        for (int s = -1; s <= 1; s += 2) {
            int wood = 0x8A5A2E;
            branch(out, f, p(s * 0.13, 0.48, 0), p(s * 0.24, 0.68, 0), 0.04, wood);
            branch(out, f, p(s * 0.24, 0.68, 0), p(s * 0.30, 0.90, -0.02), 0.03, wood);
            branch(out, f, p(s * 0.22, 0.64, 0), p(s * 0.42, 0.72, 0.02), 0.025, wood);
            branch(out, f, p(s * 0.26, 0.76, 0), p(s * 0.14, 0.87, 0.02), 0.022, wood);
            branch(out, f, p(s * 0.29, 0.84, -0.01), p(s * 0.43, 0.93, -0.02), 0.019, wood);
            ball(out, f, s * 0.30, 0.91, -0.02, 0.026, 0xD9B98A);
        }
        // красный нос, как у оленя Рудольфа
        ball(out, f, 0, 0.17, 0.265, 0.055, 0xFF2130);
        spot(out, f.at(0, 0.17, 0.325), argb(90 + (int) (50 * Math.sin(time * 4)), 0xFF4050), 11f);
    }

    /** «Лицо» с фото: оливковая шапка, бордовая полоса с жёлтой меткой, чёрный козырёк, зелёные глаза.
     *  Рисуется пикселями 8х8 по передней стороне головы, шапка обнимает макушку и бока */
    private static final String[] FACE = {
            "oooooooo",
            "oooooooo",
            "mmmyymmm",
            "kkkkkkkk",
            "hssssssh",
            "hsssssss",
            "hwgssgws",
            "hsssssss"};

    private static void clown(CircleArt.Sink out, Frame f, double time) {
        double px = 0.47 / 8, left = -0.235, top = 0.47, lift = 0.012;
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                int rgb;
                switch (FACE[row].charAt(col)) {
                    case 'o' -> rgb = 0x6F7A33;
                    case 'm' -> rgb = 0x7A2B2B;
                    case 'y' -> rgb = 0xC9B24A;
                    case 'k' -> rgb = 0x101012;
                    case 'h' -> rgb = 0xA9A55A;
                    case 'w' -> rgb = 0xE8E2CF;
                    case 'g' -> rgb = 0x1F6B2B;
                    default -> rgb = 0xEFC9B3;
                }
                double x0 = left + col * px, y1 = top - row * px;
                box(out, f, x0, y1 - px, 0.235, x0 + px, y1, 0.235 + lift, rgb);
            }
        }
        // шапка: макушка, затылок и бока тем же оливковым и бордовым
        box(out, f, -0.25, top - 3 * px, -0.25, 0.25, top + 0.03, 0.235, 0x6F7A33);
        box(out, f, -0.252, top - 3 * px, -0.252, 0.252, top - 2 * px, 0.2, 0x7A2B2B);
        box(out, f, -0.254, top - 4 * px, -0.254, 0.254, top - 3 * px, 0.2, 0x101012);
        // шапка выше козырька спереди перекрыта передним рядом пикселей, поэтому добавим мягкий блик
        spot(out, f.at(0, top + 0.03, 0.0), argb(70 + (int) (40 * Math.sin(time * 2)), 0xC9D060), 9f);
    }

    public static final String[] MODELS = {"Парень из блоков", "Боевая курица"};

    /** Голова модели: кубик чуть больше настоящей головы. Начало в шее, как у шапок */
    public static void modelHead(CircleArt.Sink out, Frame f, int style, double time) {
        if (style == 0) {
            int skin = 0xE8A33D;
            box(out, f, -0.25, -0.01, -0.25, 0.25, 0.49, 0.25, skin);
            box(out, f, -0.14, 0.27, 0.25, -0.07, 0.36, 0.262, 0x15151A);
            box(out, f, 0.07, 0.27, 0.25, 0.14, 0.36, 0.262, 0x15151A);
            box(out, f, -0.1, 0.1, 0.25, 0.1, 0.14, 0.262, 0x7A3B12);
            box(out, f, -0.14, 0.14, 0.25, -0.1, 0.18, 0.262, 0x7A3B12);
            box(out, f, 0.1, 0.14, 0.25, 0.14, 0.18, 0.262, 0x7A3B12);
        } else {
            int white = 0xF6F6F0;
            box(out, f, -0.25, -0.01, -0.25, 0.25, 0.49, 0.25, white);
            // красный гребень и серёжка
            box(out, f, -0.05, 0.49, -0.12, 0.05, 0.6, 0.12, 0xD8232F);
            box(out, f, -0.035, 0.6, -0.04, 0.035, 0.66, 0.08, 0xD8232F);
            box(out, f, -0.04, 0.0, 0.25, 0.04, 0.1, 0.275, 0xD8232F);
            // клюв
            box(out, f, -0.07, 0.16, 0.25, 0.07, 0.26, 0.37, 0xF2B01E);
            box(out, f, -0.15, 0.3, 0.25, -0.09, 0.38, 0.262, 0x15151A);
            box(out, f, 0.09, 0.3, 0.25, 0.15, 0.38, 0.262, 0x15151A);
            // сердитые брови
            box(out, f, -0.17, 0.39, 0.25, -0.07, 0.41, 0.265, 0x7C2A2A);
            box(out, f, 0.07, 0.39, 0.25, 0.17, 0.41, 0.265, 0x7C2A2A);
        }
    }

    /** Туловище; начало у ног на земле */
    public static void modelBody(CircleArt.Sink out, Frame f, int style) {
        if (style == 0) {
            box(out, f, -0.27, 0.71, -0.17, 0.27, 1.42, 0.17, 0x2F9E9A);
            box(out, f, -0.27, 0.71, -0.17, 0.27, 0.78, 0.17, 0x1F6F6C);
        } else {
            box(out, f, -0.27, 0.71, -0.17, 0.27, 1.42, 0.17, 0xF6F6F0);
            box(out, f, -0.2, 0.75, 0.17, 0.2, 1.1, 0.19, 0xE6E2D2);
            // хвост из перьев
            box(out, f, -0.14, 1.0, -0.36, 0.14, 1.5, -0.17, 0xE6E2D2);
            box(out, f, -0.07, 1.4, -0.34, 0.07, 1.6, -0.2, 0xD8232F);
        }
    }

    /** Рука: начало в плече, вниз по y */
    public static void modelArm(CircleArt.Sink out, Frame f, int style, int side) {
        double x0 = side > 0 ? 0 : -0.27, x1 = side > 0 ? 0.27 : 0;
        if (style == 0) {
            box(out, f, x0, -0.7, -0.14, x1, 0.04, 0.14, 0xE8A33D);
            box(out, f, x0, -0.34, -0.15, x1, 0.04, 0.15, 0x2F9E9A);
        } else {
            box(out, f, x0, -0.7, -0.12, x1, 0.04, 0.12, 0xF6F6F0);
            box(out, f, x0, -0.7, -0.12, x1, -0.58, 0.12, 0xE6E2D2);
        }
    }

    /** Нога: начало в бедре, вниз по y */
    public static void modelLeg(CircleArt.Sink out, Frame f, int style) {
        if (style == 0) {
            box(out, f, -0.13, -0.74, -0.15, 0.13, 0.0, 0.15, 0x2B3A67);
            box(out, f, -0.14, -0.74, -0.16, 0.14, -0.62, 0.17, 0x1B2340);
        } else {
            box(out, f, -0.045, -0.74, -0.045, 0.045, 0.0, 0.045, 0xF2B01E);
            box(out, f, -0.12, -0.74, -0.08, 0.12, -0.7, 0.14, 0xF2B01E);
        }
    }

    private static void ears(CircleArt.Sink out, Frame f) {
        for (int s = -1; s <= 1; s += 2) {
            double[] a = f.at(s * 0.06, 0.47, 0.07), b = f.at(s * 0.245, 0.47, 0.07);
            double[] c = f.at(s * 0.245, 0.47, -0.07), d = f.at(s * 0.06, 0.47, -0.07);
            double[] tip = f.at(s * 0.23, 0.70, 0);
            face(out, a, b, tip, tip, 0x26242C);
            face(out, b, c, tip, tip, 0x1B1A20);
            face(out, c, d, tip, tip, 0x201F26);
            face(out, d, a, tip, tip, 0x2D2B34);
            double[] in = f.at(s * 0.10, 0.485, 0.078), in2 = f.at(s * 0.215, 0.485, 0.078);
            double[] peak = f.at(s * 0.213, 0.64, 0.032);
            face(out, in, in2, peak, peak, 0xFF8FB8);
        }
    }

    // ───── сапоги. Начало координат в бедре, подошва на высоте -0.70, нога шириной 0.23 ─────

    public static void boot(CircleArt.Sink out, Frame f, int style, int side, double time) {
        double w = 0.133;
        switch (style) {
            case 0 -> {
                box(out, f, -w, -0.69, -w, w, -0.44, w, 0x1D1B20);
                box(out, f, -w, -0.705, w - 0.01, w, -0.59, w + 0.085, 0x1D1B20);
                box(out, f, -w - 0.005, -0.725, -w - 0.005, w + 0.005, -0.69, w + 0.095, 0x4A2E1C);
                box(out, f, -w - 0.02, -0.46, -w - 0.02, w + 0.02, -0.38, w + 0.02, 0xFFFFFF);
                box(out, f, -w - 0.004, -0.57, -w - 0.004, w + 0.004, -0.535, w + 0.004, 0xB3132B);
                box(out, f, -0.04, -0.582, w, 0.04, -0.523, w + 0.018, 0xE8B83A);
            }
            case 1 -> {
                box(out, f, -w, -0.70, -w, w, -0.46, w, 0x1E8F3C);
                // загнутый носок с колокольчиком
                box(out, f, -0.09, -0.70, w, 0.09, -0.62, w + 0.10, 0x1E8F3C);
                box(out, f, -0.055, -0.66, w + 0.09, 0.055, -0.58, w + 0.17, 0x177532);
                box(out, f, -0.03, -0.60, w + 0.14, 0.03, -0.52, w + 0.19, 0x177532);
                ball(out, f, 0, -0.50, w + 0.17, 0.04, 0xFFC928);
                box(out, f, -w - 0.012, -0.48, -w - 0.012, w + 0.012, -0.43, w + 0.012, 0xC81E2C);
                for (int i = -1; i <= 1; i++) {
                    double[] left = f.at(i * 0.08 - 0.04, -0.478, w + 0.014), right = f.at(i * 0.08 + 0.04, -0.478,
                            w + 0.014);
                    double[] tip = f.at(i * 0.08, -0.55, w + 0.02);
                    face(out, left, right, tip, tip, 0xC81E2C);
                }
            }
            case 2 -> {
                box(out, f, -w, -0.69, -w, w, -0.42, w, 0x15161D);
                box(out, f, -w, -0.70, w - 0.01, w, -0.60, w + 0.075, 0x1D1F29);
                int glow = java.awt.Color.HSBtoRGB((float) ((time * 0.18 + side * 0.1) % 1 + 1) % 1, 0.8f, 1f)
                        & 0xFFFFFF;
                for (double y : new double[]{-0.425, -0.55, -0.70}) {
                    double front = y < -0.6 ? w + 0.08 : w + 0.006;
                    double[][] ring = {f.at(-w - 0.006, y, -w - 0.006), f.at(w + 0.006, y, -w - 0.006),
                            f.at(w + 0.006, y, front), f.at(-w - 0.006, y, front)};
                    for (int i = 0; i < 4; i++) {
                        line(out, ring[i], ring[(i + 1) % 4], argb(70, glow), 9f);
                        line(out, ring[i], ring[(i + 1) % 4], argb(255, glow), 2.5f);
                    }
                }
            }
            default -> {
                box(out, f, -w, -0.69, -w, w, -0.45, w, 0x2A1410);
                box(out, f, -w, -0.705, w - 0.01, w, -0.60, w + 0.08, 0x2A1410);
                box(out, f, -w - 0.008, -0.72, -w - 0.008, w + 0.008, -0.675, w + 0.09, 0xFF5A10);
                for (int i = 0; i < 12; i++) {
                    double a = TAU * i / 12;
                    double x = Math.cos(a) * (w + 0.015), z = Math.sin(a) * (w + 0.015);
                    double high = -0.55 + 0.11 * Math.abs(Math.sin(time * 7 + i * 2.1 + side));
                    double[] left = f.at(x - Math.sin(a) * 0.045, -0.68, z + Math.cos(a) * 0.045);
                    double[] right = f.at(x + Math.sin(a) * 0.045, -0.68, z - Math.cos(a) * 0.045);
                    double[] tip = f.at(x * 1.12, high, z * 1.12);
                    out.quad(quad(left, right, tip, tip), i % 2 == 0 ? 0xD9FF7A14 : 0xD9FFC228);
                }
            }
        }
    }

    // ───── Новый год. Начало координат в ногах, шея на высоте 1.41 ─────

    public static void scarf(CircleArt.Sink out, Frame f, double time) {
        for (int i = 0; i < 20; i++) {
            double a = TAU * i / 20, b = TAU * (i + 1) / 20;
            int rgb = i % 4 < 2 ? 0xD7142A : 0xF6F7FA;
            double rx = 0.275, rz = 0.175;
            face(out, f.at(Math.cos(a) * rx, 1.325, Math.sin(a) * rz), f.at(Math.cos(b) * rx, 1.325, Math.sin(b) * rz),
                    f.at(Math.cos(b) * rx, 1.43, Math.sin(b) * rz), f.at(Math.cos(a) * rx, 1.43, Math.sin(a) * rz),
                    rgb);
            face(out, f.at(Math.cos(a) * rx, 1.43, Math.sin(a) * rz), f.at(Math.cos(b) * rx, 1.43, Math.sin(b) * rz),
                    f.at(Math.cos(b) * 0.2, 1.435, Math.sin(b) * 0.11),
                    f.at(Math.cos(a) * 0.2, 1.435, Math.sin(a) * 0.11), rgb);
        }
        // два конца свисают и покачиваются
        for (int end = 0; end < 2; end++) {
            double x = 0.06 + end * 0.09;
            for (int part = 0; part < 4 - end; part++) {
                double sway = Math.sin(time * 2 + part * 0.6 + end) * 0.012 * part;
                double top = 1.34 - part * 0.1;
                box(out, f, x + sway, top - 0.1, 0.165 + end * 0.012, x + 0.085 + sway, top,
                        0.19 + end * 0.012, part % 2 == 0 ? 0xD7142A : 0xF6F7FA);
            }
        }
    }

    public static void garland(CircleArt.Sink out, Frame f, double time) {
        int[] colors = {0xFF3040, 0xFFD020, 0x30E060, 0x30A8FF, 0xD050FF};
        int steps = 90;
        double[] last = null;
        for (int i = 0; i <= steps; i++) {
            double part = i / (double) steps;
            double a = part * TAU * 3.5;
            double wide = 0.34 - 0.03 * part;
            double[] at = f.at(Math.cos(a) * wide, 0.55 + part * 0.85 + Math.sin(a * 4) * 0.012,
                    Math.sin(a) * wide * 0.7);
            if (last != null) line(out, last, at, 0xFF1C5A2C, 2f);
            last = at;
            if (i % 3 != 0) continue;
            int n = i / 3;
            double blink = 0.5 + 0.5 * Math.sin(time * 5 + n * 1.9);
            spot(out, at, argb((int) (40 + 90 * blink), colors[n % 5]), 13f);
            spot(out, at, argb((int) (150 + 105 * blink), colors[n % 5]), 5.5f);
        }
    }

    public static void gifts(CircleArt.Sink out, Frame f, double time) {
        int[][] colors = {{0xD7142A, 0xFFD34A}, {0x1E8F3C, 0xF6F7FA}, {0x2D6BFF, 0xFFD34A}, {0x8A3FD6, 0xF6F7FA}};
        for (int i = 0; i < 4; i++) {
            double a = time * 1.1 + TAU * i / 4;
            double y = 0.85 + Math.sin(time * 2.3 + i * 1.7) * 0.13;
            double turn = time * 1.8 + i;
            // у каждого подарка свой поворот
            Frame g = new Frame(f.at(Math.cos(a) * 0.95, y, Math.sin(a) * 0.95),
                    new double[]{Math.cos(turn), 0, Math.sin(turn)}, new double[]{0, 1, 0},
                    new double[]{-Math.sin(turn), 0, Math.cos(turn)});
            double s = 0.085;
            box(out, g, -s, -s, -s, s, s, s, colors[i][0]);
            box(out, g, -0.02, -s - 0.004, -s - 0.004, 0.02, s + 0.004, s + 0.004, colors[i][1]);
            box(out, g, -s - 0.003, -s - 0.003, -0.02, s + 0.003, s + 0.003, 0.02, colors[i][1]);
            ball(out, g, -0.035, s + 0.03, 0, 0.032, colors[i][1]);
            ball(out, g, 0.035, s + 0.03, 0, 0.032, colors[i][1]);
        }
    }

    public static void flakes(CircleArt.Sink out, Frame f, double time) {
        for (int i = 0; i < 26; i++) {
            double seed = Math.sin(i * 91.7) * 43758.5453;
            seed -= Math.floor(seed);
            double a = i * 2.4 + time * (0.35 + seed * 0.4);
            double far = 0.55 + 0.75 * ((i * 0.618) % 1);
            double y = 2.3 - ((time * (0.22 + 0.2 * seed) + i * 0.137) % 1) * 2.3;
            double[] c = f.at(Math.cos(a) * far, y, Math.sin(a) * far);
            double size = 0.035 + 0.03 * seed;
            int alpha = (int) (230 * Math.min(1, Math.min(y / 0.3, (2.3 - y) / 0.3)));
            if (alpha < 8) continue;
            for (int k = 0; k < 3; k++) {
                double b = Math.PI * k / 3 + time + i;
                double dx = Math.cos(b) * size, dy = Math.sin(b) * size;
                out.line(c[0] - dx, c[1] - dy, c[2], c[0] + dx, c[1] + dy, c[2], argb(alpha, 0xFFFFFF), 1.8f);
            }
        }
    }
}
