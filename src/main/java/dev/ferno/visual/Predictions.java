package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ChargedProjectilesComponent;
import net.minecraft.entity.player.PlayerEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Линия полёта и отметка там, куда предмет прилетит */
public final class Predictions {
    /** На таком расстоянии от глаз начинается линия */
    private static final double START = 1.4;

    public static void render(MinecraftClient mc, float tickDelta) {
        ClientPlayerEntity player = mc.player;
        if (player == null || mc.world == null) return;
        ItemStack stack = player.getMainHandStack();
        double speed, gravity;
        boolean arrow = false;

        if (stack.isOf(Items.ENDER_PEARL) || stack.isOf(Items.SNOWBALL) || stack.isOf(Items.EGG)) {
            speed = 1.5;
            gravity = 0.03;
        } else if (stack.isOf(Items.BOW) && player.isUsingItem()) {
            double pull = player.getItemUseTime() / 20.0;
            double power = Math.min(1.0, (pull * pull + pull * 2) / 3);
            if (power < 0.1) return;
            speed = power * 3;
            gravity = 0.05;
            arrow = true;
        } else if (stack.isOf(Items.CROSSBOW) && CrossbowItem.isCharged(stack)) {
            speed = 3.15;
            gravity = 0.05;
            arrow = true;
        } else if (stack.isOf(Items.TRIDENT) && player.isUsingItem()) {
            speed = 2.5;
            gravity = 0.05;
            arrow = true;
        } else {
            return;
        }

        int color = Draw.alpha(Config.tint(Config.Module.PREDICT.value("color")), 255);
        float width = Config.Module.PREDICT.value("width");
        Vec3d look = player.getRotationVec(tickDelta);
        double yaw = Math.toRadians(player.getYaw(tickDelta));
        // все линии начинаются в одной точке прямо по прицелу, то есть в середине экрана
        Vec3d center = player.getCameraPosVec(tickDelta).add(look.multiply(START));
        Vec3d side = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));

        trace(mc, player, tickDelta, look.multiply(speed), gravity, arrow, center, color, width);
        // «Тройной выстрел»: две боковые стрелы летят под углом 10 градусов
        if (stack.isOf(Items.CROSSBOW)) {
            ChargedProjectilesComponent loaded = stack.get(DataComponentTypes.CHARGED_PROJECTILES);
            if (loaded != null && loaded.getProjectiles().size() >= 3) {
                double angle = Math.toRadians(10);
                for (int turn = -1; turn <= 1; turn += 2) {
                    Vec3d turned = look.multiply(Math.cos(angle)).add(side.multiply(turn * Math.sin(angle)));
                    trace(mc, player, tickDelta, turned.multiply(speed), gravity, arrow, center, color, width);
                }
            }
        }
    }

    /** Один полёт: считаем путь, рисуем линию и отметку в конце */
    private static void trace(MinecraftClient mc, ClientPlayerEntity player, float tickDelta, Vec3d velocity,
                              double gravity, boolean arrow, Vec3d center, int color, float width) {
        Vec3d pos = player.getCameraPosVec(tickDelta).add(0, -0.1, 0);

        // сначала считаем весь путь: если на нём игрок, красной становится вся линия
        List<Vec3d> path = new ArrayList<>();
        Vec3d eye = player.getCameraPosVec(tickDelta);
        path.add(center);
        // подсветка игрока это уже подсказка в PvP, поэтому на FunTime её нет
        boolean aim = Config.Module.PREDICT.flag("players") && !Config.onFuntime();
        PlayerEntity victim = null;
        BlockHitResult wall = null;
        Vec3d end = null;

        for (int step = 0; step < 100 && end == null; step++) {
            // у брошенных предметов скорость меняется до шага, у стрел после
            if (!arrow) velocity = velocity.add(0, -gravity, 0).multiply(0.99);
            Vec3d next = pos.add(velocity);
            BlockHitResult hit = mc.world.raycast(new RaycastContext(pos, next,
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
            boolean landed = hit.getType() != HitResult.Type.MISS;
            Vec3d reach = landed ? hit.getPos() : next;
            if (landed) {
                end = reach;
                wall = hit;
            }
            if (aim) {
                // игрок ближе стены: линия заканчивается на нём
                double best = pos.squaredDistanceTo(reach);
                for (PlayerEntity other : mc.world.getPlayers()) {
                    if (other == player || !other.isAlive() || other.isSpectator() || other.isInvisible()) continue;
                    Optional<Vec3d> point = other.getBoundingBox().expand(0.3).raycast(pos, reach);
                    if (point.isPresent() && pos.squaredDistanceTo(point.get()) <= best) {
                        best = pos.squaredDistanceTo(point.get());
                        victim = other;
                        end = point.get();
                        wall = null;
                    }
                }
            }
            Vec3d point = end != null ? end : next;
            if (end != null || point.distanceTo(eye) > START + 0.8) path.add(point);
            pos = next;
            if (arrow) velocity = velocity.multiply(0.99).add(0, -gravity, 0);
        }

        // летит предмет чуть ниже глаз: вблизи поднимаем линию к прицелу и плавно отпускаем,
        // чтобы к концу она без излома пришла точно туда, куда он прилетит
        for (int i = 1; i < path.size() - 1; i++) {
            Vec3d point = path.get(i);
            double lift = 0.1 * Math.max(0, 1 - point.distanceTo(eye) / 12) * (1 - i / (double) (path.size() - 1));
            path.set(i, point.add(0, lift, 0));
        }

        if (victim != null) color = 0xFFFF2828;
        Vec3d normal = null;
        if (victim != null) normal = eye.subtract(end).normalize(); // отметка повёрнута к тебе
        else if (wall != null) normal = face(wall.getSide());       // отметка лежит на блоке

        double radius = 0;
        if (normal != null) {
            // чем дальше, тем крупнее, чтобы на экране отметка оставалась заметной
            double far = end.distanceTo(eye);
            radius = victim != null ? Math.max(0.11, Math.min(0.85, far * 0.031))
                    : Math.max(0.12, Math.min(0.5, far * 0.022));
        }
        CircleArt.Sink out = JumpCircles.sink(Vec3d.ZERO);
        // в упор линию не рисуем: она бы пошла назад
        if (end == null || end.distanceTo(eye) > START + 0.3) {
            double[][] points = new double[path.size()][];
            for (int i = 0; i < points.length; i++) points[i] = array(path.get(i));
            PredictArt.line(out, points, array(eye), victim != null ? radius * 0.97 : radius * 0.15, color & 0xFFFFFF, width);
        }
        if (normal != null) {
            Vec3d u = Math.abs(normal.y) > 0.99 ? new Vec3d(1, 0, 0)
                    : new Vec3d(-normal.z, 0, normal.x).normalize();
            Vec3d v = u.crossProduct(normal).normalize();
            Vec3d spot = end.add(normal.multiply(0.03));
            PredictArt.marker(out, array(spot), array(u), array(v), radius, color & 0xFFFFFF,
                    System.currentTimeMillis() % 100_000 / 1000.0, victim != null);
        }
        int zone = FtZones.landingRadius(player.getMainHandStack());
        if (zone > 0 && end != null) FtZones.circle(end.add(0, 0.05, 0), zone, 0xFF6FD6FF);
    }

    /** Куда смотрит грань блока */
    private static Vec3d face(Direction side) {
        return switch (side) {
            case UP -> new Vec3d(0, 1, 0);
            case DOWN -> new Vec3d(0, -1, 0);
            case NORTH -> new Vec3d(0, 0, -1);
            case SOUTH -> new Vec3d(0, 0, 1);
            case EAST -> new Vec3d(1, 0, 0);
            case WEST -> new Vec3d(-1, 0, 0);
        };
    }

    private static double[] array(Vec3d v) {
        return new double[]{v.x, v.y, v.z};
    }
}
