package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;

/** Плащ с логотипом. Меняется только картинка у тебя на экране */
public final class Cape {
    public static final String[] FILES = {"ferno_dark", "ferno_fire", "ferno_light"};
    private static final AssetInfo.TextureAssetInfo[] TEXTURES = new AssetInfo.TextureAssetInfo[FILES.length];

    private static AssetInfo.TextureAssetInfo texture(int style) {
        if (TEXTURES[style] == null) {
            // игра сама добавляет "textures/" в начале и ".png" в конце
            TEXTURES[style] = new AssetInfo.TextureAssetInfo(Identifier.of("fernovisual", "cape/" + FILES[style]));
        }
        return TEXTURES[style];
    }

    public static void apply(PlayerEntityRenderState state) {
        Config.Module m = Config.Module.CAPE;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!m.active() || mc.player == null || state.id != mc.player.getId()) return;
        SkinTextures skin = state.skinTextures;
        if (skin == null) return;
        AssetInfo.TextureAssetInfo cape = texture(m.value("style"));
        state.skinTextures = SkinTextures.create(skin.body(), cape,
                m.flag("elytra") ? cape : skin.elytra(), skin.model());
        state.capeVisible = true;
    }
}
