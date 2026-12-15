package kmod.com.ucdmrpg.progress;

import kmod.com.ucdmrpg.character.Attribute;
import kmod.com.ucdmrpg.character.CharacterSheet;

/** As contas do personagem, iguais no servidor e na tela. */
public record Stats(CharacterSheet sheet, Progress progress) {
    public int total(Attribute attribute) {
        int base = this.sheet == null ? Attribute.BASE : this.sheet.total(attribute);
        return base + this.progress.spent(attribute);
    }

    /** quanto o atributo está acima do básico. */
    private float bonus(Attribute attribute) {
        return total(attribute) - Attribute.BASE;
    }

    /** o bônus que vale agora, conforme a porcentagem do poder liberada (50% = metade, 100% = tudo). */
    private float released(Attribute attribute) {
        return Math.max(0, bonus(attribute)) * this.progress.release() / 100f + Math.min(0, bonus(attribute));
    }

    public float meleeMultiplier() {
        return Math.max(-0.3f, 0.04f * released(Attribute.STRENGTH));
    }

    public float armorBonus() {
        return Math.max(0, Math.min(20, 0.4f * released(Attribute.RESISTANCE)));
    }

    /** fração do dano que ainda passa. */
    public float damageTaken() {
        return 100f / (100f + 3f * Math.max(0, released(Attribute.RESISTANCE)));
    }

    public float healthBonus() {
        return Math.max(-10, bonus(Attribute.VITALITY));
    }

    public float speedMultiplier() {
        return Math.max(-0.15f, Math.min(0.5f, 0.008f * released(Attribute.AGILITY)));
    }

    public float attackSpeedMultiplier() {
        return Math.max(-0.2f, Math.min(0.8f, 0.012f * released(Attribute.AGILITY)));
    }

    public float jumpBonus() {
        return Math.max(0, Math.min(0.18f, 0.003f * released(Attribute.AGILITY)));
    }

    public float maxEnergy() {
        return Math.max(50, 100 + 10 * bonus(Attribute.ENERGY));
    }

    public float energyPerSecond() {
        return maxEnergy() * 0.025f * Math.max(0.5f, 1 + 0.03f * bonus(Attribute.CONTROL));
    }

    /** quanta carga neural um ciber-humano aguenta antes de surtar. */
    public float neuralCapacity() {
        return Math.max(60, 100 + 3 * bonus(Attribute.ENERGY));
    }

    /** carga neural que se dissipa por segundo. */
    public float neuralRecovery() {
        return neuralCapacity() * 0.015f * Math.max(0.5f, 1 + 0.03f * bonus(Attribute.CONTROL));
    }

    public float maxStamina() {
        return Math.max(60, 100 + 4 * (bonus(Attribute.RESISTANCE) + bonus(Attribute.AGILITY)));
    }

    /** multiplicador do dano das habilidades. */
    public float skillPower() {
        return 1 + Math.max(-0.3f, 0.05f * released(Attribute.ENERGY));
    }

    public float critChance() {
        return Math.max(0, Math.min(0.4f, 0.01f * bonus(Attribute.CONTROL)));
    }

    public float cooldownFactor() {
        return 1 - Math.max(0, Math.min(0.4f, 0.008f * bonus(Attribute.CONTROL)));
    }

    public int level() {
        return 1 + this.progress.spentTotal() / 3;
    }

    /** o "poder de luta": sobe com os atributos, o nível e a porcentagem liberada. */
    public long power() {
        double sum = 0;
        for (Attribute attribute : Attribute.values()) {
            sum += Math.max(1, total(attribute));
        }
        return Math.round(sum * 10 * (1 + level() / 10.0) * this.progress.release() / 100.0);
    }

    /** preço do próximo ponto quando já foram gastos {@code spent} pontos. */
    public static long cost(int spent) {
        return 8 + 2L * spent;
    }

    public static long cost(int spent, int amount) {
        long total = 0;
        for (int i = 0; i < amount; i++) {
            total += cost(spent + i);
        }
        return total;
    }

    /** quantos pontos dá para comprar (até {@code limit}) com {@code tp}. */
    public static int affordable(int spent, long tp, int limit) {
        int amount = 0;
        while (amount < limit && tp >= cost(spent + amount)) {
            tp -= cost(spent + amount);
            amount++;
        }
        return amount;
    }
}
