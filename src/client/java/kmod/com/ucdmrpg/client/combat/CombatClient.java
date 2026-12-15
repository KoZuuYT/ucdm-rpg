package kmod.com.ucdmrpg.client.combat;

import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.client.Keys;
import kmod.com.ucdmrpg.client.anim.PlayerAnims;
import kmod.com.ucdmrpg.client.cutscene.Cutscene;
import kmod.com.ucdmrpg.cyber.Cyberware;
import kmod.com.ucdmrpg.client.hud.CombatHud;
import kmod.com.ucdmrpg.client.hud.HudSounds;
import kmod.com.ucdmrpg.progress.Progression;
import kmod.com.ucdmrpg.skill.Skill;
import kmod.com.ucdmrpg.skill.SkillTree;
import kmod.com.ucdmrpg.combat.CombatPackets;
import kmod.com.ucdmrpg.combat.Grip;
import kmod.com.ucdmrpg.combat.Move;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/** Lado do jogador no combate: transforma cliques e teclas em ações e recebe animações. */
public final class CombatClient {
    /** ticks segurando o ataque até virar golpe forte. */
    private static final int HOLD_FOR_HEAVY = 7;

    private static int attackHeld = -1;
    private static boolean charging;
    /** o clique ainda não virou golpe: se soltar logo é golpe leve, se segurar vira carga. */
    private static boolean pendingLight;
    private static boolean blocking;
    /** criaturas contornadas pela ecolocalização -> tick em que somem. */
    private static final Map<Integer, Long> REVEALED = new HashMap<>();

    private CombatClient() {
    }

    /** o que o cliente sabe para responder na hora, sem esperar o servidor. */
    private static long stunUntil;
    private static long busyUntil;
    private static int comboStep;
    private static long comboUntil;
    private static long dodgeReady;
    private static long lastDodge = -1000;
    private static boolean countered = true;

    public static boolean stunned() {
        var level = Minecraft.getInstance().level;
        return level != null && level.getGameTime() < stunUntil;
    }

    /** começa a animação do golpe na hora; o servidor confirma depois. */
    private static void predictSwing(Minecraft mc) {
        long now = mc.level.getGameTime();
        if (now < stunUntil || now < busyUntil || charging || blocking) {
            return;
        }
        if (now > comboUntil) {
            comboStep = 0;
        }
        Grip grip = Grip.of(mc.player.getMainHandItem());
        boolean counter = !countered && now - lastDodge <= 18;
        Move move = counter ? Move.COUNTER : grip.combo(comboStep);
        if (Progression.vitals(mc.player).stamina() < move.stamina) {
            return;
        }
        float speed = kmod.com.ucdmrpg.combat.Combat.speed(Progression.stats(mc.player));
        PlayerAnims.play(mc.player.getId(), move, speed);
        busyUntil = now + Math.round(move.duration / speed);
        if (counter) {
            countered = true;
        } else {
            comboStep = (comboStep + 1) % grip.length();
        }
        comboUntil = busyUntil + 12;
    }

    private static void animate(CombatPackets.Animate payload) {
        Minecraft mc = Minecraft.getInstance();
        Move move = Move.byId(payload.move());
        if (mc.player != null && payload.entity() == mc.player.getId()) {
            long now = mc.level.getGameTime();
            if (move == Move.FLINCH || move == Move.STUNNED) {
                stunUntil = Math.max(stunUntil, now + Math.round(move.duration / payload.speed()));
                busyUntil = 0;
                charging = false;
                pendingLight = false;
                attackHeld = -1;
            } else if (move == Move.ROAR) {
                // explosão: livre de novo
                stunUntil = 0;
            } else if (move.hitTick >= 0) {
                if (move.heavy() || move == Move.LUNGE || move == Move.LAUNCHER || move == Move.PLUNGE
                        || move == Move.SWEEP) {
                    comboStep = 0;
                }
                busyUntil = now + Math.round(move.duration / payload.speed());
                if (PlayerAnims.recent(payload.entity(), move)) {
                    return;
                }
            } else if (move.name().startsWith("DODGE_") && PlayerAnims.recent(payload.entity(), move)) {
                return;
            }
        }
        PlayerAnims.play(payload.entity(), move, payload.speed());
    }

    /** o impulso e a pose da esquiva saem no instante em que a tecla é apertada. */
    private static void predictDodge(Minecraft mc, int direction) {
        long now = mc.level.getGameTime();
        CharacterSheet sheet = mc.player.getAttached(Characters.SHEET);
        float cost = kmod.com.ucdmrpg.combat.Combat.dodgeCost(sheet, now - lastDodge < 60);
        if (now < dodgeReady || mc.player.isPassenger() || Progression.vitals(mc.player).stamina() < cost) {
            return;
        }
        lastDodge = now;
        countered = false;
        dodgeReady = now + 16;
        Vec3 look = mc.player.getLookAngle().multiply(1, 0, 1).normalize();
        Vec3 side = new Vec3(look.z, 0, -look.x);
        Vec3 way = switch (direction) {
            case 1 -> look.scale(-1);
            case 2 -> side;
            case 3 -> side.scale(-1);
            default -> look;
        };
        mc.player.setDeltaMovement(way.x * 1.05, mc.player.onGround() ? 0.22 : 0.05, way.z * 1.05);
        PlayerAnims.play(mc.player.getId(), Move.byId(Move.DODGE_FORWARD.ordinal() + direction));
    }

