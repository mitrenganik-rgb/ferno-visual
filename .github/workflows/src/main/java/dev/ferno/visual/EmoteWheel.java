package dev.ferno.visual;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * Колесо анимаций. В каждом кружке танцует маленький человечек.
 * Выбор: щелчок мышкой, или держи клавишу, наведи и отпусти
 */
public class EmoteWheel extends Screen {
    private static final int RADIUS = 92, BUBBLE = 50;
    private static final int WHITE = 0xFFFFFFFF, GRAY = 0xFFAAADB5;

    private final long opened = System.currentTimeMillis();
    private final int key = Config.Module.EMOTES.bind;
    private final float[] grow = new float[Emote.values().length];
    private boolean held = true;
    private long lastFrame = System.currentTimeMillis();

    public EmoteWheel() {
        super(Text.literal("Emotes"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) {
        // мир не размываем, только чуть затемняем в render
    }

    private float fit() {
        return Math.min(1f, Math.min(width, height) / (float) (2 * RADIUS + BUBBLE + 24));
    }

    /** Номер кружка в направлении мышки или -1, если мышка в центре */
    private int pick(double mouseX, double mouseY) {
        double dx = (mouseX - width / 2.0) / fit(), dy = (mouseY - height / 2.0) / fit();
        double distance = Math.hypot(dx, dy);
        if (distance < 38 || distance > RADIUS + BUBBLE) return -1;
        int count = Emote.values().length;
        double turn = Math.atan2(dx, -dy) / (Math.PI * 2);
        return Math.floorMod((int) Math.round(turn * count), count);
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        long now = System.currentTimeMillis();
        float step = Math.min(1f, (now - lastFrame) / 90f);
        lastFrame = now;
        float t = Math.min(1f, (now - opened) / 220f);
        float appear = 1 - (1 - t) * (1 - t) * (1 - t);
        int hover = pick(mouseX, mouseY);

        // отпустили клавишу над кружком: запускаем
        if (held && key != 0 && !Keys.down(key)) {
            held = false;
            if (hover >= 0 && now - opened > 200) {
                choose(hover);
                return;
            }
        }

        c.fill(0, 0, width, height, Draw.alpha(0x05060A, (int) (90 * appear)));
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(width / 2f, height / 2f);
        float size = fit() * (0.82f + 0.18f * appear);
        c.getMatrices().scale(size, size);

        int outer = RADIUS + BUBBLE / 2 + 8;
        Draw.circle(c, -outer, -outer, outer * 2, Draw.alpha(0x101218, (int) (150 * appear)));
        Draw.circle(c, -36, -36, 72, Draw.alpha(Config.accent(), (int) (200 * appear)));
        Draw.circle(c, -34, -34, 68, 0xF015171D);

        Emote[] all = Emote.values();
        for (int i = 0; i < all.length; i++) {
            grow[i] += ((i == hover ? 1f : 0f) - grow[i]) * step;
            double angle = Math.PI * 2 * i / all.length;
            int x = (int) Math.round(Math.sin(angle) * RADIUS * appear);
            int y = (int) Math.round(-Math.cos(angle) * RADIUS * appear);
            int d = BUBBLE + Math.round(8 * grow[i]);
            if (i == hover) Draw.circle(c, x - d / 2 - 2, y - d / 2 - 2, d + 4, Config.accent());
            Draw.circle(c, x - d / 2, y - d / 2, d, i == hover ? 0xF52A2D37 : 0xE01A1C23);
            // человечек под мышкой танцует, остальные стоят в характерной позе
            double time = i == hover ? (now - opened) / 1000.0 : 0.35;
            figure(c, all[i].pose(time), x, y + 1, 1f + 0.14f * grow[i],
                    i == hover ? WHITE : 0xFFD5D7DE);
        }

        if (hover >= 0) {
            Draw.center(c, all[hover].title, 0, -5, WHITE);
        } else {
            Draw.center(c, "Emotes", 0, -10, Config.accent());
            Draw.center(c, Emotes.playing() ? "стоп" : "выбери", 0, 2, GRAY);
        }
        c.getMatrices().popMatrix();
    }

    /** Человечек из палочек, вид спереди. Высота около 34 */
    private static void figure(DrawContext c, Emote.Pose p, int cx, int cy, float scale, int color) {
        c.getMatrices().pushMatrix();
        c.getMatrices().translate((float) cx, (float) cy);
        c.getMatrices().scale(scale, scale);
        c.getMatrices().translate(p.side * 14, -p.up * 8);
        if (p.flip != 0) c.getMatrices().rotate((float) Math.toRadians(p.flip));
        // вращение вокруг себя спереди выглядит как сужение фигуры
        float turn = (float) Math.cos(Math.toRadians(p.spin));
        if (Math.abs(p.spin) > 20) c.getMatrices().scale(Math.copySign(Math.max(0.25f, Math.abs(turn)), turn), 1f);

        int head = Math.round(p.head[2] * 6);
        Draw.circle(c, -4 + head, -17 + Math.round(Math.max(0, p.head[0]) * 3), 8, color);
        bar(c, 0, -9, 0, 0, 3, color);
        limb(c, -2, -7, p.rightArm, -1, 11, color);
        limb(c, 2, -7, p.leftArm, 1, 11, color);
        limb(c, -2, 1, p.rightLeg, -1, 12, color);
        limb(c, 2, 1, p.leftLeg, 1, 12, color);
        c.getMatrices().popMatrix();
    }

    private static void limb(DrawContext c, int x, int y, float[] angles, int side, int length, int color) {
        // наклон в сторону берём из roll, а движение вперёд показываем укорачиванием и подъёмом
        double pitch = angles[0], roll = angles[2], yaw = angles[1];
        double dx = -Math.sin(roll) * Math.cos(pitch) + Math.sin(pitch) * Math.sin(yaw);
        double dy = Math.cos(roll) * Math.cos(pitch);
        if (Math.abs(dx) < 0.12 && Math.abs(dy) < 0.35) dx = side * 0.3; // рука прямо на зрителя
        bar(c, x, y, x + (float) (dx * length), y + (float) (dy * length), 3, color);
    }

    private static void bar(DrawContext c, float x1, float y1, float x2, float y2, int thick, int color) {
        float length = (float) Math.hypot(x2 - x1, y2 - y1);
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(x1, y1);
        c.getMatrices().rotate((float) Math.atan2(y2 - y1, x2 - x1));
        Draw.round(c, -1, -thick / 2 - 1, Math.round(length) + 2, thick, thick / 2, color);
        c.getMatrices().popMatrix();
    }

    private void choose(int index) {
        Emotes.start(Emote.values()[index]);
        close();
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (key < 0 && Keys.mouse(click.button()) == key) {
            Features.ignoreHeld(Config.Module.EMOTES);
            close();
            return true;
        }
        if (click.button() != 0) return true;
        int index = pick(click.x(), click.y());
        if (index >= 0) {
            choose(index);
        } else {
            Emotes.stop();
            close();
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        // повторное нажатие той же клавиши (после отпускания) закрывает колесо
        if (input.key() == GLFW.GLFW_KEY_ESCAPE || !held && input.key() == key) {
            Features.ignoreHeld(Config.Module.EMOTES);
            close();
            return true;
        }
        return super.keyPressed(input);
    }
}
