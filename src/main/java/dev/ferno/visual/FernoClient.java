package dev.ferno.visual;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.random.Random;
import org.lwjgl.glfw.GLFW;

public class FernoClient implements ClientModInitializer {
    private static KeyBinding menuKey;
    private final Random random = Random.create();

    @Override
    public void onInitializeClient() {
        Config.load();

        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("fernovisual", "main"));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.fernovisual.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));

        HudElementRegistry.addLast(Identifier.of("fernovisual", "hud"), Hud::render);
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, vanilla -> (context, tick) -> {
            if (Config.Module.CROSSHAIR.enabled && MinecraftClient.getInstance().options.getPerspective().isFirstPerson()) {
                Hud.crosshair(context);
            } else {
                vanilla.render(context, tick);
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);

        // Только красивые частицы на своём клиенте, на бой они не влияют
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient() && Config.Module.HIT.enabled && !player.isSpectator()) burst(entity);
            return ActionResult.PASS;
        });
    }

    private void tick(MinecraftClient client) {
        while (menuKey.wasPressed()) {
            if (client.currentScreen == null) client.setScreen(new FernoScreen());
        }
        Optimizer.tick(client);
        autoSprint(client);
        if (Config.Module.PREDICT.enabled && !client.isPaused()) Predictions.tick(client);
        // Угли вокруг своего персонажа
        if (Config.Module.FIRE.enabled && client.world != null && client.player != null
                && !client.isPaused() && random.nextInt(3) == 0) {
            client.world.addParticleClient(ParticleTypes.SMALL_FLAME,
                    client.player.getX() + (random.nextDouble() - 0.5) * 5,
                    client.player.getY() + random.nextDouble() * 0.6,
                    client.player.getZ() + (random.nextDouble() - 0.5) * 5,
                    0, 0.02, 0);
        }
    }

    /** Включает бег, когда идёшь вперёд. Те же условия, что и у обычного бега */
    private void autoSprint(MinecraftClient client) {
        var player = client.player;
        if (!Config.Module.AUTOSPRINT.enabled || player == null || client.currentScreen != null) return;
        if (client.options.forwardKey.isPressed() && !player.isSneaking() && !player.isUsingItem()
                && !player.horizontalCollision && player.getHungerManager().getFoodLevel() > 6
                && !player.isSprinting()) {
            player.setSprinting(true);
        }
    }

    private void burst(Entity target) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null) return;
        for (int i = 0; i < 18; i++) {
            client.world.addParticleClient(ParticleTypes.FLAME,
                    target.getX(), target.getY() + target.getHeight() * 0.6, target.getZ(),
                    (random.nextDouble() - 0.5) * 0.25, random.nextDouble() * 0.15, (random.nextDouble() - 0.5) * 0.25);
        }
    }
}