    /** ticks em que o HUD ainda mostra que houve luta. */
    private static int fightTicks;

    private static boolean canFight(Minecraft mc) {
        return mc.player != null && Characters.has(mc.player) && !mc.player.isSpectator() && !mc.player.isPassenger();
    }

    public static boolean fighting() {
        return fightTicks > 0;
    }

    private static void send(int kind, int arg) {
        kmod.com.ucdmrpg.client.hud.Guide.sent(kind);
        ClientPlayNetworking.send(new CombatPackets.Action(kind, arg));
    }

    /**
     * Chamado quando o jogo ia atacar. Devolve true quando o combate do mod toma o lugar. O combate vale o tempo
     * todo, então só entra onde o clique não serve para outra coisa: num bloco continua minerando e colhendo.
     */
    public static boolean attack() {
        Minecraft mc = Minecraft.getInstance();
        if (!canFight(mc) || !combatClick(mc)) {
            return false;
        }
        // o golpe leve só sai ao soltar o botão; segurando, o clique vira carga sem soco antes
        attackHeld = 0;
        pendingLight = true;
        fightTicks = 80;
        return true;
    }

    private static boolean combatClick(Minecraft mc) {
        ItemStack main = mc.player.getMainHandItem();
        Grip grip = Grip.of(main);
        // arma ou punho; picareta, vara, comida e blocos só lutam quando o alvo é um monstro
        boolean fighter = grip != Grip.FIST || main.isEmpty();
        HitResult hit = mc.hitResult;
        if (hit instanceof EntityHitResult entity) {
            Entity target = entity.getEntity();
            if (!(target instanceof LivingEntity) || target instanceof ArmorStand
                    || target instanceof TamableAnimal pet && pet.getOwner() == mc.player) {
                return false;
            }
            return fighter || target instanceof Enemy;
        }
        if (hit instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK) {
            // capim e flores na frente de um monstro não atrapalham o golpe de quem está armado
            return grip != Grip.FIST && mc.level.getBlockState(block.getBlockPos())
                    .getCollisionShape(mc.level, block.getBlockPos()).isEmpty() && enemyAhead(mc);
        }
        return fighter;
    }

