package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.debug.gizmo.GizmoDrawing;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Свои частицы: вокруг тебя, капельки крови и следы за брошенными предметами */
public final class Particles {
    private static final int BLOOD = 0, FROST = 1, SPARK = 2, RADIATION = 3;
    private static final int LIMIT = 500;

    private record Bit(int kind, Vec3d pos, Vec3d speed, double floor, long born, long life, int shade) {
    }

    private static final List<Bit> bits = new ArrayList<>();
    private static final Map<Integer, Vec3d> flying = new HashMap<>();
    private static final Random random = new Random();
    private static Object world;

    private static void add(Bit bit) {
        bits.add(bit);
        if (bits.size() > LIMIT) bits.remove(0);
    }

    private static double spread(double size) {
        return (random.nextDouble() - 0.5) * size;
    }

    /** Капельки крови от твоего удара */
    public static void blood(MinecraftClient mc, Entity target) {
        if (!Config.Module.BLOOD.active() || !(target instanceof LivingEntity) || target instanceof ArmorStandEntity) {
            return;
        }
        Vec3d chest = new Vec3d(target.getX(), target.getY() + target.getHeight() * 0.62, target.getZ());
        var hit = mc.world.raycast(new RaycastContext(chest, chest.add(0, -5, 0),
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
        double floor = hit.getType() == HitResult.Type.MISS ? chest.y - 5 : hit.getPos().y + 0.02;
        long now = System.currentTimeMillis();
        int amount = Config.Module.BLOOD.value("amount");
        for (int i = 0; i < amount; i++) {
            Vec3d from = chest.add(spread(0.35), spread(0.4), spread(0.35));
            Vec3d speed = new Vec3d(spread(2.4), 0.4 + random.nextDouble() * 1.8, spread(2.4));
            add(new Bit(BLOOD, from, speed, floor, now, 1100 + random.nextInt(900), random.nextInt(3)));
        }
    }

    /** Каждый тик добавляем кусочки следа за твоими летящими предметами */
    public static void tick(MinecraftClient mc) {
        if (mc.world != world) {
            world = mc.world;
            bits.clear();
            flying.clear();
        }
        int trail = Config.Module.PREDICT.value("trail");
        if (!Config.Module.PREDICT.active() || trail == 0 || mc.world == null || mc.player == null) {
            flying.clear();
            return;
        }
        long now = System.currentTimeMillis();
        Map<Integer, Vec3d> seen = new HashMap<>();
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof ProjectileEntity shot) || shot.getOwner() != mc.player) continue;
            Vec3d at = new Vec3d(entity.getX(), entity.getY(), entity.getZ());
            seen.put(entity.getId(), at);
            Vec3d before = flying.get(entity.getId());
            // стрела, воткнувшаяся в блок, стоит на месте: следа от неё нет
            if (before == null || before.squaredDistanceTo(at) < 0.01) continue;
            for (int i = 0; i < 5; i++) {
                double part = (i + random.nextDouble()) / 5;
                Vec3d from = before.add(at.add(-before.x, -before.y, -before.z).multiply(part))
                        .add(spread(0.12), spread(0.12), spread(0.12));
                if (from.squaredDistanceTo(mc.player.getCameraPosVec(1)) < 2) continue;
                Vec3d speed = trail == SPARK ? new Vec3d(spread(1.2), spread(1.0) + 0.3, spread(1.2))
                        : trail == FROST ? new Vec3d(spread(0.3), -0.15, spread(0.3))
                        : new Vec3d(spread(0.5), spread(0.3) + 0.2, spread(0.5));
                add(new Bit(trail, from, speed, -1000, now, 700 + random.nextInt(700), random.nextInt(3)));
            }
        }
        flying.clear();
        flying.putAll(seen);
    }

    public static void render(MinecraftClient mc, float tickDelta) {
        ClientPlayerEntity player = mc.player;
        Vec3d eye = player.getCameraPosVec(tickDelta);
        double yaw = Math.toRadians(player.getYaw(tickDelta));
        // две стороны плоскости, повёрнутой к игроку
        Vec3d right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3d up = new Vec3d(0, 1, 0);
        long now = System.currentTimeMillis();
        for (Iterator<Bit> it = bits.iterator(); it.hasNext(); ) {
            Bit b = it.next();
            double age = (now - b.born()) / (double) b.life();
            if (age >= 1) {
                it.remove();
                continue;
            }
            double t = (now - b.born()) / 1000.0;
            double gravity = b.kind() == BLOOD ? 9 : b.kind() == SPARK ? 5 : b.kind() == FROST ? 0.5 : -0.3;
            double[] p = MotionArt.fall(b.pos().x, b.pos().y, b.pos().z, b.speed().x, b.speed().y, b.speed().z,
                    gravity, b.floor(), t);
            Vec3d at = new Vec3d(p[0], p[1], p[2]);
            double far = Math.max(1, Math.sqrt(at.squaredDistanceTo(eye)));
            int fade = (int) (255 * Math.min(1, (1 - age) * 2.5));
            if (b.kind() == BLOOD) {
                int[] reds = {0xB3001B, 0x8E0014, 0xD1122A};
                float size = (float) Math.max(2.5, Math.min(9, 17 / far));
                if (p[1] <= b.floor() + 0.001) {
                    // капля на земле: маленькое плоское пятнышко
                    double s = 0.025 + 0.012 * b.shade();
                    int color = Draw.alpha(reds[b.shade()], fade * 3 / 4);
                    WorldFx.quad(at.add(-s, 0, 0), at.add(0, 0, s), at.add(s, 0, 0), at.add(0, 0, -s), color);
                } else {
                    GizmoDrawing.point(at, Draw.alpha(reds[b.shade()], fade), size);
                }
            } else if (b.kind() == FROST) {
                int[] ice = {0xFFFFFF, 0xBDEBFF, 0x7FD4FF};
                star(at, right, up, 0.07 * (1 - age * 0.5), t * 2 + b.shade(), 3, Draw.alpha(ice[b.shade()], fade), 1.8f);
            } else if (b.kind() == SPARK) {
                int[] hot = {0xFFF2A8, 0xFFB02E, 0xFF6A1A};
                // искра это чёрточка вдоль её движения
                Vec3d tail = at.add(-b.speed().x * 0.05, -(b.speed().y - gravity * t) * 0.05, -b.speed().z * 0.05);
                WorldFx.line(tail, at, Draw.alpha(hot[b.shade()], fade), 2.4f);
            } else {
                int[] green = {0xB6FF3B, 0x57FF4A, 0xE4FF6A};
                float size = (float) Math.max(2, Math.min(12, 26 / far));
                GizmoDrawing.point(at, Draw.alpha(green[b.shade()], fade / 4), size * 2.2f);
                GizmoDrawing.point(at, Draw.alpha(green[b.shade()], fade), size * 0.8f);
            }
        }
        if (Config.Module.PARTICLES.active()) around(eye, right, up, now);
    }

    private static void star(Vec3d at, Vec3d right, Vec3d up, double size, double turn, int rays, int color,
                             float width) {
        for (int i = 0; i < rays; i++) {
            double a = turn + Math.PI * i / rays;
            Vec3d arm = right.multiply(Math.cos(a) * size).add(up.multiply(Math.sin(a) * size));
            WorldFx.line(at.add(-arm.x, -arm.y, -arm.z), at.add(arm), color, width);
        }
    }

    private static Vec3d point(Vec3d at, Vec3d right, Vec3d up, double x, double y) {
        return at.add(right.multiply(x)).add(up.multiply(y));
    }

    private static double wrap(double fixed, double center, double size) {
        double from = center - size / 2;
        return from + (((fixed - from) % size) + size) % size;
    }

    /** Частицы вокруг тебя. Места привязаны к миру, поэтому не «приклеены» к экрану */
    private static void around(Vec3d eye, Vec3d right, Vec3d up, long now) {
        Config.Module m = Config.Module.PARTICLES;
        int style = m.value("style");
        int count = m.value("amount");
        int chosen = m.value("color");
        double size = m.value("size") / 100.0;
        double time = now % 3_600_000L / 1000.0;
        Random fixed = new Random(31);
        for (int i = 0; i < count; i++) {
            double sx = fixed.nextDouble() * 18, sy = fixed.nextDouble() * 9, sz = fixed.nextDouble() * 18;
            double own = fixed.nextDouble();
            double move = style == 3 || style == 1 ? 0.25 + own * 0.3 : style == 4 ? -0.35 - own * 0.3 : 0;
            double x = wrap(sx + Math.sin(time * (0.3 + own * 0.4) + own * 30) * 0.8, eye.x, 18);
            double z = wrap(sz + Math.cos(time * (0.25 + own * 0.3) + own * 17) * 0.8, eye.z, 18);
            // сердца и листья движутся по высоте, светлячки и звёзды покачиваются
            double y = wrap(sy + time * move + Math.sin(time * 0.6 + own * 12) * 0.3, eye.y + 0.5, 9);
            Vec3d at = new Vec3d(x, y, z);
            double far = Math.sqrt(at.squaredDistanceTo(eye));
            // близко к лицу не рисуем, чтобы не мешали целиться
            if (far < 2.2) continue;
            double soft = Math.min(1, (far - 2.2) / 1.5) * Math.min(1, Math.max(0, (9 - far) / 2));
            if (soft <= 0.03) continue;
            int[] natural = {0xE8FF7A, 0xFF6F9F, 0xFFF3B0, 0xFFFFFF, 0xFF9A3C};
            int rgb = (chosen == 0 ? natural[style] : Config.tint(chosen)) & 0xFFFFFF;
            double blink = 0.55 + 0.45 * Math.sin(time * (1.5 + own * 2) + own * 40);
            if (style == 0) {
                float px = (float) (Math.max(2, Math.min(10, 24 / far)) * size);
                GizmoDrawing.point(at, Draw.alpha(rgb, (int) (60 * soft * blink)), px * 2.6f);
                GizmoDrawing.point(at, Draw.alpha(rgb, (int) (255 * soft * blink)), px * 0.8f);
            } else if (style == 1) {
                double s = 0.09 * size;
                int color = Draw.alpha(rgb, (int) (220 * soft));
                Vec3d low = point(at, right, up, 0, -s);
                WorldFx.quad(low, point(at, right, up, -s, 0.1 * s), point(at, right, up, -0.75 * s, 0.75 * s),
                        point(at, right, up, 0, 0.35 * s), color);
                WorldFx.quad(low, point(at, right, up, 0, 0.35 * s), point(at, right, up, 0.75 * s, 0.75 * s),
                        point(at, right, up, s, 0.1 * s), color);
            } else if (style == 2) {
                int color = Draw.alpha(rgb, (int) (255 * soft * blink));
                star(at, right, up, 0.11 * size * (0.6 + 0.4 * blink), 0, 2, color, 2f);
                star(at, right, up, 0.05 * size, Math.PI / 4, 2, color, 1.2f);
            } else if (style == 3) {
                star(at, right, up, 0.08 * size, time * 0.7 + own * 6, 3, Draw.alpha(rgb, (int) (230 * soft)), 1.5f);
            } else {
                double a = time * (1 + own) + own * 20, s = 0.1 * size;
                double cos = Math.cos(a) * s, sin = Math.sin(a) * s;
                int color = Draw.alpha(rgb, (int) (235 * soft));
                WorldFx.quad(point(at, right, up, cos, sin), point(at, right, up, -sin * 0.45, cos * 0.45),
                        point(at, right, up, -cos, -sin), point(at, right, up, sin * 0.45, -cos * 0.45), color);
            }
        }
    }
}
