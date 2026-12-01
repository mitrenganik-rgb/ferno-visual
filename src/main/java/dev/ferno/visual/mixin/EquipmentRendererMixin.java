package dev.ferno.visual.mixin;

import dev.ferno.visual.Tints;
import net.minecraft.client.model.Model;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.equipment.EquipmentModel;
import net.minecraft.client.render.entity.equipment.EquipmentRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Armor color: перекрашивает твою броню */
@Mixin(EquipmentRenderer.class)
public class EquipmentRendererMixin {
    private static final String RENDER = "render(Lnet/minecraft/client/render/entity/equipment/EquipmentModel$LayerType;"
            + "Lnet/minecraft/registry/RegistryKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;"
            + "Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/util/math/MatrixStack;"
            + "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/util/Identifier;II)V";

    /** Подменяем материал на белую заготовку. Цвет берём здесь же: порядок вставок в начале метода не важен */
    @ModifyVariable(method = RENDER, at = @At("HEAD"), argsOnly = true)
    private RegistryKey<?> ferno$asset(RegistryKey<?> asset, EquipmentModel.LayerType type, RegistryKey<?> same,
                                       Model<?> model, Object state, ItemStack stack, MatrixStack matrices,
                                       OrderedRenderCommandQueue queue, int light, Identifier texture, int outline,
                                       int order) {
        if (type == EquipmentModel.LayerType.WINGS) return asset;
        Tints.begin(state, stack);
        return Tints.asset(asset, stack);
    }

    @Inject(method = RENDER, at = @At("HEAD"))
    private void ferno$begin(EquipmentModel.LayerType type, RegistryKey<?> asset, Model<?> model, Object state,
                             ItemStack stack, MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                             Identifier texture, int outline, int order, CallbackInfo info) {
        // элитры не красим, чтобы был виден плащ
        if (type != EquipmentModel.LayerType.WINGS) Tints.begin(state, stack);
    }

    @Inject(method = RENDER, at = @At("RETURN"))
    private void ferno$end(EquipmentModel.LayerType type, RegistryKey<?> asset, Model<?> model, Object state,
                           ItemStack stack, MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                           Identifier texture, int outline, int order, CallbackInfo info) {
        Tints.end();
    }

    @Inject(method = "getDyeColor", at = @At("RETURN"), cancellable = true)
    private static void ferno$color(EquipmentModel.Layer layer, int dye, CallbackInfoReturnable<Integer> info) {
        // 0 значит «этот слой не рисовать», такое не трогаем
        if (Tints.armor() != 0 && info.getReturnValueI() != 0) info.setReturnValue(Tints.armor());
    }
}
