package dev.ferno.visual;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.RabbitEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** Всё, что происходит каждый тик */
public final class Features {
    private static final Random random = Random.create();
    private static final Map<Config.Module, Boolean> held = new EnumMap<>(Config.Module.class);

    // цели, по которым ты бил: для Target ESP и Kill effect
    private static final Map<Entity, Long> attacked = new HashMap<>();
    private static Entity lastTarget;
    private static long lastHit;

    private static int appliedHitColor = 0xB2FF0000;
    private static boolean grassHidden;
    private static long lastSwap;

    private static ClientWorld botWorld;
    private static OtherClientPlayerEntity bot;
    private static float botHealth = 20;

    private static ClientWorld petWorld;
    private static RabbitEntity pet;
    private static int petHop;

    // свободный обзор
    public static boolean freeLook;
    public static float lookYaw, lookPitch;
    private static Perspective beforeLook;
    private static final long RETURN = 220;
    private static long released;

    /** Угол камеры по одной оси: во время обзора свой, после него плавно догоняет игрока */
    public static float camera(float player, boolean yaw) {
        float look = yaw ? lookYaw : lookPitch;
        if (freeLook) return look;
        float part = (System.currentTimeMillis() - released) / (float) RETURN;
        if (part >= 1) return player;
        float left = (1 - part) * (1 - part) * (1 - part);
        float difference = look - player;
        if (yaw) {
            // идём коротким путём, а не через полный круг
            difference %= 360;
            if (difference > 180) difference -= 360;
            if (difference < -180) difference += 360;
        }
        return player + difference * left;
    }

    public static Entity lastTarget() {
        return System.currentTimeMillis() - lastHit < Config.Module.TARGETESP.value("time") * 1000L
                ? lastTarget : null;
    }

    /** Прячем ли верхнюю половину высокой травы */
    public static boolean hideGrass() {
        return grassHidden;
    }

    public static boolean noRender(String what) {
        return Config.Module.NORENDER.active() && Config.Module.NORENDER.flag(what);
    }

    /** Убирать слепоту, темноту и тошноту с экрана. На FunTime это запрещено */
    public static boolean hideBadEffects() {
        return noRender("effects") && !Config.onFuntime();
    }

    public static void tick(MinecraftClient mc) {
        binds(mc);
        freeLook(mc);
        fog(mc);
        grass(mc);
        hitColor(mc);
        Glint.tick(mc);
        Extras.tick(mc);
        JumpCircles.tick(mc);
        Weather.tick(mc);
        if (mc.player == null || mc.world == null) {
            bot = null;
            pet = null;
            attacked.clear();
            Effects.clear();
            Emotes.stop();
            lastTarget = null;
            return;
        }
        if (mc.isPaused()) return;
        // Затемнение вардена на FunTime запрещено, поэтому там не убираем
        if (noRender("warden") && !Config.onFuntime()) {
            mc.player.removeStatusEffectInternal(StatusEffects.DARKNESS);
        }
        // темнота и тошнота это только картинка. Слепоту не снимаем, а убираем её туман (миксин)
        if (hideBadEffects()) {
            mc.player.removeStatusEffectInternal(StatusEffects.DARKNESS);
            mc.player.removeStatusEffectInternal(StatusEffects.NAUSEA);
        }
        fakePlayer(mc);
        patrik(mc);
        kills(mc);
        fire(mc);
        Effects.tick(mc);
        Knives.tick(mc);
        Emotes.tick(mc);
        Falls.tick(mc);
    }

    private static void binds(MinecraftClient mc) {
        for (Config.Module m : Config.Module.values()) {
            if (m.bind == 0) continue;
            boolean down = Keys.down(m.bind);
            boolean was = held.getOrDefault(m, false);
            held.put(m, down);
            if (!down || was || mc.currentScreen != null || mc.player == null) continue;
            if (m == Config.Module.AUTOSWAP) {
                swap(mc);
            } else if (m == Config.Module.EMOTES) {
                if (m.enabled) mc.setScreen(new EmoteWheel());
            } else {
                m.enabled = !m.enabled;
                Config.save();
                // если watermark включён, уведомление покажет он
                if (!Config.Module.WATERMARK.active()) {
                    message(mc, m.title + (m.enabled ? ": включено" : ": выключено"));
                }
            }
        }
    }

