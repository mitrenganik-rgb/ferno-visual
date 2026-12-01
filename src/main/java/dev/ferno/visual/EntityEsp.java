package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/**
 * Entity ESP: рамки только на тех, до кого есть прямой взгляд. Невидимых не показывает,
 * линии не проходят сквозь стены, на FunTime функция выключена
 */
public final class EntityEsp {
    private static final int LIMIT = 24;

    public static void render(MinecraftClient mc, float tickDelta) {
        Config.Module m = Config.Module.ENTITYESP;
        double range = m.value("range");
        Vec3d eye = mc.player.getCameraPosVec(tickDelta);
        int drawn = 0;
        for (Entity entity : mc.world.getEntities()) {
            if (drawn >= LIMIT) break;
            if (entity == mc.player || entity.isInvisible() || entity.isRemoved()) continue;
            if (entity.getId() == Pets.ID || entity.squaredDistanceTo(mc.player) > range * range) continue;
            boolean player = entity instanceof PlayerEntity;
            boolean item = entity instanceof ItemEntity;
            boolean mob = !player && entity instanceof LivingEntity && !(entity instanceof ArmorStandEntity);
            if (!(player && m.flag("players") || mob && m.flag("mobs") || item && m.flag("items"))) continue;
            if (!mc.player.canSee(entity)) continue;
            drawn++;
            int color = player && Friends.is(entity.getName().getString()) ? Friends.GREEN
                    : Config.tint(m.value("color"));
            color = Draw.alpha(color, 235);
            Vec3d base = entity.getLerpedPos(tickDelta);
            double half = entity.getWidth() / 2 + 0.08, height = entity.getHeight() + 0.12;
            switch (m.value("style")) {
                case 1 -> box(base, half, height, color);
                case 2 -> {
                    WorldFx.flatRing(base.add(0, 0.05, 0), half + 0.15, color, 3.5f);
                    WorldFx.flatRing(base.add(0, 0.05, 0), half + 0.28, Draw.alpha(color, 90), 2f);
                }
                default -> corners(eye, base, half + 0.1, height, color);
            }
        }
    }

    /** Четыре уголка, всегда повёрнутые к тебе */
    private static void corners(Vec3d eye, Vec3d base, double half, double height, int color) {
        double dx = base.x - eye.x, dz = base.z - eye.z;
        double length = Math.max(0.001, Math.sqrt(dx * dx + dz * dz));
        Vec3d side = new Vec3d(-dz / length * half, 0, dx / length * half);
        double leg = Math.min(0.3, height * 0.22);
        for (int s = -1; s <= 1; s += 2) {
            for (int top = 0; top <= 1; top++) {
                Vec3d corner = base.add(side.x * s, top * height, side.z * s);
                WorldFx.line(corner, corner.add(0, top == 0 ? leg : -leg, 0), color, 3f);
                WorldFx.line(corner, corner.add(-side.x * s * 0.4, 0, -side.z * s * 0.4), color, 3f);
            }
        }
    }

    private static void box(Vec3d base, double half, double height, int color) {
        Vec3d[] low = {base.add(-half, 0, -half), base.add(half, 0, -half), base.add(half, 0, half),
                base.add(-half, 0, half)};
        for (int i = 0; i < 4; i++) {
            Vec3d a = low[i], b = low[(i + 1) % 4];
            WorldFx.line(a, b, color, 2f);
            WorldFx.line(a.add(0, height, 0), b.add(0, height, 0), color, 2f);
            WorldFx.line(a, a.add(0, height, 0), color, 2f);
            WorldFx.quad(a, b, b.add(0, height, 0), a.add(0, height, 0), Draw.alpha(color, 26));
        }
    }
}
