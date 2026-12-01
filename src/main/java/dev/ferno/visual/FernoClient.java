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
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class FernoClient implements ClientModInitializer {
    private static KeyBinding menuKey;

    @Override
    public void onInitializeClient() {
        Config.load();
        Friends.load();
        // .friend в чате обрабатывает мод, на сервер такое сообщение не уходит
        ClientSendMessageEvents.ALLOW_CHAT.register(message -> !Friends.command(message));

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            Extras.message(message.getString());
            if (!overlay) Anims.newMessage();
        });
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) -> Anims.newMessage());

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

        HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR, vanilla -> (context, tick) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (HotbarHud.replaces(mc)) {
                Draw.hudFade(true);
                HotbarHud.render(context, mc);
                Draw.hudFade(false);
            }
            else vanilla.render(context, tick);
        });
        HudElementRegistry.replaceElement(VanillaHudElements.CHAT, vanilla -> (context, tick) -> {
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(0f, Anims.chatShift());
            vanilla.render(context, tick);
            context.getMatrices().popMatrix();
        });
        HudElementRegistry.replaceElement(VanillaHudElements.PLAYER_LIST, vanilla -> (context, tick) -> {
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(0f, -Anims.tabShift());
            vanilla.render(context, tick);
            context.getMatrices().popMatrix();
        });

        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            ScreenEvents.afterRender(screen).register((current, context, mouseX, mouseY, delta) -> {
                AucHelper.render(current, context);
                InventoryTools.render(current, context);
                Shulker.render(current, context, mouseX, mouseY);
            });
            if (screen instanceof ChatScreen chat) ChatHelp.attach(chat);
            if (screen instanceof HandledScreen<?>) {
                ScreenKeyboardEvents.allowKeyPress(screen)
                        .register((current, input) -> !InventoryTools.key(current, input));
                ScreenMouseEvents.allowMouseScroll(screen)
                        .register((current, x, y, horizontal, vertical) -> !InventoryTools.scroll(current, vertical));
            }
        });

        // и правый клик по боту на сервер не отправляем
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
                world.isClient() && Features.isBot(entity) ? ActionResult.FAIL : ActionResult.PASS);

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient() && !player.isSpectator()) {
                // друга не бьём: удар отменяется ещё до отправки на сервер
                if (Config.Module.NOFRIENDHIT.active() && entity instanceof PlayerEntity friend
                        && Friends.is(friend.getName().getString())) {
                    return ActionResult.FAIL;
                }
                Features.onAttack(entity);
                // удар по боту засчитываем только у себя: FAIL значит, что на сервер ничего не уйдёт
                if (Features.isBot(entity)) return ActionResult.FAIL;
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
        Sounds.tick(client);
        Optimizer.tick(client);
        autoSprint(client);
        Features.tick(client);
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
