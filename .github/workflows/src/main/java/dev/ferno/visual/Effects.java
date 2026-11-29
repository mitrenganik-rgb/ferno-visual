package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.AbstractSkeletonEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.debug.gizmo.GizmoDrawing;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Визуалы из мира: X-Ray, Glass, Cyberspace, Shockwave, Hit Splash, Afterglow, Totem effect */
public final class Effects {
    private record Splash(Vec3d pos, long start, float[] spikes) {
    }

    private record Shock(long start, int radius, List<Vec3d> cells, Vec3d center) {
    }

    private record Glow(long start, Vec3d[] points, double[] speeds) {
    }

    private static final class Totem {
        final Entity entity;
        final long start = System.currentTimeMillis();
        Vec3d pos;
        float yaw;

        Totem(Entity entity) {
            this.entity = entity;
            this.pos = new Vec3d(entity.getX(), entity.getY(), entity.getZ());
            this.yaw = entity instanceof LivingEntity living ? living.bodyYaw : entity.getYaw();
        }
    }

    private static final Random random = Random.create();
    private static final List<Splash> splashes = new ArrayList<>();
    private static final List<Shock> shocks = new ArrayList<>();
    private static final List<Glow> glows = new ArrayList<>();
    private static final List<Totem> totems = new ArrayList<>();

    private static boolean airborne;
    private static double peak;
    private static long lastSplash;

    private static List<Vec3d> grid = new ArrayList<>();
    private static long gridTime;

    public static void clear() {
        splashes.clear();
        shocks.clear();
        glows.clear();
        totems.clear();
        grid = new ArrayList<>();
        airborne = false;
    }

    /** Высота верха блока под точкой. null, если внизу пусто */
    private static Vec3d floor(MinecraftClient mc, double x, double y, double z, double depth) {
        BlockHitResult hit = mc.world.raycast(new RaycastContext(new Vec3d(x, y, z), new Vec3d(x, y - depth, z),
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.ANY, mc.player));
        return hit.getType() == HitResult.Type.MISS ? null : hit.getPos();
    }

    private static List<Vec3d> cells(MinecraftClient mc, Vec3d center, int radius) {
        List<Vec3d> list = new ArrayList<>();
        int cx = (int) Math.floor(center.x), cz = (int) Math.floor(center.z);
        for (int x = cx - radius; x <= cx + radius; x++) {
            for (int z = cz - radius; z <= cz + radius; z++) {
                if (Math.hypot(x + 0.5 - center.x, z + 0.5 - center.z) > radius) continue;
                Vec3d top = floor(mc, x + 0.5, center.y + 2.4, z + 0.5, 6);
                if (top != null) list.add(top);
            }
        }
        return list;
    }

