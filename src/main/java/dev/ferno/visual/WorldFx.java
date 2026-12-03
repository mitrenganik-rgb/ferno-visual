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

    /** Линия, которую видно и сквозь блоки. Нужна только для Entity ESP в одиночной игре */
    static void lineThrough(Vec3d a, Vec3d b, int color, float width) {
        GizmoDrawing.line(a, b, color, width).ignoreOcclusion();
    }

    /** Четырёхугольник рисуем с обеих сторон */
    static void quad(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int color) {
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
            Cosmetics.render(player, tickDelta, feet, forward, right);
            if (Config.Module.CHINAHAT.active()) hat(feet.add(0, player.getHeight() - 0.04, 0));
            if (Config.Module.PHOENIX.active()) {
                Config.Module m = Config.Module.PHOENIX;
                // в движении машет быстрее
                Phoenix.draw(feet.add(0, player.getHeight() * 0.70, 0).add(forward.multiply(-0.17)), forward,
                        right, 0.95 * m.value("size") / 100.0,
                        System.currentTimeMillis() % 3_600_000 / 1000.0 * 4.2 * m.value("speed") / 100.0, 1,
                        m.flag("embers"));
            }
            if (Config.Module.WINGS.active()) {
                wings(feet.add(0, player.getHeight() * 0.72, 0), forward, right);
            }
        }
        if (Config.Module.PITBIKE.active() && upright) bike(feet, forward, right, thirdPerson);
        if (Config.Module.TARGETESP.active()) target(player, tickDelta);
        FtZones.render(player.getMainHandStack(), feet);
        if (Config.Module.ENTITYESP.active()) EntityEsp.render(mc, tickDelta);
        Graffiti.render(mc);
        if (Config.Module.PREDICT.active()) Predictions.render(mc, tickDelta);
        Effects.render(mc, tickDelta);
        Weather.render(mc, tickDelta);
        JumpCircles.render();
        Particles.render(mc, tickDelta);
        Falls.render();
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
        double flap = 32 + 20 * Math.sin(System.currentTimeMillis() / 330.0);
        wingPair(back.add(forward.multiply(-0.17)), forward, right, style, m.value("size") / 100.0, flap, color, 1);
    }

    /** Пара крыльев из точки root. strength от 0 до 1: насколько они видны */
    static void wingPair(Vec3d root, Vec3d forward, Vec3d right, int style, double size, double flapDegrees,
                         int color, double strength) {
        double flap = Math.toRadians(flapDegrees);
        float[][] shape = Shapes.WINGS[style];
        for (int side = -1; side <= 1; side += 2) {
            Vec3d out = right.multiply(side * Math.cos(flap)).add(forward.multiply(-Math.sin(flap)));
            Vec3d start = root.add(right.multiply(side * 0.07));
            Vec3d[] p = new Vec3d[shape.length];
            for (int i = 0; i < shape.length; i++) {
                p[i] = start.add(out.multiply(shape[i][0] * size)).add(0, shape[i][1] * size, 0);
            }
            for (int i = 1; i < p.length - 1; i++) {
                quad(p[0], p[i], p[i + 1], p[i + 1], Draw.alpha(color, (int) ((style == 1 ? 90 : 70) * strength)));
            }
            for (int i = 0; i < p.length; i++) {
                line(p[i], p[(i + 1) % p.length], Draw.alpha(color, (int) (255 * strength)), 2.5f);
            }
            // прожилки
            for (int i = 2; i < p.length - 2; i += 2) {
                line(p[0], p[i], Draw.alpha(color, (int) (150 * strength)), 1.5f);
            }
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
        // на новой цели метка плавно сжимается на неё, а при каждом ударе на миг белеет
        if (living != marked) {
            marked = living;
            markedAt = System.currentTimeMillis();
        }
        float appear = MotionArt.ease((System.currentTimeMillis() - markedAt) / 350f);
        color = mix(color, 0xFFFFFFFF, Math.max(0, 1 - Features.sinceHit() / 220f));
        Vec3d base = living.getLerpedPos(tickDelta);
        double height = living.getHeight();
        double radius = living.getWidth() * 0.9 * (2 - appear);
        double time = System.currentTimeMillis() % 1_000_000 / 1000.0;
        switch (m.value("style")) {
            case 1 -> ghosts(base, height, radius, time, color);
            case 2 -> crystals(base, height, radius, time, color);
            case 3 -> reticle(player, base.add(0, height * 0.55, 0), radius, time, color);
            case 4 -> spiral(base, height, radius, time, color);
            case 5 -> crown(base.add(0, height + 0.22, 0), radius * 0.7, time, color);
            case 6 -> curtain(base, height, radius + 0.05, time, color);
            case 7 -> orbits(base, height, radius + 0.18, time, color);
            default -> {
                double wave = (Math.sin(time * 3.3) + 1) / 2;
                Vec3d center = base.add(0, height * wave, 0);
                flatRing(center, radius, color, 4f);
                flatRing(center.add(0, -0.07, 0), radius, Draw.alpha(color, 120), 2f);
                flatRing(center.add(0, -0.14, 0), radius, Draw.alpha(color, 50), 2f);
            }
        }
    }

    private static Entity marked;
    private static long markedAt;

    private static int mix(int a, int b, float part) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int from = a >>> shift & 255, to = b >>> shift & 255;
            out |= (int) (from + (to - from) * part) << shift;
        }
        return out;
    }

    /** Волна: светящееся кольцо ходит вверх и вниз, а за ним тянется мягкий шлейф */
    private static void curtain(Vec3d base, double height, double radius, double time, int color) {
        double phase = time * 2.6;
        double y = height * (0.5 - 0.5 * Math.cos(phase));
        // шлейф остаётся позади и пропадает, когда кольцо разворачивается
        double tail = -Math.sin(phase) * height * 0.38;
        int sides = 36, bands = 7;
        for (int i = 0; i < sides; i++) {
            double a = Math.PI * 2 * i / sides, b = Math.PI * 2 * (i + 1) / sides;
            for (int band = 0; band < bands; band++) {
                double low = y + tail * band / bands, high = y + tail * (band + 1) / bands;
                double fade = 1 - (band + 0.5) / bands;
                quad(orbit(base, a, radius, low), orbit(base, b, radius, low), orbit(base, b, radius, high),
                        orbit(base, a, radius, high), Draw.alpha(color, (int) (125 * fade * fade)));
            }
        }
        Vec3d center = base.add(0, y, 0);
        flatRing(center, radius, Draw.alpha(color, 90), 9f);
        flatRing(center, radius, color, 4f);
        flatRing(center, radius, 0xDCFFFFFF, 1.5f);
    }

    /** Орбиты: две наклонённые кометы с тающими лентами и метка из дуг под ногами */
    private static void orbits(Vec3d base, double height, double radius, double time, int color) {
        Vec3d middle = base.add(0, height * 0.52, 0);
        for (int comet = 0; comet < 2; comet++) {
            double tilt = comet == 0 ? 0.55 : -0.55;
            double spin = time * (comet == 0 ? 4.2 : -3.6);
            double direction = comet == 0 ? 1 : -1;
            Vec3d previous = null;
            double previousWidth = 0;
            for (int i = 0; i <= 30; i++) {
                double a = spin - direction * i * 0.13;
                Vec3d p = middle.add(Math.cos(a) * radius, Math.sin(a) * radius * tilt, Math.sin(a) * radius);
                double fade = 1 - i / 30.0;
                double width = 0.085 * fade;
                if (previous != null) {
                    quad(previous.add(0, previousWidth, 0), p.add(0, width, 0), p.add(0, -width, 0),
                            previous.add(0, -previousWidth, 0), Draw.alpha(color, (int) (210 * fade)));
                    line(previous, p, Draw.alpha(0xFFFFFF, (int) (230 * fade * fade)), 2f);
                } else {
                    GizmoDrawing.point(p, Draw.alpha(color, 110), 20f);
                    GizmoDrawing.point(p, 0xF0FFFFFF, 8f);
                }
                previous = p;
                previousWidth = width;
            }
        }
        for (int arc = 0; arc < 3; arc++) {
            for (int i = 0; i < 8; i++) {
                double a = time * 1.5 + arc * Math.PI * 2 / 3 + i * 0.15, b = a + 0.15;
                line(orbit(base, a, radius, 0.05), orbit(base, b, radius, 0.05), color, 4f);
            }
        }
    }

    private static Vec3d orbit(Vec3d base, double angle, double radius, double y) {
        return base.add(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
    }

    /** Три светящихся призрака с хвостами летают вокруг цели */
    private static void ghosts(Vec3d base, double height, double radius, double time, int color) {
        for (int g = 0; g < 3; g++) {
            for (int i = 0; i < 16; i++) {
                double t = time - i * 0.028;
                Vec3d p = orbit(base, t * 3.6 + g * Math.PI * 2 / 3, radius + 0.12,
                        height * (0.5 + 0.38 * Math.sin(t * 2.2 + g * 2.1)));
                int a = 230 - i * 13;
                GizmoDrawing.point(p, Draw.alpha(color, a / 3), 17f - i * 0.8f);
                GizmoDrawing.point(p, Draw.alpha(i < 3 ? 0xFFFFFF : color, a), 8f - i * 0.4f);
            }
        }
    }

    private static void crystals(Vec3d base, double height, double radius, double time, int color) {
        for (int k = 0; k < 6; k++) {
            Vec3d c = orbit(base, time * 1.7 + k * Math.PI / 3, radius + 0.25,
                    height * (k % 2 == 0 ? 0.35 : 0.72) + Math.sin(time * 3 + k) * 0.08);
            Vec3d top = c.add(0, 0.17, 0), bottom = c.add(0, -0.17, 0);
            Vec3d[] side = {c.add(0.07, 0, 0), c.add(0, 0, 0.07), c.add(-0.07, 0, 0), c.add(0, 0, -0.07)};
            for (int i = 0; i < 4; i++) {
                Vec3d next = side[(i + 1) % 4];
                quad(top, side[i], next, next, Draw.alpha(color, 90));
                quad(bottom, side[i], next, next, Draw.alpha(color, 60));
                line(top, side[i], color, 2f);
                line(bottom, side[i], color, 2f);
                line(side[i], next, color, 1.5f);
            }
        }
    }

    /** Квадратный прицел из четырёх уголков, повёрнутый к тебе */
    private static void reticle(ClientPlayerEntity player, Vec3d center, double radius, double time, int color) {
        Vec3d toEye = player.getEyePos().subtract(center).normalize();
        Vec3d side = new Vec3d(-toEye.z, 0, toEye.x).normalize();
        Vec3d up = side.crossProduct(toEye).normalize();
        double size = radius * (1.25 + 0.12 * Math.sin(time * 6));
        Vec3d front = center.add(toEye.multiply(radius + 0.05));
        for (int k = 0; k < 4; k++) {
            double a = time * 2 + k * Math.PI / 2;
            Vec3d u = side.multiply(Math.cos(a)).add(up.multiply(Math.sin(a)));
            Vec3d v = side.multiply(-Math.sin(a)).add(up.multiply(Math.cos(a)));
            Vec3d corner = front.add(u.multiply(size));
            line(corner, corner.add(u.multiply(-size * 0.35)).add(v.multiply(size * 0.35)), color, 5f);
            line(corner, corner.add(u.multiply(-size * 0.35)).add(v.multiply(-size * 0.35)), color, 5f);
        }
    }

    private static void spiral(Vec3d base, double height, double radius, double time, int color) {
        for (int strand = 0; strand < 2; strand++) {
            Vec3d previous = null;
            for (int i = 0; i <= 48; i++) {
                double part = i / 48.0;
                Vec3d p = orbit(base, part * Math.PI * 4 + time * 3 + strand * Math.PI, radius + 0.08, part * height);
                if (previous != null) {
                    int a = (int) (80 + 175 * Math.abs(Math.sin(part * Math.PI * 2 - time * 4)));
                    line(previous, p, Draw.alpha(color, a), 3f);
                }
                previous = p;
            }
        }
    }

    private static void crown(Vec3d center, double radius, double time, int color) {
        for (int i = 0; i < 10; i++) {
            double a = time * 1.4 + i * Math.PI / 5, b = a + Math.PI / 10, c = a + Math.PI / 5;
            Vec3d low = orbit(center, a, radius, 0), peak = orbit(center, b, radius, 0.24),
                    next = orbit(center, c, radius, 0);
            quad(low, peak, next, next, Draw.alpha(color, 90));
            line(low, peak, color, 3f);
            line(peak, next, color, 3f);
            line(low, next, color, 3f);
            GizmoDrawing.point(peak, Draw.alpha(0xFFFFFF, 230), 5f);
        }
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
