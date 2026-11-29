package dev.ferno.visual;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.Heightmap;
import net.minecraft.world.LightType;
import net.minecraft.world.debug.gizmo.GizmoDrawing;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Своя погода. Дождь, снег, снежный покров и молнии мод рисует сам, поэтому они видны
 * в любом биоме. Блоки в мире не меняются
 */
public final class Weather {
    private static final int RADIUS = 16, SIZE = RADIUS * 2 + 1;
    private static final int DROPS = 420, FLAKES = 520;
    private static final double BOX = 26, TALL = 18;
    /** Случайные, но постоянные числа для каждой капли и снежинки: x, z, высота, скорость */
    private static final float[][] SEEDS = new float[Math.max(DROPS, FLAKES)][4];

    static {
        Random random = new Random(7);
        for (float[] seed : SEEDS) for (int i = 0; i < 4; i++) seed[i] = random.nextFloat();
    }

    // на какой высоте в каждом столбике вокруг тебя первый свободный воздух
    private static final int[] roof = new int[SIZE * SIZE];
    private static int originX, originZ;
    private static long scanned;
    private static Object scannedWorld;

    /** Прямоугольник снежного покрова: от x1 до x2 вдоль x, шириной в один блок по z */
    private record Snow(int x1, int x2, int z, double y, int light) {
    }

    private static final List<Snow> cover = new ArrayList<>();

    private static long nextBolt, boltStart;
    private static Vec3d[] bolt;
    private static int ticks;

    private static boolean on() {
        Config.Module m = Config.Module.WEATHER;
        return m.active() && m.value("type") != 0;
    }

    /** Брызги, звук дождя и гром */
    public static void tick(MinecraftClient mc) {
        if (!on() || mc.player == null || mc.world == null) return;
        int type = Config.Module.WEATHER.value("type");
        if (type == 3) return;
        ticks++;
        ClientPlayerEntity p = mc.player;
        scan(mc.world, p);
        Random random = new Random(System.nanoTime());
        for (int i = 0; i < 14; i++) {
            double x = p.getX() + random.nextDouble() * 20 - 10;
            double z = p.getZ() + random.nextDouble() * 20 - 10;
            double y = roofAt(x, z);
            if (Math.abs(y - p.getY()) < 10) {
                mc.world.addParticleClient(ParticleTypes.RAIN, x, y + 0.05, z, 0, 0, 0);
            }
        }
        // под крышей дождь слышно тише
        if (ticks % 18 == 0) {
            boolean outside = p.getY() + 1.6 >= roofAt(p.getX(), p.getZ());
            mc.world.playSoundClient(SoundEvents.WEATHER_RAIN, SoundCategory.WEATHER, outside ? 0.45f : 0.15f,
                    outside ? 1f : 0.7f);
        }
        long now = System.currentTimeMillis();
        if (type == 2 && now > nextBolt) {
            nextBolt = now + 5000 + random.nextInt(9000);
            bolt = lightning(p, random);
            boltStart = now;
            mc.world.playSoundClient(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.WEATHER, 0.8f,
                    0.8f + random.nextFloat() * 0.3f);
        }
    }

    private static Vec3d[] lightning(ClientPlayerEntity p, Random random) {
        double angle = random.nextDouble() * Math.PI * 2, far = 28 + random.nextDouble() * 20;
        double x = p.getX() + Math.cos(angle) * far, z = p.getZ() + Math.sin(angle) * far;
        Vec3d[] points = new Vec3d[10];
        for (int i = 0; i < points.length; i++) {
            double part = i / (points.length - 1.0);
            points[i] = new Vec3d(x + (random.nextDouble() - 0.5) * 3, p.getY() + 40 * (1 - part),
                    z + (random.nextDouble() - 0.5) * 3);
        }
        return points;
    }

    private static void scan(ClientWorld world, ClientPlayerEntity p) {
        long now = System.currentTimeMillis();
        int x0 = MathHelper.floor(p.getX()) - RADIUS, z0 = MathHelper.floor(p.getZ()) - RADIUS;
        if (world == scannedWorld && x0 == originX && z0 == originZ && now - scanned < 600) return;
        scannedWorld = world;
        scanned = now;
        originX = x0;
        originZ = z0;
        for (int dz = 0; dz < SIZE; dz++) {
            for (int dx = 0; dx < SIZE; dx++) {
                roof[dz * SIZE + dx] = world.getTopY(Heightmap.Type.MOTION_BLOCKING, x0 + dx, z0 + dz);
            }
        }
        cover.clear();
        if (Config.Module.WEATHER.value("type") == 3 && Config.Module.WEATHER.flag("ground")) {
            buildCover(world, p);
        }
    }

