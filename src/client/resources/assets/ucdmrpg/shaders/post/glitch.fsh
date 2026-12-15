#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:globals.glsl>

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform GlitchConfig {
    float Strength;
};

layout(location = 0) out vec4 fragColor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

void main() {
    // GameTime vai de 0 a 1 num dia do jogo: 1200 = segundos
    float seconds = GameTime * 1200.0;
    float step1 = floor(seconds * 14.0);
    vec2 uv = texCoord;

    float band = floor(uv.y * 26.0);
    float torn = step(1.0 - 0.2 * Strength, hash(vec2(band, step1)));
    uv.x += torn * (hash(vec2(step1, band)) - 0.5) * 0.11 * Strength;

    vec2 cell = floor(texCoord * vec2(30.0, 17.0));
    float broken = step(1.0 - 0.025 * Strength, hash(cell + floor(seconds * 8.0)));
    uv += broken * (vec2(hash(cell), hash(cell.yx + 7.0)) - 0.5) * 0.12;

    uv.y += sin(texCoord.y * 40.0 + seconds * 9.0) * 0.0015 * Strength * Strength;

    float shift = (0.0035 + 0.01 * torn) * Strength;
    vec3 color = vec3(texture(InSampler, uv + vec2(shift, 0.0)).r, texture(InSampler, uv).g,
            texture(InSampler, uv - vec2(shift, 0.0)).b);
    color = mix(color, vec3(1.0, 0.1, 0.3) * dot(color, vec3(0.6)), broken * 0.7);
    color *= 1.0 - 0.14 * min(Strength, 1.0) * step(0.5, fract(texCoord.y * OutSize.y / 4.0));
    // nas bordas, a visão fecha em vermelho
    vec2 away = texCoord - 0.5;
    color = mix(color, vec3(0.45, 0.0, 0.08), max(0.0, Strength - 0.8) * dot(away, away) * 2.2);
    fragColor = vec4(color, 1.0);
}
