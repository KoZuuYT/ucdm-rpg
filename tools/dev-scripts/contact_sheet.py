"""Folhas de contato das capturas do modo de captura (client/dev/CaptureMode).

Uso: python contact_sheet.py PASTA_DAS_PNGS PASTA_DE_SAIDA [--max 4] [--width 1000]

Agrupa os arquivos sceneN_X_NN.png por (sceneN_X; X=z e o controle neutro) e empilha os quadros na VERTICAL (um por linha), no maximo --max
por folha, cada um redimensionado para --width de largura e com o nome do arquivo escrito no canto. Saida:
PASTA_DE_SAIDA/sheet_sceneN_X.png (ou sheet_sceneN_X_p2.png... se passar do maximo).
(O sheet.py antigo e so para sprites pequenos, ampliados em pixel art, e nao serve para quadros de 1280x720.)
Rode sem -I: o Pillow esta instalado com --user.
"""
import os
import re
import sys

from PIL import Image, ImageDraw, ImageFont


def main() -> None:
    args = sys.argv[1:]
    mx, width = 4, 1000
    pos = []
    i = 0
    while i < len(args):
        if args[i] == '--max':
            mx = int(args[i + 1]); i += 2
        elif args[i] == '--width':
            width = int(args[i + 1]); i += 2
        else:
            pos.append(args[i]); i += 1
    src, out = pos[0], pos[1]
    os.makedirs(out, exist_ok=True)
    groups = {}
    for name in sorted(os.listdir(src)):
        m = re.match(r'^(scene\d+_[a-z])_(\d+)\.png$', name)
        if m:
            groups.setdefault(m.group(1), []).append(name)
    try:
        font = ImageFont.truetype('arial.ttf', 22)
    except OSError:
        font = ImageFont.load_default()
    made = []
    # controle (z) primeiro dentro de cada cena
    for key, files in sorted(groups.items(), key=lambda kv: (re.match(r'scene(\d+)', kv[0]).group(1).zfill(3), kv[0][-1] != 'z', kv[0])):
        parts = -(-len(files) // mx)  # divide por igual (5 quadros = 3+2, nao 4+1)
        base, extra = divmod(len(files), parts)
        chunks, k = [], 0
        for n in range(parts):
            size = base + (1 if n < extra else 0)
            chunks.append(files[k:k + size])
            k += size
        for n, chunk in enumerate(chunks):
            ims = []
            for f in chunk:
                im = Image.open(os.path.join(src, f)).convert('RGB')
                h = round(im.height * width / im.width)
                im = im.resize((width, h), Image.LANCZOS)
                d = ImageDraw.Draw(im)
                d.rectangle([0, 0, 8 + 12 * len(f), 30], fill=(0, 0, 0))
                d.text((6, 3), f, fill=(255, 255, 0), font=font)
                ims.append(im)
            gap = 8
            total = sum(im.height for im in ims) + gap * (len(ims) - 1)
            sheet = Image.new('RGB', (width, total), (40, 40, 40))
            y = 0
            for im in ims:
                sheet.paste(im, (0, y))
                y += im.height + gap
            name = 'sheet_%s%s.png' % (key, '' if n == 0 else '_p%d' % (n + 1))
            path = os.path.join(out, name)
            sheet.save(path)
            made.append(path)
            print(path, sheet.size)


if __name__ == '__main__':
    main()
