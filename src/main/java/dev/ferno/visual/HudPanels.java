package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Панели HUD: watermark, TNT Timer, Use Progress, Fall Damage, HotKeys и Target HUD */
public final class HudPanels {
    private static final int WHITE = 0xFFFFFFFF, GRAY = 0xFFB4B7C2, DARK = 0xE620222C;
    private static final float[][] FLAME = {{0.52f, 0f}, {0.62f, 0.22f}, {0.86f, 0.46f}, {0.92f, 0.68f},
            {0.78f, 0.9f}, {0.5f, 1f}, {0.22f, 0.9f}, {0.08f, 0.68f}, {0.16f, 0.44f}, {0.3f, 0.3f},
            {0.36f, 0.48f}, {0.48f, 0.36f}};

    // Use Progress: чтобы круг коротко вспыхнул, когда предмет использован
    private static ItemStack used = ItemStack.EMPTY;
    private static float usedProgress;
    private static long finished;
    // Target HUD: плавная полоска здоровья
    private static float shownHealth;
    private static Entity shownTarget;

    public static void render(DrawContext c, MinecraftClient mc, int width, int height) {
        if (Config.Module.TNT.active()) tnt(c, mc, width, height);
        if (Config.Module.USEPROGRESS.active()) useProgress(c, mc, width, height);
        if (Config.Module.FALL.active() && Config.Module.FALL.flag("panel")) fall(c, mc, width, height);
        if (Config.Module.HOTKEYS.active()) hotkeys(c, mc, width, height);
        if (Config.Module.TARGETHUD.active()) targetHud(c, mc, width, height);
    }

    // ───── Watermark: [логотип]  [лицо] ник   0 ms   145 FPS ─────

    public static void watermark(DrawContext c, MinecraftClient mc) {
        Config.Module m = Config.Module.WATERMARK;
        var network = mc.getNetworkHandler();
        var entry = network == null || mc.player == null ? null : network.getPlayerListEntry(mc.player.getUuid());
        String nick = mc.getSession().getUsername();
        String ping = String.valueOf(entry == null ? 0 : entry.getLatency());
        String fps = String.valueOf(mc.getCurrentFps());
        int w = 8 + 18;
        if (m.flag("nick")) w += 10 + 17 + Draw.width(nick);
        if (m.flag("ping")) w += 13 + Draw.width(ping) + 2 + Draw.width("ms");
        if (m.flag("showfps")) w += 13 + Draw.width(fps) + 2 + Draw.width("FPS");
        w += 12;
        int[] p = Hud.place(c, Config.Element.WATERMARK, w, 24, 6, 6);
        float open = Toasts.showing() ? Toasts.open() : 0;
        if (open > 0) {
            // плашка плавно меняет ширину, середина остаётся на месте
            int current = Math.round(w + (Toasts.width() - w) * open);
            float scale = Config.Element.WATERMARK.scale;
            int x = p[0] + (w - current) / 2;
            int min = p[0] - (int) (p[0] / scale);
            int max = p[0] + (int) ((c.getScaledWindowWidth() - current * scale - p[0]) / scale);
            x = Math.max(min, Math.min(max, x));
            Draw.round(c, x, p[1], current, 24, 12, 0xEA23252F);
            if (open > 0.55f) Toasts.content(c, x + (current - Toasts.width()) / 2, p[1], (open - 0.55f) / 0.45f);
            if (open >= 0.45f) return;
        } else {
            Draw.round(c, p[0], p[1], w, 24, 12, 0xEA23252F);
        }
        Draw.logo(c, p[0] + 8, p[1] + 3, 18);
        int x = p[0] + 26, y = p[1] + 7;
        if (m.flag("nick")) {
            x += 10;
            if (entry != null) PlayerSkinDrawer.draw(c, entry.getSkinTextures(), x, p[1] + 6, 12);
            else Draw.round(c, x, p[1] + 6, 12, 12, 2, Config.accent());
            Draw.text(c, nick, x + 17, y, WHITE);
            x += 17 + Draw.width(nick);
        }
        if (m.flag("ping")) x = value(c, x + 13, y, ping, "ms");
        if (m.flag("showfps")) value(c, x + 13, y, fps, "FPS");
    }

    private static int value(DrawContext c, int x, int y, String number, String unit) {
        Draw.text(c, number, x, y, WHITE);
        x += Draw.width(number) + 2;
        Draw.text(c, unit, x, y, GRAY);
        return x + Draw.width(unit);
    }

    // ───── значки ─────

