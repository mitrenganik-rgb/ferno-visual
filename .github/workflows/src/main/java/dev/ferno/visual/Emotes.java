package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.RotationAxis;

/** Какая анимация сейчас играет. Видишь её только ты: на сервер ничего не отправляется */
public final class Emotes {
    private static Emote current;
    private static long started;
    private static Perspective before;
    private static int ticks;

    public static void start(Emote emote) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        if (current == null) before = mc.options.getPerspective();
        current = emote;
        started = System.currentTimeMillis();
        // показываем себя спереди, чтобы было видно танец
        if (Config.Module.EMOTES.flag("camera")) mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
    }

    public static boolean playing() {
        return current != null;
    }

    public static void stop() {
        if (current == null) return;
        current = null;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (before != null && Config.Module.EMOTES.flag("camera")) mc.options.setPerspective(before);
        before = null;
    }

    /** Движение, удар, урон или конец времени останавливают анимацию */
    public static void tick(MinecraftClient mc) {
        if (current == null) return;
        GameOptions keys = mc.options;
        int limit = Config.Module.EMOTES.value("time");
        boolean moved = keys.forwardKey.isPressed() || keys.backKey.isPressed() || keys.leftKey.isPressed()
                || keys.rightKey.isPressed() || keys.jumpKey.isPressed() || keys.sneakKey.isPressed()
                || mc.currentScreen == null && (keys.attackKey.isPressed() || keys.useKey.isPressed());
        if (!Config.Module.EMOTES.enabled || moved || mc.player.hurtTime > 0 || mc.player.getHealth() <= 0
                || limit > 0 && System.currentTimeMillis() - started > limit * 1000L) {
            stop();
            return;
        }
        if (Config.Module.EMOTES.flag("notes") && ticks++ % 7 == 0) {
            double angle = ticks * 0.37;
            mc.world.addParticleClient(ParticleTypes.NOTE, mc.player.getX() + Math.cos(angle) * 0.9,
                    mc.player.getY() + 2.1, mc.player.getZ() + Math.sin(angle) * 0.9, (ticks % 24) / 24.0, 0, 0);
        }
    }

    /** Поза для этого персонажа или null, если ему анимация не нужна */
    public static Emote.Pose pose(LivingEntityRenderState state) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (current == null || mc.player == null || !(state instanceof PlayerEntityRenderState player)
                || player.id != mc.player.getId()) {
            return null;
        }
        double speed = Config.Module.EMOTES.value("speed") / 100.0;
        return current.pose((System.currentTimeMillis() - started) / 1000.0 * speed);
    }

    /** Прыжки, покачивания, вращение и сальто всей фигуры */
    public static void transform(LivingEntityRenderState state, MatrixStack matrices) {
        Emote.Pose p = pose(state);
        if (p == null) return;
        matrices.translate(p.side, p.up, 0f);
        if (p.spin != 0) matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(p.spin));
        if (p.flip != 0) {
            matrices.translate(0f, 0.9f, 0f); // крутимся вокруг середины тела
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(p.flip));
            matrices.translate(0f, -0.9f, 0f);
        }
    }
}
