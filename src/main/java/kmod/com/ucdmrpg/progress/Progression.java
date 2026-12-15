package kmod.com.ucdmrpg.progress;

import com.mojang.brigadier.arguments.LongArgumentType;
import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.character.Attribute;
import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.combat.Combat;
import kmod.com.ucdmrpg.cyber.Cyberware;
import kmod.com.ucdmrpg.combat.Fx;
import kmod.com.ucdmrpg.particle.ModParticles;
import kmod.com.ucdmrpg.skill.Cooldowns;
import kmod.com.ucdmrpg.skill.Skill;
import kmod.com.ucdmrpg.skill.SkillTree;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Lado do servidor do treino: ganhar pontos, gastar, liberar poder, regenerar e aplicar os atributos. */
public final class Progression {
    public static final AttachmentType<Progress> PROGRESS = AttachmentRegistry.create(UcdmRpg.id("progress"),
            builder -> builder.persistent(Progress.CODEC).copyOnDeath()
                    .syncWith(Progress.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));
    public static final AttachmentType<Vitals> VITALS = AttachmentRegistry.create(UcdmRpg.id("vitals"),
            builder -> builder.syncWith(Vitals.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

    public static final AttachmentType<Cooldowns> COOLDOWNS = AttachmentRegistry.create(UcdmRpg.id("cooldowns"),
            builder -> builder.syncWith(Cooldowns.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

    public static Cooldowns cooldowns(LivingEntity player) {
        Cooldowns cooldowns = player.getAttached(COOLDOWNS);
        return cooldowns == null ? Cooldowns.NONE : cooldowns;
    }

    /** estado que só o servidor usa e que não precisa ser salvo. */
    private static final class Runtime {
        int charge;
        int staminaDelay;
        float releaseFraction;
        boolean raising;
    }

    private static final Map<UUID, Runtime> RUNTIME = new HashMap<>();
    /** quem apanhou por último e quantas vezes seguidas: bater no mesmo alvo vale cada vez menos. */
    private static final Map<UUID, UUID> LAST_TARGET = new HashMap<>();
    private static final Map<UUID, Integer> REPEATS = new HashMap<>();
    private static final Map<UUID, Long> LAST_GAIN = new HashMap<>();
    private static final Map<UUID, Long> LAST_STYLE = new HashMap<>();
    private static final Map<UUID, Integer> STYLE_STREAK = new HashMap<>();
    /** pontos de treino por tempo certo (parry, esquiva perfeita, quebra de guarda, tiro na cabeça). */
    public static final double STYLE_POINTS = 4;

    private Progression() {
    }

    public static Progress progress(LivingEntity player) {
        Progress progress = player.getAttached(PROGRESS);
        return progress == null ? Progress.EMPTY : progress;
    }

    public static Stats stats(LivingEntity player) {
        // num duelo de atributos igualados, todos lutam com os mesmos pontos
        Progress progress = kmod.com.ucdmrpg.combat.Duels.equalAttributes(player)
                ? kmod.com.ucdmrpg.combat.Duels.equalProgress() : progress(player);
        return new Stats(player.getAttached(Characters.SHEET), progress);
    }

    /** vida do treino cheia de novo: energia e estamina no máximo. */
    public static void refill(ServerPlayer player) {
        Stats stats = stats(player);
        send(player, new Vitals(stats.maxEnergy(), stats.maxStamina()));
    }

    public static Vitals vitals(LivingEntity player) {
        Vitals vitals = vitalsQuiet.get(player.getUUID());
        if (vitals == null || player.level().isClientSide()) {
            vitals = player.getAttached(VITALS);
        }
        if (vitals == null) {
            Stats stats = stats(player);
            vitals = new Vitals(stats.maxEnergy(), stats.maxStamina());
        }
        return vitals;
    }

    /** gasta energia se houver o bastante. */
    public static boolean spendEnergy(ServerPlayer player, float cost) {
        Vitals vitals = vitals(player);
        if (vitals.energy() < cost) {
            return false;
        }
        send(player, new Vitals(vitals.energy() - cost, vitals.stamina()));
        return true;
    }

    public static boolean spendStamina(ServerPlayer player, float cost) {
        Vitals vitals = vitals(player);
        if (vitals.stamina() < cost) {
            return false;
        }
        send(player, new Vitals(vitals.energy(), vitals.stamina() - cost));
        runtime(player).staminaDelay = 20;
        return true;
    }

    public static void refundEnergy(ServerPlayer player, float amount) {
        Vitals vitals = vitals(player);
        send(player, new Vitals(Math.min(stats(player).maxEnergy(), vitals.energy() + amount), vitals.stamina()));
    }

    public static void refundStamina(ServerPlayer player, float amount) {
        Vitals vitals = vitals(player);
        send(player, new Vitals(vitals.energy(),
                Math.min(stats(player).maxStamina(), vitals.stamina() + amount)));
    }

    private static void send(ServerPlayer player, Vitals vitals) {
        vitalsQuiet.remove(player.getUUID());
        player.setAttached(VITALS, vitals);
    }

    private static Runtime runtime(ServerPlayer player) {
        return RUNTIME.computeIfAbsent(player.getUUID(), id -> new Runtime());
    }

    /** bater de novo no mesmo alvo rende menos (até 30%); trocar de alvo ou esperar restaura. */
    public static double fatigue(ServerPlayer player, LivingEntity target) {
        long now = player.level().getGameTime();
        UUID id = player.getUUID();
        boolean same = target.getUUID().equals(LAST_TARGET.get(id)) && now - LAST_GAIN.getOrDefault(id, 0L) < 200;
        int repeats = same ? REPEATS.getOrDefault(id, 0) + 1 : 0;
        LAST_TARGET.put(id, target.getUUID());
        LAST_GAIN.put(id, now);
        REPEATS.put(id, repeats);
        return Math.max(0.3, 1 - 0.04 * repeats);
    }

    /** um tempo certo na luta: pontos extras, que também rendem menos se vierem em fila. */
    public static void style(ServerPlayer player) {
        if (kmod.com.ucdmrpg.combat.Duels.active(player)) {
            return;
        }
        long now = player.level().getGameTime();
        UUID id = player.getUUID();
        long since = now - LAST_STYLE.getOrDefault(id, -1000L);
        if (since < 40) {
            return;
        }
        int streak = since < 200 ? STYLE_STREAK.getOrDefault(id, 0) + 1 : 0;
        STYLE_STREAK.put(id, streak);
        LAST_STYLE.put(id, now);
        gain(player, STYLE_POINTS * Math.max(0.35, 1 - 0.15 * streak));
    }

    /** ganha pontos de treino (o humano aprende 20% mais rápido). */
    public static void gain(ServerPlayer player, double amount) {
        var sheet = player.getAttached(Characters.SHEET);
        if (sheet == null || amount <= 0) {
            return;
        }
        if (sheet.race().equals("human")) {
            amount *= 1.2;
        }
        Progress progress = progress(player);
        player.setAttached(PROGRESS, progress.withTp(progress.tp() + Math.max(1, Math.round(amount))));
    }

    /** compra até {@code amount} pontos; devolve quantos comprou. */
    public static int buy(ServerPlayer player, Attribute attribute, int amount) {
        if (!Characters.has(player)) {
            return 0;
        }
        Progress progress = progress(player);
        int before = stats(player).level();
        int bought = Stats.affordable(progress.spentTotal(), progress.tp(), Math.max(0, Math.min(amount, 1000)));
        if (bought == 0) {
            return 0;
        }
        player.setAttached(PROGRESS, progress.plus(attribute, bought, Stats.cost(progress.spentTotal(), bought)));
        apply(player);
        ServerLevel level = player.level();
        level.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6f,
                0.8f);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1, player.getZ(), 6, 0.4,
                0.5, 0.4, 0);
        int after = stats(player).level();
        if (after > before) {
            level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1f, 1f);
            level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1, player.getZ(), 40,
                    0.3, 0.6, 0.3, 0.35);
            player.sendOverlayMessage(Component.translatable("message.ucdmrpg.level_up", after));
        }
        return bought;
    }

