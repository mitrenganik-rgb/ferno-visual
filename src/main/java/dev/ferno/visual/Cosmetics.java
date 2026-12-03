package dev.ferno.visual;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Ставит косметику на тебя: следит за поворотом головы, шагами и приседанием. Видно только тебе */
public final class Cosmetics {
    private static double[] array(Vec3d v) {
        return new double[]{v.x, v.y, v.z};
    }

    public static void render(ClientPlayerEntity player, float tickDelta, Vec3d feet, Vec3d forward, Vec3d right) {
        // во время танца поза другая, косметика бы отставала от тела
        if (Emotes.playing()) return;
        double time = System.currentTimeMillis() % 3_600_000L / 1000.0;
        CircleArt.Sink out = JumpCircles.sink(Vec3d.ZERO);
        boolean sneak = player.isSneaking();
        double drop = sneak ? 0.27 : 0;
        Vec3d up = new Vec3d(0, 1, 0);

        if (Config.Module.HAT.active()) {
            double yaw = Math.toRadians(MathHelper.lerpAngleDegrees(tickDelta, player.lastHeadYaw, player.headYaw));
            double pitch = Math.toRadians(player.getPitch(tickDelta));
            Vec3d look = new Vec3d(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
            Vec3d top = new Vec3d(-Math.sin(yaw) * Math.sin(pitch), Math.cos(pitch), Math.cos(yaw) * Math.sin(pitch));
            Vec3d side = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
            Vec3d neck = feet.add(0, 1.405 - drop, 0);
            CosmeticArt.hat(out, new CosmeticArt.Frame(array(neck), array(side), array(top), array(look)),
                    Config.Module.HAT.value("style"), time);
        }

        if (Config.Module.BOOTS.active() && !player.hasVehicle()) {
            // тот же взмах ног, что и у модели игрока
            float walk = player.limbAnimator.getAnimationProgress(tickDelta);
            float power = Math.min(1f, player.limbAnimator.getAmplitude(tickDelta));
            for (int side = -1; side <= 1; side += 2) {
                double angle = Math.cos(walk * 0.6662 + (side > 0 ? 0 : Math.PI)) * 1.4 * power;
                Vec3d legUp = up.multiply(Math.cos(angle)).add(forward.multiply(Math.sin(angle)));
                Vec3d legForward = forward.multiply(Math.cos(angle)).add(up.multiply(-Math.sin(angle)));
                Vec3d hip = feet.add(right.multiply(side * 0.112)).add(0, 0.725 - drop * 0.15, 0)
                        .add(forward.multiply(sneak ? -0.23 : 0));
                CosmeticArt.boot(out, new CosmeticArt.Frame(array(hip), array(right), array(legUp), array(legForward)),
                        Config.Module.BOOTS.value("style"), side, time);
            }
        }

        if (Config.Module.MODELS.active() && !player.hasVehicle()) {
            int style = Config.Module.MODELS.value("style");
            CosmeticArt.Frame body = new CosmeticArt.Frame(array(feet.add(0, -drop, 0)), array(right), array(up),
                    array(forward));
            CosmeticArt.modelBody(out, body, style);
            double yaw = Math.toRadians(MathHelper.lerpAngleDegrees(tickDelta, player.lastHeadYaw, player.headYaw));
            double pitch = Math.toRadians(player.getPitch(tickDelta));
            Vec3d look = new Vec3d(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
            Vec3d top = new Vec3d(-Math.sin(yaw) * Math.sin(pitch), Math.cos(pitch), Math.cos(yaw) * Math.sin(pitch));
            Vec3d across = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
            CosmeticArt.modelHead(out, new CosmeticArt.Frame(array(feet.add(0, 1.405 - drop, 0)), array(across),
                    array(top), array(look)), style, time);
            float walk = player.limbAnimator.getAnimationProgress(tickDelta);
            float power = Math.min(1f, player.limbAnimator.getAmplitude(tickDelta));
            for (int side = -1; side <= 1; side += 2) {
                double leg = Math.cos(walk * 0.6662 + (side > 0 ? 0 : Math.PI)) * 1.4 * power;
                Vec3d legUp = up.multiply(Math.cos(leg)).add(forward.multiply(Math.sin(leg)));
                Vec3d legForward = forward.multiply(Math.cos(leg)).add(up.multiply(-Math.sin(leg)));
                Vec3d hip = feet.add(right.multiply(side * 0.13)).add(0, 0.725 - drop * 0.15, 0)
                        .add(forward.multiply(sneak ? -0.23 : 0));
                CosmeticArt.modelLeg(out, new CosmeticArt.Frame(array(hip), array(right), array(legUp),
                        array(legForward)), style);
                // руки машут в противофазе ногам
                double swing = -leg * 1.1;
                Vec3d armUp = up.multiply(Math.cos(swing)).add(forward.multiply(Math.sin(swing)));
                Vec3d armForward = forward.multiply(Math.cos(swing)).add(up.multiply(-Math.sin(swing)));
                Vec3d shoulder = feet.add(right.multiply(side * 0.27)).add(0, 1.4 - drop, 0);
                CosmeticArt.modelArm(out, new CosmeticArt.Frame(array(shoulder), array(right), array(armUp),
                        array(armForward)), style, side);
            }
        }

        if (Config.Module.NEWYEAR.active()) {
            Config.Module m = Config.Module.NEWYEAR;
            CosmeticArt.Frame body = new CosmeticArt.Frame(array(feet.add(0, -drop, 0)), array(right), array(up),
                    array(forward));
            CosmeticArt.Frame ground = new CosmeticArt.Frame(array(feet), array(right), array(up), array(forward));
            if (m.flag("scarf")) CosmeticArt.scarf(out, body, time);
            if (m.flag("garland")) CosmeticArt.garland(out, body, time);
            if (m.flag("gifts")) CosmeticArt.gifts(out, ground, time);
            // снежинки и подарки не поворачиваются вместе с тобой
            if (m.flag("flakes")) {
                CosmeticArt.flakes(out, new CosmeticArt.Frame(array(feet), new double[]{1, 0, 0},
                        new double[]{0, 1, 0}, new double[]{0, 0, 1}), time);
            }
        }
    }
}
