"""Medição de model sheets. Leve: só numpy e PIL, um comando por pergunta, saída curta.

  ref.py split  SHEET [--out marcado.png]            acha as figuras da folha e as caixas em pixels
  ref.py init   medidas.json SHEET --height 115 --view front=x0,y0,x1,y1 [--view side=...] [--view back=...]
  ref.py pixel  SHEET --box x0,y0,x1,y1              tamanho do "pixel" desenhado no concept
  ref.py grid   SHEET --box ... --out crop.png [--step 10] [--zoom 4]   recorte ampliado com grade
  ref.py profile medidas.json VIEW [--every 2]       largura esquerda/direita por altura, em unidades
  ref.py outline medidas.json VIEW --at x,y [--tol 40] [--eps 0.7]      contorno de uma peça (pela cor no ponto)
  ref.py palette SHEET --box ... [-k 6]              cores dominantes e a rampa de 8 tons de cada uma
"""
import argparse
import colorsys
import json
import os
from collections import Counter

import numpy as np
from PIL import Image, ImageDraw


def load(path):
    return np.asarray(Image.open(path).convert("RGB"), float)


def box_of(text):
    return tuple(int(v) for v in text.split(","))


# ------------------------------------------------------------------ máscara e componentes
def background_colours(img, k=5):
    """cores de fundo = as mais comuns na folha inteira (aguenta moldura e grade desenhada)."""
    pix = img.reshape(-1, 3)[::7]
    common = Counter(map(tuple, (pix // 12).astype(int))).most_common(k)
    return np.array([np.array(c) * 12 + 6 for c, n in common if n > len(pix) * 0.04])


def hsv(img):
    top, low = img.max(axis=2), img.min(axis=2)
    span = np.maximum(top - low, 1e-6)
    r, g, b = img[..., 0], img[..., 1], img[..., 2]
    hue = np.where(top == r, (g - b) / span % 6, np.where(top == g, (b - r) / span + 2, (r - g) / span + 4)) / 6
    return hue, span / np.maximum(top, 1), top / 255


def opened(mask):
    """abertura 3x3: apaga linhas finas (grade, setas, letras pequenas) sem engordar as figuras."""
    for keep_all in (True, False):
        pad = np.pad(mask, 1)
        stack = [pad[1 + dy:pad.shape[0] - 1 + dy, 1 + dx:pad.shape[1] - 1 + dx] for dy in (-1, 0, 1) for dx in (-1, 0, 1)]
        mask = np.logical_and.reduce(stack) if keep_all else np.logical_or.reduce(stack)
    return mask


def foreground(img, tol=34):
    """máscara das figuras. Fundo colorido (papel azul): por matiz, pega também as linhas claras da grade.
    Fundo neutro: por distância de cor."""
    bg = background_colours(img)
    hue, sat, val = hsv(img)
    _, light_sat, light_val = hsv(bg[:1][None])
    if light_val[0, 0] > 0.75 and light_sat[0, 0] < 0.2:
        # papel claro: peças brancas quase da cor do fundo; o fundo é só o que se alcança pela borda
        like = np.min(np.stack([np.linalg.norm(img - c, axis=2) for c in bg]), axis=0) <= min(tol, 26)
        outside = np.zeros(like.shape, bool)
        for _, m in components(like, 1):
            if m[0].any() or m[-1].any() or m[:, 0].any() or m[:, -1].any() or m.sum() > like.size * 0.02:
                outside |= m
        return opened(~outside)
    bg_hue, bg_sat, _ = hsv(bg[:1][None])
    near = np.min(np.stack([np.linalg.norm(img - c, axis=2) for c in bg]), axis=0) <= tol
    if bg_sat[0, 0] > 0.3:
        gap = np.abs((hue - bg_hue[0, 0] + 0.5) % 1 - 0.5)
        near |= (gap < 0.07) & (sat > 0.18) & (val > 0.18)
    return opened(~near)


def components(mask, min_size=30):
    """componentes conexas (4 vizinhos) por preenchimento de linhas corridas; devolve [(tamanho, máscara)]."""
    h, w = mask.shape
    parent, runs, above = [], [], []

    def root(i):
        while parent[i] != i:
            parent[i] = parent[parent[i]]
            i = parent[i]
        return i

    for y in range(h):
        d = np.diff(np.concatenate(([0], mask[y].view(np.int8), [0])))
        here = []
        for a, b in zip(np.nonzero(d == 1)[0], np.nonzero(d == -1)[0]):
            i = len(parent)
            parent.append(i)
            for a2, b2, j in above:
                if a < b2 and a2 < b:
                    parent[root(j)] = root(i)
            here.append((a, b, i))
            runs.append((y, a, b, i))
        above = here
    groups = {}
    for y, a, b, i in runs:
        groups.setdefault(root(i), []).append((y, a, b))
    out = []
    for segs in groups.values():
        size = sum(b - a for _, a, b in segs)
        if size < min_size:
            continue
        m = np.zeros_like(mask)
        for y, a, b in segs:
            m[y, a:b] = True
        out.append((size, m))
    return sorted(out, key=lambda t: -t[0])


def bbox(mask):
    ys, xs = np.nonzero(mask)
    return int(xs.min()), int(ys.min()), int(xs.max()) + 1, int(ys.max()) + 1


# ------------------------------------------------------------------ medidas
def load_spec(path):
    spec = json.load(open(path, encoding="utf-8"))
    spec["_sheet"] = os.path.join(os.path.dirname(os.path.abspath(path)), spec["sheet"])
    return spec


def view_mask(spec, view):
    """figura de uma vista; enfeites soltos (engrenagens flutuando) ficam de fora."""
    v = spec["views"][view]
    x0, y0, x1, y1 = v["box"]
    if spec.get("mask") == "ink":  # peças escuras ou saturadas em papel claro com grade desenhada
        _, sat, val = hsv(load(spec["_sheet"]))
        mask = opened(~((val > 0.55) & (sat < 0.22)))[y0:y1, x0:x1]
    else:
        mask = foreground(load(spec["_sheet"]), spec.get("tol", 34))[y0:y1, x0:x1]
    for ex0, ey0, ex1, ey1 in v.get("erase", []):  # rótulos e recortes de detalhe dentro da caixa
        mask[max(0, ey0 - y0):max(0, ey1 - y0), max(0, ex0 - x0):max(0, ex1 - x0)] = False
    found = components(mask)
    keep = [m for size, m in found if size > found[0][0] * 0.08]
    return np.logical_or.reduce(keep) if keep else mask


def to_units(v, x, y):
    """pixel da folha -> (horizontal, altura) em unidades do modelo."""
    return (x - v["axis_x"]) / v["ppu"], (v["ground_y"] - y) / v["ppu"]


def cmd_split(a):
    img = load(a.sheet)
    found = [bbox(m) for size, m in components(foreground(img, a.tol), img.shape[0] * img.shape[1] // 200)]
    found.sort()
    out = Image.open(a.sheet).convert("RGB")
    draw = ImageDraw.Draw(out)
    for i, b in enumerate(found):
        print(f"figura {i}: {b[0]},{b[1]},{b[2]},{b[3]}  ({b[2] - b[0]} x {b[3] - b[1]} px)")
        draw.rectangle(b, outline=(255, 255, 0), width=2)
        draw.text((b[0] + 3, b[1] + 3), str(i), fill=(255, 255, 0))
    if a.out:
        out.save(a.out)


def cmd_init(a):
    img = load(a.sheet)
    mask = foreground(img, a.tol)
    spec = {"sheet": os.path.relpath(a.sheet, os.path.dirname(os.path.abspath(a.spec))), "height_units": a.height,
            "tol": a.tol, "views": {}}
    for item in a.view:
        name, text = item.split("=")
        x0, y0, x1, y1 = box_of(text)
        x0b, y0b, x1b, y1b = bbox(mask[y0:y1, x0:x1])
        feet = mask[y0 + y1b - max(2, (y1b - y0b) // 12):y0 + y1b, x0:x1]  # o eixo sai dos pés, não da arma/capa
        xs = np.nonzero(feet)[1]
        spec["views"][name] = {"box": [x0, y0, x1, y1], "axis_x": round(x0 + float(xs.min() + xs.max()) / 2, 1),
                               "ground_y": y0 + y1b, "ppu": round((y1b - y0b) / a.height, 4), "top_y": y0 + y0b}
    json.dump(spec, open(a.spec, "w", encoding="utf-8"), indent=1)
    heights = {n: v["ground_y"] - v["top_y"] for n, v in spec["views"].items()}
    ref = next(iter(heights.values()))
    for n, h in heights.items():
        print(f"{n}: altura {h}px, ppu {spec['views'][n]['ppu']}, escala relativa {ref / h:.4f}")
    print("Confira axis_x (lado: onde fica z=0) e se a altura de cada vista vai até o mesmo ponto do corpo.")


def cmd_pixel(a):
    img = load(a.sheet)
    mask = foreground(img)
    if a.box:
        x0, y0, x1, y1 = box_of(a.box)
        img, mask = img[y0:y1, x0:x1], mask[y0:y1, x0:x1]
    grey = img.mean(axis=2)
    for label, axis in (("horizontal", 1), ("vertical", 0)):
        d = np.abs(np.diff(grey, axis=axis))
        both = (mask[:, 1:] & mask[:, :-1]) if axis == 1 else (mask[1:] & mask[:-1])
        edges = np.where((d > 18) & both, d, 0).sum(axis=1 - axis)
        edges = edges - edges.mean()
        score = {p: float(np.dot(edges[:-p], edges[p:])) / (len(edges) - p) for p in range(2, 33) if len(edges) > p + 4}
        best = max(score.values())
        period = next(p for p in sorted(score) if score[p] > best * 0.8)  # o menor período forte, não um múltiplo
        trust = max(0.0, score[period]) / (float(np.mean(edges ** 2)) + 1e-9)
        note = "" if trust > 0.25 else "  (fraca: concept sem grade de pixel regular; escolha a escala pela altura)"
        print(f"{label}: ~{period}px (confiança {trust:.2f}){note}")


def cmd_grid(a):
    x0, y0, x1, y1 = box_of(a.box)
    crop = Image.open(a.sheet).convert("RGB").crop((x0, y0, x1, y1))
    z = a.zoom
    big = crop.resize((crop.width * z, crop.height * z), Image.NEAREST)
    draw = ImageDraw.Draw(big)
    for x in range((x0 // a.step + 1) * a.step, x1, a.step):
        draw.line([((x - x0) * z, 0), ((x - x0) * z, big.height)], fill=(0, 255, 255) if x % (a.step * 5) == 0 else (110, 110, 110))
        if x % (a.step * 5) == 0:
            draw.text(((x - x0) * z + 2, 2), str(x), fill=(0, 255, 255))
    for y in range((y0 // a.step + 1) * a.step, y1, a.step):
        draw.line([(0, (y - y0) * z), (big.width, (y - y0) * z)], fill=(0, 255, 255) if y % (a.step * 5) == 0 else (110, 110, 110))
        if y % (a.step * 5) == 0:
            draw.text((2, (y - y0) * z + 2), str(y), fill=(0, 255, 255))
    big.save(a.out)
    print(a.out, big.size)


def cmd_profile(a):
    spec = load_spec(a.spec)
    v = spec["views"][a.view]
    mask = view_mask(spec, a.view)
    x0, y0 = v["box"][:2]
    print("altura  esq    dir    largura  (unidades; esq/dir em relação ao eixo)")
    h = 0.5
    while h < spec["height_units"] + 8:
        row = int(v["ground_y"] - h * v["ppu"]) - y0
        if 0 <= row < mask.shape[0]:
            xs = np.nonzero(mask[row])[0]
            if len(xs):
                left, right = to_units(v, x0 + xs.min(), 0)[0], to_units(v, x0 + xs.max() + 1, 0)[0]
                print(f"{h:6.1f} {left:6.1f} {right:6.1f} {right - left:6.1f}")
        h += a.every


def simplify(points, eps):
    """Douglas-Peucker."""
    if len(points) < 3:
        return points
    a, b = np.array(points[0], float), np.array(points[-1], float)
    ab = b - a
    rel = np.array(points, float) - a
    if np.linalg.norm(ab) < 1e-9:
        dist = np.linalg.norm(rel, axis=1)
    else:
        dist = np.abs(ab[0] * rel[:, 1] - ab[1] * rel[:, 0]) / np.linalg.norm(ab)
    i = int(dist.argmax())
    if dist[i] <= eps:
        return [points[0], points[-1]]
    return simplify(points[:i + 1], eps)[:-1] + simplify(points[i:], eps)


def trace(mask):
    """contorno externo (vizinhança de Moore), em coordenadas (x, y) da máscara."""
    pad = np.pad(mask, 1)
    ys, xs = np.nonzero(pad)
    start = (int(xs[ys == ys.min()].min()), int(ys.min()))
    ring = [(-1, 0), (-1, -1), (0, -1), (1, -1), (1, 0), (1, 1), (0, 1), (-1, 1)]
    path, cur, back = [start], start, 0
    for _ in range(pad.size):
        for k in range(1, 9):
            d = (back + k) % 8
            nx, ny = cur[0] + ring[d][0], cur[1] + ring[d][1]
            if pad[ny, nx]:
                prev = ring[(d - 1) % 8]
                back = ring.index((cur[0] + prev[0] - nx, cur[1] + prev[1] - ny))
                cur = (nx, ny)
                break
        else:
            break
        if cur == start:
            break
        path.append(cur)
    return [(x - 1, y - 1) for x, y in path]


def cmd_outline(a):
    spec = load_spec(a.spec)
    v = spec["views"][a.view]
    img = load(spec["_sheet"])
    x0, y0, x1, y1 = v["box"]
    px, py = box_of(a.at)
    colour = np.median(img[py - 1:py + 2, px - 1:px + 2].reshape(-1, 3), axis=0)
    crop = img[y0:y1, x0:x1]
    near = np.linalg.norm(crop - colour, axis=2) < a.tol
    hue, sat, _ = hsv(crop)
    seed_hue, seed_sat, _ = hsv(colour[None, None])
    if seed_sat[0, 0] > 0.55:  # cor viva (tecido, ouro): o matiz separa melhor que a distância RGB
        near &= (np.abs((hue - seed_hue[0, 0] + 0.5) % 1 - 0.5) < 0.035) & (sat > seed_sat[0, 0] - 0.2)
    part = next((m for _, m in components(near, 8) if m[py - y0, px - x0]), None)
    if part is None:
        raise SystemExit("nenhuma região dessa cor no ponto; aumente --tol")
    if part.sum() > view_mask(spec, a.view).sum() * 0.6:
        print("AVISO: a região pegou quase a figura inteira; diminua --tol ou clique em outro ponto.")
    path = trace(part)
    far = max(range(len(path)), key=lambda i: (path[i][0] - path[0][0]) ** 2 + (path[i][1] - path[0][1]) ** 2)
    eps = a.eps * v["ppu"]
    poly = simplify(path[:far + 1], eps)[:-1] + simplify(path[far:] + path[:1], eps)[:-1]
    print(f"{len(poly)} pontos, {bbox(part)} px no recorte; unidades (horizontal, altura):")
    print([tuple(round(c, 1) for c in to_units(v, x0 + x + 0.5, y0 + y + 0.5)) for x, y in poly])
    if a.out:  # confira o contorno por cima do recorte antes de usar os pontos
        image = Image.open(spec["_sheet"]).convert("RGB").crop((x0, y0, x1, y1))
        ImageDraw.Draw(image).polygon([(int(x), int(y)) for x, y in poly], outline=(0, 255, 0))
        image.resize((image.width * 2, image.height * 2), Image.NEAREST).save(a.out)


def ramp(rgb):
    """8 tons a partir do meio-tom: sombra gira para o vinho/roxo e satura; luz gira para o âmbar e clareia."""
    h, l, s = colorsys.rgb_to_hls(*(c / 255 for c in rgb))
    out = []
    for step in range(8):
        t = (step - 3.5) / 3.5
        target = 0.92 if t < 0 else 0.11  # matiz: violeta nas sombras, âmbar nas luzes
        pull = abs(t) * (0.35 if s > 0.12 else 0.12)
        hue = (h + ((target - h + 0.5) % 1 - 0.5) * pull) % 1
        light = min(0.92, max(0.03, l * (1 + 0.78 * t) if t < 0 else l + (0.82 - l) * t * 0.75))
        sat = min(1.0, s * (1 - 0.1 * t))
        out.append("%02x%02x%02x" % tuple(int(round(c * 255)) for c in colorsys.hls_to_rgb(hue, light, sat)))
    return " ".join(out)


def cmd_palette(a):
    img = load(a.sheet)
    mask = foreground(img, a.tol)
    if a.box:
        x0, y0, x1, y1 = box_of(a.box)
        img, mask = img[y0:y1, x0:x1], mask[y0:y1, x0:x1]
    pix = img[mask]
    pix = pix[::max(1, len(pix) // 6000)]
    lum = pix @ (0.3, 0.59, 0.11)
    centres = pix[np.argsort(lum)[((np.arange(a.k) + 0.5) * len(pix) / a.k).astype(int)]]
    for _ in range(12):
        label = np.argmin(((pix[:, None] - centres[None]) ** 2).sum(axis=2), axis=1)
        centres = np.array([np.median(pix[label == i], axis=0) if np.any(label == i) else centres[i] for i in range(a.k)])
    for i in np.argsort([-np.sum(label == i) for i in range(a.k)]):
        share = np.mean(label == i)
        print("#%02x%02x%02x %4.0f%%  rampa: %s" % (*centres[i].astype(int), share * 100, ramp(centres[i])))


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = ap.add_subparsers(dest="cmd", required=True)

    def add(name, *args):
        p = sub.add_parser(name)
        for flags, kw in args:
            p.add_argument(*flags, **kw)
        p.set_defaults(run=globals()["cmd_" + name])

    sheet, spec = (("sheet",), {}), (("spec",), {})
    tol = (("--tol",), {"type": float, "default": 34})
    box = (("--box",), {})
    add("split", sheet, tol, (("--out",), {}))
    add("init", spec, sheet, tol, (("--height",), {"type": float, "required": True}),
        (("--view",), {"action": "append", "required": True}))
    add("pixel", sheet, box)
    add("grid", sheet, (("--box",), {"required": True}), (("--out",), {"required": True}),
        (("--step",), {"type": int, "default": 10}), (("--zoom",), {"type": int, "default": 4}))
    add("profile", spec, (("view",), {}), (("--every",), {"type": float, "default": 2}))
    add("outline", spec, (("view",), {}), (("--at",), {"required": True}), (("--tol",), {"type": float, "default": 40}),
        (("--eps",), {"type": float, "default": 0.7}), (("--out",), {}))
    add("palette", sheet, box, tol, (("-k",), {"type": int, "default": 6}))
    args = ap.parse_args()
    args.run(args)


if __name__ == "__main__":
    main()
