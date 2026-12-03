package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;
import java.util.Locale;

/**
 * Nametags: ник, здоровье, пинг и броня над игроком одной плашкой. Видно сквозь стены, если игрок не
 * на шифте: это ровно то, что игра показывает и сама. Рисуется на экране, поэтому стены не мешают
 */
public final class Nametags {
    private static final EquipmentSlot[] GEAR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET};
    private static final String[] HEART = {"0110110", "1111111", "1111111", "0111110", "0011100", "0001000"};
    private static final int LIMIT = 24;
    /** Угол обзора по вертикали; его кладёт сюда GameRendererMixin */
    public static volatile float fov;

    /** Родной ник игры над таким игроком не нужен: у нас свой */
    public static boolean replaces(Entity entity) {
        MinecraftClient mc = MinecraftClient.getInstance();
        return Config.Module.NAMETAGS.active() && entity instanceof PlayerEntity && entity != mc.player
                && !entity.isSneaking();
    }

    public static void render(DrawContext c, float tickProgress) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!Config.Module.NAMETAGS.active() || mc.world == null || mc.player == null || mc.options.hudHidden) return;
        if (!mc.options.getPerspective().isFirstPerson() || mc.currentScreen != null) return;
        Config.Module m = Config.Module.NAMETAGS;
        Camera camera = mc.gameRenderer.getCamera();
        double yaw = Math.toRadians(camera.getYaw()), pitch = Math.toRadians(camera.getPitch());
        Vec3d forward = new Vec3d(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
        Vec3d right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3d up = right.crossProduct(forward);
        Vec3d eye = mc.player.getCameraPosVec(tickProgress);
        double degrees = fov > 10 ? fov : mc.options.getFov().getValue();
        double tan = Math.tan(Math.toRadians(degrees) / 2);
        int width = c.getScaledWindowWidth(), height = c.getScaledWindowHeight();
        double aspect = (double) width / height;
        double range = m.value("range");
        int shown = 0;
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (shown >= LIMIT) break;
            if (p == mc.player || p.isSneaking() || p.isInvisible() || p.isSpectator()) continue;
            double distance = Math.sqrt(p.squaredDistanceTo(mc.player));
            if (distance > range) continue;
            Vec3d d = p.getLerpedPos(tickProgress).add(0, p.getHeight() + 0.5, 0).subtract(eye);
            double depth = d.dotProduct(forward);
            if (depth < 0.3) continue;
            double nx = d.dotProduct(right) / depth / (tan * aspect);
            double ny = d.dotProduct(up) / depth / tan;
            if (Math.abs(nx) > 1.1 || Math.abs(ny) > 1.1) continue;
            float x = (float) ((nx * 0.5 + 0.5) * width), y = (float) ((0.5 - ny * 0.5) * height);
            float size = m.value("size") / 100f * (float) Math.max(0.7, Math.min(1.1, 1.3 - distance / 70));
            shown++;
            c.getMatrices().pushMatrix();
            c.getMatrices().translate(x, y);
            c.getMatrices().scale(size, size);
            plate(c, mc, p, m);
            c.getMatrices().popMatrix();
        }
    }

    private static void plate(DrawContext c, MinecraftClient mc, PlayerEntity p, Config.Module m) {
        PlayerListEntry entry = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getPlayerListEntry(p.getUuid());
        String name = p.getName().getString();
        int nameColor = Friends.is(name) ? (0xFF000000 | Friends.GREEN) : 0xFFFFFFFF;
        float hp = p.getHealth() + p.getAbsorptionAmount();
        String health = String.format(Locale.ROOT, "%.1f", hp);
        String ping = (entry == null ? 0 : entry.getLatency()) + "ms";
        boolean showHealth = m.flag("health"), showPing = m.flag("ping"), showArmor = m.flag("armor");
        ItemStack[] items = new ItemStack[5];
        int count = 0;
        if (showArmor) {
            for (EquipmentSlot slot : GEAR) {
                ItemStack stack = p.getEquippedStack(slot);
                if (!stack.isEmpty()) items[count++] = stack;
            }
            if (!p.getMainHandStack().isEmpty()) items[count++] = p.getMainHandStack();
        }
        int h = 16, pad = 5, sep = 9;
        int w = pad + 12 + 4 + Draw.width(name);
        if (showHealth) w += sep + 8 + 3 + Draw.width(health);
        if (showPing) w += sep + 8 + 3 + Draw.width(ping);
        if (count > 0) w += sep + count * 10 + (count - 1);
        w += pad;
        int x = -w / 2, y = -h - 2;
        Draw.round(c, x, y, w, h, 7, 0xC4101016);
        int at = x + pad;
        if (entry != null) PlayerSkinDrawer.draw(c, entry.getSkinTextures(), at, y + 2, 12);
        at += 16;
        Draw.text(c, name, at, y + 4, nameColor);
        at += Draw.width(name);
        if (showHealth) {
            at = divider(c, at, y, h, sep);
            heart(c, at, y + 5, hp < 6 ? 0xFFFF4A4A : 0xFFFFC83C);
            Draw.text(c, health, at + 11, y + 4, hp < 6 ? 0xFFFF6A6A : 0xFFFFD84A);
            at += 11 + Draw.width(health);
        }
        if (showPing) {
            at = divider(c, at, y, h, sep);
            int latency = entry == null ? 0 : entry.getLatency();
            int color = latency < 80 ? 0xFF62E27A : latency < 160 ? 0xFFFFD84A : 0xFFFF6A6A;
            for (int i = 0; i < 3; i++) c.fill(at + i * 3, y + 11 - (i + 1) * 2, at + i * 3 + 2, y + 11, color);
            Draw.text(c, ping, at + 11, y + 4, 0xFFD8D8E0);
            at += 11 + Draw.width(ping);
        }
        if (count > 0) {
            at = divider(c, at, y, h, sep);
            for (int i = 0; i < count; i++) {
                c.getMatrices().pushMatrix();
                c.getMatrices().translate(at + i * 11, y + 3);
                c.getMatrices().scale(0.625f, 0.625f);
                c.drawItem(items[i], 0, 0);
                c.getMatrices().popMatrix();
            }
        }
    }

    /** Тонкая чёрточка между частями плашки. Возвращает, где начинается следующая часть */
    private static int divider(DrawContext c, int at, int y, int h, int sep) {
        c.fill(at + sep / 2, y + 3, at + sep / 2 + 1, y + h - 3, 0x66FFFFFF);
        return at + sep;
    }

    private static void heart(DrawContext c, int x, int y, int color) {
        for (int row = 0; row < HEART.length; row++) {
            for (int col = 0; col < 7; col++) {
                if (HEART[row].charAt(col) == '1') c.fill(x + col, y + row, x + col + 1, y + row + 1, color);
            }
        }
    }
}