    private static boolean enemyAhead(Minecraft mc) {
        Vec3 look = mc.player.getLookAngle();
        return !mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(3.5), entity -> entity instanceof Enemy
                && entity.position().subtract(mc.player.position()).normalize().dot(look) > 0.6).isEmpty();
    }

    /** o jogo não deve minerar enquanto o clique foi usado num golpe. */
    public static boolean holdingAttack() {
        return attackHeld >= 0;
    }

    /**
     * O botão de usar só defende quando não há o que usar: mirando no ar (ou num monstro), de mãos vazias ou com uma
     * arma. Portas, baús, plantação, pesca, aldeões e montarias continuam como no jogo.
     */
    private static boolean canBlockWith(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (mc.hitResult instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK) {
            return false;
        }
        if (mc.hitResult instanceof EntityHitResult entity && !(entity.getEntity() instanceof Enemy)) {
            return false;
        }
        for (ItemStack stack : new ItemStack[]{player.getMainHandItem(), player.getOffhandItem()}) {
            if (stack.getUseAnimation() != ItemUseAnimation.NONE || stack.is(Items.ENDER_PEARL)) {
                return false;
            }
        }
        ItemStack main = player.getMainHandItem();
        return main.isEmpty() || Grip.of(main) != Grip.FIST;
    }

    public static boolean use() {
        Minecraft mc = Minecraft.getInstance();
        return canFight(mc) && canBlockWith(mc);
    }

    public static boolean glowing(Entity entity) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || entity == mc.player) {
            return false;
        }
        Long until = REVEALED.get(entity.getId());
        if (until != null && mc.level.getGameTime() < until) {
            return true;
        }
        // faro do demi-human cachorro: sente os feridos por perto
        if (entity instanceof LivingEntity living && living.getHealth() < living.getMaxHealth() * 0.5f
                && entity.distanceToSqr(mc.player) < 16 * 16) {
            CharacterSheet sheet = mc.player.getAttached(Characters.SHEET);
            return sheet != null && sheet.race().equals("demihuman") && sheet.variant().equals("dog");
        }
        return false;
    }

    private static int direction(Minecraft mc) {
        if (mc.options.keyDown.isDown()) {
            return 1;
        }
        if (mc.options.keyLeft.isDown()) {
            return 2;
        }
        if (mc.options.keyRight.isDown()) {
            return 3;
        }
        return 0;
    }

    /** usa a habilidade da tecla {@code slot}, ou toca o aviso de que não dá. */
    static void skill(Minecraft mc, int slot) {
        if (ready(mc.player, slot)) {
            fightTicks = 80;
            send(CombatPackets.SKILL, slot);
        } else {
            HudSounds.denied();
        }
    }

    /** a habilidade está recarregada e há energia (o servidor confere de novo). */
    private static boolean ready(LocalPlayer player, int slot) {
        CharacterSheet sheet = player.getAttached(Characters.SHEET);
        Skill skill = sheet == null ? null : Skill.of(player, sheet, slot);
        if (skill == null && Cyberware.isCyber(player)) {
            // o servidor explica que falta o implante
            return true;
        }
        if (skill == null || Progression.cooldowns(player).left(slot, player.level().getGameTime()) > 0) {
            return false;
        }
        if (Cyberware.isCyber(player)) {
            // implante não gasta energia
            return true;
        }
        int tree = Progression.progress(player).tree();
        if (!SkillTree.has(tree, slot, SkillTree.UNLOCK)) {
            // o servidor explica que falta liberar na árvore
            return true;
        }
        float cost = skill.energy * (sheet.archetype().equals("sage") ? 0.8f : 1)
                * (SkillTree.has(tree, slot, SkillTree.SWIFT) ? SkillTree.SWIFT_COST : 1);
        return Progression.vitals(player).energy() >= cost;
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null || !Characters.has(mc.player)) {
            attackHeld = -1;
            pendingLight = false;
            charging = false;
            blocking = false;
            return;
        }
        boolean free = mc.gui.screen() == null && !Cutscene.active();
        if (fightTicks > 0) {
            fightTicks--;
        }
        SkillBar.tick(mc, free);
        LockOn.tick(mc);
        // o instante do tiro perfeito também se ouve
        if (mc.player.isUsingItem() && mc.player.getUseItem().getItem() instanceof net.minecraft.world.item.BowItem
                && mc.player.getTicksUsingItem() == kmod.com.ucdmrpg.combat.Ranged.PERFECT_FROM) {
            mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                    net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, 1.9f, 0.9f));
        }
        while (Keys.DODGE.consumeClick()) {
            if (free) {
                if (Progression.vitals(mc.player).stamina() < 17) {
                    HudSounds.denied();
                }
                // atordoado, a mesma tecla pede a explosão: quem decide é o servidor
                if (!stunned()) {
                    predictDodge(mc, direction(mc));
                }
                send(CombatPackets.DODGE, direction(mc));
            }
        }
        if (attackHeld >= 0) {
            // segurou o clique e a mira foi parar num bloco antes de carregar: é para minerar
            boolean mining = !charging && mc.hitResult instanceof BlockHitResult block
                    && block.getType() == HitResult.Type.BLOCK;
            if (mining) {
                pendingLight = false;
            }
            if (free && mc.options.keyAttack.isDown() && !mining) {
                attackHeld++;
                if (attackHeld == HOLD_FOR_HEAVY) {
                    pendingLight = false;
                    charging = true;
                    send(CombatPackets.CHARGE, 0);
                }
            } else {
                if (charging) {
                    send(CombatPackets.HEAVY, 0);
                } else if (pendingLight && free) {
                    predictSwing(mc);
                    send(CombatPackets.LIGHT, 0);
                }
                pendingLight = false;
                charging = false;
                attackHeld = -1;
            }
        }
        boolean wanted = free && canFight(mc) && mc.options.keyUse.isDown() && canBlockWith(mc);
        if (wanted != blocking) {
            blocking = wanted;
            send(wanted ? CombatPackets.BLOCK_ON : CombatPackets.BLOCK_OFF, 0);
        }
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(CombatClient::tick);
        ClientPlayNetworking.registerGlobalReceiver(CombatPackets.Animate.TYPE,
                (payload, context) -> animate(payload));
        ClientPlayNetworking.registerGlobalReceiver(CombatPackets.Status.TYPE,
                (payload, context) -> CombatHud.status(payload));
        ClientPlayNetworking.registerGlobalReceiver(CombatPackets.Hits.TYPE,
                (payload, context) -> CombatHud.hits(payload));
        ClientPlayNetworking.registerGlobalReceiver(CombatPackets.Callout.TYPE,
                (payload, context) -> CombatHud.callout(payload.kind()));
        ClientPlayNetworking.registerGlobalReceiver(CombatPackets.Casting.TYPE,
                (payload, context) -> CombatHud.casting(payload));
        ClientPlayNetworking.registerGlobalReceiver(CombatPackets.Reveal.TYPE, (payload, context) -> {
            var level = context.client().level;
            if (level != null) {
                long until = level.getGameTime() + payload.ticks();
                payload.entities().forEach(id -> REVEALED.put(id, until));
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            PlayerAnims.clear();
            REVEALED.clear();
            SkillBar.close();
            fightTicks = 0;
            attackHeld = -1;
            stunUntil = 0;
            busyUntil = 0;
            dodgeReady = 0;
            lastDodge = -1000;
            CombatHud.clear();
            LockOn.clear();
        });
    }
}
