"""Paletas e micro-detalhe de cada material. Mexer aqui não muda geometria nem UV.

Cada rampa tem 8 tons âncora; entre dois vizinhos entra um meio-tom (15 no total), o que dá transições suaves
sem ruído. Metal, gibão e aço são neutros, levemente quentes; a sombra arroxeada ficou só nos tecidos e couros.
"""
import math

import numpy as np


def hexes(s):
    return np.array([[int(h[i:i + 2], 16) for i in (0, 2, 4)] for h in s.split()], float)


RAMPS = {
    "iron": hexes("110f0f 1b1918 262322 33302e 45403d 58524d 716a62 968d80"),
    "rust": hexes("180b10 291111 3f1a14 572717 70381a 8b4d1f a76828 c78a3e"),
    "gold": hexes("21140f 37200f 4f3113 6a461a 87601f a27a2d c29c48 ead58a"),
    "bronze": hexes("231012 3a1c16 55301e 71462a 8e5e30 aa7a3c c49652 e3bd78"),
    "leather": hexes("150a0c 241111 361a14 4a2619 5f341f 774527 8f5930 a9713e"),
    "red": hexes("19040f 2a0713 3d0917 540c1b 6d121d 881b1d a52c22 c44630"),
    "steel": hexes("24201f 38332f 4f4943 6c655c 8f877b b2a998 d6cdb9 faf4e2"),
    "dark": hexes("0b0909 121010 1a1716 231f1d 2d2825 38322e 463e38 574e45"),
    "ember": hexes("3c0612 6e0d12 a41f0c d43c08 f4650c ff931c ffc53e fff08e"),
    "glow": hexes("7a3808 ab5a0a d8820f f5a81e ffc93c ffe266 fff19a fffbd6"),
}

# quanto o color grading empurra as sombras para o violeta: quase nada no metal
VIOLET = {"iron": 0.12, "steel": 0.12, "dark": 0.2, "gold": 0.3, "bronze": 0.45, "rust": 0.6, "leather": 0.45}


def grade(c, violet=1.0):
    """color grading: curva de contraste suave, sombras puxadas para o violeta e luzes para o âmbar."""
    x = c / 255.0
    x = x + 0.16 * x * (1 - x) * (2 * x - 1)  # curva em S
    lum = x @ np.array((0.3, 0.59, 0.11))
    shadow, light = np.clip(1 - lum * 1.8, 0, 1), np.clip(lum * 1.6 - 0.6, 0, 1)
    x = x + violet * shadow[:, None] * np.array((0.012, -0.008, 0.036))
    x = x + light[:, None] * np.array((0.040, 0.018, -0.030))
    lum = x @ np.array((0.3, 0.59, 0.11))
    x = lum[:, None] + (x - lum[:, None]) * 1.02
    x = x * 1.03 + 0.008  # compensa um pouco o sombreamento do Blockbench e do jogo
    return np.clip(np.round(x * 255), 0, 255)


def _halves(ramp):
    out = np.zeros((len(ramp) * 2 - 1, 3))
    out[0::2] = ramp
    out[1::2] = (ramp[:-1] + ramp[1:]) / 2
    return out


GRADED = {k: grade(_halves(v), VIOLET.get(k, 1.0)) for k, v in RAMPS.items()}
TOP = len(GRADED["iron"]) - 1


def _cell(*ints):
    h = 2166136261
    for i in ints:
        h = ((h ^ (i & 0xFFFFFFFF)) * 16777619) & 0xFFFFFFFF
    h ^= h >> 15
    h = (h * 2246822519) & 0xFFFFFFFF
    return (h ^ (h >> 13)) / 4294967295.0


def _smooth(x, y, z, seed):
    """ruído de valor suave em [0, 1]."""
    ix, iy, iz = math.floor(x), math.floor(y), math.floor(z)
    f = [a - b for a, b in ((x, ix), (y, iy), (z, iz))]
    f = [a * a * (3 - 2 * a) for a in f]
    total = 0.0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                w = (f[0] if dx else 1 - f[0]) * (f[1] if dy else 1 - f[1]) * (f[2] if dz else 1 - f[2])
                total += w * _cell(ix + dx, iy + dy, iz + dz, seed)
    return total


def detail(t, ramp, scratches):
    """o tato de cada material em 1 texel por unidade: formas de 2 a 4 pixels, nada de pontilhado."""
    p = t.p
    x, y, z = float(p[0]), float(p[1]), float(p[2])
    edge = min((d for d, _ in t.edges), default=9.0)
    v = 0.0
    if ramp in ("iron", "rust", "bronze", "steel"):
        wear = _smooth(x / 4.5, y / 4.5, z / 4.5, 41)  # manchas grandes de forja
        v += 0.6 if wear > 0.73 else (-0.55 if wear < 0.25 else 0.0)
        brush = _smooth((x + z) / 4.0, y * 0.75, (x - z) / 4.0, 7)  # veios deitados de escovado
        v += 0.5 if brush > 0.78 else (-0.45 if brush < 0.19 else 0.0)
        if edge < 1.0 and _smooth(x / 1.8, y / 1.8, z / 1.8, 23) > 0.68:
            v += 0.8  # quina gasta
        for a, b in scratches:
            d = p - a
            along = float(d @ b)
            if 0 <= along <= 4 and float(np.linalg.norm(d - b * along)) < 0.6:
                v += 1.4
    elif ramp == "gold":
        patina = _smooth(x / 3.5, y / 3.5, z / 3.5, 51)
        v += 0.6 if patina > 0.68 else (-0.7 if patina < 0.31 else 0.0)
        v -= t.ao * 1.1  # escurece onde junta sujeira: dentes e encaixes
        if edge < 1.0 and _smooth(x / 1.8, y / 1.8, z / 1.8, 57) > 0.66:
            v += 0.8  # brilho contido no fio
    elif ramp == "leather":
        grain = _smooth(x / 2.2, y / 2.2, z / 2.2, 61)
        v += 0.6 if grain > 0.7 else (-0.6 if grain < 0.3 else 0.0)
    elif ramp == "red":
        thread = _smooth(x * 0.6, y / 7.0, z * 0.6, 71)  # vincos verticais compridos
        v += 0.45 if thread > 0.68 else (-0.45 if thread < 0.3 else 0.0)
    return v
