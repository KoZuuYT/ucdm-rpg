package kmod.com.ucdmrpg.menu;

/**
 * Encaixa o desenho de 3840x2160 em qualquer janela sem esticar: o miolo (título e botões) fica centralizado
 * com a mesma proporção, e o que é de borda (moldura, cubos, versão) gruda na borda da tela.
 * Tudo em pixels reais da janela.
 */
public record MenuLayout(int width, int height, float scale, float offsetX, float offsetY) {
    public static final float DESIGN_W = 3840;
    public static final float DESIGN_H = 2160;

    public static MenuLayout of(int width, int height) {
        float scale = Math.min(width / DESIGN_W, height / DESIGN_H);
        return new MenuLayout(width, height, scale, (width - DESIGN_W * scale) / 2, (height - DESIGN_H * scale) / 2);
    }

    /** posição X de um ponto do miolo. */
    public float x(float designX) {
        return offsetX + designX * scale;
    }

    public float y(float designY) {
        return offsetY + designY * scale;
    }

    /** X de algo preso à borda esquerda (desenho na metade esquerda) ou direita. */
    public float edgeX(float designX) {
        return designX < DESIGN_W / 2 ? designX * scale : width - (DESIGN_W - designX) * scale;
    }

    public float edgeY(float designY) {
        return designY < DESIGN_H / 2 ? designY * scale : height - (DESIGN_H - designY) * scale;
    }

    public float size(float design) {
        return design * scale;
    }

    /** o ponto (px, py) está sobre o retângulo do miolo dado em medidas do desenho? */
    public boolean over(double px, double py, float designX, float designY, float w, float h) {
        return px >= x(designX) && px < x(designX + w) && py >= y(designY) && py < y(designY + h);
    }
}
