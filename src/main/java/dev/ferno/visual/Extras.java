package dev.ferno.visual;

import dev.ferno.visual.mixin.BossBarAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.ClientBossBar;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import java.util.HashMap;
import java.util.Map;

/** Бой, подбор предметов, авто-выход, shift tap */
public final class Extras {
    private static final int SLOTS = 41;
    private static final long GLOW = 5000;

    private static long lastCombat;
    private static LivingEntity target;
    private static long targetTime;

    // что лежало в слотах на прошлом тике
    private static final String[] names = new String[SLOTS];
    private static final int[] counts = new int[SLOTS];
    private static Map<String, Integer> totals;
    private static final long[] glowUntil = new long[SLOTS];
    private static int ticksInWorld;
    private static Object world;

    private static int sneakTicks;
    private static long lastNotice;

    // режим боя на серверах обычно длится до 30 секунд, берём с запасом
    private static final long COMBAT = 40_000;
    private static float lastHealth;

    private static long lastPlayerHit;

    /** Ты сам бил игрока за последние 10 секунд. Для AutoAccept важно только это, а не общий режим боя */
    public static boolean hitPlayerRecently() {
        return System.currentTimeMillis() - lastPlayerHit < 10_000;
    }

    public static boolean inCombat() {
        return System.currentTimeMillis() - lastCombat < COMBAT;
    }

    /** Сообщения сервера в чате и над панелью: так узнаём про режим PvP */
    public static void message(String text) {
        if (CombatText.starts(text)) lastCombat = System.currentTimeMillis();
    }

    private static boolean serverSaysCombat(MinecraftClient mc) {
        for (ClientBossBar bar : ((BossBarAccessor) mc.inGameHud.getBossBarHud()).ferno$bars().values()) {
            if (CombatText.bar(bar.getName().getString())) return true;
        }
        return false;
    }

    /** Тот, кого ты недавно бил: для Target HUD */
    public static LivingEntity target() {
        return target != null && !target.isRemoved() && System.currentTimeMillis() - targetTime < 6000
                ? target : null;
    }

