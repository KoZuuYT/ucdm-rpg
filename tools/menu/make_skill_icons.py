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


def war_cry(c):
    img, d = new()
    d.polygon([(2, 6), (7, 6), (12, 2), (12, 13), (7, 9), (2, 9)], fill=rgb(c))
    d.line((3, 7, 7, 7), fill=W)
    d.arc((9, 3, 15, 12), -50, 50, fill=rgb(c, 1.4))
    d.line((4, 10, 4, 13), fill=rgb(c, 0.7))
    return img


def limit_break(c):
    img, d = new()
    for y, k in ((9, 0.8), (5, 1.0), (1, 1.25)):
        d.polygon([(2, y + 5), (8, y), (14, y + 5), (14, y + 6), (8, y + 3), (2, y + 6)], fill=rgb(c, k))
    d.point([(8, 1), (3, 2), (13, 1)], fill=W)
    return img


def rail_cannon(c):
    img, d = new()
    d.line((1, 14, 13, 2), fill=rgb(c), width=3)
    d.line((3, 12, 12, 3), fill=W)
    for x, y in ((4, 9), (7, 6), (10, 3)):
        d.line((x - 2, y - 2, x + 3, y + 3), fill=rgb(c, 0.6))
    star(d, 13, 3, 3, 1, 4, rgb(c, 1.4))
    return img


def orbital_strike(c):
    img, d = new()
    d.rectangle((6, 1, 9, 11), fill=rgb(c))
    d.line((7, 1, 7, 11), fill=W)
    d.ellipse((2, 10, 13, 15), outline=rgb(c, 1.2))
    d.ellipse((5, 11, 10, 13), fill=W)
    d.point([(3, 3), (12, 5), (4, 7), (11, 2)], fill=rgb(c, 0.8))
    return img


def cross_claws(c):
    img, d = new()
    for o in (-4, 0, 4):
        d.line((3 + max(o, 0), 3 + max(-o, 0), 12 - max(-o, 0), 12 - max(o, 0)), fill=rgb(c, 0.8))
    d.line((12, 3, 3, 12), fill=rgb(c, 1.35), width=2)
    d.point([(7, 8), (8, 7)], fill=W)
    return img


def wild_hunt(c):
    img, d = new()
    d.polygon([(1, 8), (5, 4), (11, 4), (15, 8), (11, 12), (5, 12)], fill=rgb(c))
    d.ellipse((5, 5, 10, 10), fill=rgb(c, 1.4))
    d.rectangle((7, 5, 8, 11), fill=INK)
    d.point((6, 6), fill=W)
    d.line((2, 2, 5, 3), fill=rgb(c, 0.8))
    d.line((14, 2, 11, 3), fill=rgb(c, 0.8))
    return img


def beast_roar(c):
    img, d = new()
    d.polygon([(1, 3), (6, 2), (9, 5), (6, 7), (9, 9), (6, 14), (1, 12)], fill=rgb(c))
    d.line([(6, 5), (7, 6)], fill=W)
    d.line([(6, 10), (7, 9)], fill=W)
    for r, x in ((3, 9), (5, 10)):
        d.arc((x - r, 8 - r, x + r, 8 + r), -50, 50, fill=rgb(c, 1.3))
    return img


def earth_splitter(c):
    img, d = new()
    d.polygon([(1, 9), (6, 8), (8, 12), (10, 8), (15, 9), (14, 14), (9, 14), (8, 15), (7, 14), (2, 14)],
              fill=rgb(c))
    d.line([(8, 7), (7, 10), (9, 12), (8, 14)], fill=INK)
    d.rectangle((6, 1, 10, 4), fill=rgb(c, 1.3))
    d.line((8, 5, 8, 6), fill=W)
    d.point([(3, 5), (12, 4), (2, 7), (13, 7)], fill=rgb(c, 0.8))
    return img


def bubble_prison(c):
    img, d = new()
    d.ellipse((1, 2, 13, 14), fill=rgb(c, 0.55), outline=rgb(c))
    d.point([(4, 5), (5, 4), (4, 6)], fill=W)
    d.ellipse((10, 1, 14, 5), outline=rgb(c, 1.3))
    d.ellipse((12, 11, 15, 14), outline=rgb(c, 1.3))
    return img


