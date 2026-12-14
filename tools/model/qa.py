"""Checagens de um .bbmodel antes de mostrar ao usuário. Cada linha é um defeito que já aconteceu.

  qa.py MODELO.bbmodel [--skip fire]
"""
import argparse
import collections
import math

import numpy as np

import zfight
from bbmodel import Model


def area3d(pts):
    total = np.zeros(3)
    for i in range(1, len(pts) - 1):
        total += np.cross(pts[i] - pts[0], pts[i + 1] - pts[0])
    return np.linalg.norm(total) / 2


def area2d(uv):
    return abs(sum(a[0] * b[1] - b[0] * a[1] for a, b in zip(uv, uv[1:] + uv[:1]))) / 2


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("model")
    ap.add_argument("--skip", default="")
    a = ap.parse_args()
    m = Model(a.model, skip=[s for s in a.skip.split(",") if s])
    kinds = collections.Counter(p["kind"] for p in m.parts)
    lo, hi = m.bounds()
    print(f"blocos {kinds['cube']}  meshes {kinds['mesh']}  ossos {len(m.bones)}  tamanho {np.round(hi - lo, 1)}")
    if kinds["mesh"]:
        print("AVISO: o GeckoLib não desenha meshes; no jogo elas precisam de conversor e renderer próprios.")

    density, used = [], collections.defaultdict(set)
    outside = empty = faces = 0
    for part in m.parts:
        opaque = not any(f["double"] for f in part["faces"])
        for f in part["faces"]:
            tex = m.textures[f["tex"]]
            h, w = tex.shape[:2]
            uv = np.array(f["uv"], float)
            faces += 1
            if uv.min() < -0.01 or uv[:, 0].max() > w + 0.01 or uv[:, 1].max() > h + 0.01:
                outside += 1
                continue
            world = area3d([part["verts"][i] for i in f["idx"]])
            if world > 6:  # faces minúsculas distorcem a conta
                density.append(math.sqrt(area2d(f["uv"]) / world))
            x0, y0 = np.floor(uv.min(axis=0)).astype(int)
            x1, y1 = np.ceil(uv.max(axis=0)).astype(int)
            used[f["tex"]].add((x0, y0, x1, y1))
            if opaque:
                c = uv.mean(axis=0)
                probe = (uv + (c - uv) * 0.12).astype(int)
                empty += sum(tex[min(y, h - 1), min(x, w - 1), 3] < 255 for x, y in probe)
    d = np.array(density)
    mode = float(np.median(d))
    mixel = float(np.mean(np.abs(d / mode - 1) > 0.25))
    print(f"texels por unidade: mediana {mode:.2f}; faces fora da densidade (mixels) {mixel:.1%}")
    print(f"faces {faces}  UV fora da textura {outside}  cantos opacos amostrando vazio {empty}")

    for number, rects in used.items():
        tex = m.textures[number].astype(int)
        lone = total = 0
        pixels = []
        for x0, y0, x1, y1 in rects:
            tile = tex[y0:y1, x0:x1]
            pixels.append(tile[tile[..., 3] > 0][:, :3])
            if tile.shape[0] < 3 or tile.shape[1] < 3:
                continue
            mid = tile[1:-1, 1:-1]
            differs = np.ones(mid.shape[:2], bool)
            for dy in (-1, 0, 1):
                for dx in (-1, 0, 1):
                    if dx or dy:
                        other = tile[1 + dy:tile.shape[0] - 1 + dy, 1 + dx:tile.shape[1] - 1 + dx]
                        differs &= np.abs(mid[..., :3] - other[..., :3]).sum(axis=2) > 36
            differs &= mid[..., 3] > 0
            lone += int(differs.sum())
            total += int((mid[..., 3] > 0).sum())
        px = np.concatenate(pixels)
        grey = px[(px.max(axis=1) - px.min(axis=1) < 45) & (px.sum(axis=1) > 60)]
        blue = float(np.mean(grey[:, 2] > grey[:, 0] + 6)) if len(grey) else 0.0
        print(f"textura {number} {tex.shape[1]}x{tex.shape[0]}: cores {len(np.unique(px, axis=0))}  "
              f"pixels soltos (ruído) {lone / max(1, total):.1%}  cinzas azulados {blue:.0%}  "
              f"preto chapado {np.mean(px.sum(axis=1) < 20):.1%}")

    pairs = zfight.find(m)
    print(f"z-fighting (pares visíveis): {len(pairs)}")
    for (x, y), n in collections.Counter(tuple(sorted((p["name"], q["name"]))) for p, q, _ in pairs).most_common(12):
        print(f"   {n}x {x} / {y}")


if __name__ == "__main__":
    main()
