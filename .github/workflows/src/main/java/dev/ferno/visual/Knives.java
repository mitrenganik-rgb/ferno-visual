package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

/** Knives: меч в твоей руке выглядит как нож. Сам предмет не меняется, сервер этого не видит */
public final class Knives {
    private static final String[] MODELS = {"karambit", "butterfly", "bayonet", "kukri", "tanto"};
    private static final long TRICK = 900;

    private static ItemStack lastSource, lastCopy;
    private static int lastKnife = -1;
    private static long trickStart;
    private static boolean keyWasDown;
    private static int lastSlot = -1;
    private static boolean heldSword;

    public static boolean isKnife(ItemStack stack) {
        return Config.Module.KNIVES.active() && !stack.isEmpty() && stack.isIn(ItemTags.SWORDS);
    }

    /** Копия меча с нашей моделью. Нужна только для отрисовки */
    public static ItemStack swap(ItemStack stack) {
        if (!isKnife(stack)) return stack;
        int knife = Config.Module.KNIVES.value("knife");
        if (stack != lastSource || knife != lastKnife) {
            lastSource = stack;
            lastKnife = knife;
            lastCopy = stack.copy();
            lastCopy.set(DataComponentTypes.ITEM_MODEL, Identifier.of("fernovisual", "knife_" + MODELS[knife]));
        }
        return lastCopy;
    }

    public static void tick(MinecraftClient mc) {
        boolean sword = isKnife(mc.player.getMainHandStack());
        int slot = mc.player.getInventory().getSelectedSlot();
        if (sword && (!heldSword || slot != lastSlot) && Config.Module.KNIVES.flag("equip")) {
            trickStart = System.currentTimeMillis();
        }
        heldSword = sword;
        lastSlot = slot;

        boolean down = Keys.down(Config.Module.KNIVES.value("inspect"));
        if (down && !keyWasDown && sword && mc.currentScreen == null) trickStart = System.currentTimeMillis();
        keyWasDown = down;
        // прочность и зачарования могли измениться: раз в секунду делаем новую копию
        if (mc.player.age % 20 == 0) lastSource = null;
    }

    /** Поворачиваем нож вокруг руки. side: 1 правая рука, -1 левая */
    public static void animate(MatrixStack matrices, float side) {
        long passed = System.currentTimeMillis() - trickStart;
        if (passed >= TRICK) return;
        float t = passed / (float) TRICK;
        float smooth = t * t * (3 - 2 * t);
        float arc = (float) Math.sin(Math.PI * t);
        matrices.translate(side * 0.56f, -0.42f, -0.72f);
        switch (Config.Module.KNIVES.value("knife")) {
            case 0 -> // керамбит крутится на пальце
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * 720 * smooth));
            case 1 -> { // бабочка раскрывается
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(720 * smooth));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * 25 * (float) Math.sin(t * 18) * arc));
            }
            case 2 -> { // штык-нож осматриваем с двух сторон
                matrices.translate(-side * 0.22f * arc, 0.1f * arc, 0);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * 150 * (float) Math.sin(t * Math.PI * 2) * 0.6f));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * 35 * arc));
            }
            case 3 -> { // кукри подбрасываем
                matrices.translate(0, 0.45f * arc, 0);
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-side * 360 * smooth));
            }
            default -> // танто: оборот вокруг рукояти
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * 360 * smooth));
        }
        matrices.translate(-side * 0.56f, 0.42f, 0.72f);
    }
}
