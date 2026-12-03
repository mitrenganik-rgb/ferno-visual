package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Graffiti: баллончик краски. Держишь кнопку и рисуешь на стенах, полу и потолке. Краска есть
 * только в твоей игре, сервер её не видит. Кнопка в настройках стирает всё нарисованное
 */
public final class Graffiti {
    public static final String[] NAMES = {"Красный", "Оранжевый", "Жёлтый", "Зелёный", "Бирюзовый", "Голубой",
            "Синий", "Фиолетовый", "Розовый", "Белый", "Серый", "Чёрный"};
    private static final int[] COLORS = {0xFFE5262B, 0xFFFF8A1F, 0xFFFFD83A, 0xFF3CD65A, 0xFF22D3B8, 0xFF38B6FF,
            0xFF3B5BFF, 0xFF9B4DFF, 0xFFFF5FB4, 0xFFFFFFFF, 0xFF8A8F99, 0xFF15151A};
    private static final int MAX_DOTS = 2600;
    private static final double REACH = 6;

    /** Капля краски: центр, в какую сторону смотрит стена, цвет и половина размера */
    private record Dot(double x, double y, double z, Direction face, int color, float half, int order) {}

    private static final List<Dot> dots = new ArrayList<>();
    private static final Random random = new Random();
    private static ClientWorld world;
    private static boolean nextWasDown;
    private static long paintedAt;
    private static int counter;

    public static void clear() {
        dots.clear();
    }

    public static boolean painting() {
        return System.currentTimeMillis() - paintedAt < 120;
    }

    private static int color() {
        return COLORS[Math.max(0, Math.min(COLORS.length - 1, Config.Module.GRAFFITI.value("color")))];
    }