    /** Соседние клетки на одной высоте склеиваем в полоски, чтобы рисовать меньше */
    private static void buildCover(ClientWorld world, ClientPlayerEntity p) {
        long time = world.getTimeOfDay() % 24000;
        boolean night = time > 13000 && time < 23000;
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int dz = 0; dz < SIZE; dz++) {
            int start = 0;
            double runY = Double.NaN;
            int runLight = 0;
            for (int dx = 0; dx <= SIZE; dx++) {
                double y = Double.NaN;
                int light = 0;
                if (dx < SIZE && (dx - RADIUS) * (dx - RADIUS) + (dz - RADIUS) * (dz - RADIUS) <= RADIUS * RADIUS) {
                    int top = roof[dz * SIZE + dx];
                    if (Math.abs(top - p.getY()) < 24) {
                        pos.set(originX + dx, top - 1, originZ + dz);
                        BlockState state = world.getBlockState(pos);
                        // на воду и лаву снег не ложится
                        if (state.getFluidState().isEmpty()) {
                            VoxelShape shape = state.getCollisionShape(world, pos);
                            if (!shape.isEmpty()) y = top - 1 + shape.getMax(Direction.Axis.Y);
                        }
                        pos.setY(top);
                        int sky = world.getLightLevel(LightType.SKY, pos);
                        if (night) sky /= 3;
                        int bright = Math.max(sky, world.getLightLevel(LightType.BLOCK, pos));
                        light = Math.min(3, bright / 4);
                    }
                }
                boolean same = y == runY && light == runLight;
                if (!same) {
                    if (!Double.isNaN(runY)) {
                        cover.add(new Snow(originX + start, originX + dx, originZ + dz, runY + 0.025, runLight));
                    }
                    start = dx;
                    runY = y;
                    runLight = light;
                }
            }
        }
    }

    private static double roofAt(double x, double z) {
        int dx = MathHelper.floor(x) - originX, dz = MathHelper.floor(z) - originZ;
        return dx < 0 || dz < 0 || dx >= SIZE || dz >= SIZE ? Double.MAX_VALUE : roof[dz * SIZE + dx];
    }

    /** Точка в повторяющемся коробе вокруг камеры. Короб привязан к миру, а не к тебе */
    private static double wrap(double fixed, double center, double size) {
        double from = center - size / 2;
        return from + (((fixed - from) % size) + size) % size;
    }

    public static void render(MinecraftClient mc, float tickDelta) {
        if (!on() || mc.player == null || mc.world == null) return;
        scan(mc.world, mc.player);
        Vec3d eye = mc.player.getCameraPosVec(tickDelta);
        double time = System.currentTimeMillis() % 3_600_000L / 1000.0;
        int amount = Config.Module.WEATHER.value("amount");
        if (Config.Module.WEATHER.value("type") == 3) {
            if (Config.Module.WEATHER.flag("ground")) drawCover();
            snow(eye, time, FLAKES * amount / 100);
        } else {
            rain(eye, time, DROPS * amount / 100);
            drawBolt();
        }
    }

    private static void rain(Vec3d eye, double time, int count) {
        for (int i = 0; i < count; i++) {
            float[] s = SEEDS[i];
            double x = wrap(s[0] * BOX, eye.x, BOX), z = wrap(s[1] * BOX, eye.z, BOX);
            double y = wrap(s[2] * TALL - time * (13 + 5 * s[3]), eye.y + 3, TALL);
            double floor = roofAt(x, z);
            if (y <= floor) continue;
            double length = 0.45 + 0.35 * s[3];
            // самые близкие капли делаем прозрачнее, чтобы не лезли в глаза
            double near = Math.min(1, ((x - eye.x) * (x - eye.x) + (z - eye.z) * (z - eye.z)) / 6);
            WorldFx.line(new Vec3d(x, Math.max(floor, y), z), new Vec3d(x + 0.04, y + length, z),
                    Draw.alpha(0x9FC4FF, (int) (60 + 120 * near)), 1.6f);
        }
    }

    private static void snow(Vec3d eye, double time, int count) {
        for (int i = 0; i < count; i++) {
            float[] s = SEEDS[i];
            double sway = Math.sin(time * (0.7 + s[3]) + s[2] * 40) * 0.35;
            double x = wrap(s[0] * BOX + sway, eye.x, BOX);
            double z = wrap(s[1] * BOX + Math.cos(time * 0.8 + s[0] * 30) * 0.3, eye.z, BOX);
            double y = wrap(s[2] * TALL - time * (0.9 + 0.8 * s[3]), eye.y + 3, TALL);
            if (y <= roofAt(x, z)) continue;
            Vec3d at = new Vec3d(x, y, z);
            double distance = Math.sqrt(at.squaredDistanceTo(eye));
            if (distance < 0.7) continue;
            float size = (float) Math.max(2, Math.min(9, 22 / distance)) * (0.7f + 0.6f * s[3]);
            GizmoDrawing.point(at, 0xE6FFFFFF, size);
        }
    }

    private static void drawCover() {
        int[] shades = {0x7D8594, 0xA9B2C2, 0xD3DCEA, 0xF4F8FF};
        for (Snow s : cover) {
            WorldFx.quad(new Vec3d(s.x1(), s.y(), s.z()), new Vec3d(s.x1(), s.y(), s.z() + 1),
                    new Vec3d(s.x2(), s.y(), s.z() + 1), new Vec3d(s.x2(), s.y(), s.z()),
                    Draw.alpha(shades[s.light()], 238));
        }
    }

    private static void drawBolt() {
        long passed = System.currentTimeMillis() - boltStart;
        if (Config.Module.WEATHER.value("type") != 2 || bolt == null || passed > 320) return;
        int alpha = (int) (255 * (1 - passed / 320.0));
        for (int i = 1; i < bolt.length; i++) {
            WorldFx.line(bolt[i - 1], bolt[i], Draw.alpha(0x8FB8FF, alpha / 2), 11f);
            WorldFx.line(bolt[i - 1], bolt[i], Draw.alpha(0xFFFFFF, alpha), 4f);
        }
    }
}