    /** Чтобы клавиша, зажатая в момент настройки, не сработала сразу */
    public static void ignoreHeld(Config.Module m) {
        held.put(m, true);
    }

    private static void message(MinecraftClient mc, String text) {
        if (mc.player != null) mc.player.sendMessage(Draw.styled("FERNO • " + text), true);
    }

    /** Одно нажатие: один обмен предмета с левой рукой */
    private static void swap(MinecraftClient mc) {
        Config.Module m = Config.Module.AUTOSWAP;
        ClientPlayerEntity player = mc.player;
        if (!m.enabled || player == null || mc.interactionManager == null) return;
        if (!m.active()) {
            message(mc, "Auto swap на FunTime выключен: свап предметов там в списке запретов");
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastSwap < 60 || player.currentScreenHandler != player.playerScreenHandler) return;
        boolean wantSphere = player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING);
        for (int i = 0; i < 36; i++) {
            ItemStack stack = player.getInventory().getStack(i);
            // сфера это голова игрока
            if (stack.isOf(wantSphere ? Items.PLAYER_HEAD : Items.TOTEM_OF_UNDYING)) {
                int slot = i < 9 ? 36 + i : i;
                mc.interactionManager.clickSlot(player.playerScreenHandler.syncId, slot, 40,
                        SlotActionType.SWAP, player);
                lastSwap = now;
                message(mc, wantSphere ? "В левой руке сфера" : "В левой руке тотем");
                return;
            }
        }
        message(mc, wantSphere ? "Нет сферы в инвентаре" : "Нет тотема в инвентаре");
    }

    private static void freeLook(MinecraftClient mc) {
        boolean want = mc.player != null && mc.currentScreen == null && Config.Module.CAMERA.active()
                && Keys.down(Config.Module.CAMERA.value("freelook"));
        if (want && !freeLook) {
            lookYaw = mc.player.getYaw();
            lookPitch = mc.player.getPitch();
            beforeLook = mc.options.getPerspective();
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            freeLook = true;
        } else if (!want && freeLook) {
            freeLook = false;
            released = System.currentTimeMillis();
            if (beforeLook != null) mc.options.setPerspective(beforeLook);
        }
    }

    private static boolean fogRemoved;

    private static void fog(MinecraftClient mc) {
        // в лаве, снегу и при слепоте туман оставляем; на FunTime тоже
        boolean want = Config.Module.CAMERA.active() && Config.Module.CAMERA.flag("nofog")
                && mc.player != null && !Config.onFuntime()
                && !mc.player.isInLava() && !mc.player.inPowderSnow
                && !mc.player.hasStatusEffect(StatusEffects.BLINDNESS)
                && !mc.player.hasStatusEffect(StatusEffects.DARKNESS);
        if (want == fogRemoved) return;
        boolean enabled = FogRenderer.toggleFog();
        if (enabled == want) FogRenderer.toggleFog();
        fogRemoved = want;
    }

    private static void grass(MinecraftClient mc) {
        boolean want = noRender("grass");
        if (want == grassHidden) return;
        grassHidden = want;
        if (mc.world != null) mc.worldRenderer.reload();
    }

    private static void hitColor(MinecraftClient mc) {
        if (mc.gameRenderer == null) return;
        int want = 0xB2FF0000;
        Config.Module m = Config.Module.HITCOLOR;
        if (m.active()) {
            // прозрачность в этой текстуре работает наоборот: чем меньше, тем ярче цвет
            int a = 255 - m.value("power") * 255 / 100;
            want = Draw.alpha(Config.tint(m.value("color")), a);
        }
        if (want == appliedHitColor) return;
        var texture = ((dev.ferno.visual.mixin.OverlayTextureAccessor) mc.gameRenderer.getOverlayTexture())
                .ferno$texture();
        var image = texture.getImage();
        if (image == null) return;
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 16; x++) image.setColorArgb(x, y, want);
        }
        texture.upload();
        appliedHitColor = want;
    }

    // ───── Fake Player: существует только у тебя, на сервер о нём ничего не уходит ─────

    private static void removeBot() {
        if (bot != null && botWorld != null) botWorld.removeEntity(bot.getId(), Entity.RemovalReason.DISCARDED);
        bot = null;
    }

    private static void fakePlayer(MinecraftClient mc) {
        Config.Module m = Config.Module.FAKEPLAYER;
        if (bot != null && botWorld != mc.world) bot = null;
        if (!m.active()) {
            removeBot();
            return;
        }
        if (bot != null) return;
        botWorld = mc.world;
        bot = new OtherClientPlayerEntity(mc.world, new GameProfile(UUID.randomUUID(), "FernoBot"));
        bot.setId(-777001);
        bot.copyPositionAndRotation(mc.player);
        bot.setHeadYaw(mc.player.getYaw());
        bot.setBodyYaw(mc.player.getYaw());
        if (m.flag("armor")) {
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                    EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                bot.equipStack(slot, mc.player.getEquippedStack(slot).copy());
            }
        }
        botHealth = 20;
        mc.world.addEntity(bot);
    }

    public static boolean isBot(Entity entity) {
        return bot != null && entity == bot;
    }

    public static void moveBot() {
        removeBot(); // на следующем тике появится рядом с тобой
    }

    private static void hitBot(MinecraftClient mc) {
        float charge = mc.player.getAttackCooldownProgress(0.5f);
        float damage = 1 + 5 * charge;
        botHealth -= damage;
        bot.hurtTime = bot.maxHurtTime = 10;
        bot.animateDamage(mc.player.getYaw());
        mc.world.playSoundClient(SoundEvents.ENTITY_PLAYER_HURT, SoundCategory.PLAYERS, 1f, 1f);
        if (botHealth <= 0) {
            defeated(mc, bot);
            // на боте можно проверить и эффект тотема
            if (Config.Module.TOTEMFX.active()) Effects.totem(bot);
            botHealth = 20;
            message(mc, "FernoBot побеждён! Здоровье восстановлено");
        } else {
            message(mc, "FernoBot: " + (int) Math.ceil(botHealth) + " / 20");
        }
    }

    // ───── Patrik ─────

    private static void removePet() {
        if (pet != null && petWorld != null) petWorld.removeEntity(pet.getId(), Entity.RemovalReason.DISCARDED);
        pet = null;
    }

    private static void patrik(MinecraftClient mc) {
        Config.Module m = Config.Module.PATRIK;
        if (pet != null && petWorld != mc.world) pet = null;
        if (!m.active()) {
            removePet();
            return;
        }
        ClientPlayerEntity owner = mc.player;
        if (pet == null) {
            petWorld = mc.world;
            pet = new RabbitEntity(EntityType.RABBIT, mc.world) {
                @Override
                public boolean canHit() {
                    return false; // чтобы заяц не мешал бить и ставить блоки
                }

                @Override
                public boolean isPushable() {
                    return false;
                }
            };
            pet.setId(-777002);
            pet.setNoGravity(true);
            pet.setSilent(true);
            pet.refreshPositionAndAngles(owner.getX() + 1, owner.getY(), owner.getZ() + 1, 0, 0);
            mc.world.addEntity(pet);
        }
        pet.setCustomName(Text.literal("Patrik"));
        pet.setCustomNameVisible(m.flag("name"));

        double dx = owner.getX() - pet.getX(), dz = owner.getZ() - pet.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance > 14 || Math.abs(owner.getY() - pet.getY()) > 8) {
            pet.refreshPositionAndAngles(owner.getX() + 1, owner.getY(), owner.getZ(), owner.getYaw(), 0);
            return;
        }
        double step = distance > 2.2 ? Math.min(distance - 2.2, 0.38) : 0;
        double x = pet.getX(), z = pet.getZ();
        if (step > 0.01) {
            x += dx / distance * step;
            z += dz / distance * step;
            petHop++;
        } else {
            petHop = 0;
        }
        double ground = ground(mc, x, owner.getY(), z, owner);
        double hop = step > 0.01 ? Math.abs(Math.sin(petHop * Math.PI / 6)) * 0.35 : 0;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        pet.setPosition(x, ground + hop, z);
        pet.setYaw(yaw);
        pet.setHeadYaw(yaw);
        pet.setBodyYaw(yaw);
    }

    private static double ground(MinecraftClient mc, double x, double y, double z, Entity owner) {
        var hit = mc.world.raycast(new net.minecraft.world.RaycastContext(
                new Vec3d(x, y + 1.2, z), new Vec3d(x, y - 4, z),
                net.minecraft.world.RaycastContext.ShapeType.COLLIDER,
                net.minecraft.world.RaycastContext.FluidHandling.NONE, owner));
        return hit.getType() == net.minecraft.util.hit.HitResult.Type.MISS ? y : hit.getPos().y;
    }

    // ───── Удары ─────

    public static void onAttack(Entity target) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) return;
        if (Config.Module.HIT.active()) burst(mc, target);
        if (target instanceof LivingEntity) {
            lastTarget = target;
            lastHit = System.currentTimeMillis();
            attacked.put(target, lastHit);
        }
        if (target instanceof LivingEntity && Config.Module.SPLASH.active()) Effects.splash(mc, target);
        if (target == bot) hitBot(mc);
    }

    private static void burst(MinecraftClient mc, Entity target) {
        SimpleParticleType[] types = {ParticleTypes.FLAME, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.CRIT,
                ParticleTypes.HEART, ParticleTypes.END_ROD};
        int style = Config.Module.HIT.value("style");
        int amount = style == 3 ? Config.Module.HIT.value("amount") / 3 : Config.Module.HIT.value("amount");
        for (int i = 0; i < amount; i++) {
            mc.world.addParticleClient(types[style],
                    target.getX() + (random.nextDouble() - 0.5) * 0.5, target.getY() + target.getHeight() * 0.6,
                    target.getZ() + (random.nextDouble() - 0.5) * 0.5,
                    (random.nextDouble() - 0.5) * 0.25, random.nextDouble() * 0.15, (random.nextDouble() - 0.5) * 0.25);
        }
    }

    private static void kills(MinecraftClient mc) {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<Entity, Long>> it = attacked.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            Entity e = entry.getKey();
            if (e != bot && e instanceof LivingEntity living && living.isDead()) {
                defeated(mc, e);
                it.remove();
            } else if (now - entry.getValue() > 6000 || e.isRemoved()) {
                it.remove();
            }
        }
    }

    private static void defeated(MinecraftClient mc, Entity target) {
        killEffect(mc, target);
        if (Config.Module.AFTERGLOW.active()) Effects.afterglow(target);
    }

    /** У кого-то сработал тотем: об этом сообщает сам сервер */
    public static void onTotem(Entity entity) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!Config.Module.TOTEMFX.active() || !(entity instanceof LivingEntity)) return;
        if (entity == mc.player && !Config.Module.TOTEMFX.flag("self")) return;
        Effects.totem(entity);
    }

    public static Entity bot() {
        return bot;
    }

    private static void killEffect(MinecraftClient mc, Entity target) {
        Config.Module m = Config.Module.KILL;
        if (!m.active()) return;
        int style = m.value("style");
        SimpleParticleType[] types = {ParticleTypes.FLAME, ParticleTypes.SOUL_FIRE_FLAME,
                ParticleTypes.TOTEM_OF_UNDYING, ParticleTypes.HEART};
        int amount = style == 3 ? 20 : 90;
        for (int i = 0; i < amount; i++) {
            double angle = i * 0.45;
            double radius = style <= 1 ? 0.45 : random.nextDouble() * 0.8;
            mc.world.addParticleClient(types[style],
                    target.getX() + Math.cos(angle) * radius,
                    target.getY() + random.nextDouble() * (style <= 1 ? 2.6 : 1.5),
                    target.getZ() + Math.sin(angle) * radius,
                    Math.cos(angle) * 0.02, 0.06 + random.nextDouble() * (style == 2 ? 0.5 : 0.1),
                    Math.sin(angle) * 0.02);
        }
        WorldFx.wave(new Vec3d(target.getX(), target.getY(), target.getZ()));
        if (m.flag("sound")) {
            mc.world.playSoundClient(SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, SoundCategory.PLAYERS, 1f, 1f);
        }
    }

    private static void fire(MinecraftClient mc) {
        if (!Config.Module.FIRE.active() || random.nextInt(10) >= Config.Module.FIRE.value("density")) return;
        mc.world.addParticleClient(ParticleTypes.SMALL_FLAME,
                mc.player.getX() + (random.nextDouble() - 0.5) * 5,
                mc.player.getY() + random.nextDouble() * 0.6,
                mc.player.getZ() + (random.nextDouble() - 0.5) * 5,
                0, 0.02, 0);
    }
}
