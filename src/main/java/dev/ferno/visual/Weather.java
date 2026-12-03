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
    private static final int RADIUS = 22, SIZE = RADIUS * 2 + 1;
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

    /** Прямоугольник покрова (снег или мокрый пол) от x1 до x2 и от z1 до z2 */
    private record Snow(int x1, int x2, int z1, int z2, double y, int light, boolean puddle) {
    }

    private static final List<Snow> cover = new ArrayList<>();
    /** Высота верха блока в каждом столбике, NaN если класть нечего */
    private static final double[] surface = new double[SIZE * SIZE];
    /** Светящиеся блоки рядом: их отражения видны на мокром полу */
    private static final List<Vec3d> lights = new ArrayList<>();
    private static String coverKind = "";

    private static long nextBolt, boltStart;
    private static Vec3d[] bolt;
    private static int ticks;

    private static boolean on() {
        Config.Module m = Config.Module.WEATHER;
        return m.active() && (m.value("type") != 0 || m.flag("glass"));
    }

    /** Брызги, звук дождя и гром */
    public static void tick(MinecraftClient mc) {
        if (!on() || mc.player == null || mc.world == null) return;
        int type = Config.Module.WEATHER.value("type");
        if (type == 3) {
            flurry(mc);
            return;
        }
        if (type == 0) return;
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
        int x0 = Math.floorDiv(MathHelper.floor(p.getX()), 4) * 4 + 2 - RADIUS;
        int z0 = Math.floorDiv(MathHelper.floor(p.getZ()), 4) * 4 + 2 - RADIUS;
        String kind = snowGround() ? "snow" : wet() ? "wet" : "";
        if (world == scannedWorld && x0 == originX && z0 == originZ && now - scanned < 1500
                && kind.equals(coverKind)) {
            return;
        }
        coverKind = kind;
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
        lights.clear();
        if (!kind.isEmpty()) buildCover(world, p, kind.equals("wet"));
        if (kind.equals("wet")) findLights(world, p);
    }

    private static boolean snowGround() {
        return Config.Module.WEATHER.value("type") == 3 && Config.Module.WEATHER.flag("ground");
    }

    /** Под снегом мокрого пола не видно, поэтому рисуем что-то одно */
    private static boolean wet() {
        return Config.Module.WEATHER.flag("glass") && !snowGround();
    }

    private static void findLights(ClientWorld world, ClientPlayerEntity p) {
        BlockPos.Mutable pos = new BlockPos.Mutable();
        int px = MathHelper.floor(p.getX()), py = MathHelper.floor(p.getY()), pz = MathHelper.floor(p.getZ());
        // от ближних к дальним, чтобы при лимите остались ближние
        for (int ring = 0; ring <= 11 && lights.size() < 20; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                    for (int dy = -1; dy <= 6 && lights.size() < 20; dy++) {
                        pos.set(px + dx, py + dy, pz + dz);
                        if (world.getBlockState(pos).getLuminance() >= 10) {
                            lights.add(new Vec3d(px + dx + 0.5, py + dy + 0.5, pz + dz + 0.5));
                        }
                    }
                }
            }
        }
    }

    /** Лужи стоят на одних и тех же местах: пятна по несколько блоков */
    private static boolean puddle(int x, int z) {
        double n = Math.sin(x * 0.41 + z * 0.17) + Math.sin(z * 0.53 - x * 0.23) + Math.sin((x + z) * 0.29 + 1.7);
        return n > 0.55;
    }

    /** Соседние клетки на одной высоте склеиваем в полоски, чтобы рисовать меньше */
    private static void buildCover(ClientWorld world, ClientPlayerEntity p, boolean wet) {
        long time = world.getTimeOfDay() % 24000;
        boolean night = time > 13000 && time < 23000;
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int dz = 0; dz < SIZE; dz++) {
            int start = 0;
            double runY = Double.NaN;
            int runLight = 0;
            boolean runPuddle = false;
            for (int dx = 0; dx <= SIZE; dx++) {
                double y = Double.NaN;
                int light = 0;
                boolean pool = wet && puddle(originX + dx, originZ + dz);
                if (dx < SIZE && (dx - RADIUS) * (dx - RADIUS) + (dz - RADIUS) * (dz - RADIUS) <= RADIUS * RADIUS) {
                    // мокрый пол ищем рядом с тобой по высоте: тогда он есть и в доме, и в пещере
                    int top = wet ? floorTop(world, pos, originX + dx, originZ + dz, MathHelper.floor(p.getY()),
                            roof[dz * SIZE + dx]) : roof[dz * SIZE + dx];
                    if (Math.abs(top - p.getY()) < 24) {
                        pos.set(originX + dx, top - 1, originZ + dz);
                        BlockState state = world.getBlockState(pos);
                        // на воду и лаву снег не ложится
                        if (state.getFluidState().isEmpty()) {
                            VoxelShape shape = state.getCollisionShape(world, pos);
                            if (!shape.isEmpty()) {
                                double floor = FloorHeight.of(shape.getBoundingBoxes());
                                if (floor >= 0) y = top - 1 + floor;
                            }
                        }
                        pos.setY(top);
                        int sky = world.getLightLevel(LightType.SKY, pos);
                        if (night) sky /= 3;
                        int bright = Math.max(sky, world.getLightLevel(LightType.BLOCK, pos));
                        light = Math.min(3, bright / 4);
                    }
                }
                if (dx < SIZE) surface[dz * SIZE + dx] = y;
                // мокрые полоски короткие, чтобы блеск менялся с расстоянием плавно
                boolean same = y == runY && light == runLight && pool == runPuddle && !(wet && dx - start >= 3);
                if (!same) {
                    if (!Double.isNaN(runY)) {
                        add(new Snow(originX + start, originX + dx, originZ + dz, originZ + dz + 1,
                                runY + (wet ? 0.012 : 0.025), runLight, runPuddle), wet);
                    }
                    start = dx;
                    runY = y;
                    runLight = light;
                    runPuddle = pool;
                }
            }
        }
    }

    /** Высота первого воздуха над полом возле твоей высоты. Если рядом склон выше тебя, берём верх склона */
    private static int floorTop(ClientWorld world, BlockPos.Mutable pos, int x, int z, int feet, int roofTop) {
        boolean above = false;
        for (int y = feet + 2; y >= feet - 24; y--) {
            pos.set(x, y, z);
            boolean solid = !world.getBlockState(pos).getCollisionShape(world, pos).isEmpty();
            // пол это твёрдый блок, над которым пусто
            if (solid && above) return y + 1;
            above = !solid;
        }
        return roofTop;
    }

    /** Такую же полоску из соседнего ряда не добавляем, а растягиваем */
    private static void add(Snow next, boolean wet) {
        for (int i = cover.size() - 1; i >= 0 && i >= cover.size() - 48; i--) {
            Snow s = cover.get(i);
            if (s.z2() == next.z1() && s.x1() == next.x1() && s.x2() == next.x2() && s.y() == next.y()
                    && s.light() == next.light() && s.puddle() == next.puddle()
                    && !(wet && s.z2() - s.z1() >= 3)) {
                cover.set(i, new Snow(s.x1(), s.x2(), s.z1(), next.z2(), s.y(), s.light(), s.puddle()));
                return;
            }
        }
        cover.add(next);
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
        if (snowGround()) {
            drawCover();
            sparkles(eye, time);
        } else if (wet()) drawWet(mc.world, eye, time);
        if (Config.Module.WEATHER.value("type") == 3) {
            snow(eye, time, amount);
        } else if (Config.Module.WEATHER.value("type") != 0) {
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

    /**
     * Основной снегопад делают обычные частицы игры: она рисует их сотнями почти без нагрузки.
     * Появляются над головой вокруг тебя и только под открытым небом
     */
    private static void flurry(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        scan(mc.world, p);
        int count = Math.max(2, Config.Module.WEATHER.value("amount") / 7);
        for (int i = 0; i < count; i++) {
            double x = p.getX() + FLURRY.nextDouble() * 24 - 12, z = p.getZ() + FLURRY.nextDouble() * 24 - 12;
            double y = p.getY() + 2 + FLURRY.nextDouble() * 7;
            if (y <= roofAt(x, z)) continue;
            mc.world.addParticleClient(ParticleTypes.SNOWFLAKE, x, y, z, 0.015, -0.045, 0.008);
        }
    }

    private static final Random FLURRY = new Random();

    /** Немного красивых крупных снежинок рядом: шесть лучей, медленно крутятся */
    private static void snow(Vec3d eye, double time, int amount) {
        for (int i = 0; i < 24 * amount / 100 + 6; i++) {
            Vec3d at = flake(eye, time, i, 14);
            if (at == null) continue;
            double distance = Math.sqrt(at.squaredDistanceTo(eye));
            if (distance < 1.2 || distance > 7) continue;
            float[] s = SEEDS[i];
            double radius = 0.035 + 0.03 * s[3];
            double turn = time * (0.6 + s[2]) + i;
            double dx = eye.x - at.x, dz = eye.z - at.z, flat = Math.max(0.001, Math.sqrt(dx * dx + dz * dz));
            Vec3d side = new Vec3d(-dz / flat, 0, dx / flat);
            int color = Draw.alpha(0xF2F8FF, (int) (235 * Math.min(1, (7 - distance) / 2)));
            for (int ray = 0; ray < 3; ray++) {
                double a = turn + Math.PI * ray / 3;
                Vec3d arm = side.multiply(Math.cos(a) * radius).add(0, Math.sin(a) * radius, 0);
                WorldFx.line(at.subtract(arm), at.add(arm), color, 1.6f);
            }
        }
        // мягкие дальние хлопья
        for (int i = 40; i < 40 + 70 * amount / 100; i++) {
            Vec3d at = flake(eye, time, i, BOX);
            if (at == null) continue;
            double distance = Math.sqrt(at.squaredDistanceTo(eye));
            if (distance < 3) continue;
            GizmoDrawing.point(at, 0xB4FFFFFF, (float) Math.max(2, Math.min(5, 26 / distance)));
        }
    }

    private static Vec3d flake(Vec3d eye, double time, int i, double box) {
        float[] s = SEEDS[i];
        double sway = Math.sin(time * (0.7 + s[3]) + s[2] * 40) * 0.35;
        double x = wrap(s[0] * box + sway, eye.x, box);
        double z = wrap(s[1] * box + Math.cos(time * 0.8 + s[0] * 30) * 0.3, eye.z, box);
        double y = wrap(s[2] * TALL - time * (0.8 + 0.7 * s[3]), eye.y + 3, TALL);
        return y <= roofAt(x, z) ? null : new Vec3d(x, y, z);
    }

    /** Искорки на снегу */
    private static void sparkles(Vec3d eye, double time) {
        for (int i = 0; i < 28; i++) {
            float[] s = SEEDS[100 + i];
            double shine = Math.sin(time * (1.4 + s[3]) + s[2] * 50);
            if (shine < 0.6) continue;
            double x = wrap(s[0] * 18, eye.x, 18), z = wrap(s[1] * 18, eye.z, 18);
            double y = surfaceAt(x, z);
            if (Double.isNaN(y) || y >= eye.y) continue;
            GizmoDrawing.point(new Vec3d(x, y + 0.05, z), Draw.alpha(0xFFFFFF, (int) (600 * (shine - 0.6))), 3.5f);
        }
    }

    /** Снежный покров: мягкий белый с голубоватой тенью, ночью темнее */
    private static void drawCover() {
        int[] shades = {0x808BA6, 0xAFBCD6, 0xDCE6F7, 0xF7FAFF};
        for (Snow s : cover) {
            WorldFx.quad(new Vec3d(s.x1(), s.y(), s.z1()), new Vec3d(s.x1(), s.y(), s.z2()),
                    new Vec3d(s.x2(), s.y(), s.z2()), new Vec3d(s.x2(), s.y(), s.z1()),
                    Draw.alpha(shades[s.light()], 238));
        }
    }

    /**
     * Мокрый пол: прозрачная плёнка, в которой чем дальше, тем сильнее виден цвет неба,
     * как у стекла. Это имитация: настоящие отражения мира умеют только шейдеры
     */
    private static void drawWet(ClientWorld world, Vec3d eye, double time) {
        float gloss = Config.Module.WEATHER.value("gloss") / 100f;
        long hour = world.getTimeOfDay() % 24000;
        int sky = hour > 13000 && hour < 23000 ? 0x36447A : 0x9AA8E0;
        for (Snow s : cover) {
            double height = eye.y - s.y();
            if (height <= 0) continue;
            double dx = (s.x1() + s.x2()) / 2.0 - eye.x, dz = (s.z1() + s.z2()) / 2.0 - eye.z;
            double far = Math.sqrt(dx * dx + dz * dz);
            double flat = far / (far + height * 2.5);
            double shine = flat * flat * (s.puddle() ? 1 : 0.55);
            // по лужам медленно бежит блик
            if (s.puddle()) shine += 0.07 * Math.max(0, Math.sin(s.x1() * 0.7 + s.z1() * 0.45 + time * 1.3));
            int color = blend(0x101A30, sky, Math.min(1, shine * 1.4));
            double alpha = gloss * ((s.puddle() ? 85 : 45) + 130 * Math.min(1, shine));
            WorldFx.quad(new Vec3d(s.x1(), s.y(), s.z1()), new Vec3d(s.x1(), s.y(), s.z2()),
                    new Vec3d(s.x2(), s.y(), s.z2()), new Vec3d(s.x2(), s.y(), s.z1()),
                    Draw.alpha(color, (int) Math.min(215, alpha)));
        }
        for (Vec3d light : lights) streak(light, eye, time, gloss);
        int type = Config.Module.WEATHER.value("type");
        if (type == 1 || type == 2) ripples(eye, time);
    }

    private static int blend(int a, int b, double part) {
        int out = 0;
        for (int shift = 0; shift < 24; shift += 8) {
            int from = a >> shift & 255, to = b >> shift & 255;
            out |= (int) (from + (to - from) * part) << shift;
        }
        return out;
    }

    private static double surfaceAt(double x, double z) {
        int dx = MathHelper.floor(x) - originX, dz = MathHelper.floor(z) - originZ;
        return dx < 0 || dz < 0 || dx >= SIZE || dz >= SIZE ? Double.NaN : surface[dz * SIZE + dx];
    }

    /** Отражение лампы: вытянутое пятно там, где его было бы видно в ровном зеркале */
    private static void streak(Vec3d light, Vec3d eye, double time, float gloss) {
        double floor = surfaceAt(eye.x, eye.z);
        if (Double.isNaN(floor) || floor >= eye.y) return;
        double above = light.y - floor, mine = eye.y - floor;
        if (above <= 0) return;
        double part = mine / (mine + above);
        double x = eye.x + (light.x - eye.x) * part, z = eye.z + (light.z - eye.z) * part;
        double ax = light.x - eye.x, az = light.z - eye.z;
        double length = Math.sqrt(ax * ax + az * az);
        if (length < 0.3) return;
        ax /= length;
        az /= length;
        // кусочками: каждый лежит на своём блоке и чуть дрожит, как на воде
        for (int i = -5; i <= 5; i++) {
            double px = x + ax * i * 0.24, pz = z + az * i * 0.24;
            double y = surfaceAt(px, pz);
            if (Double.isNaN(y) || Math.abs(y - floor) > 0.6) continue;
            double fade = 1 - Math.abs(i) / 6.0;
            double wobble = Math.sin(time * 2.4 + i * 1.7 + light.x) * 0.05;
            double wide = 0.2 * fade + 0.04;
            Vec3d middle = new Vec3d(px - az * wobble, y + 0.02, pz + ax * wobble);
            Vec3d front = middle.add(ax * 0.1, 0, az * 0.1), back = middle.add(-ax * 0.1, 0, -az * 0.1);
            Vec3d one = middle.add(-az * wide, 0, ax * wide), two = middle.add(az * wide, 0, -ax * wide);
            WorldFx.quad(front, one, back, two, Draw.alpha(0xFFC477, (int) (170 * gloss * fade)));
        }
    }

    /** Круги от капель на мокром полу */
    private static void ripples(Vec3d eye, double time) {
        for (int i = 0; i < 26; i++) {
            float[] s = SEEDS[i];
            double life = time * (1.1 + s[3] * 0.6) + s[2];
            double age = life - Math.floor(life);
            double turn = Math.floor(life) * 0.618;
            double x = wrap((s[0] + turn) * 14, eye.x, 14), z = wrap((s[1] + turn * 1.37) * 14, eye.z, 14);
            double y = surfaceAt(x, z);
            if (Double.isNaN(y) || y >= eye.y) continue;
            double radius = 0.04 + age * 0.28;
            int color = Draw.alpha(0xD6E4FF, (int) (150 * (1 - age)));
            Vec3d previous = new Vec3d(x + radius, y + 0.025, z);
            for (int k = 1; k <= 10; k++) {
                double a = Math.PI * 2 * k / 10;
                Vec3d next = new Vec3d(x + Math.cos(a) * radius, y + 0.025, z + Math.sin(a) * radius);
                WorldFx.line(previous, next, color, 1.2f);
                previous = next;
            }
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
