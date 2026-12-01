package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Гладкие крупные буквы. Шрифт игры при уменьшении даёт рваные края, поэтому каждую букву
 * мы сами делаем ровно того размера в пикселях, каким она будет на экране
 */
public final class GlyphText {
    private record Glyph(int x, int y, int w, int h, int left, int top, float advance) {
    }

    private record Face(float cap, Map<Integer, Glyph> glyphs) {
    }

    private static final Map<String, Face> faces = new HashMap<>();

    private static Face face(String name) {
        Face face = faces.get(name);
        if (face != null) return face;
        Map<Integer, Glyph> glyphs = new HashMap<>();
        float cap = 110;
        try (InputStream in = GlyphText.class.getResourceAsStream("/assets/fernovisual/textures/glyphs/" + name + ".txt");
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                String[] p = line.split(" ");
                if (p[0].equals("cap")) cap = Float.parseFloat(p[1]);
                else {
                    glyphs.put(Integer.parseInt(p[0]), new Glyph(Integer.parseInt(p[1]), Integer.parseInt(p[2]),
                            Integer.parseInt(p[3]), Integer.parseInt(p[4]), Integer.parseInt(p[5]),
                            Integer.parseInt(p[6]), Float.parseFloat(p[7])));
                }
            }
        } catch (Exception e) {
            System.err.println("[FERNO] Не открылся шрифт " + name + ": " + e.getMessage());
        }
        face = new Face(cap, glyphs);
        faces.put(name, face);
        return face;
    }

    /** Ширина надписи, когда высота заглавных букв capHeight */
    public static float width(String font, String s, float capHeight) {
        Face face = face(font);
        float total = 0;
        for (int i = 0; i < s.length(); i++) {
            Glyph g = face.glyphs().get((int) s.charAt(i));
            if (g != null) total += g.advance();
        }
        return total * capHeight / face.cap();
    }

    /** x это левый край, cy это середина заглавных букв, всё в единицах интерфейса */
    public static void draw(DrawContext c, String font, String s, float x, float cy, float capHeight, int color) {
        Face face = face(font);
        float density = MinecraftClient.getInstance().getWindow().getScaleFactor()
                * (float) Math.hypot(c.getMatrices().m00(), c.getMatrices().m01());
        if (density <= 0) return;
        // чётный размер, чтобы при плавной анимации не создавать картинку на каждый кадр
        int capPixels = Math.max(4, Math.round(capHeight * density / 2) * 2);
        float k = capPixels / face.cap();
        float exact = capHeight * density / capPixels;
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(Math.round(x * density) / density, Math.round(cy * density) / density);
        c.getMatrices().scale(exact / density, exact / density);
        float pen = 0;
        int baseline = Math.round(capPixels / 2f);
        for (int i = 0; i < s.length(); i++) {
            Glyph g = face.glyphs().get((int) s.charAt(i));
            if (g == null) continue;
            int w = Math.max(1, Math.round(g.w() * k)), h = Math.max(1, Math.round(g.h() * k));
            if (s.charAt(i) != ' ') {
                Tex.Sprite sprite = Tex.region("textures/glyphs/" + font + ".png", g.x(), g.y(), g.w(), g.h(), w, h);
                if (sprite != null) {
                    Draw.whole(c, sprite, Math.round(pen + g.left() * k), baseline + Math.round(g.top() * k), w, h,
                            color);
                }
            }
            pen += g.advance() * k;
        }
        c.getMatrices().popMatrix();
    }
}
