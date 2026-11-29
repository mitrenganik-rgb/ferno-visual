package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayList;
import java.util.List;

/** Круги под ногами, когда прыгаешь: обычный, лотос и иней */
public final class JumpCircles {
    private record Circle(Vec3d pos, long start) {
    }

    private static final long LIFE = 1100;
    private static final List<Circle> circles = new ArrayList<>();
    private static boolean wasOnGround = true;
    private static double groundY;

    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null) {
            circles.clear();
            return;
        }
        boolean onGround = p.isOnGround();
        if (Config.Module.JUMPCIRCLE.active() && wasOnGround && !onGround && p.getVelocity().y > 0.1) {
            circles.add(new Circle(new Vec3d(p.getX(), groundY + 0.05, p.getZ()), System.currentTimeMillis()));
            if (circles.size() > 8) circles.remove(0);
        }
        if (onGround) groundY = p.getY();
        wasOnGround = onGround;
    }

    public static void render() {
        long now = System.currentTimeMillis();
        circles.removeIf(circle -> now - circle.start() > LIFE);
        if (!Config.Module.JUMPCIRCLE.active()) return;
        int style = Config.Module.JUMPCIRCLE.value("style");
        int chosen = Config.Module.JUMPCIRCLE.value("color");
        int base = style == 2 && chosen == 0 ? 0xFF9FE8FF : Config.tint(chosen);
        double size = Config.Module.JUMPCIRCLE.value("size") / 100.0;
        for (Circle circle : circles) {
            double t = (now - circle.start()) / (double) LIFE;
            double grow = 1 - Math.pow(1 - Math.min(1, t * 1.5), 3);
            int alpha = (int) (255 * Math.min(1, (1 - t) * 2));
            int color = Draw.alpha(base, alpha);
            int soft = Draw.alpha(base, alpha / 2);
            double radius = 1.25 * size * grow;
            double turn = t * 1.2;
            Vec3d c = circle.pos();
            if (style == 0) {
                WorldFx.flatRing(c, radius, color, 5);
                WorldFx.flatRing(c, radius * 0.82, soft, 3);
            } else if (style == 1) {
                petals(c, radius, 8, turn, color, 3);
                petals(c, radius * 0.68, 8, Math.PI / 8 - turn * 0.6, color, 3);
                petals(c, radius * 0.38, 6, turn * 1.4, soft, 2);
                WorldFx.flatRing(c, radius * 1.08, soft, 2);
                WorldFx.flatRing(c, radius * 0.12, color, 3);
            } else {
                frost(c, radius, turn * 0.5, color, soft);
            }
        }
    }

    private static Vec3d point(Vec3d center, double angle, double radius) {
        return center.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
    }

    /** Лепестки: каждый из двух плавных дуг от центра к острию */
    private static void petals(Vec3d center, double radius, int count, double turn, int color, float width) {
        double half = Math.PI / count * 0.95;
        for (int i = 0; i < count; i++) {
            double angle = turn + Math.PI * 2 * i / count;
            for (int side = -1; side <= 1; side += 2) {
                Vec3d last = point(center, angle, radius * 0.12);
                for (int step = 1; step <= 10; step++) {
                    double u = step / 10.0;
                    Vec3d next = point(center, angle + side * half * Math.sin(Math.PI * u) * (1 - 0.35 * u),
                            radius * (0.12 + 0.88 * u));
                    WorldFx.line(last, next, color, width);
                    last = next;
                }
            }
        }
    }

    /** Снежинка из шести лучей с веточками и искрами */
    private static void frost(Vec3d center, double radius, double turn, int color, int soft) {
        for (int i = 0; i < 6; i++) {
            double angle = turn + Math.PI / 3 * i;
            WorldFx.line(center, point(center, angle, radius), color, 4);
            for (double at : new double[]{0.4, 0.65, 0.85}) {
                Vec3d from = point(center, angle, radius * at);
                double length = radius * 0.32 * (1.1 - at);
                for (int side = -1; side <= 1; side += 2) {
                    double branch = angle + side * Math.PI / 4;
                    WorldFx.line(from, from.add(Math.cos(branch) * length, 0, Math.sin(branch) * length), color, 3);
                }
            }
            // лёгкий шестиугольник между лучами
            WorldFx.line(point(center, angle, radius * 0.52), point(center, angle + Math.PI / 3, radius * 0.52),
                    soft, 2);
            Vec3d spark = point(center, angle + Math.PI / 6, radius * 0.88);
            WorldFx.line(spark.add(-0.07, 0, 0), spark.add(0.07, 0, 0), soft, 3);
            WorldFx.line(spark.add(0, 0, -0.07), spark.add(0, 0, 0.07), soft, 3);
        }
        WorldFx.flatRing(center, radius * 1.1, soft, 2);
    }
}
