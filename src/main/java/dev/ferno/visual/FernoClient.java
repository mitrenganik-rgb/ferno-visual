package dev.ferno.visual;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class FernoClient implements ClientModInitializer {
    private static KeyBinding menuKey;
    private int triggerBotTicks;

    @Override
    public void onInitializeClient() {
        Config.load();
        Friends.load();
        // .friend в чате обрабатывает мод, на сервер такое сообщение не уходит
        ClientSendMessageEvents.ALLOW_CHAT.register(message -> !Friends.command(message));

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> Extras.message(message.getString()));

        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("fernovisual", "main"));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.fernovisual.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));

        HudElementRegistry.addLast(Identifier.of("fernovisual", "hud"), Hud::render);
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, vanilla -> (context, tick) -> {
            if (Config.Module.CROSSHAIR.active() && MinecraftClient.getInstance().options.getPerspective().isFirstPerson()) {
                Hud.crosshair(context);
            } else {
                vanilla.render(context, tick);
            }
        });

        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            ScreenEvents.afterRender(screen).register((current, context, mouseX, mouseY, delta) -> {
                AucHelper.render(current, context);
                InventoryTools.render(current, context);
                Shulker.render(current, context, mouseX, mouseY);
            });
            if (screen instanceof HandledScreen<?>) {
                ScreenKeyboardEvents.allowKeyPress(screen)
                        .register((current, input) -> !InventoryTools.key(current, input));
                ScreenMouseEvents.allowMouseScroll(screen)
                        .register((current, x, y, horizontal, vertical) -> !InventoryTools.scroll(current, vertical));
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient() && !player.isSpectator()) {
                Features.onAttack(entity);
                Extras.onAttack(entity);
            }
            return ActionResult.PASS;
        });
    }

    private void tick(MinecraftClient client) {
        while (menuKey.wasPressed()) {
            if (client.currentScreen == null) client.setScreen(new FernoScreen());
        }
        // Вместо обычного главного меню показываем своё
        if (Config.customMenu && !FernoMenu.showVanilla && client.currentScreen != null
                && client.currentScreen.getClass() == TitleScreen.class) {
            client.setScreen(new FernoMenu());
        }
        Optimizer.tick(client);
        autoSprint(client);
        Features.tick(client);
        triggerBot(client);
    }

    /** TriggerBot: атакует игрока, если он находится прямо под прицелом. */
    private void triggerBot(MinecraftClient client) {
        Config.Module module = Config.Module.TRIGGERBOT;
        if (!module.active() || client.player == null || client.world == null || client.currentScreen != null) {
            triggerBotTicks = 0;
            return;
        }
        if (!(client.crosshairTarget instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof LivingEntity target)
                || target == client.player || !target.isAlive() || client.player.isSpectator()
                || module.flag("players") && !(target instanceof PlayerEntity)) {
            triggerBotTicks = 0;
            return;
        }
        triggerBotTicks++;
        if (triggerBotTicks >= module.value("delay")
                && client.player.getAttackCooldownProgress(0.5f) >= 1.0f) {
            client.doAttack();
            triggerBotTicks = 0;
        }
    }

    /** Включает бег, когда идёшь вперёд. Те же условия, что и у обычного бега */
    private void autoSprint(MinecraftClient client) {
        var player = client.player;
        if (!Config.Module.AUTOSPRINT.active() || player == null || client.currentScreen != null) return;
        if (client.options.forwardKey.isPressed() && !player.isSneaking() && !player.isUsingItem()
                && !player.horizontalCollision && player.getHungerManager().getFoodLevel() > 6
                && !player.isSprinting()) {
            player.setSprinting(true);
        }
    }
}
