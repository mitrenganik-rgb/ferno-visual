package dev.ferno.visual.mixin;

import dev.ferno.visual.Config;
import dev.ferno.visual.HandAnim;
import dev.ferno.visual.Knives;
import dev.ferno.visual.Mace;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom hand: двигаем и меняем размер рук */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    /** Рука игры без предмета: её и рисуем под ножом, она со скином игрока */
    @Shadow
    protected abstract void renderArmHoldingItem(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                                                 float equip, float swing, Arm arm);

    /** Knives: для отрисовки подменяем меч копией с моделью ножа */
    @ModifyVariable(method = "renderFirstPersonItem", at = @At("HEAD"), argsOnly = true)
    private ItemStack ferno$knife(ItemStack stack) {
        return Mace.swap(Knives.swap(stack));
    }

    /** Knives: во время анимации нож рисуется с поворотами вокруг своих осей */
    @Redirect(method = "renderFirstPersonItem", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderItem(Lnet/minecraft/entity/LivingEntity;"
                    + "Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;"
                    + "Lnet/minecraft/client/util/math/MatrixStack;"
                    + "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V"))
    private void ferno$parts(HeldItemRenderer self, LivingEntity entity, ItemStack stack, ItemDisplayContext mode,
                             MatrixStack matrices, OrderedRenderCommandQueue queue, int light) {
        float side = mode == ItemDisplayContext.FIRST_PERSON_LEFT_HAND ? -1f : 1f;
        Knives.draw(stack, matrices, side,
                part -> self.renderItem(entity, part, mode, matrices, queue, light));
    }

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void ferno$before(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand,
                              float swing, ItemStack item, float equip, MatrixStack matrices,
                              OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        matrices.push();
        Arm arm = hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        float side = arm == Arm.RIGHT ? 1f : -1f;
        if (hand == Hand.MAIN_HAND && Knives.isKnife(player.getMainHandStack())) Knives.animate(matrices, side, swing);
        if (hand == Hand.MAIN_HAND) HandAnim.apply(matrices, side, swing);
        Config.Module m = Config.Module.HAND;
        if (!m.active()) {
            ferno$arms(player, hand, arm, swing, equip, matrices, queue, light);
            return;
        }
        float size = m.value("size") / 100f;
        float x = side * (0.56f + m.value("x") / 100f);
        float y = -0.52f + m.value("y") / 100f;
        float z = -0.72f - m.value("z") / 100f;
        // меняем размер вокруг самой руки, а не вокруг камеры
        matrices.translate(x, y, z);
        matrices.scale(size, size, size);
        matrices.translate(-side * 0.56f, 0.52f, 0.72f);
        ferno$arms(player, hand, arm, swing, equip, matrices, queue, light);
    }

    /** Knives: настоящая рука как в Minecraft под ножом. У тычков вторая рука с другой стороны */
    private void ferno$arms(AbstractClientPlayerEntity player, Hand hand, Arm arm, float swing, float equip,
                            MatrixStack matrices, OrderedRenderCommandQueue queue, int light) {
        if (hand != Hand.MAIN_HAND || !Knives.vanillaArm(player.getMainHandStack())) return;
        renderArmHoldingItem(matrices, queue, light, equip, swing, arm);
        if (Knives.twoKnives() && player.getOffHandStack().isEmpty()) {
            renderArmHoldingItem(matrices, queue, light, equip, swing, arm.getOpposite());
        }
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
    private void ferno$after(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand,
                             float swing, ItemStack item, float equip, MatrixStack matrices,
                             OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        matrices.pop();
    }
}
