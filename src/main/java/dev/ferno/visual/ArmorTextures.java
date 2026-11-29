package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Armor color: берём обычную пиксельную броню из игры (или из твоего ресурспака)
 * и делаем из неё светлую чёрно-белую копию. Рисунок остаётся, а любой цвет виден честно
 */
public final class ArmorTextures {
    private static final Set<String> MATERIALS = Set.of("leather", "chainmail", "iron", "gold", "diamond",
            "turtle_scute", "netherite", "copper");
    private static final Map<String, Boolean> ready = new HashMap<>();

    /** Готова ли копия для этого материала. Делаем её один раз при первой нужде */
    public static boolean ready(String material) {
        if (!MATERIALS.contains(material)) return false;
        Boolean done = ready.get(material);
        if (done == null) {
            done = make("humanoid", material) && make("humanoid_leggings", material);
            ready.put(material, done);
        }
        return done;
    }

    private static boolean make(String layer, String material) {
        String folder = "textures/entity/equipment/" + layer + "/";
        MinecraftClient mc = MinecraftClient.getInstance();
        Identifier source = Identifier.of("minecraft", folder + material + ".png");
        try (InputStream in = mc.getResourceManager().getResourceOrThrow(source).getInputStream()) {
            NativeImage image = NativeImage.read(in);
            int width = image.getWidth(), height = image.getHeight();
            int[] pixels = new int[width * height];
            for (int i = 0; i < pixels.length; i++) pixels[i] = image.getColorArgb(i % width, i / width);
            Whiten.apply(pixels);
            for (int i = 0; i < pixels.length; i++) image.setColorArgb(i % width, i / width, pixels[i]);
            Identifier id = Identifier.of("fernovisual", folder + "tint_" + material + ".png");
            mc.getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> id.toString(), image));
            return true;
        } catch (Exception e) {
            System.err.println("[FERNO] Не получилось перекрасить броню " + material + ": " + e.getMessage());
            return false;
        }
    }
}
