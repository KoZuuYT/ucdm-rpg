package kmod.com.ucdmrpg.client.combat;

import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.client.Keys;
import kmod.com.ucdmrpg.client.anim.PlayerAnims;
import kmod.com.ucdmrpg.client.cutscene.Cutscene;
import kmod.com.ucdmrpg.client.hud.HudSounds;
import kmod.com.ucdmrpg.progress.Progression;
import kmod.com.ucdmrpg.skill.Skill;
import kmod.com.ucdmrpg.skill.SkillTree;
import kmod.com.ucdmrpg.combat.Combat;
import kmod.com.ucdmrpg.combat.CombatPackets;
import kmod.com.ucdmrpg.combat.Grip;
import kmod.com.ucdmrpg.combat.Move;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.HitResult;

import java.util.HashMap;
import java.util.Map;

/** Lado do jogador no combate: transforma cliques e teclas em ações e recebe animações. */
public final class CombatClient {
    /** ticks segurando o ataque até virar golpe forte. */
    private static final int HOLD_FOR_HEAVY = 7;

    private static int attackHeld = -1;
    private static boolean charging;
    private static boolean blocking;
    /** criaturas contornadas pela ecolocalização -> tick em que somem. */
    private static final Map<Integer, Long> REVEALED = new HashMap<>();

    private CombatClient() {
    }

    private static boolean fighting(Minecraft mc) {
        return mc.player != null && Characters.has(mc.player) && Combat.inBattle(mc.player) && !mc.player.isSpectator();
    }

    private static void send(int kind, int arg) {
        ClientPlayNetworking.send(new CombatPackets.Action(kind, arg));
    }

    /**
     * Chamado quando o jogo ia atacar. Devolve true quando o combate do mod toma o lugar (para minerar, basta mirar
     * num bloco sem estar com arma de golpe).
     */
    public static boolean attack() {
        Minecraft mc = Minecraft.getInstance();
        if (!fighting(mc)) {
            return false;
        }
        Grip grip = Grip.of(mc.player.getMainHandItem());
        boolean block = mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK;
        if (block && grip != Grip.SWORD && grip != Grip.BLUNT && grip != Grip.POLE) {
            return false;
        }
        attackHeld = 0;
        send(CombatPackets.LIGHT, 0);
        return true;
    }

    /** o jogo não deve minerar enquanto o clique foi usado num golpe. */
    public static boolean holdingAttack() {
        return attackHeld >= 0;
    }

    /** com o botão de usar, na luta, se não há o que usar o jogador se defende. */
    private static boolean canBlockWith(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (mc.hitResult != null && mc.hitResult.getType() != HitResult.Type.MISS && Grip.of(player.getMainHandItem())
                != Grip.SWORD) {
            return false;
        }
        for (ItemStack stack : new ItemStack[]{player.getMainHandItem(), player.getOffhandItem()}) {
            if (stack.getUseAnimation() != ItemUseAnimation.NONE || stack.is(Items.ENDER_PEARL)) {
                return false;
            }
        }
        ItemStack main = player.getMainHandItem();
        return main.isEmpty() || Grip.of(main) != Grip.FIST || main.is(ItemTags.PICKAXES);
    }

    public static boolean use() {
        Minecraft mc = Minecraft.getInstance();
        return fighting(mc) && canBlockWith(mc);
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

    /** a habilidade está recarregada e há energia (o servidor confere de novo). */
    private static boolean ready(LocalPlayer player, int slot) {
        CharacterSheet sheet = player.getAttached(Characters.SHEET);
        if (sheet == null || Progression.cooldowns(player).left(slot, player.level().getGameTime()) > 0) {
            return false;
        }
        int tree = Progression.progress(player).tree();
        if (slot < SkillTree.SKILLS && !SkillTree.has(tree, slot, SkillTree.UNLOCK)) {
            // o servidor explica que falta liberar na árvore
            return true;
        }
        float cost = Skill.of(sheet, slot).energy * (sheet.archetype().equals("sage") ? 0.8f : 1)
                * (slot < SkillTree.SKILLS && SkillTree.has(tree, slot, SkillTree.SWIFT) ? SkillTree.SWIFT_COST : 1);
        return Progression.vitals(player).energy() >= cost;
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null || !Characters.has(mc.player)) {
            attackHeld = -1;
            charging = false;
            blocking = false;
            return;
        }
        boolean free = mc.gui.screen() == null && !Cutscene.active();
        while (Keys.BATTLE.consumeClick()) {
            send(CombatPackets.TOGGLE, 0);
        }
        while (Keys.DODGE.consumeClick()) {
            if (free) {
                if (Progression.vitals(mc.player).stamina() < 13) {
                    HudSounds.denied();
                }
                send(CombatPackets.DODGE, direction(mc));
            }
        }
        for (int i = 0; i < Keys.SKILLS.length; i++) {
            while (Keys.SKILLS[i].consumeClick()) {
                if (free) {
                    if (ready(mc.player, i)) {
                        send(CombatPackets.SKILL, i);
                    } else {
                        HudSounds.denied();
                    }
                }
            }
        }
        if (attackHeld >= 0) {
            if (free && mc.options.keyAttack.isDown()) {
                attackHeld++;
                if (attackHeld == HOLD_FOR_HEAVY) {
                    charging = true;
                    send(CombatPackets.CHARGE, 0);
                }
            } else {
                if (charging) {
                    send(CombatPackets.HEAVY, 0);
                }
                charging = false;
                attackHeld = -1;
            }
        }
        boolean wanted = free && fighting(mc) && mc.options.keyUse.isDown() && canBlockWith(mc);
        if (wanted != blocking) {
            blocking = wanted;
            send(wanted ? CombatPackets.BLOCK_ON : CombatPackets.BLOCK_OFF, 0);
        }
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(CombatClient::tick);
        ClientPlayNetworking.registerGlobalReceiver(CombatPackets.Animate.TYPE,
                (payload, context) -> PlayerAnims.play(payload.entity(), Move.byId(payload.move())));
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
            attackHeld = -1;
        });
    }
}
