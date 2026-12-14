package kmod.com.ucdmrpg.client.menu;

/** Implementado (por mixin) pelas telas de espera do jogo. */
public interface LoadingProgress {
    String ucdmrpg$title();

    /** de 0 a 1, ou negativo quando não se sabe quanto falta. */
    float ucdmrpg$progress();
}
