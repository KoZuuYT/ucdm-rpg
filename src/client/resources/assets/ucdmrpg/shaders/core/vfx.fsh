#version 330
#extension GL_ARB_separate_shader_objects : require

// Efeitos do UCDM, desenhados "pixelados" (32x32 e poucos tons) para combinar com o jogo.
// O andamento do efeito (0 a 1) vem escondido no UV: uv.x = 2 * andamento_em_centesimos + u.

#include <minecraft:dynamictransforms.glsl>

layout(location = 0) in vec2 texCoord0;
layout(location = 1) in vec4 vertexColor;

layout(location = 0) out vec4 fragColor;

const float PI = 3.14159265;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0)), f.x), f.y);
}

void main() {
    float k = floor(texCoord0.x * 0.5 + 0.0005);
    float p = clamp(k / 100.0, 0.0, 1.0);
    vec2 uv = vec2(texCoord0.x - 2.0 * k, texCoord0.y);
    uv = (floor(uv * 32.0) + 0.5) / 32.0;
    vec2 c = uv * 2.0 - 1.0;
    float r = length(c);
    float a = atan(c.x, -c.y);
    float alpha = 0.0;
    float white = 0.0;

#ifdef SHAPE_ARC
    // corte: um crescente que varre da direita para a esquerda, com rastro
    float head = mix(1.5, -1.7, 1.0 - pow(1.0 - min(p * 1.7, 1.0), 3.0));
    float behind = a - head;
    float trail = 2.2 * (1.0 - p * 0.6);
    if (behind > 0.0 && behind < trail && abs(a) < 1.9) {
        float along = 1.0 - behind / trail;
        float width = 0.34 * along * (1.0 - p * 0.4);
        float edge = 0.94 - r;
        if (edge > 0.0 && edge < width) {
            alpha = along * (1.0 - p * p);
            white = edge < width * 0.35 ? 1.0 : 0.0;
            if (noise(vec2(a * 14.0, r * 9.0)) > along + 0.25) alpha = 0.0;
        }
    }
#endif

#ifdef SHAPE_RING
    // onda de choque: anel quebrado que cresce
    float radius = 1.0 - pow(1.0 - p, 3.0);
    float jag = (noise(vec2(a * 5.0, p * 3.0)) - 0.5) * 0.12;
    float d = radius * 0.92 + jag - r;
    float thick = 0.26 * (1.0 - p) + 0.03;
    if (d > 0.0 && d < thick) {
        alpha = 1.0 - p;
        white = d < thick * 0.35 ? 1.0 : 0.0;
    }
#endif

#ifdef SHAPE_ORB
    float pulse = 0.06 * sin(p * 60.0);
    float core = 0.42 + pulse;
    if (r < core) {
        alpha = 1.0;
        white = 1.0;
    } else if (r < core + 0.2) {
        alpha = 0.95;
    } else if (r < 1.0) {
        alpha = pow(1.0 - r, 1.5) * 1.6 * step(0.35, noise(vec2(a * 6.0, r * 8.0 - p * 30.0)));
    }
#endif

#ifdef SHAPE_BURST
    // estrela de impacto: raios que saem do centro e somem
    float rays = pow(abs(sin(a * 5.0 + hash(vec2(k, 1.0)) * 0.2 + 0.6)), 6.0) * 0.7
            + pow(abs(sin(a * 3.0 + 1.7)), 14.0) * 0.6;
    float inner = p * 0.75;
    float outer = 0.25 + rays * 0.75 * min(1.0, p * 2.5 + 0.3);
    if (r > inner && r < outer) {
        alpha = 1.0 - p * p;
        white = r < inner + 0.22 ? 1.0 : 0.0;
    }
#endif

#ifdef SHAPE_FLAME
    // aura: línguas de energia subindo pelos lados
    float up = 1.0 - uv.y;
    float n = noise(vec2(uv.x * 7.0, up * 4.0 - p * 26.0)) * 0.7 + noise(vec2(uv.x * 15.0, up * 9.0 - p * 44.0)) * 0.3;
    float side = abs(c.x);
    float body = n - up * 0.75 - side * side * 0.45;
    if (body > 0.12) {
        float fade = smoothstep(0.0, 0.12, p) * (1.0 - smoothstep(0.75, 1.0, p));
        alpha = fade * (body > 0.3 ? 0.75 : 0.45) * smoothstep(0.15, 0.55, side + up * 0.4);
        white = body > 0.42 ? 1.0 : 0.0;
    }
#endif

#ifdef SHAPE_SHIELD
    // barreira: favos que brilham numa onda que sobe
    vec2 h = uv * vec2(6.0, 9.0);
    h.x += mod(floor(h.y), 2.0) * 0.5;
    vec2 cell = abs(fract(h) - 0.5);
    float line = step(0.4, max(cell.x, cell.y));
    float wave = pow(max(0.0, sin((uv.y * 4.0 + p * 40.0))), 8.0);
    float edge = step(0.9, max(abs(c.x), abs(c.y)));
    alpha = max(line * (0.22 + wave * 0.6), edge * 0.55) + wave * 0.08;
    alpha *= smoothstep(0.0, 0.06, p) * (1.0 - smoothstep(0.93, 1.0, p));
    white = wave > 0.6 && line > 0.5 ? 1.0 : 0.0;
#endif

#ifdef SHAPE_BOLT
    // raio entre dois pontos (u ao longo, v na largura)
    float wobble = (noise(vec2(uv.x * 9.0, p * 25.0)) - 0.5) * 1.3 * sin(uv.x * PI);
    float d2 = abs(c.y - wobble);
    if (d2 < 0.3 * (1.0 - p * 0.7)) {
        alpha = 1.0 - p * p;
        white = d2 < 0.1 ? 1.0 : 0.0;
    }
#endif

#ifdef SHAPE_STREAK
    // risco de velocidade feito de blocos: encurta da cauda para a ponta
    float cell = floor(uv.x * 8.0) / 8.0;
    if (cell >= p * 0.9 && abs(c.y) < 0.75) {
        alpha = 0.35 + cell * 0.75;
        white = cell > 0.7 ? 1.0 : 0.0;
    }
#endif

#ifdef SHAPE_SOLID
    // face de um vulto: cor chapada com borda mais forte, em blocos de 8x8
    vec2 block = (floor(uv * 8.0) + 0.5) / 8.0;
    vec2 away = abs(block * 2.0 - 1.0);
    alpha = max(away.x, away.y) > 0.7 ? 1.0 : 0.6;
#endif

#ifdef SHAPE_HEX
    // anel hexagonal com marcas que giram
    float turn = a + p * PI * 0.667;
    float sector = mod(turn + PI, PI / 3.0) - PI / 6.0;
    float hex = r * cos(sector);
    if (hex < 0.86 && hex > 0.72) {
        alpha = 1.0;
        white = hex > 0.8 ? 1.0 : 0.0;
    } else if (hex < 0.66 && hex > 0.6 && fract(turn * 12.0 / PI) < 0.5) {
        alpha = 0.6;
    }
#endif

#ifdef SHAPE_BEAM
    // raio grosso (u ao longo, v na largura): miolo branco, anéis de energia correndo e bordas quebradas
    float open = min(1.0, p * 5.0) * (1.0 - max(0.0, p - 0.55) / 0.45);
    float band = step(0.55, fract(uv.x * 6.0 - p * 9.0));
    float side3 = abs(c.y);
    float limit = (0.75 + 0.2 * noise(vec2(uv.x * 14.0, p * 40.0))) * open;
    if (side3 < limit) {
        white = side3 < limit * 0.4 ? 1.0 : 0.0;
        alpha = side3 < limit * 0.4 ? 1.0 : (band > 0.5 ? 0.85 : 0.5);
    }
#endif

#ifdef SHAPE_WAVE
    // parede de água: crista branca irregular que se quebra e corpo em faixas
    float crest = 0.18 + 0.16 * noise(vec2(uv.x * 7.0 + p * 6.0, p * 9.0)) + 0.25 * pow(abs(c.x), 3.0);
    if (uv.y > crest) {
        float depth = uv.y - crest;
        float stripe = noise(vec2(uv.x * 11.0, uv.y * 7.0 + p * 24.0));
        white = depth < 0.1 || stripe > 0.76 ? 1.0 : 0.0;
        alpha = depth < 0.1 ? 1.0 : 0.8 - depth * 0.45;
        alpha *= smoothstep(0.0, 0.1, p) * (1.0 - smoothstep(0.8, 1.0, p));
    }
#endif

#ifdef SHAPE_BUBBLE
    // bolha: borda forte, miolo quase transparente e um brilho no alto
    float wob = 0.9 + 0.04 * sin(a * 4.0 + p * 2.0 * PI * 3.0);
    if (r < wob) {
        alpha = r > wob - 0.14 ? 0.85 : 0.22;
        if (length(c - vec2(-0.38, -0.42)) < 0.17) {
            alpha = 1.0;
            white = 1.0;
        }
    }
#endif

#ifdef SHAPE_HAND
    // mão que sai do chão: braço, palma e três dedos tortos
    float grow = min(1.0, p * 6.0) * (1.0 - max(0.0, p - 0.85) / 0.15);
    float up2 = 1.0 - uv.y;
    float x = c.x + 0.12 * sin(up2 * 5.0 + p * 20.0);
    if (up2 < grow) {
        bool arm = up2 < 0.5 && abs(x) < 0.22;
        bool palm = up2 >= 0.5 && up2 < 0.68 && abs(x) < 0.42;
        bool finger = up2 >= 0.68 && (abs(x + 0.32) < 0.1 && up2 < 0.9 || abs(x) < 0.1 && up2 < 0.98
                || abs(x - 0.32) < 0.1 && up2 < 0.87);
        if (arm || palm || finger) {
            alpha = 0.95;
            white = finger && up2 > 0.82 ? 1.0 : 0.0;
        }
    }
#endif

#ifdef SHAPE_SIGIL
    // círculo de magia no chão: dois anéis, marcas girando e uma estrela
    float spin = a + p * PI * 3.0;
    float show = min(1.0, p * 5.0) * (1.0 - smoothstep(0.85, 1.0, p));
    if (r < 0.96 && r > 0.88) {
        alpha = show;
        white = r > 0.92 ? 1.0 : 0.0;
    } else if (r < 0.82 && r > 0.72 && fract(spin * 12.0 / PI) > 0.5) {
        alpha = 0.75 * show;
    } else if (r < 0.62) {
        float point = 0.3 + 0.3 * pow(abs(cos((a - p * PI * 2.0) * 3.0)), 6.0);
        if (abs(r - point) < 0.05) {
            alpha = 0.85 * show;
        }
    }
#endif

#ifdef SHAPE_CLAW
    // três riscos curvos de garra que se abrem de cima para baixo
    for (int i = -1; i <= 1; i++) {
        float path = float(i) * 0.46 + 0.22 * c.y * c.y - 0.1;
        float taper = 0.13 * (1.0 - c.y * c.y);
        if (abs(c.x - path) < taper && uv.y < p * 3.2) {
            alpha = 1.0 - p * p;
            white = abs(c.x - path) < taper * 0.4 ? 1.0 : 0.0;
        }
    }
#endif

    alpha = floor(clamp(alpha, 0.0, 1.0) * 5.0 + 0.5) / 5.0;
    if (alpha <= 0.0) {
        discard;
    }
    vec3 color = mix(vertexColor.rgb, vec3(1.0), white * 0.85);
    fragColor = vec4(color, alpha * vertexColor.a) * ColorModulator;
}
