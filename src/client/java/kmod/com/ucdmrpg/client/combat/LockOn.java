package kmod.com.ucdmrpg.client.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

/** Travar a mira: a câmera segue o alvo até ele morrer, sumir ou a tecla ser apertada de novo. */
public final class LockOn {
    private static final double RANGE = 24;
    private static LivingEntity target;
    private static int hidden;

    private LockOn() {
    }

    public static LivingEntity target() {
        return target;
    }

    public static void clear() {
        target = null;
    }

    private static void sound(float pitch) {
        Minecraft.getInstance().getSoundManager()
                .play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT.value(), pitch, 0.6f));
    }

    public static void toggle(Minecraft mc) {
        if (target != null) {
            target = null;
            sound(0.8f);
            return;
        }
        target = find(mc.player);
        hidden = 0;
        sound(target == null ? 0.5f : 1.7f);
    }

    /** o que está mais perto do centro da tela. */
    private static LivingEntity find(LocalPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        LivingEntity best = null;
        double score = 0.6;
        for (Entity entity : player.level().getEntities(player, player.getBoundingBox().inflate(RANGE))) {
            if (!(entity instanceof LivingEntity living) || !living.isAlive() || living instanceof ArmorStand
                    || living.isInvisible() || living instanceof TamableAnimal pet && pet.getOwner() == player
                    || !player.hasLineOfSight(living)) {
                continue;
            }
            double aim = chest(living).subtract(eye).normalize().dot(look);
            if (aim > score) {
                score = aim;
                best = living;
            }
        }
        return best;
    }

    private static Vec3 chest(LivingEntity entity) {
        return entity.position().add(0, entity.getBbHeight() * 0.6, 0);
    }

    static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (target == null || player == null) {
            return;
        }
        hidden = player.hasLineOfSight(target) ? 0 : hidden + 1;
        if (!target.isAlive() || target.isRemoved() || target.level() != player.level()
                || target.distanceTo(player) > RANGE + 4 || hidden > 40) {
            target = null;
            sound(0.6f);
            return;
        }
        if (mc.gui.screen() != null) {
            return;
        }
        Vec3 to = chest(target).subtract(player.getEyePosition());
        double flat = Math.sqrt(to.x * to.x + to.z * to.z);
        float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        float pitch = Mth.clamp((float) -Math.toDegrees(Math.atan2(to.y, flat)), -60, 60);
        player.setYRot(player.getYRot() + Mth.wrapDegrees(yaw - player.getYRot()) * 0.5f);
        player.setXRot(player.getXRot() + (pitch - player.getXRot()) * 0.35f);
    }
}