    public static void tick(MinecraftClient mc) {
        if (mc.world != world) {
            world = mc.world;
            dots.clear();
        }
        Config.Module m = Config.Module.GRAFFITI;
        if (!m.active() || mc.player == null || mc.world == null) return;
        boolean next = Keys.down(m.value("next")) && mc.currentScreen == null;
        if (next && !nextWasDown) m.get("color").value = (m.value("color") + 1) % COLORS.length;
        nextWasDown = next;
        if (mc.currentScreen != null || mc.isPaused() || !Keys.down(m.value("draw"))) return;

        Vec3d eye = mc.player.getCameraPosVec(1f);
        Vec3d end = eye.add(mc.player.getRotationVecClient().multiply(REACH));
        BlockHitResult hit = mc.world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE, mc.player));
        if (hit.getType() != HitResult.Type.BLOCK) return;
        paintedAt = System.currentTimeMillis();
        float size = m.value("size") / 100f;
        Vec3d at = hit.getPos();
        Direction face = hit.getSide();
        int color = color();
        // облачко из мелких капель: в середине гуще, к краям реже
        for (int i = 0; i < 7; i++) {
            double radius = 0.16 * size * Math.sqrt(random.nextDouble());
            double angle = random.nextDouble() * Math.PI * 2;
            double[] u = axisU(face), v = axisV(face);
            double dx = Math.cos(angle) * radius, dy = Math.sin(angle) * radius;
            float half = (0.028f + random.nextFloat() * 0.03f) * (0.6f + size * 0.6f);
            add(new Dot(at.x + u[0] * dx + v[0] * dy, at.y + u[1] * dx + v[1] * dy, at.z + u[2] * dx + v[2] * dy,
                    face, color, half, counter++));
        }
    }

    private static void add(Dot dot) {
        if (dots.size() >= MAX_DOTS) dots.remove(0);
        dots.add(dot);
    }

    private static double[] axisU(Direction face) {
        return face.getAxis() == Direction.Axis.X ? new double[]{0, 1, 0} : new double[]{1, 0, 0};
    }

    private static double[] axisV(Direction face) {
        return face.getAxis() == Direction.Axis.Y ? new double[]{0, 0, 1}
                : face.getAxis() == Direction.Axis.X ? new double[]{0, 0, 1} : new double[]{0, 1, 0};
    }

    public static void render(MinecraftClient mc) {
        if (!Config.Module.GRAFFITI.active() || dots.isEmpty() || mc.player == null) return;
        Vec3d eye = mc.player.getCameraPosVec(1f);
        for (Dot d : dots) {
            double dx = d.x - eye.x, dy = d.y - eye.y, dz = d.z - eye.z;
            if (dx * dx + dy * dy + dz * dz > 56 * 56) continue;
            double[] u = axisU(d.face), v = axisV(d.face);
            // чуть над стеной; поздние капли выше ранних, чтобы не мигали
            double lift = 0.004 + (d.order % 4000) * 0.0000012;
            double nx = d.face.getOffsetX() * lift, ny = d.face.getOffsetY() * lift, nz = d.face.getOffsetZ() * lift;
            double h = d.half;
            Vec3d a = new Vec3d(d.x + nx - u[0] * h - v[0] * h, d.y + ny - u[1] * h - v[1] * h, d.z + nz - u[2] * h - v[2] * h);
            Vec3d b = new Vec3d(d.x + nx + u[0] * h - v[0] * h, d.y + ny + u[1] * h - v[1] * h, d.z + nz + u[2] * h - v[2] * h);
            Vec3d c = new Vec3d(d.x + nx + u[0] * h + v[0] * h, d.y + ny + u[1] * h + v[1] * h, d.z + nz + u[2] * h + v[2] * h);
            Vec3d e = new Vec3d(d.x + nx - u[0] * h + v[0] * h, d.y + ny - u[1] * h + v[1] * h, d.z + nz - u[2] * h + v[2] * h);
            WorldFx.quad(a, b, c, e, d.color);
        }
    }

    /** Баллончик в руке и палитра справа. Рисуется поверх экрана */
    public static void hud(DrawContext c, int width, int height) {
        Config.Module m = Config.Module.GRAFFITI;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!m.active() || !m.flag("hud") || mc.player == null) return;
        int current = m.value("color");
        int color = COLORS[Math.max(0, Math.min(COLORS.length - 1, current))];
        long now = System.currentTimeMillis();
        boolean spray = painting();

        // палитра
        int px = width - 22, py = height / 2 - COLORS.length * 7;
        Draw.round(c, px - 6, py - 6, 24, COLORS.length * 14 + 10, 8, 0x90101016);
        for (int i = 0; i < COLORS.length; i++) {
            int y = py + i * 14;
            if (i == current) {
                Draw.round(c, px - 8, y - 2, 16, 14, 4, 0xFFFFFFFF);
                Draw.round(c, px - 7, y - 1, 14, 12, 3, COLORS[i]);
            } else {
                Draw.round(c, px - 4, y, 10, 10, 3, COLORS[i]);
            }
        }
        Draw.text(c, NAMES[current], px - 12 - Draw.width(NAMES[current]), py + current * 14 + 1, 0xFFFFFFFF);

        // баллончик справа внизу, тряска во время рисования
        float shake = spray ? (float) Math.sin(now / 18.0) * 0.03f : (float) Math.sin(now / 700.0) * 0.012f;
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(width - 74, height - 28);
        c.getMatrices().rotate(-0.28f + shake);
        c.getMatrices().scale(1.5f, 1.5f);
        Draw.round(c, -12, -44, 24, 54, 7, 0xFFB9C0CC);
        c.fill(-12, -30, 12, -8, color);
        c.fill(-12, -30, 12, -29, 0x55000000);
        c.fill(-12, -9, 12, -8, 0x55000000);
        c.fill(-9, -42, -6, 8, 0x66FFFFFF);
        Draw.round(c, -10, -52, 20, 12, 5, 0xFF8E95A3);
        Draw.round(c, -6, -60, 12, 10, 3, color);
        c.fill(-2, -64, 2, -60, 0xFF22222A);
        c.getMatrices().popMatrix();

        if (spray) {
            // облачко краски у сопла
            for (int i = 0; i < 14; i++) {
                float t = ((now / 4 + i * 37) % 100) / 100f;
                int sx = (int) (width - 92 - t * 46 + Math.sin(i * 7.3 + now / 90.0) * 6);
                int sy = (int) (height - 130 - t * 18 + Math.cos(i * 5.1) * 8);
                int d = 3 + (int) (t * 7);
                Draw.circle(c, sx, sy, d, Draw.alpha(color, (int) (190 * (1 - t))));
            }
        }
    }
}
