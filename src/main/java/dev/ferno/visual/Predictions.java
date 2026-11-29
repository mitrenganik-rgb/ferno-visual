package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ChargedProjectilesComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.debug.gizmo.GizmoDrawing;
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

/** Линия полёта и круг там, куда предмет упадёт на блок */
public final class Predictions {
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
        // начало линии чуть сдвигаем в сторону руки, чтобы её было видно
        double yaw = Math.toRadians(player.getYaw(tickDelta));
        Vec3d side = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3d hand = side.multiply(0.18).add(0, -0.08, 0);

        trace(mc, player, tickDelta, look.multiply(speed), gravity, arrow, hand, color, width);
        // «Тройной выстрел»: две боковые стрелы летят под углом 10 градусов
        if (stack.isOf(Items.CROSSBOW)) {
            ChargedProjectilesComponent loaded = stack.get(DataComponentTypes.CHARGED_PROJECTILES);
            if (loaded != null && loaded.getProjectiles().size() >= 3) {
                double angle = Math.toRadians(10);
                for (int turn = -1; turn <= 1; turn += 2) {
                    Vec3d turned = look.multiply(Math.cos(angle)).add(side.multiply(turn * Math.sin(angle)));
                    trace(mc, player, tickDelta, turned.multiply(speed), gravity, arrow, hand, color, width);
                }
            }
        }
    }

    /** Один полёт: считаем путь, рисуем линию и отметку в конце */
    private static void trace(MinecraftClient mc, ClientPlayerEntity player, float tickDelta, Vec3d velocity,
                              double gravity, boolean arrow, Vec3d hand, int color, float width) {
        Vec3d pos = player.getCameraPosVec(tickDelta).add(0, -0.1, 0);

        // сначала считаем весь путь: если на нём игрок, красной становится вся линия
        List<Vec3d> path = new ArrayList<>();
        path.add(pos.add(hand));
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
            path.add(point.add(hand.multiply(Math.max(0, 1 - (step + 1) / 8.0))));
            pos = next;
            if (arrow) velocity = velocity.multiply(0.99).add(0, -gravity, 0);
        }

        if (victim != null) color = 0xFFFF2828;
        // первый кусок у брошенных предметов проходит прямо перед глазами, его пропускаем
        for (int i = arrow || path.size() < 3 ? 1 : 2; i < path.size(); i++) {
            WorldFx.line(path.get(i - 1), path.get(i), color, width);
        }
        if (victim != null) {
            Vec3d feet = victim.getLerpedPos(tickDelta);
            WorldFx.flatRing(feet.add(0, 0.05, 0), 0.65, color, width + 1);
            WorldFx.flatRing(feet.add(0, victim.getHeight() + 0.1, 0), 0.45, color, width);
            GizmoDrawing.point(end, color, 11f);
        } else if (wall != null) {
            landing(end, wall.getSide(), color, width);
        }
        int zone = FtZones.landingRadius(player.getMainHandStack());
        if (zone > 0 && end != null) FtZones.circle(end.add(0, 0.05, 0), zone, 0xFF6FD6FF);
    }

    private static void landing(Vec3d point, Direction side, int color, float width) {
        Vec3d u, v, normal;
        if (side == Direction.UP || side == Direction.DOWN) {
            u = new Vec3d(1, 0, 0);
            v = new Vec3d(0, 0, 1);
            normal = new Vec3d(0, side == Direction.UP ? 1 : -1, 0);
        } else if (side == Direction.NORTH || side == Direction.SOUTH) {
            u = new Vec3d(1, 0, 0);
            v = new Vec3d(0, 1, 0);
            normal = new Vec3d(0, 0, side == Direction.SOUTH ? 1 : -1);
        } else {
            u = new Vec3d(0, 0, 1);
            v = new Vec3d(0, 1, 0);
            normal = new Vec3d(side == Direction.EAST ? 1 : -1, 0, 0);
        }
        Vec3d center = point.add(normal.multiply(0.03));
        WorldFx.ring(center, u, v, 0.32, color, width + 1);
        WorldFx.ring(center, u, v, 0.12, color, width);
    }
}