    private static void square(Vec3d center, double lift, int color, float width) {
        double y = center.y + lift;
        Vec3d a = new Vec3d(center.x - 0.5, y, center.z - 0.5), b = new Vec3d(center.x + 0.5, y, center.z - 0.5);
        Vec3d c = new Vec3d(center.x + 0.5, y, center.z + 0.5), d = new Vec3d(center.x - 0.5, y, center.z + 0.5);
        WorldFx.line(a, b, color, width);
        WorldFx.line(b, c, color, width);
        WorldFx.line(c, d, color, width);
        WorldFx.line(d, a, color, width);
    }

    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity player = mc.player;
        // Shockwave: запоминаем высшую точку полёта и ждём приземления
        boolean flying = !player.isOnGround() && !player.getAbilities().flying && !player.isGliding()
                && !player.isTouchingWater() && !player.isClimbing() && !player.hasVehicle();
        if (flying) {
            peak = airborne ? Math.max(peak, player.getY()) : player.getY();
            airborne = true;
        } else if (airborne) {
            airborne = false;
            if (player.isOnGround() && peak - player.getY() > 0.9 && Config.Module.SHOCKWAVE.active()) {
                int radius = Config.Module.SHOCKWAVE.value("radius");
                Vec3d center = new Vec3d(player.getX(), player.getY(), player.getZ());
                shocks.add(new Shock(System.currentTimeMillis(), radius, cells(mc, center, radius), center));
                if (shocks.size() > 3) shocks.remove(0);
            }
        }
        // сетка Cyberspace пересчитывается два раза в секунду
        if (Config.Module.CYBER.active() && Config.Module.CYBER.flag("ground")) {
            if (System.currentTimeMillis() - gridTime > 500) {
                gridTime = System.currentTimeMillis();
                grid = cells(mc, new Vec3d(player.getX(), player.getY(), player.getZ()), 10);
            }
        } else {
            grid = new ArrayList<>();
        }
    }

    public static void splash(MinecraftClient mc, Entity target) {
        long now = System.currentTimeMillis();
        if (now - lastSplash < 350) return;
        Vec3d ground = floor(mc, target.getX(), target.getY() + 0.3, target.getZ(), 5);
        if (ground == null) return;
        lastSplash = now;
        float[] spikes = new float[36];
        for (int i = 0; i < spikes.length; i++) {
            spikes[i] = (float) (i % 2 == 0 ? 0.55 + random.nextDouble() * 0.75 : 0.25 + random.nextDouble() * 0.2);
        }
        // каждая следующая клякса чуть выше, чтобы они не мерцали друг в друге
        splashes.add(new Splash(ground.add(0, 0.015 + (splashes.size() % 5) * 0.003, 0), now, spikes));
        if (splashes.size() > 8) splashes.remove(0);
    }

    public static void afterglow(Entity target) {
        Vec3d[] points = new Vec3d[70];
        double[] speeds = new double[points.length];
        for (int i = 0; i < points.length; i++) {
            points[i] = new Vec3d(target.getX() + (random.nextDouble() - 0.5) * target.getWidth() * 1.2,
                    target.getY() + random.nextDouble() * target.getHeight(),
                    target.getZ() + (random.nextDouble() - 0.5) * target.getWidth() * 1.2);
            speeds[i] = 0.4 + random.nextDouble() * 1.3;
        }
        glows.add(new Glow(System.currentTimeMillis(), points, speeds));
        if (glows.size() > 5) glows.remove(0);
    }

    public static void totem(Entity entity) {
        totems.removeIf(t -> t.entity == entity);
        totems.add(new Totem(entity));
        if (totems.size() > 6) totems.remove(0);
    }

    public static void render(MinecraftClient mc, float tickDelta) {
        long now = System.currentTimeMillis();
        if (Config.Module.XRAY.active()) xray(mc, tickDelta);
        if (Config.Module.GLASS.active() && !mc.options.getPerspective().isFirstPerson()) glass(mc.player, tickDelta);
        if (Config.Module.CYBER.active()) cyberspace(mc, tickDelta);
        renderShocks(now);
        renderSplashes(now);
        renderGlows(now);
        renderTotems(now, tickDelta);
    }

    // ───── Скелет ─────

    /** Точки тела: где находятся суставы с учётом поворота, приседания и шага */
    private static final class Body {
        final Vec3d feet, forward, right, up = new Vec3d(0, 1, 0);
        final double k, lean, drop;
        final Vec3d head, neck, chest, pelvis;
        final Vec3d[] shoulder = new Vec3d[2], elbow = new Vec3d[2], hand = new Vec3d[2];
        final Vec3d[] hip = new Vec3d[2], knee = new Vec3d[2], foot = new Vec3d[2];

        Body(LivingEntity e, float tickDelta) {
            feet = e.getLerpedPos(tickDelta);
            double yaw = Math.toRadians(MathHelper.lerpAngleDegrees(tickDelta, e.lastBodyYaw, e.bodyYaw));
            forward = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
            right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
            boolean sneak = e.isInSneakingPose();
            k = e.isBaby() ? 0.5 : 1;
            lean = sneak ? 0.22 : 0;
            drop = sneak ? 0.18 : 0;
            head = at(lean + 0.03, 1.66 - drop * 1.3, 0);
            neck = at(lean, 1.43 - drop, 0);
            chest = at(lean * 0.7, 1.18 - drop, 0);
            pelvis = at(0, 0.76 - drop * 0.4, 0);
            double progress = e.limbAnimator.getAnimationProgress(tickDelta) * 0.6662;
            double amount = Math.min(1, e.limbAnimator.getAmplitude(tickDelta));
            for (int i = 0; i < 2; i++) {
                int side = i == 0 ? -1 : 1;
                double leg = Math.cos(progress + (i == 0 ? 0 : Math.PI)) * 0.9 * amount;
                double arm = -leg * 0.75;
                shoulder[i] = at(lean * 0.9, 1.37 - drop, side * 0.30);
                elbow[i] = swing(shoulder[i], arm, 0.33);
                hand[i] = swing(shoulder[i], arm, 0.66);
                hip[i] = at(0, 0.72 - drop * 0.4, side * 0.12);
                knee[i] = swing(hip[i], leg, 0.35);
                foot[i] = swing(hip[i], leg, 0.70 - drop * 0.4);
            }
        }

        Vec3d at(double f, double y, double r) {
            return feet.add(forward.multiply(f * k)).add(right.multiply(r * k)).add(0, y * k, 0);
        }

        Vec3d swing(Vec3d from, double angle, double length) {
            return from.add(forward.multiply(Math.sin(angle) * length * k)).add(0, -Math.cos(angle) * length * k, 0);
        }
    }

    /** Видит ли персонаж эту точку. Так скелет никогда не просвечивает сквозь блоки */
    private static boolean seen(MinecraftClient mc, Vec3d eye, Vec3d point, Map<Vec3d, Boolean> cache) {
        Boolean known = cache.get(point);
        if (known != null) return known;
        boolean visible = mc.world.raycast(new RaycastContext(eye, point, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, mc.player)).getType() == HitResult.Type.MISS;
        cache.put(point, visible);
        return visible;
    }

    private static final class Pen {
        final MinecraftClient mc;
        final Vec3d eye;
        final Map<Vec3d, Boolean> cache = new HashMap<>();

        Pen(MinecraftClient mc, float tickDelta) {
            this.mc = mc;
            this.eye = mc.player.getCameraPosVec(tickDelta);
        }

        void line(Vec3d a, Vec3d b, int color, float width) {
            // рисуем поверх модели, поэтому сначала проверяем, что оба конца видно
            if (seen(mc, eye, a, cache) && seen(mc, eye, b, cache)) {
                GizmoDrawing.line(a, b, color, width).ignoreOcclusion();
            }
        }

        void dot(Vec3d p, int color, float size) {
            if (seen(mc, eye, p, cache)) GizmoDrawing.point(p, color, size).ignoreOcclusion();
        }

        void bone(Vec3d a, Vec3d b, int color, float width) {
            line(a, b, Draw.alpha(color, 90), width * 2.4f);
            line(a, b, Draw.alpha(0xFFFFFF, 220), width);
        }
    }

    private static void xray(MinecraftClient mc, float tickDelta) {
        Config.Module m = Config.Module.XRAY;
        int color = Config.tint(m.value("color"));
        int range = m.value("range");
        List<LivingEntity> list = new ArrayList<>();
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof LivingEntity living) || !living.isAlive() || living.isInvisible()
                    || living.isSpectator() || living.isSleeping() || living.isGliding() || living.isSwimming()) {
                continue;
            }
            boolean wanted = living instanceof PlayerEntity
                    || (m.flag("mobs") && (living instanceof ZombieEntity || living instanceof AbstractSkeletonEntity));
            if (living == mc.player) {
                wanted = m.flag("self") && !mc.options.getPerspective().isFirstPerson();
            }
            if (wanted && mc.player.distanceTo(living) <= range) list.add(living);
        }
        list.sort(java.util.Comparator.comparingDouble(e -> mc.player.distanceTo(e)));
        Pen pen = new Pen(mc, tickDelta);
        for (int i = 0; i < Math.min(8, list.size()); i++) {
            Body body = new Body(list.get(i), tickDelta);
            // целиком спрятанных пропускаем сразу: так меньше нагрузка
            boolean any = false;
            for (Vec3d part : new Vec3d[]{body.head, body.chest, body.pelvis, body.hand[0], body.hand[1],
                    body.foot[0], body.foot[1]}) {
                any |= seen(mc, pen.eye, part, pen.cache);
            }
            if (any) skeleton(pen, body, m.value("style"), color);
        }
    }

    private static void skeleton(Pen pen, Body b, int style, int color) {
        if (style == 1) {
            // Неон: человечек из палочек с круглой головой
            circle(pen, b.head, b.right, b.up, 0.2 * b.k, 0.2 * b.k, color, 5f);
            joint(pen, b.neck, b.pelvis, color);
            joint(pen, b.shoulder[0], b.shoulder[1], color);
            joint(pen, b.hip[0], b.hip[1], color);
            for (int i = 0; i < 2; i++) {
                joint(pen, b.shoulder[i], b.elbow[i], color);
                joint(pen, b.elbow[i], b.hand[i], color);
                joint(pen, b.hip[i], b.knee[i], color);
                joint(pen, b.knee[i], b.foot[i], color);
            }
            return;
        }
        // череп с глазами и челюстью
        circle(pen, b.head, b.right, b.up, 0.19 * b.k, 0.2 * b.k, color, 3f);
        circle(pen, b.head, b.forward, b.up, 0.19 * b.k, 0.2 * b.k, color, 2f);
        for (int side = -1; side <= 1; side += 2) {
            Vec3d eye = b.head.add(b.forward.multiply(0.18 * b.k)).add(b.right.multiply(side * 0.07 * b.k));
            circle(pen, eye, b.right, b.up, 0.045 * b.k, 0.045 * b.k, color, 2f);
        }
        Vec3d chin = b.head.add(0, -0.22 * b.k, 0).add(b.forward.multiply(0.12 * b.k));
        for (int side = -1; side <= 1; side += 2) {
            pen.bone(b.head.add(0, -0.09 * b.k, 0).add(b.right.multiply(side * 0.15 * b.k)), chin, color, 2f);
        }
        pen.bone(b.neck, b.chest, color, 3f);
        pen.bone(b.chest, b.pelvis, color, 3f);
        // рёбра: пять дуг от позвоночника вперёд
        for (int rib = 0; rib < 5; rib++) {
            Vec3d spine = b.neck.lerp(b.pelvis, 0.12 + rib * 0.11);
            double wide = (0.20 - Math.abs(rib - 1.5) * 0.018) * b.k;
            for (int side = -1; side <= 1; side += 2) {
                Vec3d previous = spine;
                for (int step = 1; step <= 5; step++) {
                    double a = Math.PI * step / 6;
                    Vec3d next = spine.add(b.right.multiply(side * Math.sin(a) * wide))
                            .add(b.forward.multiply((1 - Math.cos(a)) * 0.07 * b.k))
                            .add(0, -step * 0.012 * b.k, 0);
                    pen.line(previous, next, Draw.alpha(color, 235), 2f);
                    previous = next;
                }
            }
        }
        pen.bone(b.shoulder[0], b.neck, color, 2.5f);
        pen.bone(b.neck, b.shoulder[1], color, 2.5f);
        // таз
        Vec3d tail = b.pelvis.add(0, -0.09 * b.k, 0);
        for (int i = 0; i < 2; i++) {
            Vec3d wing = b.pelvis.lerp(b.hip[i], 1.35).add(0, 0.08 * b.k, 0);
            pen.bone(b.pelvis, wing, color, 2.5f);
            pen.bone(wing, b.hip[i], color, 2.5f);
            pen.bone(b.hip[i], tail, color, 2.5f);
            pen.bone(b.shoulder[i], b.elbow[i], color, 3f);
            pen.bone(b.elbow[i], b.hand[i], color, 2.5f);
            pen.bone(b.hip[i], b.knee[i], color, 3.5f);
            pen.bone(b.knee[i], b.foot[i], color, 3f);
            for (Vec3d joint : new Vec3d[]{b.shoulder[i], b.elbow[i], b.hand[i], b.hip[i], b.knee[i], b.foot[i]}) {
                pen.dot(joint, Draw.alpha(0xFFFFFF, 220), 5f);
            }
        }
        if (style == 2) {
            // Голограмма: рамка вокруг тела и бегущая полоса
            double scan = (System.currentTimeMillis() % 1600) / 1600.0 * 1.9;
            frame(pen, b, 0, Draw.alpha(color, 150));
            frame(pen, b, 1.9, Draw.alpha(color, 150));
            frame(pen, b, scan, Draw.alpha(color, 255));
            for (int f = -1; f <= 1; f += 2) {
                for (int r = -1; r <= 1; r += 2) {
                    pen.line(b.at(f * 0.25, 0.05, r * 0.45), b.at(f * 0.25, 1.9, r * 0.45),
                            Draw.alpha(color, 90), 1.5f);
                }
            }
        }
    }

    private static void frame(Pen pen, Body b, double y, int color) {
        double h = Math.max(0.05, y);
        Vec3d p = b.at(0.25, h, 0.45), q = b.at(0.25, h, -0.45), r = b.at(-0.25, h, -0.45), s = b.at(-0.25, h, 0.45);
        pen.line(p, q, color, 2f);
        pen.line(q, r, color, 2f);
        pen.line(r, s, color, 2f);
        pen.line(s, p, color, 2f);
    }

    private static void joint(Pen pen, Vec3d a, Vec3d b, int color) {
        pen.line(a, b, Draw.alpha(color, 110), 10f);
        pen.line(a, b, 0xFFFFFFFF, 3.5f);
        pen.dot(a, 0xFFFFFFFF, 8f);
        pen.dot(b, 0xFFFFFFFF, 8f);
    }

    private static void circle(Pen pen, Vec3d c, Vec3d u, Vec3d v, double ru, double rv, int color, float width) {
        Vec3d previous = c.add(u.multiply(ru));
        for (int i = 1; i <= 16; i++) {
            double a = Math.PI * 2 * i / 16;
            Vec3d next = c.add(u.multiply(Math.cos(a) * ru)).add(v.multiply(Math.sin(a) * rv));
            pen.line(previous, next, Draw.alpha(color, 90), width * 2.2f);
            pen.line(previous, next, Draw.alpha(0xFFFFFF, 220), width);
            previous = next;
        }
    }

    // ───── Glass ─────

    /** Стеклянный брусок вдоль части тела */
    private static void pane(Vec3d a, Vec3d b, Vec3d right, double wide, double deep, int color, int alpha) {
        Vec3d axis = b.subtract(a).normalize();
        Vec3d front = right.crossProduct(axis).normalize();
        Vec3d[] p = new Vec3d[8];
        for (int i = 0; i < 8; i++) {
            Vec3d end = i < 4 ? a : b;
            double r = (i % 4 == 0 || i % 4 == 3) ? -wide : wide;
            double f = i % 4 < 2 ? -deep : deep;
            p[i] = end.add(right.multiply(r)).add(front.multiply(f));
        }
        int[][] faces = {{0, 1, 2, 3}, {4, 5, 6, 7}, {0, 1, 5, 4}, {1, 2, 6, 5}, {2, 3, 7, 6}, {3, 0, 4, 7}};
        for (int[] face : faces) {
            WorldFx.quad(p[face[0]], p[face[1]], p[face[2]], p[face[3]], Draw.alpha(color, alpha));
        }
        int edge = Draw.alpha(0xFFFFFF, 170);
        for (int i = 0; i < 4; i++) {
            WorldFx.line(p[i], p[(i + 1) % 4], edge, 1.6f);
            WorldFx.line(p[i + 4], p[(i + 1) % 4 + 4], edge, 1.6f);
            WorldFx.line(p[i], p[i + 4], edge, 1.6f);
        }
    }

    private static void glass(ClientPlayerEntity player, float tickDelta) {
        if (player.isInvisible() || player.isSleeping() || player.isGliding() || player.isSwimming()) return;
        Config.Module m = Config.Module.GLASS;
        int color = Config.tint(m.value("color"));
        int alpha = m.value("alpha") * 255 / 200;
        Body b = new Body(player, tickDelta);
        pane(b.head.add(0, -0.25, 0), b.head.add(0, 0.28, 0), b.right, 0.27, 0.27, color, alpha);
        pane(b.neck.add(0, -0.02, 0), b.pelvis.add(0, -0.06, 0), b.right, 0.25, 0.14, color, alpha);
        for (int i = 0; i < 2; i++) {
            int side = i == 0 ? -1 : 1;
            Vec3d shift = b.right.multiply(side * 0.065);
            pane(b.shoulder[i].add(shift).add(0, 0.06, 0), b.hand[i].add(shift).add(0, -0.04, 0),
                    b.right, 0.125, 0.135, color, alpha);
            pane(b.hip[i], b.foot[i].add(0, 0.01, 0), b.right, 0.122, 0.135, color, alpha);
        }
    }

    // ───── Cyberspace ─────

    private static Vec3d dome(Vec3d center, double radius, double around, double rise) {
        return center.add(Math.cos(around) * Math.cos(rise) * radius, Math.sin(rise) * radius,
                Math.sin(around) * Math.cos(rise) * radius);
    }

    private static void cyberspace(MinecraftClient mc, float tickDelta) {
        Config.Module m = Config.Module.CYBER;
        int color = Config.tint(m.value("color"));
        Vec3d center = mc.player.getLerpedPos(tickDelta);
        double radius = 40;
        if (m.flag("dome")) {
            int shade = Draw.alpha(color, 105);
            for (int k = 0; k < 28; k++) {
                double around = Math.PI * 2 * k / 28;
                for (int i = 0; i < 10; i++) {
                    WorldFx.line(dome(center, radius, around, -0.2 + i * 0.16),
                            dome(center, radius, around, -0.2 + (i + 1) * 0.16), shade, 2f);
                }
            }
            for (int ring = 0; ring < 7; ring++) {
                double rise = ring * 0.2;
                for (int i = 0; i < 56; i++) {
                    WorldFx.line(dome(center, radius, Math.PI * 2 * i / 56, rise),
                            dome(center, radius, Math.PI * 2 * (i + 1) / 56, rise), shade, 2f);
                }
            }
        }
        if (m.flag("comets")) {
            double time = System.currentTimeMillis() % 10_000_000 / 1000.0;
            for (int k = 0; k < 16; k++) {
                double speed = (0.07 + (k * 37 % 11) * 0.012) * (k % 3 == 0 ? -1 : 1);
                double start = k * 2.399;
                double rise = 0.18 + (k * 53 % 17) * 0.045;
                double far = 24 + (k * 29 % 13);
                Vec3d previous = dome(center, far, start + time * speed, rise);
                GizmoDrawing.point(previous, Draw.alpha(color, 90), 20f);
                GizmoDrawing.point(previous, 0xFFFFFFFF, 8f);
                for (int i = 1; i <= 10; i++) {
                    Vec3d next = dome(center, far, start + (time - i * 0.2) * speed, rise);
                    WorldFx.line(previous, next, Draw.alpha(color, 240 - i * 22), 4f - i * 0.3f);
                    previous = next;
                }
            }
        }
        if (m.flag("ground")) {
            for (Vec3d cell : grid) {
                double far = Math.hypot(cell.x - center.x, cell.z - center.z);
                int a = (int) Math.max(0, 150 - far * 13);
                if (a > 8) square(cell, 0.012, Draw.alpha(color, a), 1.5f);
            }
        }
    }

    // ───── Shockwave ─────

    private static void renderShocks(long now) {
        shocks.removeIf(s -> now - s.start() > 1100);
        for (Shock shock : shocks) {
            double t = (now - shock.start()) / 1100.0;
            double front = t * (shock.radius() + 1);
            int color = Config.tint(Config.Module.SHOCKWAVE.value("color"));
            for (Vec3d cell : shock.cells()) {
                double gap = front - Math.hypot(cell.x - shock.center().x, cell.z - shock.center().z);
                if (gap < 0 || gap > 1.8) continue;
                double power = Math.sin(Math.PI * gap / 1.8) * (1 - t * 0.6);
                double lift = 0.02 + power * 0.22;
                square(cell, lift, Draw.alpha(color, (int) (255 * power)), 3f);
                Vec3d top = cell.add(0, lift, 0);
                WorldFx.quad(top.add(-0.5, 0, -0.5), top.add(0.5, 0, -0.5), top.add(0.5, 0, 0.5),
                        top.add(-0.5, 0, 0.5), Draw.alpha(color, (int) (70 * power)));
            }
        }
    }

    // ───── Hit Splash ─────

    private static void renderSplashes(long now) {
        splashes.removeIf(s -> now - s.start() > 3000);
        Config.Module m = Config.Module.SPLASH;
        int color = Config.tint(m.value("color"));
        for (Splash s : splashes) {
            double age = (now - s.start()) / 3000.0;
            double grow = 1 - Math.pow(1 - Math.min(1, age * 9), 3);
            double fade = age < 0.55 ? 1 : (1 - age) / 0.45;
            double size = grow * m.value("size") / 100.0;
            int n = s.spikes().length;
            for (int i = 0; i < n; i++) {
                double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n;
                Vec3d p = orbitFlat(s.pos(), a, s.spikes()[i] * size);
                Vec3d q = orbitFlat(s.pos(), b, s.spikes()[(i + 1) % n] * size);
                WorldFx.quad(s.pos(), p, q, q, Draw.alpha(color, (int) (150 * fade)));
                WorldFx.line(p, q, Draw.alpha(color, (int) (230 * fade)), 2f);
                // светлая середина
                Vec3d mid = s.pos().add(0, 0.004, 0);
                WorldFx.quad(mid, orbitFlat(mid, a, 0.22 * size), orbitFlat(mid, b, 0.22 * size),
                        orbitFlat(mid, b, 0.22 * size), Draw.alpha(0xFFFFFF, (int) (150 * fade)));
                if (i % 4 == 0) {
                    Vec3d drop = orbitFlat(s.pos(), a + 0.07, s.spikes()[i] * size * 1.3 + 0.12 * size);
                    double r = 0.05 * size;
                    WorldFx.quad(drop.add(-r, 0, 0), drop.add(0, 0, r), drop.add(r, 0, 0), drop.add(0, 0, -r),
                            Draw.alpha(color, (int) (220 * fade)));
                }
            }
        }
    }

    private static Vec3d orbitFlat(Vec3d center, double angle, double radius) {
        return center.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
    }

    // ───── Afterglow ─────

    private static void renderGlows(long now) {
        glows.removeIf(g -> now - g.start() > 2600);
        int color = Config.tint(Config.Module.AFTERGLOW.value("color"));
        for (Glow g : glows) {
            double t = (now - g.start()) / 2600.0;
            for (int i = 0; i < g.points().length; i++) {
                double sway = Math.sin(t * 7 + i) * 0.18 * t;
                Vec3d p = g.points()[i].add(sway, t * t * 1.4 * g.speeds()[i] + t * 0.6, Math.cos(t * 6 + i) * 0.18 * t);
                float fade = (float) (1 - t);
                GizmoDrawing.point(p, Draw.alpha(color, (int) (110 * fade)), 18f * fade + 3);
                GizmoDrawing.point(p, Draw.alpha(0xFFFFFF, (int) (245 * fade)), 7f * fade + 1);
            }
        }
    }

    // ───── Totem effect ─────

    private static void renderTotems(long now, float tickDelta) {
        totems.removeIf(t -> now - t.start > 2600);
        int style = Config.Module.TOTEMFX.value("style");
        for (Totem totem : totems) {
            if (!totem.entity.isRemoved()) {
                if (totem.entity.isInvisible()) continue;
                totem.pos = totem.entity.getLerpedPos(tickDelta);
                if (totem.entity instanceof LivingEntity living) totem.yaw = living.bodyYaw;
            }
            double t = (now - totem.start) / 2600.0;
            double appear = Math.min(1, t * 5);
            double fade = t < 0.65 ? 1 : (1 - t) / 0.35;
            double yaw = Math.toRadians(totem.yaw);
            Vec3d forward = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
            Vec3d right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
            Vec3d back = totem.pos.add(forward.multiply(-0.22)).add(0, 1.3 + t * 0.35, 0);
            Vec3d feet = totem.pos.add(0, 0.05, 0);
            double flap = 18 + 28 * Math.sin(t * 22);
            if (style == 0) {
                // Крылья феникса: три слоя пламени и искры
                WorldFx.wingPair(back, forward, right, 0, 2.1 * appear, flap, 0xFFFF3B00, fade);
                WorldFx.wingPair(back.add(forward.multiply(0.02)), forward, right, 0, 1.55 * appear, flap + 6,
                        0xFFFF8A00, fade);
                WorldFx.wingPair(back.add(forward.multiply(0.04)), forward, right, 0, 1.0 * appear, flap + 12,
                        0xFFFFD23D, fade);
                sparks(feet, t, fade, 0xFFFF8A00);
                WorldFx.flatRing(feet, 0.4 + t * 2.4, Draw.alpha(0xFF6A00, (int) (255 * fade)), 4f);
            } else if (style == 1) {
                WorldFx.wingPair(back, forward, right, 1, 1.9 * appear, flap * 0.7, 0xFFF4F6FF, fade);
                Vec3d halo = totem.pos.add(0, 2.2 + t * 0.35, 0);
                WorldFx.flatRing(halo, 0.34 * appear, Draw.alpha(0xFFE27A, (int) (255 * fade)), 6f);
                sparks(feet, t, fade, 0xFFFFF2B0);
            } else if (style == 2) {
                for (int g = 0; g < 5; g++) {
                    for (int i = 0; i < 14; i++) {
                        double u = Math.max(0, t - i * 0.012);
                        double a = u * 14 + g * Math.PI * 2 / 5;
                        Vec3d p = totem.pos.add(Math.cos(a) * (0.6 + u), 0.2 + u * 2.8, Math.sin(a) * (0.6 + u));
                        int alpha = (int) ((220 - i * 14) * fade);
                        GizmoDrawing.point(p, Draw.alpha(0x7CF5E0, alpha / 2), 19f - i);
                        GizmoDrawing.point(p, Draw.alpha(0xE8FFFB, alpha), Math.max(1f, 9f - i * 0.6f));
                    }
                }
            } else {
                bolt(totem, now, t, fade);
                WorldFx.flatRing(feet, 0.3 + t * 3, Draw.alpha(Config.accent(), (int) (255 * fade)), 4f);
                WorldFx.flatRing(feet, 0.1 + t * 1.8, Draw.alpha(0xFFFFFF, (int) (200 * fade)), 2f);
            }
        }
    }

    private static void sparks(Vec3d feet, double t, double fade, int color) {
        for (int i = 0; i < 40; i++) {
            double a = i * 2.399;
            double radius = 0.3 + (i % 7) * 0.12 + t * 0.5;
            double y = (i % 11) * 0.12 + t * (1.2 + (i % 5) * 0.35);
            Vec3d p = feet.add(Math.cos(a + t * 3) * radius, y, Math.sin(a + t * 3) * radius);
            GizmoDrawing.point(p, Draw.alpha(color, (int) (230 * fade)), 4f + i % 4);
        }
    }

    private static void bolt(Totem totem, long now, double t, double fade) {
        if (t > 0.55) return;
        // молния меняет форму несколько раз в секунду
        long shape = (now - totem.start) / 90;
        Vec3d previous = totem.pos.add(0, 9, 0);
        for (int i = 1; i <= 14; i++) {
            double wobble = i == 14 ? 0 : 0.55;
            double dx = Math.sin(shape * 12.9 + i * 78.2) * wobble;
            double dz = Math.cos(shape * 4.7 + i * 39.4) * wobble;
            Vec3d next = totem.pos.add(dx, 9 - i * 9 / 14.0, dz);
            WorldFx.line(previous, next, Draw.alpha(Config.accent(), (int) (130 * fade)), 12f);
            WorldFx.line(previous, next, Draw.alpha(0xFFFFFF, (int) (255 * fade)), 4f);
            previous = next;
        }
    }
}