def tsunami(c):
    img, d = new()
    d.polygon([(1, 14), (2, 8), (5, 3), (10, 1), (14, 4), (12, 6), (10, 5), (8, 7), (9, 10), (12, 12), (15, 11),
               (15, 14)], fill=rgb(c))
    d.line([(4, 7), (6, 4), (10, 3), (12, 4)], fill=W)
    d.line((3, 12, 13, 13), fill=rgb(c, 1.4))
    return img


def grave_grasp(c):
    img, d = new()
    d.rectangle((6, 8, 9, 12), fill=rgb(c, 0.85))
    d.rectangle((4, 7, 11, 9), fill=rgb(c))
    for x, top in ((4, 3), (6, 1), (9, 2), (11, 4)):
        d.line((x, top, x, 7), fill=rgb(c))
        d.point((x, top), fill=W)
    d.rectangle((2, 13, 13, 14), fill=(120, 96, 78, 255))
    return img


def soul_legion(c):
    img, d = new()
    for x, y, k in ((8, 4, 1.2), (3, 10, 1.0), (12, 11, 0.85)):
        d.ellipse((x - 2, y - 2, x + 2, y + 2), fill=rgb(c, k))
        d.line((x, y + 3, x - 1, y + 4), fill=rgb(c, k * 0.7))
        d.point((x - 1, y - 1), fill=W)
        d.point((x + 1, y), fill=INK)
    return img


def sonic_boom(c):
    img, d = new()
    for x, r in ((3, 2), (7, 4), (11, 6)):
        d.ellipse((x - 2, 8 - r, x + 2, 8 + r), outline=rgb(c, 0.8 + r * 0.08))
    d.line((1, 8, 14, 8), fill=W)
    return img


def sculk_eruption(c):
    img, d = new()
    d.ellipse((1, 10, 14, 15), fill=(10, 44, 56, 255))
    for x, top, k in ((4, 6, 0.8), (8, 1, 1.2), (12, 5, 1.0)):
        d.polygon([(x - 2, 12), (x, top), (x + 2, 12)], fill=rgb(c, k))
        d.point((x, top + 2), fill=W)
    d.point([(2, 3), (13, 2), (6, 3)], fill=rgb(c, 1.4))
    return img


def up_power(c):
    img, d = new()
    d.polygon([(8, 1), (14, 7), (10, 7), (10, 14), (6, 14), (6, 7), (2, 7)], fill=rgb(c))
    d.line((8, 3, 8, 12), fill=W)
    return img


def up_swift(c):
    img, d = new()
    for x in (2, 8):
        d.polygon([(x, 2), (x + 6, 8), (x, 14), (x, 11), (x + 3, 8), (x, 5)], fill=rgb(c))
    d.line((3, 4, 6, 7), fill=W)
    return img


def locked(c):
    img, d = new()
    d.arc((4, 1, 11, 10), 180, 360, fill=rgb(c, 1.2), width=2)
    d.rectangle((3, 6, 12, 14), fill=rgb(c))
    d.rectangle((7, 8, 8, 11), fill=INK)
    d.line((4, 7, 4, 12), fill=W)
    return img


COLORS = dict(war_cry=0xFFC24A, limit_break=0xFFE27A, rail_cannon=0x54F0E0, orbital_strike=0x8FF8FF,
              cross_claws=0xFF7A5C, wild_hunt=0xFFB454, beast_roar=0xFF6A4A, earth_splitter=0xC8884E,
              bubble_prison=0x7FD0FF, tsunami=0x2F6CFF, grave_grasp=0x86B06A, soul_legion=0xB4F0A0,
              sonic_boom=0x2FE0D0, sculk_eruption=0x14B8B0, up_power=0xFF5A4A, up_swift=0x7FD8FF, locked=0x9A8CB0,
              second_wind=0x7FE08A, overload=0x35D0C0, pounce=0xFF9F6E, horn_charge=0xE8D8B8, wing_leap=0xC9577A,
              dragon_breath=0xB05CFF, tide_jet=0x3F8CFF, drain=0x9CD070, echolocation=0x2FE0D0, flurry=0xEE4A3A,
              triple_shot=0xFFB03A, arcane_nova=0xC184FF, barrier=0x7FB2FF, redstone_bomb=0xFF4030, ki_blast=0xFFD66A)

OUT.mkdir(parents=True, exist_ok=True)
for name, color in COLORS.items():
    finish(globals()[name](color)).save(OUT / f"{name}.png")
