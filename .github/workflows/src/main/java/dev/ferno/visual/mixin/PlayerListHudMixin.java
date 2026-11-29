package dev.ferno.visual.mixin;

import dev.ferno.visual.Friends;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Зелёный ник друга в списке игроков (TAB) */
@Mixin(PlayerListHud.class)
public class PlayerListHudMixin {
    @Inject(method = "getPlayerName", at = @At("RETURN"), cancellable = true)
    private void ferno$friend(PlayerListEntry entry, CallbackInfoReturnable<Text> info) {
        info.setReturnValue(Friends.paint(info.getReturnValue()));
    }
}
