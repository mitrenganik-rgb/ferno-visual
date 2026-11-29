package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import java.util.List;

/** Mace Helper: булава в руке меняет цвет, пока перезаряжается удар. Сам предмет не меняется */
public final class Mace {
    private static ItemStack lastSource, lastCopy;
    private static int lastColor;
    private static boolean lastGlint;

    /** Копия булавы с нашей светящейся моделью. Нужна только для отрисовки */
    public static ItemStack swap(ItemStack stack) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!Config.Module.MACE.active() || mc.player == null || !stack.isOf(Items.MACE)) return stack;
        // в левой руке удара нет, её не красим
        if (stack != mc.player.getMainHandStack() && !ItemStack.areEqual(stack, mc.player.getMainHandStack())) {
            return stack;
        }
        float ready = mc.player.getAttackCooldownProgress(0f);
        int color = MaceColor.at(ready);
        boolean glint = ready >= 1f && Config.Module.MACE.flag("glint");
        if (stack != lastSource || color != lastColor || glint != lastGlint) {
            lastSource = stack;
            lastColor = color;
            lastGlint = glint;
            lastCopy = stack.copy();
            lastCopy.set(DataComponentTypes.ITEM_MODEL, Identifier.of("fernovisual", "mace_glow"));
            lastCopy.set(DataComponentTypes.CUSTOM_MODEL_DATA,
                    new CustomModelDataComponent(List.of(), List.of(), List.of(), List.of(color)));
            lastCopy.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, glint);
        }
        return lastCopy;
    }
}
