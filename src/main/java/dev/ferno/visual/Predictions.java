package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Примерная траектория полёта: рисуется частицами только у тебя на экране */
public final class Predictions {
    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity player = mc.player;
        if (player == null || mc.world == null || mc.currentScreen != null || player.age % 3 != 0) return;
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

        Vec3d pos = player.getEyePos().add(0, -0.1, 0);
        Vec3d velocity = player.getRotationVec(1.0f).multiply(speed);
        DustParticleEffect dust = new DustParticleEffect(Config.accent() & 0xFFFFFF, 0.55f);

        for (int step = 0; step < 80; step++) {
            // у брошенных предметов скорость меняется до шага, у стрел после
            if (!arrow) velocity = velocity.add(0, -gravity, 0).multiply(0.99);
            Vec3d next = pos.add(velocity);
            HitResult hit = mc.world.raycast(new RaycastContext(pos, next,
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
            if (hit.getType() != HitResult.Type.MISS) {
                Vec3d end = hit.getPos();
                for (int i = 0; i < 8; i++) {
                    double angle = Math.PI * 2 * i / 8;
                    mc.world.addParticleClient(dust, end.x + Math.cos(angle) * 0.35, end.y + 0.08,
                            end.z + Math.sin(angle) * 0.35, 0, 0, 0);
                }
                return;
            }
            if (step > 1) mc.world.addParticleClient(dust, next.x, next.y, next.z, 0, 0, 0);
            pos = next;
            if (arrow) velocity = velocity.multiply(0.99).add(0, -gravity, 0);
        }
    }
}
