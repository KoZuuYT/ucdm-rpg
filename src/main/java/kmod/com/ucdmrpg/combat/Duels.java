package kmod.com.ucdmrpg.combat;

import io.netty.buffer.ByteBuf;
import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.particle.ModParticles;
import kmod.com.ucdmrpg.progress.Progress;
import kmod.com.ucdmrpg.progress.Progression;
import kmod.com.ucdmrpg.skill.Cooldowns;
import kmod.com.ucdmrpg.skill.Skill;
import kmod.com.ucdmrpg.skill.Skills;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Duelos: dois jogadores combinam regras pelo menu, lutam em rodadas e ninguém morre. O equilíbrio do jogo vale só
 * entre as raças; quem quiser uma luta "justa" iguala atributos, equipamento e poderes aqui, sem mexer em nada do
 * inventário nem do personagem (as regras só valem durante o duelo).
 */
public final class Duels {
    /** os pontos de cada atributo na luta com atributos igualados. */
    private static final Progress EQUAL = new Progress(Collections.nCopies(6, 8), 0, 100, 511);
    /** equipamento igualado: sem armadura e com dano de arma padrão; a defesa é um corte fixo. */
    public static final float EQUAL_WEAPON = 6;
    public static final float EQUAL_ARMOR = 0.7f;
    private static final int COUNTDOWN = 60;
    private static final int BETWEEN = 70;
    private static final int INVITE_LIFE = 20 * 60;
    private static final double LEAVE = 80;

    /** 0 como estão / 1 igualados (atributos e equipamento); poderes 0 tudo, 1 sem supremas, 2 nenhum. */
    public record Rules(int attributes, int equipment, int powers, int healing, int rounds) {
        public static final Rules FREE = new Rules(0, 0, 0, 0, 1);
        public static final Rules FAIR = new Rules(1, 1, 1, 1, 3);
        public static final StreamCodec<ByteBuf, Rules> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Rules::attributes, ByteBufCodecs.VAR_INT, Rules::equipment,
                ByteBufCodecs.VAR_INT, Rules::powers, ByteBufCodecs.VAR_INT, Rules::healing,
                ByteBufCodecs.VAR_INT, Rules::rounds, Rules::new);

        /** conserta valores vindos da rede. */
        Rules clean() {
            int rounds = this.rounds >= 5 ? 5 : this.rounds >= 3 ? 3 : 1;
            return new Rules(this.attributes == 0 ? 0 : 1, this.equipment == 0 ? 0 : 1,
                    Math.max(0, Math.min(2, this.powers)), this.healing == 0 ? 0 : 1, rounds);
        }

