package kmod.com.ucdmrpg.progress;

import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.character.Characters;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** As passivas que não são sobre dano: fôlego na água, visão, quedas, fome, mineração e a teimosia do revenant. */
public final class Perks {
    /** quando o revenant de cada jogador pode voltar de novo (tempo de jogo). */
    private static final Map<UUID, Long> REVIVED = new HashMap<>();
    private static final int REVIVE_WAIT = 20 * 180;

    private Perks() {
    }

    private static void modifier(ServerPlayer player, Holder<Attribute> type, String id, double value,
                                 AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(type);
        if (instance == null) {
            return;
        }
        if (value == 0) {
            instance.removeModifier(UcdmRpg.id(id));
        } else {
            instance.addOrUpdateTransientModifier(new AttributeModifier(UcdmRpg.id(id), value, operation));
        }
    }

    private static void effect(ServerPlayer player, Holder<MobEffect> effect, int ticks, int level) {
        player.addEffect(new MobEffectInstance(effect, ticks, level, true, false, true));
    }

    private static void apply(ServerPlayer player, CharacterSheet sheet) {
        String race = sheet.race();
        boolean ondina = race.equals("ondina");
        modifier(player, Attributes.KNOCKBACK_RESISTANCE, "perk_hide", race.equals("beast") ? 0.4 : 0,
                AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.WATER_MOVEMENT_EFFICIENCY, "perk_gills", ondina ? 0.8 : 0,
                AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.BLOCK_BREAK_SPEED, "perk_miner", sheet.origin().equals("caves") ? 0.2 : 0,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modifier(player, Attributes.FALL_DAMAGE_MULTIPLIER, "perk_void", sheet.origin().equals("frontier") ? -0.75 : 0,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        boolean cat = race.equals("demihuman") && sheet.variant().equals("cat");
        modifier(player, Attributes.SAFE_FALL_DISTANCE, "perk_cat", cat ? 8 : 0, AttributeModifier.Operation.ADD_VALUE);
        if (ondina) {
            effect(player, MobEffects.WATER_BREATHING, 60, 0);
            if (player.isInWater()) {
                effect(player, MobEffects.DOLPHINS_GRACE, 60, 0);
                if (player.isSwimming()) {
                    ServerLevel level = player.level();
                    level.sendParticles(ParticleTypes.NAUTILUS, player.getX(), player.getY() + 0.4, player.getZ(), 2,
                            0.3, 0.2, 0.3, 0.1);
                }
            }
        }
        if (race.equals("demihuman") && sheet.variant().equals("fox")) {
            effect(player, MobEffects.NIGHT_VISION, 320, 0);
        }
    }

    private static void tick(ServerPlayer player) {
        if (!Characters.has(player) || !player.isAlive()) {
            return;
        }
        CharacterSheet sheet = player.getAttached(Characters.SHEET);
        if (player.tickCount % 20 == 0) {
            apply(player, sheet);
        }
        // vila: a fome demora mais (um respiro de saturação de tempos em tempos)
        if (sheet.origin().equals("village") && player.tickCount % 600 == 0 && player.getFoodData().getFoodLevel() > 0) {
            var food = player.getFoodData();
            food.setSaturation(Math.min(food.getFoodLevel(), food.getSaturationLevel() + 1));
        }
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                tick(player);
            }
        });
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (!(entity instanceof ServerPlayer player) || !Characters.has(player)
                    || !player.getAttached(Characters.SHEET).race().equals("revenant")) {
                return true;
            }
            ServerLevel level = player.level();
            long now = level.getGameTime();
            Long ready = REVIVED.get(player.getUUID());
            if (ready != null && now < ready && ready - now <= REVIVE_WAIT) {
                return true;
            }
            REVIVED.put(player.getUUID(), now + REVIVE_WAIT);
            // morto por outro jogador volta com menos vida: a teimosia da raça não decide uma luta
            float back = source.getEntity() instanceof Player ? 0.15f : 0.3f;
            player.setHealth(Math.max(2, player.getMaxHealth() * back));
            effect(player, MobEffects.RESISTANCE, 60, 2);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX(), player.getY() + 1, player.getZ(), 50,
                    0.4, 0.8, 0.4, 0.12);
            level.playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.7f, 0.7f);
            player.sendOverlayMessage(Component.translatable("message.ucdmrpg.revived"));
            return false;
        });
        // sucateiro: monstros às vezes deixam peças
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof Enemy && source.getEntity() instanceof ServerPlayer player && Characters.has(player)
                    && player.getAttached(Characters.SHEET).clazz().equals("tinker")
                    && player.getRandom().nextFloat() < 0.25f) {
                ServerLevel level = player.level();
                entity.spawnAtLocation(level, new ItemStack(player.getRandom().nextBoolean() ? Items.IRON_NUGGET
                        : Items.REDSTONE, 1 + player.getRandom().nextInt(3)));
            }
        });
    }
}
