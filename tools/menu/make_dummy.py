"""Pele PROVISÓRIA do boneco de treino (palha, saco e alvo pintado). Uso: python -X utf8 tools/menu/make_dummy.py"""
import random
from pathlib import Path

from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[2] / "src/client/resources/assets/ucdmrpg/textures/entity/training_dummy.png"
STRAW = [(201, 164, 92), (184, 146, 76), (214, 180, 108), (160, 124, 62)]
SACK = [(150, 122, 88), (136, 108, 76), (164, 136, 100)]
ROPE, INK, RED, PAPER = (92, 66, 40), (40, 26, 18), (190, 46, 40), (232, 224, 208)

random.seed(7)
img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
d = ImageDraw.Draw(img)


def noise(x, y, w, h, colors):
    for i in range(x, x + w):
        for j in range(y, y + h):
            img.putpixel((i, j), random.choice(colors) + (255,))


# cabeça (saco), tronco (saco), braços e pernas (palha)
noise(0, 0, 32, 16, SACK)
noise(16, 16, 24, 16, SACK)
for box in ((40, 16), (32, 48), (0, 16), (16, 48)):
    noise(box[0], box[1], 16, 16, STRAW)
    d.line((box[0], box[1] + 8, box[0] + 15, box[1] + 8), fill=ROPE)
    d.line((box[0], box[1] + 14, box[0] + 15, box[1] + 14), fill=ROPE)
# rosto costurado: dois xis e uma boca de pontos
for ex in (9, 13):
    d.line((ex, 11, ex + 1, 12), fill=INK)
    d.line((ex + 1, 11, ex, 12), fill=INK)
for mx in (10, 12, 14):
    d.point((mx, 14), fill=INK)
# corda no pescoço e no cinto
d.line((16, 21, 39, 21), fill=ROPE)
d.line((16, 29, 39, 29), fill=ROPE)
# alvo no peito (frente do tronco: 20..27 x 20..31)
d.ellipse((20, 22, 27, 29), fill=PAPER, outline=RED)
d.ellipse((22, 24, 25, 27), fill=RED)
OUT.parent.mkdir(parents=True, exist_ok=True)
img.save(OUT)
print("ok", OUT)
