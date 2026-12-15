"""Desenha os botoes, barras e campos dos menus no estilo do menu do UCDM (placeholder: a arte final e do usuario).

Uso: python -X utf8 tools/menu/make_widgets.py
Le do jar do jogo so o tamanho e o .mcmeta de cada textura vanilla; os pixels sao todos gerados aqui.
"""
import glob
import io
import json
import os
import zipfile

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, 'src', 'client', 'resources', 'assets', 'minecraft', 'textures', 'gui')
_HOMES = [os.environ.get('GRADLE_USER_HOME'), os.path.expanduser('~/.gradle'), 'D:/gradle-home', 'C:/gradle-home']
JAR = next(j for h in _HOMES if h for j in glob.glob(
    h + '/caches/fabric-loom/minecraftMaven/net/minecraft/minecraft-clientonly-deobf/26.3/*26.3.jar'))
BASE = 'assets/minecraft/textures/gui/'

BLACK = (0, 0, 0, 255)
WHITE = (255, 255, 255, 255)
GOLD = (255, 214, 106, 255)
DARK = (25, 19, 30, 240)
PURPLE = (62, 36, 74, 245)
GRAY = (112, 104, 116, 255)
DIM = (20, 18, 22, 200)

jar = zipfile.ZipFile(JAR)
names = set(jar.namelist())


def vanilla_size(path):
    return Image.open(io.BytesIO(jar.read(BASE + path + '.png'))).size


def vanilla_meta(path):
    key = BASE + path + '.png.mcmeta'
    return json.loads(jar.read(key)) if key in names else None


def save(path, img, meta=None):
    target = os.path.join(OUT, path + '.png')
    os.makedirs(os.path.dirname(target), exist_ok=True)
    img.save(target)
    if meta:
        with open(target + '.mcmeta', 'w', encoding='utf-8') as f:
            json.dump(meta, f, indent=1)


def box(w, h, fill, border, inner=None, shade=None):
    """contorno preto, linha do estilo do menu e miolo escuro com um degrau 3D embaixo."""
    img = Image.new('RGBA', (w, h), BLACK)
    d = ImageDraw.Draw(img)
    d.rectangle((1, 1, w - 2, h - 2), fill=border)
    d.rectangle((2, 2, w - 3, h - 3), fill=fill)
    if inner:
        d.line((2, 2, w - 3, 2), fill=inner)
    if shade and h > 8:
        d.line((2, h - 3, w - 3, h - 3), fill=shade)
    # cantos cortados, como os recortes do desenho
    for x, y in ((0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)):
        img.putpixel((x, y), (0, 0, 0, 0))
    return img


def wide_border(meta):
    """o nosso contorno tem 2 pixels: a borda do recorte em 9 partes precisa cobri-los."""
    scaling = (meta or {}).get('gui', {}).get('scaling', {})
    border = scaling.get('border')
    if isinstance(border, int):
        # peças estreitas (barra de rolagem) não podem ter borda maior que a metade: o miolo sumiria e bugaria
        limit = (min(scaling.get('width', 99), scaling.get('height', 99)) - 1) // 2
        scaling['border'] = min(limit, max(3, border))
    elif isinstance(border, dict):
        for side in border:
            border[side] = max(2, border[side])


def widget(name, fill, border, inner=None, shade=None):
    path = 'sprites/widget/' + name
    w, h = vanilla_size(path)
    meta = vanilla_meta(path)
    # texturas animadas vanilla guardam os quadros empilhados
    if meta and 'animation' in meta:
        h = meta['animation'].get('height', w)
        del meta['animation']
    wide_border(meta)
    save(path, box(w, h, fill, border, inner, shade), meta)


