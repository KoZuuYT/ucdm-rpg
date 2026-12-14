"""Fonte Small Caps do mod: maiúsculas de 7 px e minúsculas desenhadas como maiúsculas de 5 px.
Uso: python -X utf8 tools/menu/make_font.py
"""
import json
from pathlib import Path
from PIL import Image

ASSETS = Path(__file__).resolve().parents[2] / "src/client/resources/assets/ucdmrpg"
CELL_W, CELL_H = 6, 12
BASE = 10  # linha de base: as letras terminam na linha 9 da célula

# linhas separadas por espaço; "#" é pixel
BIG = {
    "A": ".###. #...# #...# ##### #...# #...# #...#",
    "B": "####. #...# #...# ####. #...# #...# ####.",
    "C": ".###. #...# #.... #.... #.... #...# .###.",
    "D": "####. #...# #...# #...# #...# #...# ####.",
    "E": "##### #.... #.... ####. #.... #.... #####",
    "F": "##### #.... #.... ####. #.... #.... #....",
    "G": ".#### #.... #.... #..## #...# #...# .###.",
    "H": "#...# #...# #...# ##### #...# #...# #...#",
    "I": "### .#. .#. .#. .#. .#. ###",
    "J": "..### ...#. ...#. ...#. #..#. #..#. .##..",
    "K": "#...# #..#. #.#.. ##... #.#.. #..#. #...#",
    "L": "#.... #.... #.... #.... #.... #.... #####",
    "M": "#...# ##.## #.#.# #.#.# #...# #...# #...#",
    "N": "#...# ##..# ##..# #.#.# #..## #..## #...#",
    "O": ".###. #...# #...# #...# #...# #...# .###.",
    "P": "####. #...# #...# ####. #.... #.... #....",
    "Q": ".###. #...# #...# #...# #.#.# #..#. .##.#",
    "R": "####. #...# #...# ####. #.#.. #..#. #...#",
    "S": ".#### #.... #.... .###. ....# ....# ####.",
    "T": "##### ..#.. ..#.. ..#.. ..#.. ..#.. ..#..",
    "U": "#...# #...# #...# #...# #...# #...# .###.",
    "V": "#...# #...# #...# #...# #...# .#.#. ..#..",
    "W": "#...# #...# #...# #.#.# #.#.# ##.## #...#",
    "X": "#...# #...# .#.#. ..#.. .#.#. #...# #...#",
    "Y": "#...# #...# .#.#. ..#.. ..#.. ..#.. ..#..",
    "Z": "##### ....# ...#. ..#.. .#... #.... #####",
}

SMALL = {
    "a": ".##. #..# #### #..# #..#",
    "b": "###. #..# ###. #..# ###.",
    "c": ".### #... #... #... .###",
    "d": "###. #..# #..# #..# ###.",
    "e": "#### #... ###. #... ####",
    "f": "#### #... ###. #... #...",
    "g": ".### #... #.## #..# .###",
    "h": "#..# #..# #### #..# #..#",
    "i": "### .#. .#. .#. ###",
    "j": "..## ...# ...# #..# .##.",
    "k": "#..# #.#. ##.. #.#. #..#",
    "l": "#... #... #... #... ####",
    "m": "#...# ##.## #.#.# #...# #...#",
    "n": "#..# ##.# #.## #..# #..#",
    "o": ".##. #..# #..# #..# .##.",
    "p": "###. #..# ###. #... #...",
    "q": ".##. #..# #..# #.#. .#.#",
    "r": "###. #..# ###. #.#. #..#",
    "s": ".### #... .##. ...# ###.",
    "t": "##### ..#.. ..#.. ..#.. ..#..",
    "u": "#..# #..# #..# #..# .##.",
    "v": "#...# #...# #...# .#.#. ..#..",
    "w": "#...# #...# #.#.# ##.## #...#",
    "x": "#...# .#.#. ..#.. .#.#. #...#",
    "y": "#...# .#.#. ..#.. ..#.. ..#..",
    "z": "#### ...# .##. #... ####",
}

# acentos: duas linhas, desenhadas logo acima da letra
ACCENTS = {
    "´": "..#. .#..",
    "`": ".#.. ..#.",
    "^": ".##. #..#",
    "~": ".#.# #.#.",
    "¨": "#..# ....",
}
ACCENTED = {
    "á": ("a", "´"), "à": ("a", "`"), "â": ("a", "^"), "ã": ("a", "~"), "é": ("e", "´"), "ê": ("e", "^"),
    "í": ("i", "´"), "ó": ("o", "´"), "ô": ("o", "^"), "õ": ("o", "~"), "ú": ("u", "´"), "ü": ("u", "¨"),
}
CEDILLA = ".#.. #..."


def rows(text):
    return text.split(" ")


def paint(px, x0, y0, art):
    for y, row in enumerate(art):
        for x, c in enumerate(row):
            if c == "#":
                px[x0 + x, y0 + y] = (255, 255, 255, 255)


def glyph(char):
    """devolve a lista de (linha inicial, desenho) de um caractere."""
    lower = char.lower()
    upper = char != lower
    if lower in ACCENTED:
        base, accent = ACCENTED[lower]
        art = rows(BIG[base.upper()]) if upper else rows(SMALL[base])
        top = BASE - len(art)
        mark = rows(ACCENTS[accent])
        if len(art[0]) == 3:
            mark = [line[1:] for line in mark]
        elif len(art[0]) == 5:
            mark = ["." + line for line in mark]
        return [(top, art), (top - 2, mark)]
    if lower == "ç":
        art = rows(BIG["C"]) if upper else rows(SMALL["c"])
        return [(BASE - len(art), art), (BASE, rows(CEDILLA))]
    art = rows(BIG[char]) if char in BIG else rows(SMALL[char])
    return [(BASE - len(art), art)]


LINES = [
    "ABCDEFGHIJKLM",
    "NOPQRSTUVWXYZ",
    "abcdefghijklm",
    "nopqrstuvwxyz",
    "ÁÀÂÃÉÊÍÓÔÕÚÜÇ",
    "áàâãéêíóôõúüç",
]


def main():
    img = Image.new("RGBA", (CELL_W * 13, CELL_H * len(LINES)), (0, 0, 0, 0))
    px = img.load()
    for row, line in enumerate(LINES):
        for col, char in enumerate(line):
            for top, art in glyph(char):
                paint(px, col * CELL_W, row * CELL_H + top, art)
    (ASSETS / "textures/font").mkdir(parents=True, exist_ok=True)
    (ASSETS / "font").mkdir(parents=True, exist_ok=True)
    img.save(ASSETS / "textures/font/smallcaps.png")
    definition = {"providers": [
        {"type": "bitmap", "file": "ucdmrpg:font/smallcaps.png", "ascent": BASE, "height": CELL_H, "chars": LINES},
        {"type": "reference", "id": "minecraft:default"},
    ]}
    (ASSETS / "font/smallcaps.json").write_text(json.dumps(definition, ensure_ascii=False, indent=2), encoding="utf-8")


if __name__ == "__main__":
    main()