        public int needed() {
            return this.rounds / 2 + 1;
        }
    }

    public static final int NONE = 0;
    public static final int COUNT = 1;
    public static final int FIGHT = 2;
    public static final int ROUND_END = 3;
    public static final int OVER = 4;

    // ------------------------------------------------------------------ pacotes
    public record Challenge(UUID target, Rules rules) implements CustomPacketPayload {
        public static final Type<Challenge> TYPE = new Type<>(UcdmRpg.id("duel_challenge"));
        public static final StreamCodec<ByteBuf, Challenge> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Challenge::target, Rules.CODEC, Challenge::rules, Challenge::new);

        @Override
        public Type<Challenge> type() {
            return TYPE;
        }
    }

    public record Invite(String from, Rules rules) implements CustomPacketPayload {
        public static final Type<Invite> TYPE = new Type<>(UcdmRpg.id("duel_invite"));
        public static final StreamCodec<ByteBuf, Invite> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Invite::from, Rules.CODEC, Invite::rules, Invite::new);

        @Override
        public Type<Invite> type() {
            return TYPE;
        }
    }

    /** resposta do desafiado, ou, com {@code accept} falso fora de convite, desistência. */
    public record Answer(boolean accept) implements CustomPacketPayload {
        public static final Type<Answer> TYPE = new Type<>(UcdmRpg.id("duel_answer"));
        public static final StreamCodec<ByteBuf, Answer> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Answer::accept, Answer::new);

        @Override
        public Type<Answer> type() {
            return TYPE;
        }
    }

    /** o estado do duelo para quem luta. {@code winner}: -1 ninguém ainda, 0 o outro, 1 você. */
    public record State(int phase, String opponent, int mine, int theirs, Rules rules, int count, int winner)
            implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(UcdmRpg.id("duel_state"));
        public static final StreamCodec<ByteBuf, State> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, State::phase, ByteBufCodecs.STRING_UTF8, State::opponent,
                ByteBufCodecs.VAR_INT, State::mine, ByteBufCodecs.VAR_INT, State::theirs,
                Rules.CODEC, State::rules, ByteBufCodecs.VAR_INT, State::count, ByteBufCodecs.VAR_INT, State::winner,
                State::new);

        @Override
        public Type<State> type() {
            return TYPE;
        }
    }

    // ------------------------------------------------------------------ estado
    private static final class Duel {
        UUID a;
        UUID b;
        Rules rules;
        int scoreA;
        int scoreB;
        int phase = COUNT;
        int timer = COUNTDOWN;
        int lastWinner = -1;
        final Map<UUID, Float> health = new HashMap<>();

        UUID other(UUID id) {
            return id.equals(this.a) ? this.b : this.a;
        }

        int score(UUID id) {
            return id.equals(this.a) ? this.scoreA : this.scoreB;
        }
    }

    private record Pending(UUID from, Rules rules, long until) {
    }

    private static final Map<UUID, Duel> BY_PLAYER = new HashMap<>();
    private static final Map<UUID, Pending> INVITES = new HashMap<>();
    /** no cliente: os atributos estão igualados neste instante. */
    public static volatile boolean clientEqual;

    private Duels() {
    }

    // ------------------------------------------------------------------ consultas (servidor e cliente)
    private static Duel duelOf(net.minecraft.world.entity.LivingEntity entity) {
        return entity.level().isClientSide() ? null : BY_PLAYER.get(entity.getUUID());
    }

    public static boolean active(net.minecraft.world.entity.LivingEntity entity) {
        return duelOf(entity) != null;
    }

    public static boolean equalAttributes(net.minecraft.world.entity.LivingEntity entity) {
        if (entity.level().isClientSide()) {
            return clientEqual;
        }
        Duel duel = duelOf(entity);
        return duel != null && duel.rules.attributes() == 1;
    }

    public static boolean equalEquipment(net.minecraft.world.entity.LivingEntity entity) {
        Duel duel = duelOf(entity);
        return duel != null && duel.rules.equipment() == 1;
    }

    public static Progress equalProgress() {
        return EQUAL;
    }

    /** entre rodadas e na contagem ninguém se machuca. */
    public static boolean frozen(net.minecraft.world.entity.LivingEntity entity) {
        Duel duel = duelOf(entity);
        return duel != null && duel.phase != FIGHT;
    }

    /** a chave de texto do motivo, se as regras do duelo proíbem esta habilidade. */
    public static String forbids(net.minecraft.world.entity.LivingEntity entity, Skill skill) {
        Duel duel = duelOf(entity);
        if (duel == null) {
            return null;
        }
        if (duel.rules.powers() == 2 || duel.rules.powers() == 1 && skill.ultimate()) {
            return "message.ucdmrpg.duel_no_power";
        }
        return null;
    }

    // ------------------------------------------------------------------ convite
    private static void say(ServerPlayer player, String key, Object... args) {
        player.sendOverlayMessage(Component.translatable(key, args));
    }

    public static void challenge(ServerPlayer from, UUID targetId, Rules rules) {
        MinecraftServer server = from.level().getServer();
        ServerPlayer target = server.getPlayerList().getPlayer(targetId);
        if (target == null || target == from || !Characters.has(from) || !Characters.has(target)) {
            say(from, "message.ucdmrpg.duel_unavailable");
            return;
        }
        if (BY_PLAYER.containsKey(from.getUUID()) || BY_PLAYER.containsKey(targetId)) {
            say(from, "message.ucdmrpg.duel_busy");
            return;
        }
        rules = rules.clean();
        INVITES.put(targetId, new Pending(from.getUUID(), rules, from.level().getGameTime() + INVITE_LIFE));
        say(from, "message.ucdmrpg.duel_sent", target.getGameProfile().name());
        if (ServerPlayNetworking.canSend(target, Invite.TYPE)) {
            ServerPlayNetworking.send(target, new Invite(from.getGameProfile().name(), rules));
        }
        Fx.sound(target.level(), target.position(), SoundEvents.NOTE_BLOCK_BELL.value(), 1f, 1.2f);
    }

    public static void answer(ServerPlayer player, boolean accept) {
        Pending pending = INVITES.remove(player.getUUID());
        Duel duel = BY_PLAYER.get(player.getUUID());
        if (pending == null) {
            if (!accept && duel != null) {
                forfeit(player.level().getServer(), player.getUUID());
            }
            return;
        }
        ServerPlayer from = player.level().getServer().getPlayerList().getPlayer(pending.from());
        if (from == null || player.level().getGameTime() > pending.until()) {
            say(player, "message.ucdmrpg.duel_unavailable");
            return;
        }
        if (!accept) {
            say(from, "message.ucdmrpg.duel_declined", player.getGameProfile().name());
            return;
        }
        if (BY_PLAYER.containsKey(from.getUUID()) || BY_PLAYER.containsKey(player.getUUID())) {
            say(player, "message.ucdmrpg.duel_busy");
            return;
        }
        Duel fresh = new Duel();
        fresh.a = from.getUUID();
        fresh.b = player.getUUID();
        fresh.rules = pending.rules();
        BY_PLAYER.put(fresh.a, fresh);
        BY_PLAYER.put(fresh.b, fresh);
        for (ServerPlayer fighter : new ServerPlayer[]{from, player}) {
            fresh.health.put(fighter.getUUID(), fighter.getHealth());
            prepare(fighter, fresh);
        }
        send(from.level().getServer(), fresh);
    }

    // ------------------------------------------------------------------ regras em ação
    private static void modifier(ServerPlayer player, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> type,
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

    /** começo de rodada (e do duelo): tudo cheio, recargas zeradas, regras valendo. */
    private static void prepare(ServerPlayer player, Duel duel) {
        boolean gear = duel.rules.equipment() == 1;
        modifier(player, Attributes.ARMOR, "duel_armor", gear ? -1 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modifier(player, Attributes.ARMOR_TOUGHNESS, "duel_toughness", gear ? -1 : 0,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        Progression.apply(player);
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.clearFire();
        player.removeAllEffects();
        Combat.reset(player);
        player.setAttached(Progression.COOLDOWNS, Cooldowns.NONE);
        Progression.refill(player);
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, COUNTDOWN, 5, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, COUNTDOWN, 128, false, false));
        duel.health.put(player.getUUID(), player.getMaxHealth());
        Fx.particles(player.level(), ModParticles.RUNE, player.position().add(0, 1, 0), 24, 0.6, 0.15);
    }

    private static void restore(ServerPlayer player) {
        modifier(player, Attributes.ARMOR, "duel_armor", 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modifier(player, Attributes.ARMOR_TOUGHNESS, "duel_toughness", 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        Progression.apply(player);
        player.removeAllEffects();
        player.setHealth(player.getMaxHealth());
        Progression.refill(player);
        Combat.reset(player);
        player.setAttached(Progression.COOLDOWNS, Cooldowns.NONE);
    }

    private static void send(MinecraftServer server, Duel duel) {
        for (UUID id : new UUID[]{duel.a, duel.b}) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            ServerPlayer other = server.getPlayerList().getPlayer(duel.other(id));
            if (player != null && ServerPlayNetworking.canSend(player, State.TYPE)) {
                int winner = duel.lastWinner < 0 ? -1 : (duel.lastWinner == (id.equals(duel.a) ? 0 : 1)) ? 1 : 0;
                ServerPlayNetworking.send(player, new State(duel.phase,
                        other == null ? "?" : other.getGameProfile().name(), duel.score(id), duel.score(duel.other(id)),
                        duel.rules, duel.timer, winner));
            }
        }
    }

    private static void finish(MinecraftServer server, Duel duel, UUID winnerId) {
        duel.phase = OVER;
        duel.timer = 100;
        duel.lastWinner = winnerId == null ? -1 : winnerId.equals(duel.a) ? 0 : 1;
        for (UUID id : new UUID[]{duel.a, duel.b}) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null) {
                continue;
            }
            restore(player);
            Float before = duel.health.get(id);
            ServerLevel level = player.level();
            Vec3 chest = player.position().add(0, 1, 0);
            boolean won = id.equals(winnerId);
            Fx.sound(level, chest, won ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.NOTE_BLOCK_BASS.value(),
                    1f, won ? 1f : 0.6f);
            if (won) {
                Fx.particles(level, ParticleTypes.FIREWORK, chest, 30, 0.5, 0.2);
            }
        }
        send(server, duel);
    }

    static void forfeit(MinecraftServer server, UUID loser) {
        Duel duel = BY_PLAYER.get(loser);
        if (duel != null && duel.phase != OVER) {
            finish(server, duel, duel.other(loser));
        }
    }

    /** alguém ia morrer: a rodada acaba e o outro ganha o ponto. */
    private static boolean lethal(net.minecraft.world.entity.LivingEntity entity) {
        if (!(entity instanceof ServerPlayer player)) {
            return true;
        }
        Duel duel = BY_PLAYER.get(player.getUUID());
        if (duel == null) {
            return true;
        }
        MinecraftServer server = player.level().getServer();
        player.setHealth(player.getMaxHealth());
        if (duel.phase != FIGHT) {
            return false;
        }
        UUID winner = duel.other(player.getUUID());
        if (winner.equals(duel.a)) {
            duel.scoreA++;
        } else {
            duel.scoreB++;
        }
        duel.lastWinner = winner.equals(duel.a) ? 0 : 1;
        if (duel.score(winner) >= duel.rules.needed()) {
            finish(server, duel, winner);
        } else {
            duel.phase = ROUND_END;
            duel.timer = BETWEEN;
            ServerPlayer champion = server.getPlayerList().getPlayer(winner);
            for (UUID id : new UUID[]{duel.a, duel.b}) {
                ServerPlayer fighter = server.getPlayerList().getPlayer(id);
                if (fighter != null) {
                    Fx.sound(fighter.level(), fighter.position(), SoundEvents.PLAYER_LEVELUP, 0.8f,
                            id.equals(winner) ? 1.4f : 0.7f);
                    Fx.particles(fighter.level(), ParticleTypes.CRIT, fighter.position().add(0, 1, 0), 24, 0.5, 0.4);
                }
            }
            send(server, duel);
        }
        return false;
    }

    private static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        INVITES.values().removeIf(pending -> now > pending.until());
        for (Duel duel : new java.util.HashSet<>(BY_PLAYER.values())) {
            ServerPlayer a = server.getPlayerList().getPlayer(duel.a);
            ServerPlayer b = server.getPlayerList().getPlayer(duel.b);
            if (duel.phase == OVER) {
                if (--duel.timer <= 0) {
                    BY_PLAYER.remove(duel.a);
                    BY_PLAYER.remove(duel.b);
                    if (a != null && ServerPlayNetworking.canSend(a, State.TYPE)) {
                        ServerPlayNetworking.send(a, new State(NONE, "", 0, 0, duel.rules, 0, -1));
                    }
                    if (b != null && ServerPlayNetworking.canSend(b, State.TYPE)) {
                        ServerPlayNetworking.send(b, new State(NONE, "", 0, 0, duel.rules, 0, -1));
                    }
                }
                continue;
            }
            if (a == null || b == null) {
                finish(server, duel, a == null ? duel.b : duel.a);
                continue;
            }
            if (a.level() != b.level() || a.distanceTo(b) > LEAVE) {
                // quem se afastou desistiu; se não dá para saber, ninguém ganha
                finish(server, duel, null);
                continue;
            }
            switch (duel.phase) {
                case COUNT -> {
                    duel.timer--;
                    if (duel.timer % 20 == 0) {
                        send(server, duel);
                        for (ServerPlayer fighter : new ServerPlayer[]{a, b}) {
                            Fx.sound(fighter.level(), fighter.position(),
                                    duel.timer == 0 ? SoundEvents.AMETHYST_BLOCK_RESONATE : SoundEvents.NOTE_BLOCK_HAT.value(),
                                    1f, duel.timer == 0 ? 1.4f : 1f);
                        }
                    }
                    if (duel.timer <= 0) {
                        duel.phase = FIGHT;
                        a.removeAllEffects();
                        b.removeAllEffects();
                        send(server, duel);
                    }
                }
                case ROUND_END -> {
                    if (--duel.timer <= 0) {
                        duel.phase = COUNT;
                        duel.timer = COUNTDOWN;
                        prepare(a, duel);
                        prepare(b, duel);
                        send(server, duel);
                    }
                }
                default -> {
                    if (duel.rules.healing() == 1) {
                        for (ServerPlayer fighter : new ServerPlayer[]{a, b}) {
                            // sem cura: nada que suba a vida vale durante a luta
                            float last = duel.health.getOrDefault(fighter.getUUID(), fighter.getHealth());
                            if (fighter.getHealth() > last) {
                                fighter.setHealth(last);
                            }
                            duel.health.put(fighter.getUUID(), fighter.getHealth());
                        }
                    }
                }
            }
        }
    }

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(Challenge.TYPE, Challenge.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Answer.TYPE, Answer.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Invite.TYPE, Invite.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(State.TYPE, State.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Challenge.TYPE,
                (payload, context) -> challenge(context.player(), payload.target(), payload.rules()));
        ServerPlayNetworking.registerGlobalReceiver(Answer.TYPE,
                (payload, context) -> answer(context.player(), payload.accept()));
        // antes das outras regras de morte (como a volta do revenant): a morte no duelo nunca é de verdade
        Identifier early = UcdmRpg.id("duel_first");
        ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(early, Event.DEFAULT_PHASE);
        ServerLivingEntityEvents.ALLOW_DEATH.register(early, (entity, source, amount) -> lethal(entity));
        ServerTickEvents.END_SERVER_TICK.register(Duels::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID id = handler.getPlayer().getUUID();
            INVITES.remove(id);
            forfeit(server, id);
        });
    }
}