    private static void bar(DrawContext c, float x, float y, float degrees, int length, int thick, int color) {
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(x, y);
        c.getMatrices().rotate((float) Math.toRadians(degrees));
        Draw.round(c, 0, -thick / 2, length, thick, thick / 2, color);
        c.getMatrices().popMatrix();
    }

    private static void bone(DrawContext c, int x, int y, int color) {
        bar(c, x + 3, y + 8, -45, 8, 2, color);
        Draw.circle(c, x, y + 6, 4, color);
        Draw.circle(c, x + 2, y + 8, 4, color);
        Draw.circle(c, x + 6, y, 4, color);
        Draw.circle(c, x + 8, y + 2, 4, color);
    }

    private static void clock(DrawContext c, int x, int y) {
        Draw.circle(c, x, y + 1, 11, WHITE);
        Draw.circle(c, x + 2, y + 3, 7, 0xFF2A2C38);
        c.fill(x + 5, y + 4, x + 6, y + 7, WHITE);
        c.fill(x + 5, y + 6, x + 8, y + 7, WHITE);
        c.fill(x + 4, y, x + 7, y + 1, WHITE);
    }

    private static void check(DrawContext c, int x, int y) {
        bar(c, x + 1, y + 6, 45, 5, 2, WHITE);
        bar(c, x + 4, y + 9.5f, -48, 9, 2, WHITE);
    }

    /** Заголовок над панелью: значок, название и крестик, который выключает функцию (в чате) */
    private static void header(DrawContext c, Config.Element e, Config.Module m, int x, int y, int w, String title,
                               String icon) {
        int tx = x + 2;
        switch (icon) {
            case "fire" -> {
                Draw.polygon(c, "flame", FLAME, tx, y + 1, 9, 12, WHITE);
                Draw.circle(c, tx + 3, y + 7, 4, 0xFF3A3C48);
            }
            case "bone" -> bone(c, tx - 1, y + 1, WHITE);
            case "clock" -> clock(c, tx, y + 1);
            default -> {
                Draw.round(c, tx, y + 3, 11, 8, 2, WHITE);
                for (int k = 0; k < 3; k++) c.fill(tx + 2 + k * 3, y + 5, tx + 4 + k * 3, y + 6, 0xFF2A2C38);
                c.fill(tx + 3, y + 8, tx + 8, y + 9, 0xFF2A2C38);
            }
        }
        // тень под буквами, чтобы читалось на светлом
        Draw.text(c, title, tx + 15, y + 3, 0x90000000);
        Draw.text(c, title, tx + 14, y + 2, WHITE);
        int cx = x + w - 14;
        Draw.circle(c, cx, y, 14, 0xD815171D);
        Draw.center(c, "×", cx + 7, y + 2, WHITE);
        Hud.closeButton(e, m, cx, y, 14, 14);
    }

    /** Полупрозрачная коробка с ярким квадратом слева, как на фото */
    private static void tintedBox(DrawContext c, int x, int y, int w, int h, int left, int rgb) {
        Draw.round(c, x, y, w, h, 5, Draw.alpha(rgb, 125));
        Draw.round(c, x + 2, y + 2, left, h - 4, 4, Draw.alpha(rgb, 225));
    }

    // ───── TNT Timer ─────

    private static void tnt(DrawContext c, MinecraftClient mc, int width, int height) {
        TntEntity nearest = null;
        double best = 32;
        for (Entity entity : mc.world.getEntities()) {
            if (entity instanceof TntEntity tnt && mc.player.distanceTo(tnt) < best && mc.player.canSee(tnt)) {
                best = mc.player.distanceTo(tnt);
                nearest = tnt;
            }
        }
        if (nearest == null && !Hud.editing(mc)) return;
        int w = 104;
        int[] p = Hud.place(c, Config.Element.TNT, w, 46, (width - w) / 2, height / 2 + 62);
        header(c, Config.Element.TNT, Config.Module.TNT, p[0], p[1], w, "TNT", "fire");
        tintedBox(c, p[0], p[1] + 17, w, 29, 40, 0xFF6F68);
        c.drawItem(new ItemStack(Items.TNT), p[0] + 14, p[1] + 23);
        float seconds = nearest == null ? 4f : nearest.getFuse() / 20f;
        Draw.center(c, String.format(Locale.US, "%.1fs", seconds), p[0] + 42 + (w - 42) / 2, p[1] + 27, WHITE);
    }

    // ───── Use Progress ─────

