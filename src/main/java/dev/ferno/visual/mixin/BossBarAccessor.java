package dev.ferno.visual.mixin;

import net.minecraft.client.gui.hud.BossBarHud;
import net.minecraft.client.gui.hud.ClientBossBar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import java.util.Map;
import java.util.UUID;

/** Auto leave читает полоски сверху экрана */
@Mixin(BossBarHud.class)
public interface BossBarAccessor {
    @Accessor("bossBars")
    Map<UUID, ClientBossBar> ferno$bars();
}
