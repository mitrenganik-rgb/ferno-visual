package dev.ferno.visual;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Меню моделек. Пока пустое */
public class ModelsScreen extends Screen {
    private static final int W = 430, H = 270;
    private static final int WHITE = 0xFFFFFFFF, DIM = 0xFF8C8F98;

    private float scale = 1;
    private int left, top;

    public ModelsScreen() {
        super(Text.literal("FERNO Модели"));
    }

    @Override
    protected void init() {
        float fit = Math.min((width - 8) / (float) W, (height - 8) / (float) (H + ModelsButton.SPACE));
        scale = Math.max(0.4f, Math.min(Config.menuScale / 100f, fit));
        left = Math.round((width - W * scale) / 2);
        top = Math.round((height - (H - ModelsButton.SPACE) * scale) / 2);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        double mx = (mouseX - left) / scale, my = (mouseY - top) / scale;
        c.getMatrices().pushMatrix();
        c.getMatrices().translate((float) left, (float) top);
        c.getMatrices().scale(scale, scale);

        ModelsButton.render(c, W / 2, mx, my, true);
        Draw.round(c, 0, 0, W, H, 14, Draw.alpha(0x202329, Math.min(255, Config.menuOpacity * 255 / 100)));
        Draw.logo(c, 10, 8, 22);
        Draw.text(c, "Модели", 40, 14, WHITE);
        c.fill(1, 36, W - 1, 37, 0x30FFFFFF);
        Draw.image(c, "textures/gui/palette.png", W / 2 - 24, 100, 48, 48, 0x70FFFFFF);
        Draw.center(c, "Здесь пока пусто", W / 2, 160, DIM);

        c.getMatrices().popMatrix();
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 0
                && ModelsButton.hit(W / 2, (click.x() - left) / scale, (click.y() - top) / scale)) {
            client.setScreen(new FernoScreen());
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            client.setScreen(new FernoScreen());
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }
}