def shimmering(name, fill):
    """destacado: borda dourada com um brilho que atravessa o botao."""
    path = 'sprites/widget/' + name
    w, h = vanilla_size(path)
    meta = vanilla_meta(path) or {}
    frames = 32
    sheet = Image.new('RGBA', (w, h * frames), (0, 0, 0, 0))
    for i in range(frames):
        frame = box(w, h, fill, GOLD, (120, 78, 140, 255), (40, 22, 48, 255))
        shine = Image.new('RGBA', (w, h), (0, 0, 0, 0))
        d = ImageDraw.Draw(shine)
        x = -h - 24 + i * (w + h + 48) / (frames * 0.6)
        d.polygon((x, h - 3, x + h, 2, x + h + 18, 2, x + 18, h - 3), fill=(255, 236, 190, 70))
        d.polygon((x + 24, h - 3, x + h + 24, 2, x + h + 30, 2, x + 30, h - 3), fill=(255, 236, 190, 45))
        inside = shine.crop((2, 2, w - 2, h - 2))
        frame.alpha_composite(inside, (2, 2))
        sheet.paste(frame, (0, h * i))
    meta['animation'] = {'frametime': 2, 'width': w, 'height': h}
    wide_border(meta)
    meta.setdefault('gui', {}).setdefault('scaling', {})['stretch_inner'] = True
    save(path, sheet, meta)


def checkbox(name, checked, highlighted):
    path = 'sprites/widget/' + name
    w, h = vanilla_size(path)
    img = box(w, h, PURPLE if highlighted else DARK, GOLD if highlighted else WHITE)
    if checked:
        d = ImageDraw.Draw(img)
        d.line((w * 0.25, h * 0.55, w * 0.42, h * 0.72, w * 0.76, h * 0.28), fill=GOLD, width=max(2, w // 8))
    save(path, img, vanilla_meta(path))


def cross(name, color):
    path = 'sprites/widget/' + name
    w, h = vanilla_size(path)
    img = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.line((2, 2, w - 3, h - 3), fill=color, width=2)
    d.line((w - 3, 2, 2, h - 3), fill=color, width=2)
    save(path, img, vanilla_meta(path))


def separator(name, top_white):
    w, h = vanilla_size(name)
    img = Image.new('RGBA', (w, h), BLACK)
    ImageDraw.Draw(img).line((0, 0 if top_white else h - 1, w, 0 if top_white else h - 1), fill=(255, 255, 255, 210))
    save(name, img, vanilla_meta(name))


def flat(name, color):
    save(name, Image.new('RGBA', vanilla_size(name), color), vanilla_meta(name))


def main():
    widget('button', DARK, (232, 226, 224, 255), (70, 52, 84, 255), (10, 8, 14, 255))
    shimmering('button_highlighted', PURPLE)
    widget('button_disabled', DIM, GRAY)
    widget('slider', (16, 12, 20, 240), (190, 182, 188, 255))
    widget('slider_highlighted', (30, 20, 38, 240), GOLD)
    widget('slider_handle', (86, 62, 104, 255), WHITE, (160, 130, 180, 255), (40, 26, 52, 255))
    widget('slider_handle_highlighted', (150, 106, 60, 255), GOLD, (255, 240, 190, 255), (80, 50, 30, 255))
    widget('text_field', (12, 9, 16, 250), (190, 182, 188, 255))
    widget('text_field_highlighted', (12, 9, 16, 250), GOLD)
    widget('scroller', (232, 226, 224, 255), (120, 110, 126, 255))
    widget('scroller_background', (10, 8, 14, 220), (50, 40, 60, 255))
    widget('tab', DARK, GRAY)
    widget('tab_highlighted', PURPLE, GOLD)
    widget('tab_selected', (48, 32, 60, 250), WHITE)
    widget('tab_selected_highlighted', PURPLE, GOLD)
    for checked in (False, True):
        for highlighted in (False, True):
            checkbox('checkbox' + ('_selected' if checked else '') + ('_highlighted' if highlighted else ''),
                     checked, highlighted)
    cross('cross_button', (232, 226, 224, 255))
    cross('cross_button_highlighted', GOLD)
    separator('header_separator', True)
    separator('footer_separator', False)
    separator('inworld_header_separator', True)
    separator('inworld_footer_separator', False)
    flat('menu_list_background', (10, 6, 14, 150))
    flat('inworld_menu_list_background', (10, 6, 14, 150))
    flat('tab_header_background', (10, 8, 14, 235))
    print('widgets ->', OUT)


if __name__ == '__main__':
    main()
