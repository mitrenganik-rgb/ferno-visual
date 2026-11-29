package dev.ferno.visual.mixin;

import dev.ferno.visual.Emote;
import dev.ferno.visual.Emotes;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Поза рук, ног и головы во время анимации. Броня двигается вместе с телом */
@Mixin(BipedEntityModel.class)
public class BipedModelMixin {
    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/BipedEntityRenderState;)V",
            at = @At("TAIL"))
    private void ferno$emote(BipedEntityRenderState state, CallbackInfo info) {
        Emote.Pose pose = Emotes.pose(state);
        if (pose == null) return;
        BipedEntityModel<?> model = (BipedEntityModel<?>) (Object) this;
        ferno$turn(model.head, pose.head);
        ferno$turn(model.body, pose.body);
        ferno$turn(model.rightArm, pose.rightArm);
        ferno$turn(model.leftArm, pose.leftArm);
        ferno$turn(model.rightLeg, pose.rightLeg);
        ferno$turn(model.leftLeg, pose.leftLeg);
    }

    private static void ferno$turn(ModelPart part, float[] angles) {
        part.pitch = angles[0];
        part.yaw = angles[1];
        part.roll = angles[2];
    }
}
