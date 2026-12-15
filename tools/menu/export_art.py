"""Recorta o menu.kra (e a logo da equipe) do usuario em texturas do mod. So LE os arquivos dele.

Uso: python -X utf8 tools/menu/export_art.py
Gera src/client/resources/assets/ucdmrpg/textures/gui/menu/*.png e MenuArt.java (posicoes no desenho 3840x2160).
Rode de novo sempre que a arte mudar.
"""
import io
import math
import os
import sys
import xml.etree.ElementTree as ET
import zipfile

from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
USER_DIR = os.path.join(os.path.dirname(ROOT), 'UCDM RPG')
OUT = os.path.join(ROOT, 'src', 'client', 'resources', 'assets', 'ucdmrpg', 'textures', 'gui', 'menu')
JAVA = os.path.join(ROOT, 'src', 'main', 'java', 'kmod', 'com', 'ucdmrpg', 'menu', 'MenuArt.java')


def lzf(data, size):
    out, i, n = bytearray(), 0, len(data)
    while i < n:
        c = data[i]
        i += 1
        if c < 32:
            out += data[i:i + c + 1]
            i += c + 1
        else:
            length = c >> 5
            if length == 7:
                length += data[i]
                i += 1
            ref = len(out) - ((c & 31) << 8) - data[i] - 1
            i += 1
            for _ in range(length + 2):
                out.append(out[ref])
                ref += 1
    assert len(out) == size
    return bytes(out)


class Kra:
    def __init__(self, path):
        self.zip = zipfile.ZipFile(path)
        ns = '{http://www.calligra.org/DTD/krita}'
        image = ET.fromstring(self.zip.read('maindoc.xml')).find(ns + 'IMAGE')
        self.size = int(image.get('width')), int(image.get('height'))
        self.name = image.get('name')

    def layer(self, filename):
        base = f'{self.name}/layers/{filename}'
        f = io.BytesIO(self.zip.read(base))
        head = {}
        while True:
            key, value = f.readline().decode().split()
            head[key] = int(value)
            if key == 'DATA':
                break
        tw, th, ps = head['TILEWIDTH'], head['TILEHEIGHT'], head['PIXELSIZE']
        d = self.zip.read(base + '.defaultpixel')
        img = Image.new('RGBA', self.size, (d[2], d[1], d[0], d[3]))
        n = tw * th
        for _ in range(head['DATA']):
            x, y, _, size = f.readline().decode().strip().split(',')
            buf = f.read(int(size))
            if buf[0] == 1:
                planar = lzf(buf[1:], n * ps)
                planes = [planar[i * n:(i + 1) * n] for i in range(ps)]
            else:
                planes = [buf[1:][i::ps] for i in range(ps)]
            b, g, r, a = (Image.frombytes('L', (tw, th), p) for p in planes)
            img.paste(Image.merge('RGBA', (r, g, b, a)), (int(x), int(y)))
        return img


