"""Ícones 16x16 das habilidades (placeholder desenhado em código). Uso: python -X utf8 tools/menu/make_skill_icons.py"""
import math
from pathlib import Path
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[2] / "src/client/resources/assets/ucdmrpg/textures/gui/skill"
INK = (16, 9, 20, 255)
W = (250, 248, 255, 255)


def new():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    return img, ImageDraw.Draw(img)


def finish(img):
    src, out = img.load(), img.copy()
    dst = out.load()
    for x in range(16):
        for y in range(16):
            if src[x, y][3] == 0 and any(0 <= x + i < 16 and 0 <= y + j < 16 and src[x + i, y + j][3]
                                         for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                dst[x, y] = INK
    return out


def rgb(c, k=1.0):
    return (min(255, int((c >> 16 & 255) * k)), min(255, int((c >> 8 & 255) * k)), min(255, int((c & 255) * k)), 255)


def star(d, cx, cy, r, r2, n, color, turn=0.0):
    pts = []
    for i in range(n * 2):
        a = turn - math.pi / 2 + i * math.pi / n
        k = r if i % 2 == 0 else r2
        pts.append((cx + math.cos(a) * k, cy + math.sin(a) * k))
    d.polygon(pts, fill=color)


def second_wind(c):
    img, d = new()
    d.polygon([(8, 14), (2, 8), (2, 5), (4, 3), (6, 3), (8, 5), (10, 3), (12, 3), (14, 5), (14, 8)], fill=rgb(c))
    d.line((8, 7, 8, 11), fill=W)
    d.line((6, 9, 10, 9), fill=W)
    return img


def overload(c):
    img, d = new()
    d.polygon([(9, 1), (3, 9), (7, 9), (5, 15), (13, 6), (9, 6), (12, 1)], fill=rgb(c))
    d.line((9, 3, 6, 7), fill=W)
    return img


def pounce(c):
    img, d = new()
    for x, y in ((3, 4), (6, 2), (10, 2), (13, 4)):
        d.ellipse((x - 1, y, x + 1, y + 3), fill=rgb(c))
    d.ellipse((4, 7, 12, 14), fill=rgb(c, 0.9))
    d.ellipse((6, 9, 10, 12), fill=rgb(c, 1.25))
    return img


def horn_charge(c):
    img, d = new()
    d.polygon([(2, 14), (3, 7), (7, 2), (14, 1), (10, 5), (8, 9), (7, 14)], fill=rgb(c))
    d.line((4, 12, 6, 6), fill=W)
    for y in (6, 9, 12):
        d.line((11, y, 14, y), fill=rgb(0xEE4A3A))
    return img


def wing_leap(c):
    img, d = new()
    d.polygon([(2, 12), (1, 4), (5, 6), (6, 2), (9, 5), (13, 1), (14, 6), (10, 11), (5, 13)], fill=rgb(c))
    for end in ((2, 4), (6, 3), (13, 2)):
        d.line([(3, 12), end], fill=rgb(c, 0.6))
    return img


def dragon_breath(c):
    img, d = new()
    d.polygon([(1, 8), (15, 2), (13, 6), (15, 8), (13, 10), (15, 14)], fill=rgb(c))
    d.polygon([(3, 8), (11, 5), (10, 8), (11, 11)], fill=rgb(c, 1.4))
    d.polygon([(3, 8), (7, 7), (7, 9)], fill=W)
    return img


def tide_jet(c):
    img, d = new()
    d.polygon([(1, 13), (4, 6), (9, 3), (14, 5), (11, 5), (10, 8), (12, 10), (15, 9), (13, 13)], fill=rgb(c))
    d.arc((4, 5, 12, 13), 160, 300, fill=W)
    d.point([(14, 2), (12, 1), (2, 5)], fill=rgb(c, 1.5))
    return img


def drain(c):
    img, d = new()
    d.ellipse((3, 2, 13, 11), fill=rgb(c))
    d.rectangle((5, 10, 11, 13), fill=rgb(c))
    d.rectangle((5, 6, 6, 8), fill=INK)
    d.rectangle((10, 6, 11, 8), fill=INK)
    d.line((7, 12, 7, 13), fill=INK)
    d.line((9, 12, 9, 13), fill=INK)
    return img


def echolocation(c):
    img, d = new()
    for r, k in ((7, 0.6), (5, 0.9), (3, 1.2)):
        d.arc((8 - r, 8 - r, 8 + r, 8 + r), -60, 60, fill=rgb(c, k))
        d.arc((8 - r, 8 - r, 8 + r, 8 + r), 120, 240, fill=rgb(c, k))
    d.ellipse((6, 6, 10, 10), fill=W)
    return img


def flurry(c):
    img, d = new()
    for x, y in ((8, 2), (5, 6), (8, 10)):
        d.rectangle((x, y, x + 5, y + 3), fill=rgb(c))
        d.line((x + 5, y, x + 5, y + 3), fill=rgb(c, 1.4))
        d.line((x - 5, y + 1, x - 2, y + 1), fill=W)
    return img


def triple_shot(c):
    img, d = new()
    for x, y in ((11, 3), (12, 8), (11, 13)):
        d.line((2, y + (8 - y) // 3, x - 2, y), fill=rgb(c, 0.8))
        d.ellipse((x - 2, y - 2, x + 2, y + 1), fill=rgb(c))
        d.point((x, y - 1), fill=W)
    return img


def arcane_nova(c):
    img, d = new()
    star(d, 8, 8, 7.5, 3, 8, rgb(c))
    d.ellipse((5, 5, 11, 11), fill=rgb(c, 1.35))
    d.ellipse((7, 7, 9, 9), fill=W)
    return img


def barrier(c):
    img, d = new()
    d.polygon([(8, 1), (14, 3), (13, 10), (8, 15), (3, 10), (2, 3)], fill=rgb(c))
    d.polygon([(8, 3), (12, 4), (11, 9), (8, 12)], fill=rgb(c, 1.3))
    d.line((5, 5, 5, 8), fill=W)
    return img


def redstone_bomb(c):
    img, d = new()
    d.ellipse((2, 4, 12, 14), fill=(70, 66, 80, 255))
    d.rectangle((9, 3, 11, 5), fill=(120, 116, 134, 255))
    d.line([(10, 3), (12, 1), (13, 2)], fill=(200, 170, 120, 255))
    star(d, 13, 2, 2.5, 1, 4, rgb(0xFFD66A))
    d.rectangle((5, 8, 8, 10), fill=rgb(c))
    d.point((5, 8), fill=W)
    return img


def ki_blast(c):
    img, d = new()
    d.polygon([(1, 13), (7, 6), (9, 8)], fill=rgb(c, 0.75))
    d.ellipse((6, 2, 14, 10), fill=rgb(c))
    d.ellipse((8, 3, 12, 7), fill=W)
    d.line((2, 9, 5, 7), fill=rgb(c))
    d.line((7, 14, 9, 11), fill=rgb(c))
    return img


COLORS = dict(second_wind=0x7FE08A, overload=0x35D0C0, pounce=0xFF9F6E, horn_charge=0xE8D8B8, wing_leap=0xC9577A,
              dragon_breath=0xB05CFF, tide_jet=0x3F8CFF, drain=0x9CD070, echolocation=0x2FE0D0, flurry=0xEE4A3A,
              triple_shot=0xFFB03A, arcane_nova=0xC184FF, barrier=0x7FB2FF, redstone_bomb=0xFF4030, ki_blast=0xFFD66A)

OUT.mkdir(parents=True, exist_ok=True)
for name, color in COLORS.items():
    finish(globals()[name](color)).save(OUT / f"{name}.png")