    private static float progress(MinecraftClient mc) {
        if (!mc.player.isUsingItem()) return -1;
        ItemStack stack = mc.player.getActiveItem();
        float time = mc.player.getItemUseTime();
        if (stack.isOf(Items.BOW)) return Math.min(1f, time / 20f);
        if (stack.isOf(Items.CROSSBOW)) return Math.min(1f, time / 25f);
        if (stack.isOf(Items.TRIDENT)) return Math.min(1f, time / 10f);
        int max = stack.getMaxUseTime(mc.player);
        // щит и подзорную трубу держат сколько угодно, у них нет прогресса
        return max > 0 && max <= 200 ? Math.min(1f, time / max) : -1;
    }

    private static void useProgress(DrawContext c, MinecraftClient mc, int width, int height) {
        long now = System.currentTimeMillis();
        float progress = progress(mc);
        if (progress >= 0) {
            used = mc.player.getActiveItem().copy();
            usedProgress = progress;
            finished = 0;
        } else if (usedProgress >= 0.85f) {
            finished = now;
            usedProgress = 0;
        } else {
            usedProgress = 0;
        }
        boolean flash = now - finished < 350;
        if (progress < 0 && !flash && !Hud.editing(mc)) return;
        float shown = progress >= 0 ? progress : flash ? 1f : 0.6f;
        ItemStack icon = progress >= 0 || flash ? used : new ItemStack(Items.GOLDEN_APPLE);

        int w = 96;
        int[] p = Hud.place(c, Config.Element.USEPROGRESS, w, 66, (width - w) / 2, height / 2 + 4 - 66 - 18);
        header(c, Config.Element.USEPROGRESS, Config.Module.USEPROGRESS, p[0], p[1], w, "Use Progress", "clock");
        int accent = Config.accent();
        int cx = p[0] + w / 2, cy = p[1] + 41;
        Draw.circle(c, cx - 24, cy - 24, 48, Draw.alpha(Draw.mix(0x10111A, accent, 0.22f), 232));
        Draw.circle(c, cx - 17, cy - 17, 34, Draw.alpha(Draw.mix(0x14151F, accent, 0.10f), 255));
        // середина постепенно наливается цветом
        Draw.circle(c, cx - 17, cy - 17, 34, Draw.alpha(accent, (int) (175 * shown * shown)));
        int dots = Math.round(110 * shown);
        int ring = 0xFF000000 | (flash ? Draw.mix(accent, 0xFFFFFF, 0.55f) : accent & 0xFFFFFF);
        for (int k = 0; k <= dots; k++) {
            double angle = -Math.PI / 2 + Math.PI * 2 * k / 110.0;
            c.getMatrices().pushMatrix();
            c.getMatrices().translate((float) (cx + Math.cos(angle) * 20.5), (float) (cy + Math.sin(angle) * 20.5));
            Draw.circle(c, -2, -2, 4, ring);
            c.getMatrices().popMatrix();
        }
        if (flash) Draw.circle(c, cx - 22, cy - 22, 44, Draw.alpha(0xFFFFFF, (int) (80 * (1 - (now - finished) / 350f))));
        if (!icon.isEmpty()) {
            c.createNewRootLayer();
            c.drawItem(icon, cx - 8, cy - 8);
        }
    }

    // ───── Fall Damage ─────

    private static void fall(DrawContext c, MinecraftClient mc, int width, int height) {
        Falls.Fall fall = Falls.current();
        if (fall == null && !Hud.editing(mc)) return;
        Falls.Kind kind = fall == null ? Falls.Kind.HURT : fall.kind();
        String distance = String.format(Locale.US, "%.1fм", fall == null ? 23.5 : fall.distance());
        String result = kind == Falls.Kind.WATER ? "вода"
                : fall == null ? "-7hp" : fall.damage() == 0 ? "0hp" : "-" + fall.damage() + "hp";
        int rgb = kind == Falls.Kind.DEAD ? 0xE5383B : kind == Falls.Kind.HURT ? 0xE09A1E : 0x35C94A;
        int w = 128, left = Math.max(64, Draw.width(distance) + 30);
        int[] p = Hud.place(c, Config.Element.FALL, w, 46, (width - w) / 2, height / 2 + 14);
        boolean safe = kind == Falls.Kind.SAFE || kind == Falls.Kind.WATER;
        if (!safe) header(c, Config.Element.FALL, Config.Module.FALL, p[0], p[1], w, "Fall Damage", "bone");
        int y = p[1] + 17;
        tintedBox(c, p[0], y, w, 27, left, rgb);
        if (safe) check(c, p[0] + 9, y + 7);
        else bone(c, p[0] + 9, y + 8, WHITE);
        Draw.text(c, distance, p[0] + 25, y + 9, WHITE);
        Draw.center(c, result, p[0] + left + 2 + (w - left - 2) / 2, y + 9, WHITE);
        if (kind == Falls.Kind.DEAD) Draw.center(c, "это смертельно!", p[0] + w / 2, y + 30, 0xFFFF6B6B);
    }