    public static void onAttack(Entity entity) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (entity instanceof LivingEntity living) {
            target = living;
            targetTime = System.currentTimeMillis();
        }
        if (entity instanceof PlayerEntity && entity != Features.bot()) {
            lastCombat = System.currentTimeMillis();
            lastPlayerHit = lastCombat;
        }
        shiftTap(mc);
    }

    /** После крита на мгновение приседает. Это макрос, поэтому только в одиночной игре */
    private static void shiftTap(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (!Config.Module.SHIFTTAP.active() || p == null) return;
        boolean crit = p.fallDistance > 0 && !p.isOnGround() && !p.isClimbing() && !p.isTouchingWater()
                && !p.hasVehicle() && p.getAttackCooldownProgress(0.5f) > 0.9f;
        if (crit && !mc.options.sneakKey.isPressed()) {
            sneakTicks = Config.Module.SHIFTTAP.value("ticks");
            mc.options.sneakKey.setPressed(true);
        }
    }

    public static void tick(MinecraftClient mc) {
        if (sneakTicks > 0 && --sneakTicks == 0) mc.options.sneakKey.setPressed(false);
        if (mc.player == null || mc.world == null) {
            world = null;
            totals = null;
            target = null;
            lastCombat = 0;
            return;
        }
        if (world != mc.world) {
            world = mc.world;
            ticksInWorld = 0;
            totals = null;
            lastCombat = 0;
            lastHealth = 0;
        }
        ticksInWorld++;
        ClientPlayerEntity p = mc.player;
        // получил урон, а где-то недалеко игрок (стрелять могут издалека): считаем это боем
        float health = p.getHealth() + p.getAbsorptionAmount();
        if ((p.hurtTime > 0 || health < lastHealth - 0.01f) && anyoneNear(mc, 48)) {
            lastCombat = System.currentTimeMillis();
        }
        lastHealth = health;
        // сервер сам пишет в полоске сверху, что идёт бой
        if (serverSaysCombat(mc)) lastCombat = System.currentTimeMillis();
        pickups(mc);
        autoLeave(mc);
    }

    private static AbstractClientPlayerEntity stranger(MinecraftClient mc, double range) {
        for (AbstractClientPlayerEntity other : mc.world.getPlayers()) {
            if (other != mc.player && other != Features.bot() && !other.isSpectator() && !other.isInvisible()
                    && mc.player.distanceTo(other) <= range && !Friends.is(other.getName().getString())) {
                return other;
            }
        }
        return null;
    }

    private static boolean anyoneNear(MinecraftClient mc, double range) {
        for (AbstractClientPlayerEntity other : mc.world.getPlayers()) {
            if (other != mc.player && other != Features.bot() && !other.isSpectator()
                    && mc.player.distanceTo(other) <= range) {
                return true;
            }
        }
        return false;
    }

    // ───── Auto leave ─────

    private static void autoLeave(MinecraftClient mc) {
        Config.Module m = Config.Module.AUTOLEAVE;
        if (!m.active() || mc.isInSingleplayer() || ticksInWorld < 100) return;
        ClientPlayerEntity p = mc.player;
        if (p.isCreative() || p.isSpectator() || p.getHealth() <= 0) return;
        String reason = null;
        if (m.flag("lowhp") && p.getHealth() <= m.value("hearts") * 2) reason = "мало здоровья";
        if (reason == null && m.flag("stranger")) {
            AbstractClientPlayerEntity other = stranger(mc, m.value("range"));
            if (other != null) reason = "рядом игрок " + other.getName().getString();
        }
        if (reason == null) return;
        // во время боя не выходим: на серверах это называется «лив из боя» и за это наказывают
        if (inCombat()) {
            if (System.currentTimeMillis() - lastNotice > 8000) {
                lastNotice = System.currentTimeMillis();
                p.sendMessage(Draw.styled("FERNO • Идёт бой, Auto leave не выходит"), true);
            }
            return;
        }
        m.enabled = false; // чтобы после захода не выкинуло сразу снова
        Config.save();
        mc.world.disconnect(Text.literal("FERNO Auto leave: " + reason
                + ". Функция выключилась, включи её снова после захода."));
    }

    // ───── Item Pickup Logger ─────

    private static ItemStack stack(ClientPlayerEntity p, int i) {
        if (i < 36) return p.getInventory().getStack(i);
        EquipmentSlot[] slots = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST,
                EquipmentSlot.HEAD, EquipmentSlot.OFFHAND};
        return p.getEquippedStack(slots[i - 36]);
    }

    private static void pickups(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        Map<String, Integer> now = new HashMap<>();
        String[] newNames = new String[SLOTS];
        int[] newCounts = new int[SLOTS];
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = stack(p, i);
            if (stack.isEmpty()) continue;
            newNames[i] = stack.getName().getString();
            newCounts[i] = stack.getCount();
            now.merge(newNames[i], newCounts[i], Integer::sum);
        }
        ItemStack cursor = p.currentScreenHandler.getCursorStack();
        if (!cursor.isEmpty()) now.merge(cursor.getName().getString(), cursor.getCount(), Integer::sum);

        // в сундуках и крафте предметы появляются не от подбора, там не считаем
        boolean window = mc.currentScreen instanceof HandledScreen<?>;
        if (Config.Module.PICKUP.active() && totals != null && !window && ticksInWorld > 60 && p.getHealth() > 0) {
            for (Map.Entry<String, Integer> entry : now.entrySet()) {
                int added = entry.getValue() - totals.getOrDefault(entry.getKey(), 0);
                if (added <= 0) continue;
                for (int i = 0; i < SLOTS; i++) {
                    if (entry.getKey().equals(newNames[i])
                            && (!newNames[i].equals(names[i]) || newCounts[i] > counts[i])) {
                        glowUntil[i] = System.currentTimeMillis() + GLOW;
                    }
                }
                if (Config.Module.PICKUP.flag("chat")) {
                    p.sendMessage(Draw.styled("FERNO » ").styled(s -> s.withColor(Config.accent() & 0xFFFFFF))
                            .append(Draw.styled("Подобрано: ").styled(s -> s.withColor(0xAAADB5)))
                            .append(Draw.styled(entry.getKey() + " x" + added).styled(s -> s.withColor(0xFFFFFF))),
                            false);
                }
            }
        }
        totals = window ? null : now;
        System.arraycopy(newNames, 0, names, 0, SLOTS);
        System.arraycopy(newCounts, 0, counts, 0, SLOTS);
    }

    /** 0, если слот не подсвечен; иначе яркость до 1 */
    public static float highlight(int slot) {
        if (!Config.Module.PICKUP.active() || slot < 0 || slot >= SLOTS) return 0;
        long left = glowUntil[slot] - System.currentTimeMillis();
        return left <= 0 ? 0 : Math.min(1f, left / 800f);
    }

    /** Мягкое свечение вокруг слота 16x16 */
    public static void glow(DrawContext c, int x, int y, int rgb, float strength) {
        float pulse = 0.75f + 0.25f * (float) Math.sin(System.currentTimeMillis() / 140.0);
        c.fill(x, y, x + 16, y + 16, Draw.alpha(rgb, (int) (55 * strength * pulse)));
        for (int i = 0; i < 3; i++) {
            int color = Draw.alpha(rgb, (int) ((i == 0 ? 255 : i == 1 ? 120 : 50) * strength * pulse));
            int a = x - i, b = y - i, e = x + 16 + i, f = y + 16 + i;
            c.fill(a, b - 1, e, b, color);
            c.fill(a, f, e, f + 1, color);
            c.fill(a - 1, b, a, f, color);
            c.fill(e, b, e + 1, f, color);
        }
    }

    // ───── подсветка на панели быстрого доступа ─────

    public static void hotbar(DrawContext c, MinecraftClient mc, int width, int height) {
        if (mc.player.isSpectator()) return;
        int y = height - 19;
        for (int i = 0; i < 9; i++) {
            int x = width / 2 - 88 + i * 20;
            float fresh = highlight(i);
            if (fresh > 0) glow(c, x, y, 0x3DFF72, fresh);
            if (Config.Module.SLOTLOCK.active() && SlotLock.locked(i)) SlotLock.icon(c, x, y);
        }
        if (highlight(40) > 0) glow(c, width / 2 - 117, y, 0x3DFF72, highlight(40));

    }
}
