package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import java.util.Locale;

/**
 * FT Helper: где подействует предмет FunTime, который ты держишь. Точные размеры сервер
 * не публикует там, где мы смогли найти, поэтому каждый размер настраивается ползунком
 */
public final class FtZones {
    /** Часть названия предмета, настройка с размером и цвет зоны */
    private record Kind(String name, String setting, int color) {
    }

    private static final Kind[] KINDS = {
            new Kind("трапка", "trap", 0xFFFF4A4A),
            new Kind("пласт", "plast", 0xFFD9A441),
            new Kind("дезориентац", "disor", 0xFFB45CFF),
            new Kind("явная пыль", "dust", 0xFFFFE45C),
            new Kind("божья аура", "aura", 0xFFFFF1A8),
            new Kind("снежок заморозк", "snow", 0xFF6FD6FF),
            new Kind("огненный смерч", "tornado", 0xFFFF8A1F)};

    private static Kind kind(ItemStack stack) {
        if (stack.isEmpty() || !Config.Module.FTHELPER.active() || !Config.Module.FTHELPER.flag("ring")) {
            return null;
        }
        String name = stack.getName().getString().toLowerCase(Locale.ROOT).replace('-', ' ');
        for (Kind kind : KINDS) if (name.contains(kind.name())) return kind;
        return null;
    }

    /** Радиус вокруг точки падения для снежка-заморозки, иначе 0 */
    public static int landingRadius(ItemStack stack) {
        Kind kind = kind(stack);
        return kind != null && kind.setting().equals("snow") ? Config.Module.FTHELPER.value("snow") : 0;
    }

    public static void render(ItemStack stack, Vec3d feet) {
        Kind kind = kind(stack);
        if (kind == null) return;
        // у снежка зона там, куда он прилетит: её рисуют Predictions
        if (kind.setting().equals("snow") && Config.Module.PREDICT.active()) return;
        if (kind.setting().equals("plast")) {
            plate(feet, kind.color());
            return;
        }
        int size = Config.Module.FTHELPER.value(kind.setting());
        if (kind.setting().equals("trap")) cube(feet, size, kind.color());
        else circle(feet.add(0, 0.08, 0), size, kind.color());
    }

    public static void circle(Vec3d center, double radius, int color) {
        WorldFx.flatRing(center, radius, Draw.alpha(color, 235), 3.5f);
        WorldFx.flatRing(center, radius - 0.18, Draw.alpha(color, 90), 2f);
        // невысокая светящаяся стенка по краю, чтобы зону было видно на неровной земле
        for (int step = 0; step < 3; step++) {
            for (int i = 0; i < 40; i++) {
                double a = Math.PI * 2 * i / 40, b = Math.PI * 2 * (i + 1) / 40;
                Vec3d from = center.add(Math.cos(a) * radius, step * 0.3, Math.sin(a) * radius);
                Vec3d to = center.add(Math.cos(b) * radius, step * 0.3, Math.sin(b) * radius);
                WorldFx.quad(from, to, to.add(0, 0.3, 0), from.add(0, 0.3, 0), Draw.alpha(color, 48 - step * 15));
            }
        }
    }

    /** Пласт: плита по клеткам. Смотришь прямо - стена перед тобой, вверх или вниз - она лежит */
    private static void plate(Vec3d feet, int color) {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player == null) return;
        Config.Module m = Config.Module.FTHELPER;
        grid(PlateShape.box(feet.x, feet.y, feet.z, player.getYaw(), player.getPitch(), m.value("plastw"),
                m.value("plasth"), m.value("plastt"), m.value("plastd")), color);
    }

    /** Коробка по клеткам: прозрачные грани, яркие края и сетка блоков */
    private static void grid(int[] b, int color) {
        int fill = Draw.alpha(color, 38);
        for (int axis = 0; axis < 3; axis++) {
            int u = (axis + 1) % 3, v = (axis + 2) % 3;
            for (int side : new int[]{b[axis], b[axis + 3]}) {
                WorldFx.quad(point(axis, side, b[u], b[v]), point(axis, side, b[u + 3], b[v]),
                        point(axis, side, b[u + 3], b[v + 3]), point(axis, side, b[u], b[v + 3]), fill);
                for (int i = b[u]; i <= b[u + 3]; i++) {
                    boolean edge = i == b[u] || i == b[u + 3];
                    WorldFx.line(point(axis, side, i, b[v]), point(axis, side, i, b[v + 3]),
                            Draw.alpha(color, edge ? 240 : 80), edge ? 3.5f : 1.2f);
                }
                for (int i = b[v]; i <= b[v + 3]; i++) {
                    boolean edge = i == b[v] || i == b[v + 3];
                    WorldFx.line(point(axis, side, b[u], i), point(axis, side, b[u + 3], i),
                            Draw.alpha(color, edge ? 240 : 80), edge ? 3.5f : 1.2f);
                }
            }
        }
    }

    private static Vec3d point(int axis, double along, double u, double v) {
        double[] p = new double[3];
        p[axis] = along;
        p[(axis + 1) % 3] = u;
        p[(axis + 2) % 3] = v;
        return new Vec3d(p[0], p[1], p[2]);
    }

    /** Куб по клеткам мира: так видно, какие блоки займёт трапка */
    private static void cube(Vec3d feet, int side, int color) {
        double x0 = MathHelper.floor(feet.x) - (side - 1) / 2, z0 = MathHelper.floor(feet.z) - (side - 1) / 2;
        double y0 = MathHelper.floor(feet.y + 0.01) - 1;
        double x1 = x0 + side, y1 = y0 + side, z1 = z0 + side;
        int strong = Draw.alpha(color, 240), thin = Draw.alpha(color, 85);
        for (int i = 0; i <= side; i++) {
            float width = i == 0 || i == side ? 3.5f : 1.2f;
            int shade = i == 0 || i == side ? strong : thin;
            // сетка пола
            line(x0 + i, y0 + 1.03, z0, x0 + i, y0 + 1.03, z1, shade, width);
            line(x0, y0 + 1.03, z0 + i, x1, y0 + 1.03, z0 + i, shade, width);
        }
        for (double x : new double[]{x0, x1}) {
            for (double z : new double[]{z0, z1}) line(x, y0, z, x, y1, z, strong, 3.5f);
            line(x, y0, z0, x, y0, z1, strong, 3.5f);
            line(x, y1, z0, x, y1, z1, strong, 3.5f);
        }
        for (double z : new double[]{z0, z1}) {
            line(x0, y0, z, x1, y0, z, strong, 3.5f);
            line(x0, y1, z, x1, y1, z, strong, 3.5f);
        }
    }

    private static void line(double x1, double y1, double z1, double x2, double y2, double z2, int color,
                             float width) {
        WorldFx.line(new Vec3d(x1, y1, z1), new Vec3d(x2, y2, z2), color, width);
    }
}