    /** compra um nó da árvore de habilidades; devolve false se não podia. */
    public static boolean unlock(ServerPlayer player, int node) {
        if (!Characters.has(player) || Cyberware.isCyber(player) || node < 0 || node >= SkillTree.NODES) {
            return false;
        }
        Progress progress = progress(player);
        if (SkillTree.check(progress, node) != SkillTree.Check.OK) {
            return false;
        }
        player.setAttached(PROGRESS, progress.withNode(node, SkillTree.cost(node)));
        ServerLevel level = player.level();
        Skill skill = Skill.race(player.getAttached(Characters.SHEET))[node / 3];
        Vec3 pos = player.position();
        boolean main = node % 3 == SkillTree.UNLOCK;
        Fx.SHOCKWAVE.send(level, 0, pos, Vec3.ZERO, skill.color, main ? 3 : 2, 14);
        Fx.HEAL.send(level, player.getId(), pos, Vec3.ZERO, skill.color, 1, 20);
        Fx.particles(level, ModParticles.RUNE, pos.add(0, 1, 0), main ? 40 : 18, 0.6, 0.2);
        Fx.sound(level, pos, SoundEvents.ENCHANTMENT_TABLE_USE, 0.8f, main ? 1.1f : 1.5f);
        if (main) {
            Fx.sound(level, pos, SoundEvents.PLAYER_LEVELUP, 0.6f, 1.6f);
        }
        return true;
    }

