package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.DrawStyle;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;
import java.util.ArrayList;
import java.util.List;

/** Всё, что рисуется прямо в мире. Видно только тебе и не видно сквозь стены */
public final class WorldFx {
    private record Wave(Vec3d pos, long start) {
    }

    private static final List<Wave> waves = new ArrayList<>();
    private static double wheelAngle;
    private static Vec3d lastBikePos;

    /** Расходящиеся кольца от Kill effect */
    public static void wave(Vec3d pos) {
        waves.add(new Wave(pos, System.currentTimeMillis()));
    }

    public static void line(Vec3d a, Vec3d b, int color, float width) {
        GizmoDrawing.line(a, b, color, width);
    }

    /** Четырёхугольник рисуем с обеих сторон */
    private static void quad(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int color) {
        DrawStyle style = DrawStyle.filled(color);
        GizmoDrawing.quad(a, b, c, d, style);
        GizmoDrawing.quad(d, c, b, a, style);
    }

    /** Круг в плоскости с осями u и v */
    public static void ring(Vec3d center, Vec3d u, Vec3d v, double radius, int color, float width) {
        Vec3d previous = center.add(u.multiply(radius));
        for (int i = 1; i <= 40; i++) {
            double a = Math.PI * 2 * i / 40;
            Vec3d next = center.add(u.multiply(Math.cos(a) * radius)).add(v.multiply(Math.sin(a) * radius));
            line(previous, next, color, width);
            previous = next;
        }
    }

    public static void flatRing(Vec3d center, double radius, int color, float width) {
        ring(center, new Vec3d(1, 0, 0), new Vec3d(0, 0, 1), radius, color, width);
    }

    public static void render(float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity player = mc.player;
        if (player == null || mc.world == null) return;
        Vec3d feet = player.getLerpedPos(tickDelta);
        float bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, player.lastBodyYaw, player.bodyYaw);
        double rad = Math.toRadians(bodyYaw);
        Vec3d forward = new Vec3d(-Math.sin(rad), 0, Math.cos(rad));
        Vec3d right = new Vec3d(-Math.cos(rad), 0, -Math.sin(rad));
        boolean thirdPerson = !mc.options.getPerspective().isFirstPerson();
        boolean upright = !player.isGliding() && !player.isSwimming() && !player.isSleeping()
                && !player.isSpectator() && !player.isInvisible();

