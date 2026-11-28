package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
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
        Vec3d pos = player.getCameraPosVec(tickDelta).add(0, -0.1, 0);
        Vec3d velocity = look.multiply(speed);
        // начало линии чуть сдвигаем в сторону руки, чтобы её было видно
        double yaw = Math.toRadians(player.getYaw(tickDelta));
        Vec3d hand = new Vec3d(-Math.cos(yaw) * 0.18, -0.08, -Math.sin(yaw) * 0.18);
        Vec3d drawn = pos.add(hand);

        for (int step = 0; step < 100; step++) {
            // у брошенных предметов скорость меняется до шага, у стрел после
            if (!arrow) velocity = velocity.add(0, -gravity, 0).multiply(0.99);
            Vec3d next = pos.add(velocity);
            BlockHitResult hit = mc.world.raycast(new RaycastContext(pos, next,
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
            boolean landed = hit.getType() != HitResult.Type.MISS;
            Vec3d end = landed ? hit.getPos() : next;
            Vec3d shown = end.add(hand.multiply(Math.max(0, 1 - (step + 1) / 8.0)));
            if (step > 0 || arrow) WorldFx.line(drawn, shown, color, width);
            drawn = shown;
            if (landed) {
                landing(end, hit.getSide(), color, width);
                return;
            }
            pos = next;
            if (arrow) velocity = velocity.multiply(0.99).add(0, -gravity, 0);
        }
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
