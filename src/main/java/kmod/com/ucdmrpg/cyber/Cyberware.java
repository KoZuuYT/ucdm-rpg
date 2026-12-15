package kmod.com.ucdmrpg.cyber;

import com.mojang.brigadier.arguments.StringArgumentType;
import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.combat.Fx;
import kmod.com.ucdmrpg.particle.ModParticles;
import kmod.com.ucdmrpg.progress.Progress;
import kmod.com.ucdmrpg.progress.Progression;
import kmod.com.ucdmrpg.progress.Stats;
import kmod.com.ucdmrpg.skill.SkillTree;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** O lado do servidor dos ciber-humanos: implantes, carga neural, ciberpsicose e o ripperdoc. */
public final class Cyberware {
    public static final String RACE = "cyberhuman";
    public static final int TREATMENT_PRICE = 4;
    /** duração da cirurgia (o implante já fica instalado; é o tempo da cena). */
    public static final int SURGERY_TICKS = 80;

    public static final AttachmentType<Cyber> CYBER = AttachmentRegistry.create(UcdmRpg.id("cyber"),
            builder -> builder.persistent(Cyber.CODEC).copyOnDeath()
                    .syncWith(Cyber.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));
    /** onde já apareceu um ripperdoc neste mundo, para não encher as vilas. */
    private static final AttachmentType<List<BlockPos>> DOCS = AttachmentRegistry.create(UcdmRpg.id("ripperdocs"),
            builder -> builder.persistent(BlockPos.CODEC.listOf()));

    /** o que só o servidor lembra: carga ainda não enviada e quando foi o último uso. */
    private static final class Runtime {
        float load = -1;
        long lastUse;
        long nextFit;
        long surgeryEnd;
    }

    private static final Map<UUID, Runtime> RUNTIME = new HashMap<>();

    private Cyberware() {
    }

    public static boolean isCyber(LivingEntity player) {
        CharacterSheet sheet = player.getAttached(Characters.SHEET);
        return sheet != null && sheet.race().equals(RACE);
    }

    private static Runtime runtime(ServerPlayer player) {
        return RUNTIME.computeIfAbsent(player.getUUID(), id -> new Runtime());
    }

    public static Cyber of(LivingEntity player) {
        Cyber cyber = player.getAttached(CYBER);
        return cyber == null ? Cyber.EMPTY : cyber;
    }

    public static float capacity(LivingEntity player) {
        return Progression.stats(player).neuralCapacity();
    }

    /** a carga com o que ainda não foi enviado ao cliente. */
    private static Cyber exact(ServerPlayer player) {
        Cyber cyber = of(player);
        Runtime runtime = runtime(player);
        return runtime.load < 0 ? cyber : new Cyber(cyber.implants(), runtime.load, cyber.psychotic());
    }

    private static void store(ServerPlayer player, Cyber cyber) {
        runtime(player).load = -1;
        player.setAttached(CYBER, cyber);
    }