    // ───── HotKeys ─────

    private static void hotkeys(DrawContext c, MinecraftClient mc, int width, int height) {
        List<Config.Module> bound = new ArrayList<>();
        for (Config.Module m : Config.Module.values()) if (m.bind != 0) bound.add(m);
        if (bound.isEmpty() && !Hud.editing(mc)) return;
        int w = 110;
        for (Config.Module m : bound) {
            w = Math.max(w, Draw.width(m.title) + Draw.width(Keys.name(m.bind)) + 36);
        }
        int h = 20 + Math.max(1, bound.size()) * 15;
        int[] p = Hud.place(c, Config.Element.HOTKEYS, w, h, 6, height / 2 - h - 28);
        Draw.round(c, p[0], p[1] + 17, w, h - 17, 6, DARK);
        header(c, Config.Element.HOTKEYS, Config.Module.HOTKEYS, p[0], p[1], w, "HotKeys", "keys");
        int y = p[1] + 20;
        if (bound.isEmpty()) Draw.center(c, "нет bind", p[0] + w / 2, y + 1, GRAY);
        for (Config.Module m : bound) {
            String key = Keys.name(m.bind);
            // для кнопок-действий включённость не важна, они просто готовы
            boolean on = m.active();
            c.fill(p[0] + 5, y + 3, p[0] + 7, y + 9, on ? Config.accent() : 0xFF555966);
            Draw.text(c, m.title, p[0] + 11, y + 1, on ? WHITE : GRAY);
            int kw = Draw.width(key) + 8;
            Draw.round(c, p[0] + w - kw - 4, y, kw, 12, 4, on ? Draw.alpha(Config.accent(), 170) : 0x35FFFFFF);
            Draw.center(c, key, p[0] + w - 4 - kw / 2, y + 1, WHITE);
            y += 15;
        }
    }

    // ───── Target HUD ─────

    private static void targetHud(DrawContext c, MinecraftClient mc, int width, int height) {
        LivingEntity target = Extras.target();
        // только тот, кого ты и так видишь
        if (target != null && (!mc.player.canSee(target) || target.isInvisible())) target = null;
        if (target == null && !Hud.editing(mc)) return;
        LivingEntity shown = target == null ? mc.player : target;
        float health = Math.max(0, shown.getHealth() + shown.getAbsorptionAmount());
        float max = Math.max(1, shown.getMaxHealth());
        if (shown != shownTarget) {
            shownTarget = shown;
            shownHealth = health;
        }
        shownHealth += (health - shownHealth) * 0.12f;

        int w = 138, h = 40;
        int[] p = Hud.place(c, Config.Element.TARGET, w, h, width / 2 + 24, height / 2 + 20);
        int accent = Config.accent();
        Draw.round(c, p[0] - 1, p[1] - 1, w + 2, h + 2, 10, Draw.alpha(Draw.mix(0x2A2B35, accent, 0.35f), 150));
        Draw.round(c, p[0], p[1], w, h, 9, Draw.alpha(Draw.mix(0x14151C, accent, 0.10f), 232));
        String name = shown.getName().getString();
        var network = mc.getNetworkHandler();
        var entry = network == null || !(shown instanceof AbstractClientPlayerEntity) ? null
                : network.getPlayerListEntry(shown.getUuid());
        if (entry != null) {
            PlayerSkinDrawer.draw(c, entry.getSkinTextures(), p[0] + 6, p[1] + 6, 28);
        } else {
            Draw.round(c, p[0] + 6, p[1] + 6, 28, 28, 6, Draw.alpha(accent, 150));
            Draw.center(c, name.isEmpty() ? "?" : name.substring(0, 1), p[0] + 20, p[1] + 15, WHITE);
        }
        Draw.text(c, Draw.trim(name, w - 46), p[0] + 40, p[1] + 6,
                Friends.is(name) ? 0xFF000000 | Friends.GREEN : WHITE);
        Draw.text(c, String.format(Locale.US, "%.1f HP", health), p[0] + 40, p[1] + 18, GRAY);
        int full = w - 46;
        Draw.round(c, p[0] + 40, p[1] + 31, full, 4, 2, 0x70000000);
        int filled = Math.round(full * Math.max(0, Math.min(1, shownHealth / max)));
        if (filled > 2) Draw.round(c, p[0] + 40, p[1] + 31, filled, 4, 2, accent);
    }
}
