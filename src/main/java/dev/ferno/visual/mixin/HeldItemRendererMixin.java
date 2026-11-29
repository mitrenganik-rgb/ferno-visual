package dev.ferno.visual.mixin;

import dev.ferno.visual.Config;
import dev.ferno.visual.Knives;
import dev.ferno.visual.Mace;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom hand: двигаем и меняем размер рук */
@Mixin(HeldItemRenderer.class)
public class HeldItemRendererMixin {
    /** Knives: для отрисовки подменяем меч копией с моделью ножа */
    @ModifyVariable(method = "renderFirstPersonItem", at = @At("HEAD"), argsOnly = true)
    private ItemStack ferno$knife(ItemStack stack) {
        return Mace.swap(Knives.swap(stack));
    }

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void ferno$before(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand,
                              float swing, ItemStack item, float equip, MatrixStack matrices,
                              OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        matrices.push();
        Arm arm = hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        float side = arm == Arm.RIGHT ? 1f : -1f;
        if (hand == Hand.MAIN_HAND && Knives.isKnife(player.getMainHandStack())) Knives.animate(matrices, side);
        Config.Module m = Config.Module.HAND;
        if (!m.active()) return;
        float size = m.value("size") / 100f;
        float x = side * (0.56f + m.value("x") / 100f);
        float y = -0.52f + m.value("y") / 100f;
        float z = -0.72f - m.value("z") / 100f;
        // меняем размер вокруг самой руки, а не вокруг камеры
        matrices.translate(x, y, z);
        matrices.scale(size, size, size);
        matrices.translate(-side * 0.56f, 0.52f, 0.72f);
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
    private void ferno$after(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand,
                             float swing, ItemStack item, float equip, MatrixStack matrices,
                             OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        matrices.pop();
    }
}