def components(img, scale=4):
    """Retangulos das partes separadas de uma imagem (para mexer cada runa sozinha)."""
    small = img.getchannel('A').resize((img.width // scale, img.height // scale), Image.BOX)
    w, h = small.size
    px = small.load()
    seen = set()
    boxes = []
    for y in range(h):
        for x in range(w):
            if px[x, y] < 40 or (x, y) in seen:
                continue
            stack, box = [(x, y)], [x, y, x, y]
            seen.add((x, y))
            while stack:
                cx, cy = stack.pop()
                box = [min(box[0], cx), min(box[1], cy), max(box[2], cx), max(box[3], cy)]
                for nx in (cx - 1, cx, cx + 1):
                    for ny in (cy - 1, cy, cy + 1):
                        if 0 <= nx < w and 0 <= ny < h and (nx, ny) not in seen and px[nx, ny] >= 40:
                            seen.add((nx, ny))
                            stack.append((nx, ny))
            boxes.append([box[0] * scale, box[1] * scale, (box[2] + 1) * scale, (box[3] + 1) * scale])
    # partes empilhadas na mesma coluna formam uma runa so
    boxes.sort()
    merged = []
    for b in boxes:
        if merged and b[0] < merged[-1][2] - 8:
            m = merged[-1]
            merged[-1] = [min(m[0], b[0]), min(m[1], b[1]), max(m[2], b[2]), max(m[3], b[3])]
        else:
            merged.append(b)
    return merged


sprites = {}


def save(name, img, x=0, y=0, blur=True, clamp=True):
    img.save(os.path.join(OUT, name + '.png'))
    with open(os.path.join(OUT, name + '.png.mcmeta'), 'w', encoding='utf-8') as f:
        f.write('{"texture":{"blur":%s,"clamp":%s}}\n' % (str(blur).lower(), str(clamp).lower()))
    sprites[name] = (x, y, img.width, img.height)


def crop_save(name, img, box=None, pad=4):
    box = box or img.getbbox(alpha_only=True)
    box = (max(0, box[0] - pad), max(0, box[1] - pad), min(img.width, box[2] + pad), min(img.height, box[3] + pad))
    save(name, img.crop(box), box[0], box[1])


def white(img):
    out = Image.new('RGBA', img.size, (255, 255, 255, 0))
    out.putalpha(img.getchannel('A'))
    return out


def main():
    os.makedirs(OUT, exist_ok=True)
    os.makedirs(os.path.dirname(JAVA), exist_ok=True)
    kra = Kra(os.path.join(USER_DIR, 'menu.kra'))

    # titulo (UCDM + subtitulo) e runas, cada runa solta
    logo = kra.layer('layer4')
    runes_only = Image.new('RGBA', logo.size)
    for box in ((0, 0, 1320, 650), (2600, 0, 3840, 650)):
        runes_only.paste(logo.crop(box), box[:2])
        logo.paste((0, 0, 0, 0), box)
    crop_save('title', logo)
    crop_save('title_white', white(logo))
    boxes = components(runes_only)
    for i, box in enumerate(boxes):
        crop_save(f'rune{i}', runes_only, tuple(box))

    # brilho ao redor do titulo (halo borrado da silhueta)
    glow = logo.copy()
    glow.alpha_composite(kra.layer('layer6'))
    bbox = glow.getbbox(alpha_only=True)
    pad = 140
    sil = Image.new('L', (bbox[2] - bbox[0] + pad * 2, bbox[3] - bbox[1] + pad * 2), 0)
    sil.paste(glow.getchannel('A').crop(bbox), (pad, pad))
    sil = sil.filter(ImageFilter.MaxFilter(25)).filter(ImageFilter.GaussianBlur(36))
    halo = Image.new('RGBA', sil.size, (255, 255, 255, 0))
    halo.putalpha(sil)
    save('title_halo', halo, bbox[0] - pad, bbox[1] - pad)

    # as tres variacoes da outline branca
    for i, fn in enumerate(('layer6', 'layer7', 'layer8')):
        crop_save(f'outline{i}', kra.layer(fn))

    for name, fn in (('single', 'layer17'), ('multi', 'layer12'), ('arrow', 'layer18'),
                     ('gear', 'layer11'), ('essential', 'layer9'), ('exit', 'layer10')):
        img = kra.layer(fn)
        crop_save(name, img)
        crop_save(name + '_white', white(img))

    cubes = kra.layer('layer2')
    crop_save('cube_bottom', cubes, _offset(cubes, (0, 1080, 1920, 2160)))
    crop_save('cube_top', cubes, _offset(cubes, (1920, 0, 3840, 1080)))

    version = kra.layer('layer3')
    # so o papel: o recorte pega um pedaco da letra vizinha, que fica de fora (maior mancha, sem sobras)
    from scipy import ndimage
    import numpy as np
    box = _offset(version, (2060, 0, 3840, 400))
    cut = version.crop(box)
    arr = np.array(cut)
    labels, count = ndimage.label(arr[..., 3] > 0, structure=np.ones((3, 3)))
    if count > 1:
        sizes = ndimage.sum(arr[..., 3] > 0, labels, range(1, count + 1))
        arr[labels != 1 + int(np.argmax(sizes))] = 0
        version = Image.fromarray(arr)
        box = (0, 0, version.width, version.height)
    crop_save('paper', version, box)

    # recorte arredondado do topo, holofote atras dos botoes e logo da equipe
    frame = kra.layer('layer15')
    frame.alpha_composite(kra.layer('layer13'))
    save('notch', frame.crop((1196, 128, 2745, 480)), 1196, 128)
    spot = kra.layer('layer19')
    # a ponta de cima fica escondida atras do titulo: sem ela nada escapa em telas quadradas
    spot.paste((0, 0, 0, 0), (0, 0, 3840, 780))
    crop_save('spotlight', spot, pad=0)

    team = Image.open(os.path.join(USER_DIR, 'logo ucedeêmica.png')).convert('RGBA')
    team = team.crop(team.getbbox(alpha_only=True))
    save('team_logo', team)

    # raio de luz (brilho do titulo ao passar o mouse): triangulo que nasce no centro e some na ponta
    ray = Image.new('RGBA', (128, 512), (255, 255, 255, 0))
    px = ray.load()
    for y in range(512):
        t = y / 511  # 0 = ponta (longe), 1 = base (centro)
        half = 4 + 60 * (1 - t)
        for x in range(128):
            edge = max(0.0, 1 - abs(x - 63.5) / half)
            px[x, y] = (255, 255, 255, int(255 * edge * math.sin(math.pi * min(1.0, t * 0.92 + 0.04))))
    save('ray', ray)

    write_java(len(boxes))
    print(f'{len(sprites)} texturas, {len(boxes)} runas -> {OUT}')


def _offset(img, region):
    box = img.crop(region).getbbox(alpha_only=True)
    return box[0] + region[0], box[1] + region[1], box[2] + region[0], box[3] + region[1]


def write_java(runes):
    lines = ['package kmod.com.ucdmrpg.menu;', '',
             '/** GERADO por tools/menu/export_art.py a partir do menu.kra. Nao editar a mao. */',
             'public final class MenuArt {',
             '    /** nome da textura, posicao e tamanho no desenho de 3840x2160. */',
             '    public record Sprite(String name, int x, int y, int w, int h) {',
             '        public float cx() { return x + w / 2f; }',
             '        public float cy() { return y + h / 2f; }',
             '    }', '']
    for name, (x, y, w, h) in sprites.items():
        lines.append(f'    public static final Sprite {name.upper()} = new Sprite("{name}", {x}, {y}, {w}, {h});')
    lines.append('')
    lines.append('    public static final Sprite[] RUNES = {%s};' % ', '.join(f'RUNE{i}' for i in range(runes)))
    lines += ['', '    private MenuArt() {', '    }', '}', '']
    with open(JAVA, 'w', encoding='utf-8', newline='\n') as f:
        f.write('\n'.join(lines))


if __name__ == '__main__':
    sys.exit(main())
