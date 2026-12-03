package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;

/** Сам пишет /tpaccept Ник, когда сервер сообщает о просьбе телепортироваться */
public final class AutoAccept {
    private static long last;

    public static void message(String text) {
        Config.Module m = Config.Module.AUTOACCEPT;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!m.active() || mc.player == null || mc.getNetworkHandler() == null || mc.isInSingleplayer()) return;
        String name = TpaParse.sender(text);
        if (name == null || name.equalsIgnoreCase(mc.player.getName().getString())) return;
        if (m.flag("friends") && !Friends.is(name)) return;
        long now = System.currentTimeMillis();
        if (now - last < 3000) return;
        // в бою не принимаем: телепорт к тебе посреди боя опасен
        if (Extras.hitPlayerRecently()) {
            mc.player.sendMessage(Draw.styled("FERNO • Ты только что бил игрока, телепорт от " + name + " не принят"), true);
            return;
        }
        last = now;
        // ник в команде нужен, чтобы принять именно эту просьбу, а не чужую
        mc.getNetworkHandler().sendChatCommand("tpaccept " + name);
        mc.player.sendMessage(Draw.styled("FERNO • Принимаю телепорт от " + name), true);
    }
}
