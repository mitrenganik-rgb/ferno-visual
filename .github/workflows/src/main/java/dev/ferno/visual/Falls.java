package dev.ferno.visual;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Куда ты упадёшь и сколько здоровья отнимет */
public final class Falls {
    public enum Kind { SAFE, WATER, HURT, DEAD }

    /** point: место приземления; distance: сколько блоков падать всего; damage: урон в очках здоровья */
    public record Fall(Vec3d point, double distance, int damage, Kind kind) {
        public int color() {
            return kind == Kind.DEAD ? 0xFFFF3B3B : kind == Kind.HURT ? 0xFFFFA526 : 0xFF3DFF72;
        }
    }

    private static Fall current;

    public static Fall current() {
        return Config.Module.FALL.active() ? current : null;
    }

    public static void tick(MinecraftClient mc) {
        current = null;
        ClientPlayerEntity p = mc.player;
        if (!Config.Module.FALL.active() || p == null || mc.world == null || p.isOnGround() || p.isCreative()
                || p.isSpectator() || p.getAbilities().flying || p.isGliding() || p.isTouchingWater()
                || p.isClimbing() || p.hasVehicle() || p.hasStatusEffect(StatusEffects.SLOW_FALLING)
                || p.hasStatusEffect(StatusEffects.LEVITATION)) {
            return;
        }
        current = predict(mc, p);
    }

    private static Fall predict(MinecraftClient mc, ClientPlayerEntity p) {
        Vec3d pos = new Vec3d(p.getX(), p.getY(), p.getZ());
        Vec3d velocity = p.getVelocity();
        double fallen = p.fallDistance;
        // центр и четыре угла ног: приземлиться можно и краем
        double[][] feet = {{0, 0}, {0.29, 0.29}, {-0.29, 0.29}, {0.29, -0.29}, {-0.29, -0.29}};
        for (int step = 0; step < 160; step++) {
            if (velocity.y > 0) fallen = 0;
            Vec3d next = pos.add(velocity);
            BlockHitResult best = null;
            double bestY = -1e9;
            boolean wall = false;
            for (double[] offset : feet) {
                BlockHitResult hit = mc.world.raycast(new RaycastContext(pos.add(offset[0], 0.01, offset[1]),
                        next.add(offset[0], 0, offset[1]), RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.ANY, p));
                if (hit.getType() == HitResult.Type.MISS) continue;
                boolean water = mc.world.getFluidState(hit.getBlockPos()).isIn(FluidTags.WATER);
                if (hit.getSide() != Direction.UP && !water) {
                    if (offset[0] == 0) wall = true;
                } else if (hit.getPos().y > bestY) {
                    bestY = hit.getPos().y;
                    best = hit;
                }
            }
            if (best != null && velocity.y <= 0) {
                double total = fallen + Math.max(0, pos.y - bestY);
                if (total < 3) return null; // обычные прыжки не показываем
                Vec3d point = new Vec3d(pos.x, bestY, pos.z);
                if (mc.world.getFluidState(best.getBlockPos()).isIn(FluidTags.WATER)) {
                    return new Fall(point, total, 0, Kind.WATER);
                }
                int damage = damage(p, total, softness(mc.world.getBlockState(best.getBlockPos())));
                Kind kind = damage <= 0 ? Kind.SAFE
                        : damage >= p.getHealth() + p.getAbsorptionAmount() ? Kind.DEAD : Kind.HURT;
                return new Fall(point, total, damage, kind);
            }
            if (velocity.y < 0) fallen += -velocity.y;
            if (wall) next = new Vec3d(pos.x, next.y, pos.z);
            pos = next;
            velocity = new Vec3d(wall ? 0 : velocity.x * 0.91, (velocity.y - 0.08) * 0.98,
                    wall ? 0 : velocity.z * 0.91);
        }
        return null;
    }

    /** Во сколько раз блок смягчает удар */
    private static double softness(BlockState state) {
        if (state.isOf(Blocks.SLIME_BLOCK) || state.isOf(Blocks.COBWEB) || state.isOf(Blocks.POWDER_SNOW)) return 0;
        if (state.isOf(Blocks.HAY_BLOCK) || state.isOf(Blocks.HONEY_BLOCK)) return 0.2;
        return 1;
    }

    private static int damage(ClientPlayerEntity p, double distance, double softness) {
        double safe = p.getAttributeValue(EntityAttributes.SAFE_FALL_DISTANCE);
        double multiplier = p.getAttributeValue(EntityAttributes.FALL_DAMAGE_MULTIPLIER);
        double damage = Math.floor((distance + 1e-6 - safe) * softness * multiplier);
        if (damage <= 0) return 0;
        var resistance = p.getStatusEffect(StatusEffects.RESISTANCE);
        if (resistance != null) damage *= Math.max(0, 1 - 0.2 * (resistance.getAmplifier() + 1));
        int protection = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            for (var entry : p.getEquippedStack(slot).getEnchantments().getEnchantmentEntries()) {
                if (entry.getKey().matchesKey(Enchantments.FEATHER_FALLING)) protection += 3 * entry.getIntValue();
                if (entry.getKey().matchesKey(Enchantments.PROTECTION)) protection += entry.getIntValue();
            }
        }
        return (int) Math.ceil(damage * (1 - Math.min(20, protection) / 25.0) - 1e-6);
    }

    /** Круг на месте приземления */
    public static void render() {
        Fall fall = current();
        if (fall == null || !Config.Module.FALL.flag("circle")) return;
        int color = fall.color();
        double pulse = 1 + 0.06 * Math.sin(System.currentTimeMillis() / 130.0);
        Vec3d center = fall.point().add(0, 0.04, 0);
        WorldFx.flatRing(center, 0.75 * pulse, color, 5);
        WorldFx.flatRing(center, 0.55, Draw.alpha(color, 140), 3);
        WorldFx.flatRing(center, 0.15, color, 4);
    }
}
