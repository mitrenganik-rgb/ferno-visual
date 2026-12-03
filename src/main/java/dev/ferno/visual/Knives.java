package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import java.util.function.Consumer;

/** Knives: меч в твоей руке выглядит как нож. Сам предмет не меняется, сервер этого не видит */
public final class Knives {
    private static final String[] MODELS = {"karambit", "butterfly", "bayonet", "kukri", "m9", "daggers", "skeleton", "kunai"};
    private static final int DAGGERS = 5;
    private static final String[] PARTS = {"butterfly_handle_a", "butterfly_blade", "butterfly_handle_b"};

    private static ItemStack lastSource, lastCopy;
    private static ItemStack[] parts;
    private static ItemStack[] hands;
    /** Из какого меча сделаны копии рук */
    private static ItemStack handSource;
    private static int lastKnife = -1;
    private static long trickStart;
    private static boolean inspecting;
    private static boolean keyWasDown;
    private static int lastSlot = -1;
    private static boolean heldSword;

    /** Рисовать ли настоящую руку игры (со скином) вместо модели-перчатки */
    public static boolean vanillaArm(ItemStack mainHand) {
        return isKnife(mainHand) && Config.Module.KNIVES.value("hands") == 0;
    }

    /** У тычков две руки */
    public static boolean twoKnives() {
        return Config.Module.KNIVES.value("knife") == DAGGERS;
    }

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
            lastCopy = withModel(stack, MODELS[knife]);
            parts = null;
        }
        return lastCopy;
    }

    private static ItemStack withModel(ItemStack stack, String model) {
        ItemStack copy = stack.copy();
        // на руке не должно быть блеска зачарований
        if (model.startsWith("hand")) copy.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, false);
        copy.set(DataComponentTypes.ITEM_MODEL, Identifier.of("fernovisual", "knife_" + model));
        return copy;
    }

    private static void start(boolean inspect) {
        trickStart = System.currentTimeMillis();
        inspecting = inspect;
    }

    public static void tick(MinecraftClient mc) {
        boolean sword = isKnife(mc.player.getMainHandStack());
        int slot = mc.player.getInventory().getSelectedSlot();
        if (sword && (!heldSword || slot != lastSlot) && Config.Module.KNIVES.flag("equip")) start(false);
        heldSword = sword;
        lastSlot = slot;

        boolean down = Keys.down(Config.Module.KNIVES.value("inspect"));
        if (down && !keyWasDown && sword && mc.currentScreen == null) start(true);
        keyWasDown = down;
        // прочность и зачарования могли измениться: раз в секунду делаем новую копию
        if (mc.player.age % 20 == 0) lastSource = null;
    }

    /** Где мы в анимации: от 0 до 1, или -1, если она не идёт */
    private static float progress() {
        long length = KnifeMoves.length(Config.Module.KNIVES.value("knife"), inspecting);
        long passed = System.currentTimeMillis() - trickStart;
        return passed >= length ? -1 : passed / (float) length;
    }

    /** Движение всей руки с ножом. side: 1 правая рука, -1 левая. Удар прерывает анимацию */
    public static void animate(MatrixStack matrices, float side, float swing) {
        if (swing > 0.01f && System.currentTimeMillis() - trickStart > 250) trickStart = 0;
        // тычковыми ножами бьют прямым выпадом вперёд
        if (Config.Module.KNIVES.value("knife") == DAGGERS && swing > 0) {
            float jab = (float) Math.sin(Math.PI * Math.min(1, swing * 1.25));
            matrices.translate(-side * 0.14f * jab, 0.05f * jab, -0.34f * jab);
        }
        float t = progress();
        if (t < 0) return;
        float[] p = KnifeMoves.hand(Config.Module.KNIVES.value("knife"), inspecting, t);
        // x, y, z, наклон, поворот, крен
        matrices.translate(side * p[0], p[1], p[2]);
        matrices.translate(side * 0.56f, -0.42f, -0.72f);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(p[3]));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * p[4]));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * p[5]));
        matrices.translate(-side * 0.56f, 0.42f, 0.72f);
    }

    /**
     * Рисуем нож во время анимации: керамбит крутится вокруг кольца, у бабочки отдельно
     * двигаются клинок и вторая рукоять. draw рисует один предмет обычным способом игры
     */
    public static void draw(ItemStack stack, MatrixStack matrices, float side, Consumer<ItemStack> draw) {
        // с рукой нож поднят выше, иначе кулак уезжает за нижний край экрана
        boolean lifted = stack == lastCopy && Config.Module.KNIVES.active() && Config.Module.KNIVES.value("hands") > 0 && Config.Module.KNIVES.value("hands") < 3;
        matrices.push();
        if (lifted) matrices.translate(-side * 0.10f, 0.17f, -0.12f);
        one(stack, matrices, side, draw);
        hand(stack, matrices, side, draw);
        // тычковых ножей два: второй во второй руке, если она пустая
        var player = MinecraftClient.getInstance().player;
        if (stack == lastCopy && lastKnife == DAGGERS && Config.Module.KNIVES.active() && player != null
                && player.getOffHandStack().isEmpty()) {
            matrices.push();
            matrices.translate(-side * (lifted ? 0.92f : 1.12f), 0, 0);
            one(stack, matrices, side, draw);
            hand(stack, matrices, side, draw);
            matrices.pop();
        }
        matrices.pop();
    }

    /** Кулак на рукояти. Сам не крутится: крутится нож, а рука двигается целиком */
    private static void hand(ItemStack stack, MatrixStack matrices, float side, Consumer<ItemStack> draw) {
        int look = Config.Module.KNIVES.value("hands");
        if (look == 0 || look == 3 || stack != lastCopy || !Config.Module.KNIVES.active()) return;
        if (hands == null || handSource != lastCopy) {
            handSource = lastCopy;
            hands = new ItemStack[]{null, withModel(lastCopy, "hand"), withModel(lastCopy, "hand_skin")};
        }
        // модель руки сделана под одну точку рукояти, у каждого ножа сдвигаем её на свою
        float shift = (KnifeMoves.grip(lastKnife) - 17) * 0.25f * 0.7071f;
        float[] from = KnifeMoves.inHand(4.5f, 4.5f, side);
        float[] to = KnifeMoves.inHand(4.5f + shift, 4.5f + shift, side);
        matrices.push();
        matrices.translate(to[0] - from[0], to[1] - from[1], to[2] - from[2]);
        draw.accept(hands[look]);
        matrices.pop();
    }

    private static void one(ItemStack stack, MatrixStack matrices, float side, Consumer<ItemStack> draw) {
        float t = stack == lastCopy && Config.Module.KNIVES.active() ? progress() : -1;
        if (t < 0) {
            draw.accept(stack);
            return;
        }
        int knife = lastKnife;
        if (knife == 1) {
            if (parts == null) {
                parts = new ItemStack[PARTS.length];
                for (int i = 0; i < PARTS.length; i++) parts[i] = withModel(lastCopy, PARTS[i]);
            }
            float[] angles = KnifeMoves.butterfly(inspecting, t);
            matrices.push();
            draw.accept(parts[0]);
            around(matrices, side, KnifeMoves.PIVOT_A, angles[0]);
            draw.accept(parts[1]);
            around(matrices, side, KnifeMoves.PIVOT_B, angles[1]);
            draw.accept(parts[2]);
            matrices.pop();
            return;
        }
        matrices.push();
        around(matrices, side, KnifeMoves.spinPivot(knife), KnifeMoves.spin(knife, inspecting, t));
        draw.accept(stack);
        matrices.pop();
    }

    /** Поворот в плоскости ножа вокруг точки его модели */
    private static void around(MatrixStack matrices, float side, float[] point, float degrees) {
        float[] at = KnifeMoves.inHand(point[0], point[1], side);
        matrices.translate(at[0], at[1], at[2]);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-80));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(25));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(degrees));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-25));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(80));
        matrices.translate(-at[0], -at[1], -at[2]);
    }
}
