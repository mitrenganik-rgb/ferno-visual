package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Питомец. Существует только в твоей игре; удары и клики проходят сквозь него */
public final class Pets {
    public static final int ID = -777002;
    public static final String[] NAMES = {"Заяц", "Лиса", "Кот", "Волк", "Лягушка", "Аксолотль", "Курица",
            "Броненосец", "Попугай", "Пчела", "Тихоня", "Котик на плече"};
    private static final int SHOULDER = 11;
    /** С этого номера питомцы летают */
    private static final int FLYING = 8;

    private static Entity pet;
    private static ClientWorld petWorld;
    private static int kind = -1;
    private static int steps;
    private static long fought;

    public static void fight() {
        fought = System.currentTimeMillis();
    }

    public static void forget() {
        pet = null;
    }

    private static void remove() {
        if (pet != null && petWorld != null) petWorld.removeEntity(pet.getId(), Entity.RemovalReason.DISCARDED);
        pet = null;
    }

    private static EntityType<?> type(int index) {
        return switch (index) {
            case 1 -> EntityType.FOX;
            case 2 -> EntityType.CAT;
            case 3 -> EntityType.WOLF;
            case 4 -> EntityType.FROG;
            case 5 -> EntityType.AXOLOTL;
            case 6 -> EntityType.CHICKEN;
            case 7 -> EntityType.ARMADILLO;
            case 8 -> EntityType.PARROT;
            case 9 -> EntityType.BEE;
            case 10 -> EntityType.ALLAY;
            case 11 -> EntityType.CAT;
            default -> EntityType.RABBIT;
        };
    }

    public static void tick(MinecraftClient mc) {
        Config.Module m = Config.Module.PATRIK;
        if (pet != null && petWorld != mc.world) pet = null;
        boolean hide = m.flag("combat") && System.currentTimeMillis() - fought < 8000;
        if (!m.active() || hide) {
            remove();
            return;
        }
        ClientPlayerEntity owner = mc.player;
        int wanted = m.value("kind");
        if (pet != null && (wanted != kind || pet.isRemoved())) remove();
        if (pet == null) {
            Entity created = type(wanted).create(mc.world, SpawnReason.LOAD);
            if (created == null) return;
            kind = wanted;
            petWorld = mc.world;
            pet = created;
            pet.setId(ID);
            pet.setNoGravity(true);
            pet.setSilent(true);
            // котёнок на плече совсем маленький
            if (wanted == SHOULDER && pet instanceof net.minecraft.entity.mob.MobEntity kitten) kitten.setBaby(true);
            pet.refreshPositionAndAngles(owner.getX() + 1, owner.getY(), owner.getZ() + 1, 0, 0);
            mc.world.addEntity(pet);
        }
        pet.setCustomName(Text.literal(kind == 0 ? "Patrik" : NAMES[kind]));
        pet.setCustomNameVisible(m.flag("name") && kind != SHOULDER);
        if (kind == SHOULDER) {
            shoulder(owner);
            return;
        }

        boolean flies = kind >= FLYING;
        double targetX = owner.getX(), targetZ = owner.getZ(), keep = 2.2;
        if (flies) {
            // летающий держится позади и справа, чтобы не закрывать обзор
            double rad = Math.toRadians(owner.getYaw());
            targetX += Math.sin(rad) * 0.9 - Math.cos(rad) * 1.0;
            targetZ += -Math.cos(rad) * 0.9 - Math.sin(rad) * 1.0;
            keep = 0.05;
        }
        double dx = targetX - pet.getX(), dz = targetZ - pet.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance > 14 || Math.abs(owner.getY() - pet.getY()) > 8) {
            pet.refreshPositionAndAngles(targetX + 1, owner.getY(), targetZ, owner.getYaw(), 0);
            return;
        }
        double step = distance > keep ? Math.min(distance - keep, flies ? distance * 0.3 : 0.38) : 0;
        double x = pet.getX(), z = pet.getZ();
        boolean moving = step > 0.01;
        if (moving) {
            x += dx / distance * step;
            z += dz / distance * step;
            steps++;
        } else {
            steps = 0;
        }
        double y;
        if (flies) {
            double want = owner.getY() + 1.5 + Math.sin(System.currentTimeMillis() / 400.0) * 0.15;
            y = pet.getY() + (want - pet.getY()) * 0.25;
        } else {
            // прыгают только заяц и лягушка, остальные идут
            double hop = moving && (kind == 0 || kind == 4) ? Math.abs(Math.sin(steps * Math.PI / 6)) * 0.35 : 0;
            y = ground(mc, x, owner.getY(), z, owner) + hop;
        }
        float yaw = flies || !moving ? owner.getYaw() : (float) Math.toDegrees(Math.atan2(-dx, dz));
        if (!flies && !moving) yaw = pet.getYaw();
        pet.setPosition(x, y, z);
        pet.setYaw(yaw);
        pet.setHeadYaw(yaw);
        pet.setBodyYaw(yaw);
    }

    /** Котёнок сидит на правом плече и всё время перебирает лапками */
    private static void shoulder(ClientPlayerEntity owner) {
        double rad = Math.toRadians(owner.bodyYaw);
        double x = owner.getX() - Math.cos(rad) * 0.3;
        double z = owner.getZ() - Math.sin(rad) * 0.3;
        double y = owner.getY() + (owner.isSneaking() ? 1.12 : 1.38);
        // прошлое место нужно игре, чтобы плавно двигать котёнка между тиками
        pet.lastX = pet.getX();
        pet.lastY = pet.getY();
        pet.lastZ = pet.getZ();
        pet.setPosition(x, y, z);
        float yaw = owner.bodyYaw;
        float head = yaw + Math.max(-45f, Math.min(45f, owner.getHeadYaw() - yaw));
        pet.setYaw(yaw);
        pet.setPitch(0);
        if (pet instanceof net.minecraft.entity.LivingEntity living) {
            living.setBodyYaw(yaw);
            living.setHeadYaw(head);
            // лапки двигаются, даже когда ты стоишь на месте
            living.limbAnimator.updateLimbs(0.75f, 0.5f, 1f);
        }
    }

    private static double ground(MinecraftClient mc, double x, double y, double z, Entity owner) {
        var hit = mc.world.raycast(new RaycastContext(new Vec3d(x, y + 1.2, z), new Vec3d(x, y - 4, z),
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, owner));
        return hit.getType() == HitResult.Type.MISS ? y : hit.getPos().y;
    }
}