    private static void modifier(ServerPlayer player, Holder<net.minecraft.world.entity.ai.attributes.Attribute> type,
                                 String id, double value, AttributeModifier.Operation operation) {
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

    /** escreve os atributos do personagem nos atributos do Minecraft. */
    public static void apply(ServerPlayer player) {
        Stats stats = stats(player);
        modifier(player, Attributes.ATTACK_DAMAGE, "strength", stats.meleeMultiplier(),
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modifier(player, Attributes.ARMOR, "resistance", stats.armorBonus(), AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.MAX_HEALTH, "vitality", stats.healthBonus(),
                AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.MOVEMENT_SPEED, "agility_speed", stats.speedMultiplier(),
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modifier(player, Attributes.ATTACK_SPEED, "agility_attack", stats.attackSpeedMultiplier(),
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modifier(player, Attributes.JUMP_STRENGTH, "agility_jump", stats.jumpBonus(),
                AttributeModifier.Operation.ADD_VALUE);
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    private static void tick(ServerPlayer player) {
        if (!Characters.has(player) || !player.isAlive()) {
            return;
        }
        Runtime runtime = runtime(player);
        Progress progress = progress(player);
        Vitals vitals = vitals(player);
        Stats stats = stats(player);
        float energy = vitals.energy();
        float stamina = vitals.stamina();
        int release = progress.release();

        // liberar ou segurar o poder
        if (runtime.charge != 0) {
            runtime.releaseFraction += runtime.charge * 1.25f;
            int whole = (int) runtime.releaseFraction;
            runtime.releaseFraction -= whole;
            release = Math.max(5, Math.min(100, release + whole));
            boolean raising = runtime.charge > 0;
            if (raising) {
                if (player.tickCount % 3 == 0) {
                    Fx.RELEASE.send(player.level(), player.getId(), player.position(), Vec3.ZERO, 0xFFFFFF,
                            release / 100f, 5);
                }
                Combat.stance(player, true);
            } else if (runtime.raising) {
                Combat.stance(player, false);
            }
            runtime.raising = raising;
        } else if (runtime.raising) {
            runtime.raising = false;
            Combat.stance(player, false);
        }
        // acima de 50% o poder custa energia
        // no ciber-humano o poder liberado vira carga neural (ver Cyberware)
        if (release > Progress.DEFAULT_RELEASE && !Cyberware.isCyber(player)) {
            energy -= (release - Progress.DEFAULT_RELEASE) * 0.12f / 20f;
            if (energy <= 0) {
                energy = 0;
                release = Progress.DEFAULT_RELEASE;
                player.sendOverlayMessage(Component.translatable("message.ucdmrpg.no_energy_release"));
                player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE,
                        SoundSource.PLAYERS, 0.8f, 1.2f);
            }
        } else {
            energy += stats.energyPerSecond() / 20f;
        }
        var sheet = player.getAttached(Characters.SHEET);
        if (sheet.clazz().equals("mystic")) {
            energy += stats.energyPerSecond() * 0.4f / 20f;
        }
        energy = Math.max(0, Math.min(stats.maxEnergy(), energy));
        if (runtime.staminaDelay > 0) {
            runtime.staminaDelay--;
        } else {
            stamina += stats.maxStamina() * 0.18f / 20f;
        }
        stamina = Math.max(0, Math.min(stats.maxStamina(), stamina));

        if (release != progress.release()) {
            player.setAttached(PROGRESS, progress.withRelease(release));
            apply(player);
        }
        // manda para o cliente poucas vezes por segundo
        Vitals next = new Vitals(energy, stamina);
        if (player.getAttached(VITALS) == null || (player.tickCount % 4 == 0 && !next.equals(vitals))) {
            send(player, next);
        } else if (!next.equals(vitals)) {
            vitalsQuiet.put(player.getUUID(), next);
        }
        if (player.tickCount % 40 == 0) {
            apply(player);
        }
    }

    /** valores ainda não enviados ao cliente. */
    private static final Map<UUID, Vitals> vitalsQuiet = new HashMap<>();

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(ProgressPackets.Buy.TYPE, ProgressPackets.Buy.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ProgressPackets.Charge.TYPE, ProgressPackets.Charge.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ProgressPackets.Buy.TYPE, (payload, context) -> {
            if (payload.attribute() >= 0 && payload.attribute() < Attribute.values().length) {
                buy(context.player(), Attribute.values()[payload.attribute()], payload.amount());
            }
        });
        PayloadTypeRegistry.serverboundPlay().register(ProgressPackets.Unlock.TYPE, ProgressPackets.Unlock.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ProgressPackets.Unlock.TYPE,
                (payload, context) -> unlock(context.player(), payload.node()));
        ServerPlayNetworking.registerGlobalReceiver(ProgressPackets.Charge.TYPE, (payload, context) ->
                runtime(context.player()).charge = Integer.signum(payload.direction()));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                tick(player);
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            RUNTIME.remove(handler.getPlayer().getUUID());
            vitalsQuiet.remove(handler.getPlayer().getUUID());
            UUID leaving = handler.getPlayer().getUUID();
            LAST_TARGET.remove(leaving);
            REPEATS.remove(leaving);
            LAST_GAIN.remove(leaving);
            LAST_STYLE.remove(leaving);
            STYLE_STREAK.remove(leaving);
        });

        // bater e derrotar rende pontos de treino
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (source.getEntity() instanceof ServerPlayer player && entity != player && taken > 0
                    && !(entity instanceof kmod.com.ucdmrpg.combat.TrainingDummy)
                    && !kmod.com.ucdmrpg.combat.Duels.active(player)) {
                gain(player, Math.min(taken, entity.getMaxHealth()) * (entity instanceof Enemy ? 1 : 0.25)
                        * fatigue(player, entity));
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (source.getEntity() instanceof ServerPlayer player && entity != player
                    && !kmod.com.ucdmrpg.combat.Duels.active(player)) {
                gain(player, entity.getMaxHealth() * (entity instanceof Enemy ? 0.6 : 0.15));
            }
        });

        // /ucdm tp <quantidade>: dá pontos de treino (para testar)
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> dispatcher.register(
                Commands.literal("ucdm")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("tp").then(Commands.argument("quantidade",
                                LongArgumentType.longArg(1, 1_000_000_000L)).executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            Progress progress = progress(player);
                            long amount = LongArgumentType.getLong(context, "quantidade");
                            player.setAttached(PROGRESS, progress.withTp(progress.tp() + amount));
                            context.getSource().sendSuccess(
                                    () -> Component.translatable("command.ucdmrpg.tp", amount), false);
                            return 1;
                        })))));
    }
}
