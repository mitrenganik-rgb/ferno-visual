package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;
import java.util.ArrayList;
import java.util.List;

/** Круги под ногами, когда прыгаешь: обычный, лотос и иней */
public final class JumpCircles {
    private record Circle(Vec3d pos, long start) {
    }

    private static final long LIFE = 1600;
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
            if (circles.size() > 4) circles.remove(0);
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
        int base = style == 2 && chosen == 0 ? 0xFF6FCBFF : Config.tint(chosen);
        double size = Config.Module.JUMPCIRCLE.value("size") / 100.0;
        for (Circle circle : circles) {
            CircleArt.draw(sink(circle.pos()), style, (now - circle.start()) / (double) LIFE, 1.35 * size,
                    base & 0xFFFFFF);
        }
    }

    /** Переносит кусочки рисунка в мир, к месту прыжка */
    static CircleArt.Sink sink(Vec3d o) {
        return new CircleArt.Sink() {
            @Override
            public void quad(double[] q, int color) {
                // совсем прозрачное не рисуем
                if (color >>> 24 < 4) return;
                WorldFx.quad(o.add(q[0], q[1], q[2]), o.add(q[3], q[4], q[5]), o.add(q[6], q[7], q[8]),
                        o.add(q[9], q[10], q[11]), color);
            }

            @Override
            public void line(double x1, double y1, double z1, double x2, double y2, double z2, int color,
                             float width) {
                if (color >>> 24 >= 4) WorldFx.line(o.add(x1, y1, z1), o.add(x2, y2, z2), color, width);
            }

            @Override
            public void point(double x, double y, double z, int color, float size) {
                if (color >>> 24 >= 4) GizmoDrawing.point(o.add(x, y, z), color, size);
            }
        };
    }
}
