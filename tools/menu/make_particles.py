"""Texturas 8x8 das partículas do mod e os arquivos que as listam. Uso: python -X utf8 tools/menu/make_particles.py"""
import json
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[2] / "src/client/resources/assets/ucdmrpg"
W, G, O, P, V, C = (255, 255, 255, 255), (255, 214, 106, 255), (255, 138, 40, 255), (193, 132, 255, 255), \
    (122, 70, 190, 255), (150, 235, 255, 255)


def img(rows, colors):
    out = Image.new("RGBA", (8, 8), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c in colors:
                out.load()[x, y] = colors[c]
    return out


FRAMES = {
    "spark": [
        img(["...a....", "...a....", "..aba...", "aabwbaa.", "..aba...", "...a....", "...a....", "........"],
            {"a": O, "b": G, "w": W}),
        img(["........", "...a....", "...b....", ".abwba..", "...b....", "...a....", "........", "........"],
            {"a": O, "b": G, "w": W}),
        img(["........", "........", "...a....", "..awa...", "...a....", "........", "........", "........"],
            {"a": G, "w": W}),
    ],
    "shard": [
        img(["........", ".....ww.", "....wwc.", "...wwc..", "..wwc...", ".wwc....", ".wc.....", "........"],
            {"w": W, "c": C}),
        img(["........", "........", "....ww..", "...wc...", "..wc....", "..c.....", "........", "........"],
            {"w": W, "c": C}),
    ],
    "wisp": [
        img(["........", "...cc...", "..cwwc..", "..cwwc..", "...cc...", "....c...", "...c....", "........"],
            {"w": W, "c": C}),
        img(["........", "....c...", "...cw...", "...wc...", "...c....", "....c...", "........", "........"],
            {"w": W, "c": C}),
        img(["........", "........", "....c...", "...c....", "........", "....c...", "........", "........"],
            {"c": C}),
    ],
    "rune": [
        img(["........", ".pppp...", ".p..v...", ".pppv...", "...pv...", ".p.pp...", ".vvv....", "........"],
            {"p": P, "v": V}),
        img(["........", "..p.p...", ".ppppp..", "..v.p...", ".pp.pp..", "..ppv...", "...v....", "........"],
            {"p": P, "v": V}),
    ],
    "puff": [
        img(["..wwww..", ".wwwwww.", "wwwwwwgg", "wwwwwggg", "wwwwgggg", "wwwggggg", ".ggggdd.", "..dddd.."],
            {"w": W, "g": (222, 226, 232, 255), "d": (168, 172, 188, 255)}),
        img(["........", "..wwww..", ".wwwwgg.", ".wwwggg.", ".wwgggg.", ".wgggdd.", "..gddd..", "........"],
            {"w": W, "g": (222, 226, 232, 255), "d": (168, 172, 188, 255)}),
        img(["........", "........", "..ww....", "..wg.gg.", ".....gd.", "...gg...", "...gd...", "........"],
            {"w": W, "g": (222, 226, 232, 255), "d": (168, 172, 188, 255)}),
    ],
    "bit": [
        img(["........", ".cccc...", ".cwwc...", ".cwwc...", ".cccc...", "......c.", "........", "........"],
            {"w": W, "c": (70, 224, 255, 255)}),
        img(["........", "........", "..cc....", "..cw..c.", "........", "....cc..", "....cc..", "........"],
            {"w": W, "c": (70, 224, 255, 255)}),
    ],
    "paw": [
        img(["........", ".aa..aa.", ".aa..aa.", "a.....a.", "..aaaa..", ".aabbaa.", ".abbbba.", "..a..a.."],
            {"a": (255, 150, 110, 255), "b": (255, 225, 190, 255)}),
    ],
    "drop": [
        img(["...a....", "...a....", "..aaa...", "..awa...", ".awaaa..", ".aaaab..", "..abb...", "........"],
            {"a": (90, 170, 255, 255), "b": (40, 100, 210, 255), "w": W}),
        img(["........", "........", "...a....", "..awa...", "..aab...", "...b....", "........", "........"],
            {"a": (90, 170, 255, 255), "b": (40, 100, 210, 255), "w": W}),
    ],
    "bone": [
        img(["........", ".ww.....", ".wwg....", "..gw....", "...wg...", "....gww.", ".....ww.", "........"],
            {"w": (236, 232, 214, 255), "g": (170, 164, 140, 255)}),
        img(["........", "........", "..ww....", "..wg....", "...wg...", "....ww..", "........", "........"],
            {"w": (236, 232, 214, 255), "g": (170, 164, 140, 255)}),
    ],
}

(ROOT / "textures/particle").mkdir(parents=True, exist_ok=True)
(ROOT / "particles").mkdir(parents=True, exist_ok=True)
for name, frames in FRAMES.items():
    ids = []
    for i, frame in enumerate(frames):
        frame.save(ROOT / f"textures/particle/{name}_{i}.png")
        ids.append(f"ucdmrpg:{name}_{i}")
    (ROOT / f"particles/{name}.json").write_text(json.dumps({"textures": ids}, indent=2), encoding="utf-8")
