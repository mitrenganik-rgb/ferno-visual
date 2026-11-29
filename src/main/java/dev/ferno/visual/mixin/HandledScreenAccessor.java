package dev.ferno.visual.mixin;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Окна с предметами: слот под мышкой, все слоты и где стоит окно */
@Mixin(HandledScreen.class)
public interface HandledScreenAccessor {
    @Accessor("focusedSlot")
    Slot ferno$focused();

    @Accessor("handler")
    ScreenHandler ferno$handler();

    @Accessor("x")
    int ferno$x();

    @Accessor("y")
    int ferno$y();
}
