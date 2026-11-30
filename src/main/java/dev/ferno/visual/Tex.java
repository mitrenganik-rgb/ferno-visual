package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Сглаженные картинки. Minecraft растягивает текстуры без сглаживания, поэтому
 * каждую картинку мы делаем ровно того размера в пикселях, каким она будет на экране.
 */
public final class Tex {
    public record Sprite(Identifier id, int w, int h) {
    }

    private static final Map<String, Sprite> cache = new HashMap<>();
    private static final Map<String, int[][]> sources = new HashMap<>();
    private static int counter;

    private static Sprite register(NativeImage image, int w, int h) {
        Identifier id = Identifier.of("fernovisual", "gen/" + (counter++));
        MinecraftClient.getInstance().getTextureManager()
                .registerTexture(id, new NativeImageBackedTexture(() -> id.toString(), image));
        return new Sprite(id, w, h);
    }

    /** Белый круг с мягким краем */
    public static Sprite circle(int d) {
        Sprite s = cache.get("c" + d);
        if (s != null) return s;
        NativeImage image = new NativeImage(d, d, false);
        double r = d / 2.0;
        for (int y = 0; y < d; y++) {
            for (int x = 0; x < d; x++) {
                double dist = Math.sqrt((x + 0.5 - r) * (x + 0.5 - r) + (y + 0.5 - r) * (y + 0.5 - r));
                int a = (int) Math.round(255 * Math.max(0, Math.min(1, r - dist + 0.5)));
                image.setColorArgb(x, y, (a << 24) | 0xFFFFFF);
            }
        }
        s = register(image, d, d);
        cache.put("c" + d, s);
        return s;
    }

