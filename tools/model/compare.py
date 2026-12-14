"""Compara o modelo com a sheet em números: cobertura da silhueta, excesso, piores alturas e cor por faixa.

  compare.py MODELO.bbmodel medidas.json --out comparacao.png [--neutral] [--skip sword,fx_] [--views front,side]

Imagem: referência | modelo | diferença (vermelho = falta no modelo, azul = sobra).
"""
import argparse

import numpy as np
from PIL import Image, ImageDraw

from bbmodel import Model, render
from ref import load, load_spec, view_mask


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("model")
    ap.add_argument("spec")
    ap.add_argument("--out", required=True)
    ap.add_argument("--neutral", action="store_true")
    ap.add_argument("--skip", default="")
    ap.add_argument("--views", default="")
    ap.add_argument("--bands", type=int, default=12)
    a = ap.parse_args()
    spec = load_spec(a.spec)
    sheet = load(spec["_sheet"])
    model = Model(a.model, a.neutral, [s for s in a.skip.split(",") if s])
    rows = []
    for name in (a.views.split(",") if a.views else spec["views"]):
        v = spec["views"][name]
        x0, y0, x1, y1 = v["box"]
        ppu = v["ppu"]
        window = ((x0 - v["axis_x"]) / ppu, (x1 - v["axis_x"]) / ppu, (v["ground_y"] - y1) / ppu, (v["ground_y"] - y0) / ppu)
        rgba = render(model, v.get("dir", name), ppu, window, light_it=False)[:y1 - y0, :x1 - x0]
        rgba = np.pad(rgba, ((0, y1 - y0 - rgba.shape[0]), (0, x1 - x0 - rgba.shape[1]), (0, 0)))
        ref, mine = view_mask(spec, name), rgba[..., 3] > 0
        inter, union = (ref & mine).sum(), (ref | mine).sum()
        print(f"[{name}] IoU {inter / max(1, union):.3f}  falta {(ref & ~mine).sum() / max(1, ref.sum()):.1%}"
              f"  sobra {(mine & ~ref).sum() / max(1, ref.sum()):.1%}")
        crop = sheet[y0:y1, x0:x1]
        worst = []
        top, bottom = v.get("top_y", y0) - y0, v["ground_y"] - y0
        for i in range(a.bands):
            r0, r1 = (int(top + (bottom - top) * k / a.bands) for k in (i, i + 1))
            band_ref, band_mine = ref[r0:r1], mine[r0:r1]
            both = band_ref & band_mine
            diff = (band_ref ^ band_mine).sum() / max(1, band_ref.sum())
            colour = None
            if both.sum() > 20:
                colour = np.median(rgba[r0:r1][both][:, :3], axis=0) - np.median(crop[r0:r1][both], axis=0)
            heights = ((bottom - r1) / ppu, (bottom - r0) / ppu)
            worst.append((diff, heights, colour))
        for diff, (h0, h1), colour in sorted(worst, key=lambda t: -t[0])[:3]:
            tint = "" if colour is None else "  cor modelo-ref RGB %+d %+d %+d" % tuple(int(c) for c in colour)
            print(f"   altura {h0:5.1f}-{h1:5.1f}: {diff:.0%} diferente{tint}")
        ref_img = Image.fromarray(crop.astype(np.uint8))
        model_img = Image.new("RGB", ref_img.size, (60, 90, 130))
        layer = Image.fromarray(rgba, "RGBA")
        model_img.paste(layer, (0, 0), layer)
        delta = np.full(ref.shape + (3,), 40, np.uint8)
        delta[ref & mine] = (150, 150, 150)
        delta[ref & ~mine] = (230, 50, 50)
        delta[mine & ~ref] = (50, 110, 230)
        row = Image.new("RGB", (ref_img.width * 3 + 16, ref_img.height), (255, 255, 255))
        for i, img in enumerate((ref_img, model_img, Image.fromarray(delta))):
            row.paste(img, (i * (ref_img.width + 8), 0))
        ImageDraw.Draw(row).text((6, 6), name, fill=(255, 255, 0))
        rows.append(row)
    out = Image.new("RGB", (max(r.width for r in rows), sum(r.height + 8 for r in rows)), (255, 255, 255))
    y = 0
    for r in rows:
        out.paste(r, (0, y))
        y += r.height + 8
    out.save(a.out)
    print(a.out)


if __name__ == "__main__":
    main()
