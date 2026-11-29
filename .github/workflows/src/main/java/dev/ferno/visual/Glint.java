package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.ResourceTexture;
import net.minecraft.client.texture.TextureContents;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import java.io.IOException;

/** Enchant glint: перекрашиваем картинку блеска. При выключении игра сама загрузит обычную */
public final class Glint {
    private static final Identifier[] IDS = {ItemRenderer.ITEM_ENCHANTMENT_GLINT, ItemRenderer.ENTITY_ENCHANTMENT_GLINT};
    private static final int OFF = 0;
    private static int applied = OFF;
    private static int ticks;
    private static boolean failed;

    /** Обычная картинка из ресурсов, но перекрашенная. Настройки сглаживания остаются игровыми */
    private static final class Tinted extends ResourceTexture {
        private final int color;

        Tinted(Identifier id, int color) {
            super(id);
            this.color = color;
        }

        @Override
        public TextureContents loadContents(ResourceManager manager) throws IOException {
            TextureContents contents = super.loadContents(manager);
            NativeImage image = contents.image();
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int p = image.getColorArgb(x, y);
                    int light = Math.min(255, Math.max((p >> 16) & 255, Math.max((p >> 8) & 255, p & 255)) * 5 / 4);
                    int r = ((color >> 16) & 255) * light / 255;
                    int g = ((color >> 8) & 255) * light / 255;
                    int b = (color & 255) * light / 255;
                    image.setColorArgb(x, y, (p & 0xFF000000) | (r << 16) | (g << 8) | b);
                }
            }
            return contents;
        }
    }

    public static void tick(MinecraftClient mc) {
        if (failed) return;
        Config.Module m = Config.Module.ENCHANT;
        int want = OFF;
        if (m.active()) {
            int choice = m.value("color");
            // номера цветов в этом списке без чёрного: он на блеске не виден
            int[] fixed = {0, 0xFF1A1A, 0xFFFFFF, 0x38D5FF, 0x4ADE80, 0xFF5FB0, 0xFFD23D};
            if (choice == 7) {
                // радуга меняется несколько раз в секунду
                if (++ticks % 4 != 0 && applied != OFF) return;
                want = java.awt.Color.HSBtoRGB(ticks % 240 / 240f, 0.9f, 1f);
            } else {
                want = 0xFF000000 | (choice == 0 ? Config.accent() : fixed[choice]);
            }
        }
        if (want == applied) return;
        try {
            for (Identifier id : IDS) {
                if (want == OFF) mc.getTextureManager().destroyTexture(id);
                else mc.getTextureManager().registerTexture(id, new Tinted(id, want));
            }
            applied = want;
        } catch (Exception e) {
            failed = true;
            System.err.println("[FERNO] Не удалось перекрасить блеск зачарования: " + e);
        }
    }
}