    /** Белый многоугольник с мягким краем. Точки в долях от 0 до 1 */
    public static Sprite polygon(String name, float[][] pts, int w, int h) {
        String key = "p" + name + w + "x" + h;
        Sprite s = cache.get(key);
        if (s != null) return s;
        NativeImage image = new NativeImage(w, h, false);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int hits = 0;
                for (int sy = 0; sy < 4; sy++) {
                    for (int sx = 0; sx < 4; sx++) {
                        float px = (x + (sx + 0.5f) / 4) / w, py = (y + (sy + 0.5f) / 4) / h;
                        if (inPolygon(pts, px, py)) hits++;
                    }
                }
                image.setColorArgb(x, y, ((hits * 255 / 16) << 24) | 0xFFFFFF);
            }
        }
        s = register(image, w, h);
        cache.put(key, s);
        return s;
    }

    private static boolean inPolygon(float[][] p, float x, float y) {
        boolean in = false;
        for (int i = 0, j = p.length - 1; i < p.length; j = i++) {
            if ((p[i][1] > y) != (p[j][1] > y)
                    && x < (p[j][0] - p[i][0]) * (y - p[i][1]) / (p[j][1] - p[i][1]) + p[i][0]) in = !in;
        }
        return in;
    }

    private static int[][] source(String path) {
        if (sources.containsKey(path)) return sources.get(path);
        int[][] data = null;
        try (InputStream in = Tex.class.getResourceAsStream("/assets/fernovisual/" + path)) {
            if (in != null) data = pixels(NativeImage.read(in));
        } catch (Exception e) {
            System.err.println("[FERNO] Нет картинки " + path + ": " + e.getMessage());
        }
        sources.put(path, data);
        return data;
    }

    private static int[][] pixels(NativeImage image) {
        int[][] data = new int[image.getHeight()][image.getWidth()];
        for (int y = 0; y < data.length; y++) {
            for (int x = 0; x < data[0].length; x++) data[y][x] = image.getColorArgb(x, y);
        }
        image.close();
        return data;
    }

    /** Картинка из мода, уменьшенная до w на h пикселей с усреднением */
    public static Sprite image(String path, int w, int h) {
        String key = path + w + "x" + h;
        if (cache.containsKey(key)) return cache.get(key);
        int[][] src = source(path);
        Sprite s = src == null ? null : register(resize(src, w, h), w, h);
        cache.put(key, s);
        return s;
    }

    private static NativeImage resize(int[][] src, int w, int h) {
        int sh = src.length, sw = src[0].length;
        NativeImage out = new NativeImage(w, h, false);
        for (int y = 0; y < h; y++) {
            int y0 = y * sh / h, y1 = Math.max(y0 + 1, (y + 1) * sh / h);
            for (int x = 0; x < w; x++) {
                int x0 = x * sw / w, x1 = Math.max(x0 + 1, (x + 1) * sw / w);
                long a = 0, r = 0, g = 0, b = 0;
                for (int j = y0; j < y1; j++) {
                    for (int i = x0; i < x1; i++) {
                        int c = src[j][i];
                        int ca = c >>> 24;
                        a += ca;
                        r += ((c >> 16) & 255) * ca;
                        g += ((c >> 8) & 255) * ca;
                        b += (c & 255) * ca;
                    }
                }
                int n = (y1 - y0) * (x1 - x0);
                int color = a == 0 ? 0
                        : (int) (((a / n) << 24) | ((r / a) << 16) | ((g / a) << 8) | (b / a));
                out.setColorArgb(x, y, color);
            }
        }
        return out;
    }

    /** Свои обои пользователя из папки config. null, если файла нет */
    public static Sprite userImage(java.nio.file.Path file) {
        String key = "user" + file;
        if (cache.containsKey(key)) return cache.get(key);
        Sprite s = null;
        if (java.nio.file.Files.exists(file)) {
            try (InputStream in = java.nio.file.Files.newInputStream(file)) {
                NativeImage image = NativeImage.read(in);
                s = register(image, image.getWidth(), image.getHeight());
            } catch (Exception e) {
                System.err.println("[FERNO] Не открылись свои обои: " + e.getMessage());
            }
        }
        cache.put(key, s);
        return s;
    }

    /** Забыть свои обои, чтобы перечитать файл */
    public static void reloadUser(java.nio.file.Path file) {
        cache.remove("user" + file);
    }

    /**
     * Значок мира как карточка w на h с круглыми углами: середина картинки растягивается плавно.
     * null, если у мира нет значка
     */
    public static Sprite card(java.nio.file.Path file, int w, int h, int r) {
        if (file == null) return null;
        String key = "card" + file;
        if (cache.containsKey(key)) return cache.get(key);
        Sprite s = null;
        if (java.nio.file.Files.exists(file)) {
            try (InputStream in = java.nio.file.Files.newInputStream(file)) {
                int[][] src = pixels(NativeImage.read(in));
                NativeImage out = new NativeImage(w, h, false);
                int sw = src[0].length, sh = src.length;
                // квадратный значок обрезаем сверху и снизу под форму карточки
                double cut = sh - sw * h / (double) w;
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        double u = (x + 0.5) * sw / w - 0.5, v = cut / 2 + (y + 0.5) * (sh - cut) / h - 0.5;
                        out.setColorArgb(x, y, (corner(x, y, w, h, r) << 24) | (smooth(src, u, v) & 0xFFFFFF));
                    }
                }
                s = register(out, w, h);
            } catch (Exception e) {
                System.err.println("[FERNO] Не открылся значок мира: " + e.getMessage());
            }
        }
        cache.put(key, s);
        return s;
    }

    private static int corner(int x, int y, int w, int h, int r) {
        double dx = Math.max(0, Math.max(r - (x + 0.5), (x + 0.5) - (w - r)));
        double dy = Math.max(0, Math.max(r - (y + 0.5), (y + 0.5) - (h - r)));
        return (int) Math.round(255 * Math.max(0, Math.min(1, r - Math.hypot(dx, dy) + 0.5)));
    }

    private static int smooth(int[][] src, double u, double v) {
        int sw = src[0].length, sh = src.length;
        int x0 = (int) Math.floor(u), y0 = (int) Math.floor(v);
        double fx = u - x0, fy = v - y0;
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            double sum = 0;
            for (int j = 0; j < 2; j++) {
                for (int i = 0; i < 2; i++) {
                    int c = src[Math.max(0, Math.min(sh - 1, y0 + j))][Math.max(0, Math.min(sw - 1, x0 + i))];
                    sum += (c >> shift & 255) * (i == 0 ? 1 - fx : fx) * (j == 0 ? 1 - fy : fy);
                }
            }
            result |= (int) Math.round(sum) << shift;
        }
        return result;
    }
}
