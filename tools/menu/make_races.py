"""Traços das raças para a criação de personagem (placeholder desenhado em código).

Cada raça tem duas camadas 32x32 em textures/gui/character: <nome>_back (atrás do rosto) e <nome>_front (na frente).
O rosto do jogador ocupa o quadrado de 16x16 que começa em (8, 11).
Uso: python -X utf8 tools/menu/make_races.py [folha.png]
"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[2] / "src/client/resources/assets/ucdmrpg/textures/gui/character"
INK = (16, 9, 20, 255)


def canvas():
    return Image.new("RGBA", (32, 32), (0, 0, 0, 0))


def outline(img):
    """contorno escuro de 1 pixel em volta do que foi desenhado."""
    src, out = img.load(), img.copy()
    dst = out.load()
    for x in range(32):
        for y in range(32):
            if src[x, y][3] == 0 and any(0 <= x + i < 32 and 0 <= y + j < 32 and src[x + i, y + j][3] > 200
                                         for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                dst[x, y] = INK
    return out


def mirror(points):
    return [(31 - x, y) for x, y in points]


def pair(d, points, color):
    d.polygon(points, fill=color)
    d.polygon(mirror(points), fill=color)


def dot_pair(d, x, y, color):
    d.point([(x, y), (31 - x, y)], fill=color)


def tint(color):
    img = canvas()
    ImageDraw.Draw(img).rectangle((8, 11, 23, 26), fill=color)
    return img


def over(base, top):
    return Image.alpha_composite(base, top)


def human():
    return canvas(), canvas()


def cyberhuman():
    back, front = canvas(), canvas()
    d = ImageDraw.Draw(back)
    d.rectangle((24, 15, 26, 22), fill=(120, 132, 148, 255))
    d.line((26, 15, 28, 6), fill=(170, 182, 196, 255))
    d.rectangle((27, 4, 29, 6), fill=(53, 208, 192, 255))
    d.rectangle((5, 17, 7, 21), fill=(120, 132, 148, 255))
    d = ImageDraw.Draw(front)
    d.polygon([(19, 11), (23, 11), (23, 25), (21, 25), (19, 23), (17, 22), (17, 16), (19, 14)], fill=(150, 162, 178, 255))
    d.line((19, 12, 22, 12), fill=(205, 214, 224, 255))
    d.line((21, 23, 23, 23), fill=(92, 100, 118, 255))
    d.rectangle((18, 18, 22, 20), fill=(30, 24, 40, 255))
    d.rectangle((19, 19, 21, 19), fill=(90, 255, 235, 255))
    d.point([(22, 13), (18, 21), (22, 25)], fill=(70, 76, 92, 255))
    return outline(back), outline(front)


def demihuman_dog():
    back, front = canvas(), canvas()
    d = ImageDraw.Draw(front)
    pair(d, [(10, 10), (7, 9), (4, 12), (3, 19), (5, 22), (8, 20), (8, 14), (11, 11)], (150, 98, 58, 255))
    pair(d, [(7, 11), (5, 13), (5, 19), (6, 20), (7, 18), (7, 13)], (112, 70, 42, 255))
    d.rectangle((14, 21, 17, 22), fill=(40, 28, 30, 255))
    d.line((15, 23, 16, 23), fill=(40, 28, 30, 255))
    d = ImageDraw.Draw(back)
    d.polygon([(24, 24), (29, 19), (30, 16), (28, 16), (24, 20)], fill=(150, 98, 58, 255))
    return outline(back), outline(front)


def demihuman_cat():
    back, front = canvas(), canvas()
    d = ImageDraw.Draw(front)
    pair(d, [(8, 12), (8, 3), (14, 11)], (70, 58, 78, 255))
    pair(d, [(9, 10), (9, 6), (12, 10)], (255, 150, 170, 255))
    d.point([(15, 22), (16, 22)], fill=(255, 120, 150, 255))
    d = ImageDraw.Draw(back)
    d.line([(23, 26), (27, 25), (29, 21), (28, 17), (26, 15)], fill=(70, 58, 78, 255), width=2)
    front = outline(front)
    d = ImageDraw.Draw(front)
    for y in (22, 24):
        d.line((5, y - 1, 10, y), fill=(245, 240, 250, 255))
        d.line((26, y - 1, 21, y), fill=(245, 240, 250, 255))
    return outline(back), front


def demihuman_fox():
    back, front = canvas(), canvas()
    d = ImageDraw.Draw(back)
    d.polygon([(23, 27), (26, 18), (30, 13), (31, 19), (30, 25), (26, 28)], fill=(232, 112, 36, 255))
    d.polygon([(28, 17), (30, 13), (31, 19)], fill=(250, 244, 236, 255))
    d = ImageDraw.Draw(front)
    pair(d, [(7, 13), (6, 2), (15, 11)], (232, 112, 36, 255))
    pair(d, [(8, 11), (8, 6), (12, 10)], (250, 244, 236, 255))
    pair(d, [(6, 2), (6, 5), (9, 5)], (50, 30, 34, 255))
    pair(d, [(8, 21), (4, 22), (8, 24), (5, 26), (10, 26)], (250, 244, 236, 255))
    d.rectangle((15, 22, 16, 22), fill=(50, 30, 34, 255))
    return outline(back), outline(front)


def beast_horned():
    back, front = canvas(), canvas()
    d = ImageDraw.Draw(front)
    pair(d, [(9, 11), (6, 10), (3, 7), (3, 1), (6, 5), (9, 7), (12, 11)], (228, 214, 188, 255))
    for x, y in ((5, 8), (7, 9), (4, 5)):
        dot_pair(d, x, y, (170, 148, 122, 255))
    front = outline(front)
    d = ImageDraw.Draw(front)
    for x in (12, 19):
        d.line((x, 24, x, 25), fill=(250, 246, 235, 255))
    return outline(back), front


def wings(dark, membrane):
    back = canvas()
    d = ImageDraw.Draw(back)
    pair(d, [(9, 16), (4, 8), (0, 6), (1, 13), (0, 19), (3, 18), (3, 24), (6, 21), (9, 25)], membrane)
    for end in ((0, 6), (0, 19), (3, 24)):
        d.line([(9, 16), (4, 9), end], fill=dark)
        d.line([(22, 16), (27, 9), (31 - end[0], end[1])], fill=dark)
    return back


def beast_winged():
    front = canvas()
    d = ImageDraw.Draw(front)
    pair(d, [(10, 11), (9, 8), (13, 11)], (228, 214, 188, 255))
    return outline(wings((90, 34, 56, 255), (201, 87, 122, 255))), outline(front)


def beast_draconic():
    back = wings((52, 20, 82, 255), (124, 60, 176, 255))
    d = ImageDraw.Draw(back)
    pair(d, [(10, 13), (7, 5), (2, 1), (8, 3), (13, 11)], (176, 160, 196, 255))
    front = canvas()
    d = ImageDraw.Draw(front)
    for x, y in ((8, 21), (9, 22), (8, 23), (10, 24), (9, 25), (8, 26), (11, 11), (13, 12), (15, 11)):
        dot_pair(d, x, y, (142, 63, 191, 255))
    for x in (11, 19):
        d.rectangle((x, 19, x + 1, 20), fill=(255, 214, 80, 255))
        d.line((x + 1, 19, x + 1, 20), fill=INK)
    return outline(back), front


def ondina():
    back = canvas()
    d = ImageDraw.Draw(back)
    d.polygon([(10, 12), (13, 4), (15, 8), (18, 2), (19, 8), (23, 6), (22, 12)], fill=(40, 150, 205, 255))
    front = canvas()
    d = ImageDraw.Draw(front)
    pair(d, [(8, 17), (1, 12), (4, 17), (1, 20), (5, 21), (3, 25), (8, 23)], (78, 214, 226, 255))
    for y in (18, 21):
        d.line((3, y - 2, 7, y), fill=(30, 120, 170, 255))
        d.line((28, y - 2, 24, y), fill=(30, 120, 170, 255))
    front = outline(front)
    skin = tint((40, 130, 255, 82))
    d = ImageDraw.Draw(skin)
    for y in (22, 24):
        d.line((8, y, 10, y + 1), fill=(20, 70, 130, 255))
        d.line((23, y, 21, y + 1), fill=(20, 70, 130, 255))
    d.point([(12, 13), (19, 14), (15, 12)], fill=(190, 250, 255, 255))
    return outline(back), over(skin, front)


def revenant():
    skin = tint((92, 140, 96, 128))
    d = ImageDraw.Draw(skin)
    for x in (10, 18):
        d.rectangle((x, 18, x + 3, 21), fill=(24, 18, 28, 255))
        d.rectangle((x + 1, 19, x + 2, 20), fill=(214, 255, 170, 255))
    stitch = (40, 22, 34, 255)
    d.line((8, 14, 17, 16), fill=stitch)
    for x in (10, 13, 16):
        y = 14 + (x - 8) * 2 // 9
        d.line((x, y - 1, x, y + 1), fill=stitch)
    d.line((19, 23, 21, 26), fill=stitch)
    d.point([(19, 25), (22, 24)], fill=stitch)
    front = canvas()
    d = ImageDraw.Draw(front)
    d.polygon([(7, 11), (8, 8), (11, 10), (10, 13), (7, 16)], fill=(62, 58, 74, 255))
    d.polygon([(21, 11), (24, 9), (25, 14), (24, 13)], fill=(62, 58, 74, 255))
    return canvas(), over(skin, outline(front))


def wardenborn():
    front = canvas()
    d = ImageDraw.Draw(front)
    pair(d, [(10, 11), (6, 10), (2, 7), (1, 2), (3, 2), (4, 6), (6, 7), (6, 3), (8, 3), (8, 8), (12, 11)],
         (22, 96, 108, 255))
    for x, y in ((2, 3), (7, 4), (3, 6), (7, 8), (10, 10)):
        dot_pair(d, x, y, (80, 240, 230, 255))
    front = outline(front)
    skin = tint((6, 44, 58, 168))
    d = ImageDraw.Draw(skin)
    for x in (10, 18):
        d.rectangle((x, 19, x + 3, 20), fill=(90, 255, 240, 255))
    for p in ((12, 13), (13, 14), (19, 12), (9, 23), (10, 24), (22, 22), (15, 26), (16, 25)):
        d.point(p, fill=(64, 214, 214, 255))
    return canvas(), over(skin, front)


LOOKS = [human, cyberhuman, demihuman_dog, demihuman_cat, demihuman_fox, beast_horned, beast_winged, beast_draconic,
         ondina, revenant, wardenborn]

OUT.mkdir(parents=True, exist_ok=True)
sheet = Image.new("RGBA", (32 * 6, 32 * 2), (54, 37, 70, 255))
for i, look in enumerate(LOOKS):
    back, front = look()
    back.save(OUT / f"{look.__name__}_back.png")
    front.save(OUT / f"{look.__name__}_front.png")
    face = canvas()
    d = ImageDraw.Draw(face)
    d.rectangle((8, 11, 23, 26), fill=(214, 166, 128, 255))
    d.rectangle((8, 11, 23, 14), fill=(70, 46, 34, 255))
    for x in (10, 18):
        d.rectangle((x, 19, x + 1, 20), fill=(255, 255, 255, 255))
        d.rectangle((x + 2, 19, x + 3, 20), fill=(60, 60, 140, 255))
    sheet.alpha_composite(over(over(back, face), front), ((i % 6) * 32, (i // 6) * 32))
if len(sys.argv) > 1:
    sheet.resize((sheet.width * 6, sheet.height * 6), Image.NEAREST).save(sys.argv[1])