        if (thirdPerson && upright) {
            if (Config.Module.CHINAHAT.active()) hat(feet.add(0, player.getHeight() - 0.04, 0));
            if (Config.Module.WINGS.active()) {
                wings(feet.add(0, player.getHeight() * 0.72, 0), forward, right);
            }
        }
        if (Config.Module.PITBIKE.active() && upright) bike(feet, forward, right, thirdPerson);
        if (Config.Module.TARGETESP.active()) target(player, tickDelta);
        if (Config.Module.FTHELPER.active() && Config.Module.FTHELPER.flag("ring")
                && Hud.isFtItem(player.getMainHandStack())) {
            flatRing(feet.add(0, 0.08, 0), Config.Module.FTHELPER.value("radius"),
                    Draw.alpha(Config.accent(), 220), 3f);
        }
        if (Config.Module.PREDICT.active()) Predictions.render(mc, tickDelta);
        renderWaves();
    }

    private static void hat(Vec3d base) {
        Config.Module m = Config.Module.CHINAHAT;
        int color = Config.tint(m.value("color"));
        double radius = 0.56 * m.value("size") / 100.0;
        Vec3d top = base.add(0, 0.30 * m.value("size") / 100.0, 0);
        int fill = Draw.alpha(color, m.value("alpha") * 255 / 200);
        Vec3d previous = base.add(radius, 0, 0);
        for (int i = 1; i <= 36; i++) {
            double a = Math.PI * 2 * i / 36;
            Vec3d next = base.add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
            quad(top, previous, next, next, fill);
            line(previous, next, Draw.alpha(color, 255), 2.5f);
            previous = next;
        }
    }

    private static void wings(Vec3d back, Vec3d forward, Vec3d right) {
        Config.Module m = Config.Module.WINGS;
        int style = m.value("style");
        int color = Config.tint(m.value("color"));
        if (style == 1 && m.value("color") == 0) color = 0xFFF4F6FF;
        double size = m.value("size") / 100.0;
        double flap = Math.toRadians(32 + 20 * Math.sin(System.currentTimeMillis() / 330.0));
        Vec3d root = back.add(forward.multiply(-0.17));
        float[][] shape = Shapes.WINGS[style];
        for (int side = -1; side <= 1; side += 2) {
            Vec3d out = right.multiply(side * Math.cos(flap)).add(forward.multiply(-Math.sin(flap)));
            Vec3d start = root.add(right.multiply(side * 0.07));
            Vec3d[] p = new Vec3d[shape.length];
            for (int i = 0; i < shape.length; i++) {
                p[i] = start.add(out.multiply(shape[i][0] * size)).add(0, shape[i][1] * size, 0);
            }
            for (int i = 1; i < p.length - 1; i++) {
                quad(p[0], p[i], p[i + 1], p[i + 1], Draw.alpha(color, style == 1 ? 90 : 70));
            }
            for (int i = 0; i < p.length; i++) {
                line(p[i], p[(i + 1) % p.length], Draw.alpha(color, 255), 2.5f);
            }
            // прожилки
            for (int i = 2; i < p.length - 2; i += 2) line(p[0], p[i], Draw.alpha(color, 150), 1.5f);
        }
    }

    /** Точка на байке: вперёд, вверх, вправо */
    private static Vec3d at(Vec3d o, Vec3d f, Vec3d r, double x, double y, double z) {
        return o.add(f.multiply(x)).add(0, y, 0).add(r.multiply(z));
    }

    /** Объёмный брусок между двумя профилями (перед и зад) */
    private static void block(Vec3d o, Vec3d f, Vec3d r, double x1, double lo1, double hi1,
                              double x2, double lo2, double hi2, double half, int color) {
        Vec3d a = at(o, f, r, x1, lo1, -half), b = at(o, f, r, x1, hi1, -half);
        Vec3d c = at(o, f, r, x1, hi1, half), d = at(o, f, r, x1, lo1, half);
        Vec3d e = at(o, f, r, x2, lo2, -half), g = at(o, f, r, x2, hi2, -half);
        Vec3d h = at(o, f, r, x2, hi2, half), i = at(o, f, r, x2, lo2, half);
        int solid = Draw.alpha(color, 235);
        int dark = Draw.alpha(((color >> 1) & 0x7F7F7F), 235);
        quad(a, b, c, d, dark);
        quad(e, g, h, i, dark);
        quad(a, b, g, e, solid);
        quad(d, c, h, i, solid);
        quad(b, c, h, g, solid);
        quad(a, d, i, e, dark);
    }

    private static void bike(Vec3d o, Vec3d f, Vec3d r, boolean thirdPerson) {
        if (lastBikePos != null) {
            double moved = o.subtract(lastBikePos).dotProduct(f);
            if (Math.abs(moved) < 2) wheelAngle += moved / 0.27;
        }
        lastBikePos = o;
        int paint = Config.tint(Config.Module.PITBIKE.value("color"));
        int metal = 0xFFB9BEC8, tyre = 0xFF15161A;

        for (double x : new double[]{0.62, -0.58}) {
            if (!thirdPerson && x < 0) continue;
            Vec3d hub = at(o, f, r, x, 0.27, 0);
            Vec3d up = new Vec3d(0, 1, 0);
            for (double z : new double[]{-0.05, 0, 0.05}) ring(hub.add(r.multiply(z)), f, up, 0.27, tyre, 6f);
            ring(hub, f, up, 0.18, metal, 2f);
            for (int s = 0; s < 6; s++) {
                double a = -wheelAngle + Math.PI * s / 3;
                line(hub, hub.add(f.multiply(Math.cos(a) * 0.18)).add(0, Math.sin(a) * 0.18, 0), metal, 1.5f);
            }
        }
        // вилка и руль
        for (double z : new double[]{-0.08, 0.08}) {
            line(at(o, f, r, 0.62, 0.27, z), at(o, f, r, 0.38, 0.92, z), metal, 5f);
        }
        line(at(o, f, r, 0.36, 0.98, -0.34), at(o, f, r, 0.36, 0.98, 0.34), metal, 5f);
        line(at(o, f, r, 0.36, 0.98, -0.40), at(o, f, r, 0.36, 0.98, -0.27), tyre, 9f);
        line(at(o, f, r, 0.36, 0.98, 0.27), at(o, f, r, 0.36, 0.98, 0.40), tyre, 9f);
        // переднее крыло и номер
        block(o, f, r, 0.88, 0.58, 0.62, 0.46, 0.62, 0.69, 0.09, paint);
        block(o, f, r, 0.47, 0.70, 0.90, 0.43, 0.70, 0.92, 0.08, 0xFFF1F2F4);
        if (!thirdPerson) return;
        // бак, сиденье, заднее крыло
        block(o, f, r, 0.38, 0.58, 0.78, 0.02, 0.56, 0.74, 0.11, paint);
        block(o, f, r, 0.02, 0.62, 0.72, -0.52, 0.66, 0.74, 0.08, tyre);
        block(o, f, r, -0.36, 0.60, 0.67, -0.86, 0.72, 0.76, 0.08, paint);
        // двигатель, рама, выхлоп
        block(o, f, r, 0.22, 0.24, 0.46, -0.10, 0.24, 0.48, 0.09, 0xFF4A4D55);
        line(at(o, f, r, 0.40, 0.74, 0), at(o, f, r, 0.20, 0.30, 0), paint, 5f);
        line(at(o, f, r, -0.10, 0.34, 0), at(o, f, r, -0.58, 0.27, 0), metal, 5f);
        line(at(o, f, r, -0.10, 0.60, 0), at(o, f, r, -0.58, 0.27, 0), paint, 4f);
        line(at(o, f, r, 0.16, 0.30, 0.13), at(o, f, r, -0.30, 0.40, 0.14), metal, 5f);
        line(at(o, f, r, -0.30, 0.40, 0.14), at(o, f, r, -0.70, 0.56, 0.14), metal, 9f);
        line(at(o, f, r, 0.04, 0.24, -0.20), at(o, f, r, 0.04, 0.24, 0.20), metal, 4f);
    }

    private static void target(ClientPlayerEntity player, float tickDelta) {
        Entity target = Features.lastTarget();
        if (!(target instanceof LivingEntity living) || living.isRemoved() || !living.isAlive()
                || living.isInvisible() || !player.canSee(living)) return;
        Config.Module m = Config.Module.TARGETESP;
        int color = Draw.alpha(Config.tint(m.value("color")), 255);
        double wave = (Math.sin(System.currentTimeMillis() / 300.0) + 1) / 2;
        Vec3d center = living.getLerpedPos(tickDelta).add(0, living.getHeight() * wave, 0);
        double radius = living.getWidth() * 0.9;
        flatRing(center, radius, color, 4f);
        flatRing(center.add(0, -0.07, 0), radius, Draw.alpha(color, 120), 2f);
        flatRing(center.add(0, -0.14, 0), radius, Draw.alpha(color, 50), 2f);
    }

    private static void renderWaves() {
        long now = System.currentTimeMillis();
        waves.removeIf(w -> now - w.start() > 900);
        for (Wave w : waves) {
            float t = (now - w.start()) / 900f;
            int color = Draw.alpha(Config.accent(), (int) (255 * (1 - t)));
            flatRing(w.pos().add(0, 0.1, 0), 0.3 + t * 2.2, color, 4f);
            flatRing(w.pos().add(0, 0.1 + t * 2, 0), 0.7 * (1 - t) + 0.1, color, 3f);
        }
    }
}
