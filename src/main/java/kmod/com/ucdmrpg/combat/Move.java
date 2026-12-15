package kmod.com.ucdmrpg.combat;

/**
 * Cada movimento com animação: golpes (tempo do acerto em ticks, força, alcance, abertura, empurrão, estamina e
 * atordoamento) e poses de habilidades. O número da ordem vai pela rede: acrescentar sempre no FIM.
 */
public enum Move {
    //      duração acerto dano alcance abertura empurrão estamina atordoa(ticks)
    FIST1(9, 4, 1.00f, 3.2, 0.45, 0.20, 5, 6),
    FIST2(9, 4, 1.10f, 3.2, 0.45, 0.20, 5, 6),
    FIST3(13, 6, 1.70f, 3.4, 0.35, 0.70, 8, 16),
    FIST_HEAVY(17, 7, 2.60f, 3.6, 0.35, 1.30, 24, 30),
    SWORD1(10, 4, 1.00f, 3.8, 0.15, 0.20, 6, 6),
    SWORD2(10, 4, 1.05f, 3.8, 0.15, 0.20, 6, 6),
    SWORD3(15, 7, 1.60f, 4.0, 0.00, 0.65, 10, 16),
    SWORD_HEAVY(19, 8, 2.30f, 4.6, 0.75, 0.90, 24, 28),
    AXE1(13, 7, 1.15f, 3.5, 0.30, 0.40, 8, 10),
    AXE2(13, 7, 1.20f, 3.5, 0.20, 0.40, 8, 10),
    AXE3(18, 9, 1.80f, 3.6, 0.30, 0.90, 14, 22),
    AXE_HEAVY(22, 11, 2.60f, 3.9, -0.10, 1.10, 30, 40),
    BLUNT1(14, 7, 1.15f, 3.4, 0.30, 0.60, 9, 14),
    BLUNT2(14, 7, 1.20f, 3.4, 0.25, 0.60, 9, 14),
    BLUNT3(19, 10, 1.80f, 3.5, 0.30, 1.20, 15, 30),
    BLUNT_HEAVY(24, 12, 2.50f, 3.8, 0.10, 1.80, 32, 50),
    POLE1(10, 5, 0.95f, 4.8, 0.80, 0.30, 6, 6),
    POLE2(10, 5, 1.00f, 4.8, 0.80, 0.30, 6, 6),
    POLE3(15, 7, 1.50f, 4.4, 0.00, 0.90, 11, 16),
    POLE_HEAVY(20, 9, 2.30f, 5.4, 0.85, 1.20, 26, 30),

    // poses sem golpe próprio
    CHARGE(200, -1),
    BLOCK(200, -1),
    PARRY(10, -1),
    DODGE_FORWARD(11, -1),
    DODGE_BACK(11, -1),
    DODGE_LEFT(11, -1),
    DODGE_RIGHT(11, -1),
    CAST(14, -1),
    SLAM(18, -1),
    DASH(12, -1),
    BREATH(30, -1),
    LEAP(16, -1),
    FLURRY(30, -1),
    BLAST(12, -1),
    FOCUS(24, -1),
    STOP(1, -1),

    // chegada ao mundo (uma por raça)
    INTRO_HUMAN(110, -1),
    INTRO_CYBERHUMAN(110, -1),
    INTRO_DEMIHUMAN(110, -1),
    INTRO_BEAST(110, -1),
    INTRO_ONDINA(110, -1),
    INTRO_REVENANT(110, -1),
    INTRO_WARDENBORN(110, -1),

    // pose de quem libera o poder (uma por raça)
    POWER_HUMAN(200, -1),
    POWER_CYBERHUMAN(200, -1),
    POWER_DEMIHUMAN(200, -1),
    POWER_BEAST(200, -1),
    POWER_ONDINA(200, -1),
    POWER_REVENANT(200, -1),
    POWER_WARDENBORN(200, -1),

    // poses das habilidades de raça
    ROAR(22, -1),
    CLAW(14, -1),
    AIM(20, -1),
    RAISE(26, -1),
    GRIP(20, -1),

    // reações de quem apanha (a velocidade da animação diz quanto tempo dura)
    FLINCH(10, -1),
    STUNNED(30, -1),

    // sequências especiais (ver Combat.special)
    LAUNCHER(16, 7, 1.30f, 3.6, 0.35, 0.10, 16, 10),
    LUNGE(14, 7, 1.20f, 4.2, 0.40, 0.60, 16, 10),
    COUNTER(10, 4, 1.50f, 4.0, 0.30, 0.80, 6, 12),
    PLUNGE(18, 8, 1.80f, 3.6, -1.0, 0.90, 22, 20),
    SWEEP(18, 8, 1.20f, 4.0, -0.2, 0.40, 20, 16),
    /** com arco ou besta na mão: chute que abre distância. */
    KICK(11, 4, 0.80f, 3.0, 0.35, 1.70, 8, 10);

    public final int duration;
    public final int hitTick;
    public final float damage;
    public final double range;
    /** cosseno mínimo entre o olhar e o alvo: 1 = só bem na frente, -1 = em volta. */
    public final double arc;
    public final double knockback;
    public final float stamina;
    public final int stagger;

    Move(int duration, int hitTick, float damage, double range, double arc, double knockback, float stamina,
         int stagger) {
        this.duration = duration;
        this.hitTick = hitTick;
        this.damage = damage;
        this.range = range;
        this.arc = arc;
        this.knockback = knockback;
        this.stamina = stamina;
        this.stagger = stagger;
    }

    Move(int duration, int hitTick) {
        this(duration, hitTick, 0, 0, 0, 0, 0, 0);
    }

    public boolean heavy() {
        return name().endsWith("HEAVY");
    }

    /** último golpe da sequência ou golpe forte: mais impacto. */
    public boolean finisher() {
        return heavy() || name().endsWith("3") || this == PLUNGE || this == SWEEP;
    }

    public static Move byId(int id) {
        return id >= 0 && id < values().length ? values()[id] : STOP;
    }
}
