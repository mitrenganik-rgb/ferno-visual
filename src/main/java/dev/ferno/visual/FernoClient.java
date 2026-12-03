package dev.ferno.visual;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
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
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;

public class FernoClient implements ClientModInitializer {
    private static boolean menuWasDown;

    @Override
    public void onInitializeClient() {
        Config.load();
        Friends.load();
        // .friend в чате обрабатывает мод, на сервер такое сообщение не уходит
        ClientSendMessageEvents.ALLOW_CHAT.register(message -> !Friends.command(message));

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            Extras.message(message.getString());
            Notices.message(message.getString());
            if (!overlay) AutoAccept.message(message.getString());
            if (!overlay) Anims.newMessage();
        });
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) -> Anims.newMessage());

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
                Sorter.render(current, context, mouseX, mouseY);
                Shulker.render(current, context, mouseX, mouseY);
            });
            if (screen instanceof ChatScreen chat) ChatHelp.attach(chat);
            if (screen instanceof HandledScreen<?>) {
                ScreenKeyboardEvents.allowKeyPress(screen)
                        .register((current, input) -> !InventoryTools.key(current, input));
                ScreenMouseEvents.allowMouseClick(screen).register((current, click) -> !Sorter.click(current, click));
                ScreenEvents.remove(screen).register(current -> Sorter.closed());
                ScreenMouseEvents.allowMouseScroll(screen)
                        .register((current, x, y, horizontal, vertical) -> !InventoryTools.scroll(current, vertical));
            }
        });

        // и правый клик по боту на сервер не отправляем
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
                world.isClient() && Features.isBot(entity) ? ActionResult.FAIL : ActionResult.PASS);

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING
                .register(FrameSync::restore);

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
        // клавишу меню выбирают в самом меню: Настройки, внизу
        boolean menuDown = Keys.down(Config.menuKey);
        if (menuDown && !menuWasDown && client.currentScreen == null) client.setScreen(new FernoScreen());
        menuWasDown = menuDown;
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

    private boolean sprintHeld;

    /**
     * Включает бег, когда идёшь вперёд. Нажимаем саму клавишу бега, тогда игра сама решает про голод и
     * препятствия и возвращает бег после удара и остановки: раньше он иногда не включался
     */
    private void autoSprint(MinecraftClient client) {
        var player = client.player;
        boolean want = Config.Module.AUTOSPRINT.active() && player != null && client.currentScreen == null
                && client.options.forwardKey.isPressed() && !player.isSneaking() && !player.isUsingItem();
        if (want) {
            client.options.sprintKey.setPressed(true);
            sprintHeld = true;
            if (!player.isSprinting() && !player.horizontalCollision && player.getHungerManager().getFoodLevel() > 6) {
                player.setSprinting(true);
            }
        } else if (sprintHeld) {
            client.options.sprintKey.setPressed(false);
            sprintHeld = false;
        }
    }
}
