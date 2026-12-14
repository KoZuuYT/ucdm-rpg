"""Ícones 9x9 dos atributos e do HUD (placeholder desenhado em código).
Uso: python -X utf8 tools/menu/make_icons.py
"""
from pathlib import Path
from PIL import Image

OUT = Path(__file__).resolve().parents[2] / "src/client/resources/assets/ucdmrpg/textures/gui/icon"
INK = (16, 9, 20, 255)

ICONS = {
    "strength": ((255, 90, 80), ["......##.", ".....###.", "....###..", "#..###...", "##.##....", ".###.....", "..##.....",
                                 ".#.##....", "#........"]),
    "resistance": ((132, 176, 255), [".#######.", "##.....##", "##..#..##", "##.###.##", "##..#..##", ".##...##.",
                                     "..##.##..", "...###...", "....#...."]),
    "vitality": ((255, 112, 150), [".##...##.", "####.####", "###.#####", "##.######", "#########", ".#######.",
                                   "..#####..", "...###...", "....#...."]),
    "agility": ((150, 230, 90), ["....####.", "...####..", "..####...", ".#######.", "....###..", "...###...",
                                 "..##.....", ".##......", ".#......."]),
    "energy": ((193, 132, 255), ["....#....", "...##....", "..###.#..", "..####...", ".######..", ".###.###.",
                                 ".##..###.", ".###.##..", "..####..."]),
    "control": ((80, 224, 214), ["..#####..", ".#.....#.", "#..###..#", "#.#...#.#", "#.#.#.#.#", "#.#...#.#",
                                 "#..###..#", ".#.....#.", "..#####.."]),
    "power": ((255, 214, 106), ["....#....", "....#....", "...###...", "#########", ".#######.", "..#####..",
                                "..##.##..", ".##...##.", ".#.....#."]),
    "hunger": ((230, 160, 80), ["..####...", ".######..", "########.", "########.", ".######..", "..#####..",
                                ".....##..", "......##.", "......###"]),
}


def make(color, rows):
    img = Image.new("RGBA", (11, 11), (0, 0, 0, 0))
    px = img.load()
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c == "#":
                light = 1.25 if y < 3 else 1.0 if y < 6 else 0.75
                px[x + 1, y + 1] = tuple(min(255, int(v * light)) for v in color) + (255,)
    out = img.copy()
    for x in range(11):
        for y in range(11):
            if px[x, y][3] == 0 and any(0 <= x + i < 11 and 0 <= y + j < 11 and px[x + i, y + j][3]
                                        for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                out.load()[x, y] = INK
    return out


OUT.mkdir(parents=True, exist_ok=True)
for name, (color, rows) in ICONS.items():
    make(color, rows).save(OUT / f"{name}.png")


# fileiras de armadura, fome e ar acima da hotbar (cheio, metade e vazio), 11x11 com sombra por tom
# 9x9 cada; "o" é a parte clara (osso, reflexo). Largura de 7 para sobrar um respiro entre um e outro
PIPS = {
    "armor": ([".........", ".##...##.", ".##o.o##.", ".#######.", "..#o###..", "..#o###..", "..#####..", "..#####..",
               "........."], (150, 190, 255)),
    "food": (["...###...", "..#o###..", ".#o#####.", ".#######.", "..#####..", "...###...", "..oo.....", ".ooo.....",
              ".oo......"], (232, 128, 60)),
    "air": ([".........", "..####...", ".#....#..", ".#.o..#..", ".#....#..", ".#....#..", "..####...",
             ".........", "........."], (130, 214, 255)),
}
BONE = (250, 240, 220)
EMPTY = (78, 62, 102)


def shade(color, x, y):
    """luz de cima à esquerda: claros puxam para o quente, sombras para o roxo."""
    light = 4 - (x + y) / 2.2
    if light > 0:
        target, k = (255, 244, 205), min(0.7, light * 0.22)
    else:
        target, k = (36, 16, 74), min(0.6, -light * 0.14)
    return tuple(int(c + (t - c) * k) for c, t in zip(color, target))


def pip(rows, color, amount):
    img = Image.new("RGBA", (11, 11), (0, 0, 0, 0))
    px = img.load()
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != ".":
                full = amount == 2 or (amount == 1 and x < 5)
                base = (BONE if c == "o" else color) if full else EMPTY
                px[x + 1, y + 1] = shade(base, x, y) + (255,)
    out = img.copy()
    for x in range(11):
        for y in range(11):
            if px[x, y][3] == 0 and any(0 <= x + i < 11 and 0 <= y + j < 11 and px[x + i, y + j][3]
                                        for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                out.load()[x, y] = INK
    return out


for name, (rows, color) in PIPS.items():
    for amount, suffix in ((0, "empty"), (1, "half"), (2, "full")):
        pip(rows, color, amount).save(OUT / f"pip_{name}_{suffix}.png")