    /** soma carga neural (um implante usado). */
    public static void strain(ServerPlayer player, float amount) {
        Cyber before = exact(player);
        Cyber after = before.withLoad(before.load() + amount, capacity(player));
        store(player, after);
        runtime(player).lastUse = player.level().getGameTime();
        if (after.psychotic() && !before.psychotic()) {
            snap(player);
        } else if (after.stage(capacity(player)) > before.stage(capacity(player))) {
            player.sendOverlayMessage(Component.translatable("message.ucdmrpg.cyber_stage"
                    + after.stage(capacity(player))));
            Fx.sound(player.level(), player.position(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 0.7f, 1.8f);
        }
    }

    /** o momento em que a cabeça vira. */
    private static void snap(ServerPlayer player) {
        ServerLevel level = player.level();
        Vec3 chest = player.position().add(0, 1.2, 0);
        player.sendOverlayMessage(Component.translatable("message.ucdmrpg.cyber_stage3"));
        Fx.NOVA.send(level, player.getId(), chest, Vec3.ZERO, 0xFF2040, 3, 14);
        Fx.particles(level, ParticleTypes.ELECTRIC_SPARK, chest, 50, 0.5, 1);
        Fx.sound(level, chest, SoundEvents.ELDER_GUARDIAN_CURSE, 0.7f, 1.6f);
        Fx.sound(level, chest, SoundEvents.WARDEN_ANGRY, 0.8f, 1.4f);
        runtime(player).nextFit = level.getGameTime() + 40;
    }

    /** em ciberpsicose o implante pode falhar e dar choque em quem o usa. */
    public static boolean misfire(ServerPlayer player, Implant implant) {
        if (!of(player).psychotic() || ThreadLocalRandom.current().nextFloat() >= 0.35f) {
            return false;
        }
        ServerLevel level = player.level();
        Vec3 chest = player.position().add(0, 1.1, 0);
        if (player.getHealth() > 4) {
            player.hurtServer(level, player.damageSources().magic(), 2);
        }
        Fx.particles(level, ParticleTypes.ELECTRIC_SPARK, chest, 30, 0.3, 0.6);
        Fx.particles(level, ModParticles.BIT, chest, 20, 0.5, 0.2);
        Fx.sound(level, chest, SoundEvents.FIRE_EXTINGUISH, 0.8f, 1.6f);
        player.sendOverlayMessage(Component.translatable("message.ucdmrpg.cyber_misfire"));
        strain(player, implant.load / 2);
        return true;
    }

    /** instabilidade: o corpo não obedece. */
    private static void fit(ServerPlayer player) {
        ServerLevel level = player.level();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Vec3 chest = player.position().add(0, 1.1, 0);
        double angle = random.nextDouble() * Math.PI * 2;
        kmod.com.ucdmrpg.combat.Combat.push(player, new Vec3(Math.cos(angle) * 0.45, 0.12, Math.sin(angle) * 0.45));
        switch (random.nextInt(3)) {
            case 0 -> player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120, 0, false, false));
            case 1 -> player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 2, false, false));
            default -> {
                if (player.getHealth() > 4) {
                    player.hurtServer(level, player.damageSources().magic(), 1);
                }
            }
        }
        Fx.ELECTRIC.send(level, 0, chest, new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.5,
                random.nextDouble() - 0.5).scale(2), 0xFF2040, 1, 8);
        Fx.particles(level, ModParticles.BIT, chest, 10, 0.4, 0.15);
        Fx.sound(level, chest, SoundEvents.VEX_HURT, 0.5f, 0.6f);
    }

    private static void tick(ServerPlayer player) {
        if (!Characters.has(player) || !player.isAlive() || !isCyber(player)) {
            return;
        }
        ServerLevel level = player.level();
        long now = level.getGameTime();
        Runtime runtime = runtime(player);
        Progress progress = Progression.progress(player);
        // quem já tinha comprado habilidade por nível recebe os pontos de volta
        if (progress.tree() != 0) {
            player.setAttached(Progression.PROGRESS, progress.withoutTree(SkillTree.spent(progress.tree())));
        }
        Cyber cyber = exact(player);
        Stats stats = Progression.stats(player);
        float capacity = stats.neuralCapacity();
        float load = cyber.load();
        if (progress.release() > Progress.DEFAULT_RELEASE) {
            // liberar poder também força o sistema
            load += (progress.release() - Progress.DEFAULT_RELEASE) * 0.09f / 20f;
            runtime.lastUse = now;
        } else if (now - runtime.lastUse > 100) {
            load -= stats.neuralRecovery() / 20f;
        }
        Cyber next = cyber.withLoad(load, capacity);
        if (next.psychotic() && !cyber.psychotic()) {
            store(player, next);
            snap(player);
        } else if (next.load() != cyber.load()) {
            if (next.psychotic() != cyber.psychotic() || now % 5 == 0) {
                if (cyber.psychotic() && !next.psychotic()) {
                    player.sendOverlayMessage(Component.translatable("message.ucdmrpg.cyber_calm"));
                    Fx.sound(level, player.position(), SoundEvents.BEACON_POWER_SELECT, 0.6f, 0.8f);
                }
                store(player, next);
            } else {
                runtime.load = next.load();
            }
        }
        if (next.psychotic()) {
            if (progress.release() > Progress.DEFAULT_RELEASE) {
                player.setAttached(Progression.PROGRESS,
                        Progression.progress(player).withRelease(Progress.DEFAULT_RELEASE));
            }
            if (now >= runtime.nextFit) {
                runtime.nextFit = now + 40 + ThreadLocalRandom.current().nextInt(50);
                fit(player);
            }
        }
        if (now % 100 == 0) {
            findDoc(player, next);
        }
    }

    // ------------------------------------------------------------------ o ripperdoc

    /** o Doc aparece nas vilas; o implante de rastreio avisa quando há um por perto. */
    private static void findDoc(ServerPlayer player, Cyber cyber) {
        ServerLevel level = player.level();
        if (level.dimension() != Level.OVERWORLD) {
            return;
        }
        BlockPos here = player.blockPosition();
        List<BlockPos> docs = level.getAttachedOrElse(DOCS, List.of());
        BlockPos nearest = null;
        for (BlockPos doc : docs) {
            if (nearest == null || doc.distSqr(here) < nearest.distSqr(here)) {
                nearest = doc;
            }
        }
        if ((nearest == null || nearest.distSqr(here) > 220 * 220) && level.isCloseToVillage(here, 2)) {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            for (int attempt = 0; attempt < 20; attempt++) {
                int x = here.getX() + random.nextInt(-12, 13);
                int z = here.getZ() + random.nextInt(-12, 13);
                BlockPos spot = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
                if (level.getFluidState(spot.below()).isEmpty() && level.getBlockState(spot).isAir()
                        && level.getBlockState(spot.above()).isAir() && Math.abs(spot.getY() - here.getY()) < 8) {
                    if (spawnDoc(level, spot)) {
                        player.sendOverlayMessage(Component.translatable("message.ucdmrpg.doc_near"));
                        Fx.sound(level, player.position(), SoundEvents.NOTE_BLOCK_BIT.value(), 0.8f, 1.6f);
                    }
                    return;
                }
            }
        } else if (nearest != null && cyber.implants().isEmpty() && level.getGameTime() % 600 == 0
                && nearest.distSqr(here) < 160 * 160 && nearest.distSqr(here) > 8 * 8) {
            double dx = nearest.getX() - here.getX();
            double dz = nearest.getZ() - here.getZ();
            String way = Math.abs(dx) > Math.abs(dz) ? dx > 0 ? "east" : "west" : dz > 0 ? "south" : "north";
            player.sendOverlayMessage(Component.translatable("message.ucdmrpg.doc_signal",
                    (int) Math.sqrt(dx * dx + dz * dz), Component.translatable("direction.ucdmrpg." + way)));
            Fx.sound(level, player.position(), SoundEvents.NOTE_BLOCK_BIT.value(), 0.5f, 1.2f);
        }
    }

    /** cria o Doc no ponto e anota o lugar. */
    public static boolean spawnDoc(ServerLevel level, BlockPos spot) {
        Ripperdoc doc = ModCyber.RIPPERDOC.create(level, EntitySpawnReason.EVENT);
        if (doc == null) {
            return false;
        }
        // nasce olhando para quem está mais perto
        var near = level.getNearestPlayer(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 48, false);
        float yaw = near == null ? 0 : (float) Math.toDegrees(Math.atan2(spot.getX() + 0.5 - near.getX(),
                near.getZ() - spot.getZ() - 0.5));
        doc.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, yaw, 0);
        doc.setYHeadRot(yaw);
        doc.setYBodyRot(yaw);
        doc.setCustomName(Component.translatable("entity.ucdmrpg.ripperdoc"));
        doc.setCustomNameVisible(true);
        if (!level.addFreshEntity(doc)) {
            return false;
        }
        List<BlockPos> docs = new ArrayList<>(level.getAttachedOrElse(DOCS, List.of()));
        docs.add(spot);
        level.setAttached(DOCS, List.copyOf(docs));
        return true;
    }

    // ------------------------------------------------------------------ a clínica

    public static int count(ServerPlayer player, Item item) {
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static boolean take(ServerPlayer player, Item item, int amount) {
        if (count(player, item) < amount) {
            return false;
        }
        for (int i = 0; i < player.getInventory().getContainerSize() && amount > 0; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(item)) {
                int used = Math.min(amount, stack.getCount());
                stack.shrink(used);
                amount -= used;
            }
        }
        return true;
    }

    /** compra, cirurgia ou tratamento. {@code doc} é quem atende (null nos testes). */
    public static boolean clinic(ServerPlayer player, Entity doc, int action, Implant implant) {
        if (!Characters.has(player) || !isCyber(player) || implant == null) {
            return false;
        }
        ServerLevel level = player.level();
        Vec3 where = doc == null ? player.position() : doc.position();
        Vec3 chest = player.position().add(0, 1.1, 0);
        Cyber cyber = exact(player);
        switch (action) {
            case CyberPackets.BUY -> {
                if (!take(player, Items.EMERALD, implant.price)) {
                    return false;
                }
                ItemStack piece = new ItemStack(ModCyber.item(implant));
                if (!player.getInventory().add(piece)) {
                    // mochila cheia: a peça fica no chão, ao lado
                    level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level, player.getX(),
                            player.getY() + 0.5, player.getZ(), piece));
                }
                Fx.sound(level, where, SoundEvents.VILLAGER_TRADE, 0.9f, 0.7f);
                Fx.sound(level, where, SoundEvents.ARMOR_EQUIP_IRON.value(), 0.8f, 1.6f);
                Fx.particles(level, ParticleTypes.HAPPY_VILLAGER, where.add(0, 1.5, 0), 8, 0.4, 0);
            }
            case CyberPackets.OPERATE -> {
                Runtime runtime = runtime(player);
                if (cyber.has(implant) || level.getGameTime() < runtime.surgeryEnd
                        || !take(player, ModCyber.item(implant), 1)) {
                    return false;
                }
                runtime.surgeryEnd = level.getGameTime() + SURGERY_TICKS;
                store(player, cyber.with(implant));
                player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, SURGERY_TICKS, 0, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SURGERY_TICKS, 6, false, false));
                Fx.particles(level, ParticleTypes.ELECTRIC_SPARK, chest, 40, 0.3, 0.5);
                Fx.particles(level, ModParticles.BIT, chest, 30, 0.6, 0.1);
                Fx.sound(level, where, SoundEvents.GRINDSTONE_USE, 1f, 1.5f);
                Fx.sound(level, where, SoundEvents.RESPAWN_ANCHOR_CHARGE, 1f, 1.2f);
            }
            case CyberPackets.TREAT -> {
                if (cyber.load() <= 0 || !take(player, Items.EMERALD, TREATMENT_PRICE)) {
                    return false;
                }
                store(player, new Cyber(cyber.implants(), 0, false));
                player.removeEffect(MobEffects.NAUSEA);
                Fx.HEAL.send(level, player.getId(), player.position(), Vec3.ZERO, 0x7FE8FF, 1, 24);
                Fx.sound(level, where, SoundEvents.BEACON_POWER_SELECT, 0.8f, 1.2f);
                Fx.sound(level, where, SoundEvents.BREWING_STAND_BREW, 1f, 1.4f);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(CyberPackets.Open.TYPE, CyberPackets.Open.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(CyberPackets.Clinic.TYPE, CyberPackets.Clinic.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(CyberPackets.Clinic.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            Entity doc = player.level().getEntity(payload.doc());
            if (doc instanceof Ripperdoc && doc.distanceToSqr(player) < 64 && payload.implant() >= 0
                    && payload.implant() < Implant.values().length) {
                clinic(player, doc, payload.action(), Implant.values()[payload.implant()]);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                tick(player);
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                RUNTIME.remove(handler.getPlayer().getUUID()));

        // /ucdm ripperdoc e /ucdm implante <id>: para testar sem procurar uma vila
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> dispatcher.register(
                Commands.literal("ucdm")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("ripperdoc").executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            Vec3 look = player.getLookAngle().multiply(1, 0, 1).normalize();
                            spawnDoc(player.level(), BlockPos.containing(player.position().add(look.scale(2))));
                            return 1;
                        }))
                        .then(Commands.literal("implante").then(Commands.argument("id", StringArgumentType.word())
                                .suggests((context, builder) -> {
                                    for (Implant implant : Implant.values()) {
                                        builder.suggest(implant.id());
                                    }
                                    return builder.buildFuture();
                                }).executes(context -> {
                                    Implant implant = Implant.byId(StringArgumentType.getString(context, "id"));
                                    if (implant == null) {
                                        return 0;
                                    }
                                    context.getSource().getPlayerOrException().getInventory()
                                            .add(new ItemStack(ModCyber.item(implant)));
                                    return 1;
                                })))));
    }
}
