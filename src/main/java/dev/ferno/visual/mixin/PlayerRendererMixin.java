package dev.ferno.visual.mixin;

import dev.ferno.visual.Cape;
import dev.ferno.visual.Draw;
import dev.ferno.visual.Features;
import dev.ferno.visual.Friends;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.PlayerLikeEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ник друга над головой и наш плащ на тебе */
@Mixin(PlayerEntityRenderer.class)
public class PlayerRendererMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;"
            + "Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V", at = @At("TAIL"))
    private void ferno$look(PlayerLikeEntity entity, PlayerEntityRenderState state, float tickDelta,
                            CallbackInfo info) {
        state.displayName = Friends.paint(state.displayName);
        state.playerName = Friends.paint(state.playerName);
        if (Features.isBot(entity)) {
            state.displayName = Draw.styled(Features.botLabel());
        }
        Cape.apply(state);
    }
}
