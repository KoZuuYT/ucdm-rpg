"""Ajudantes para escrever os JSON do mod (indentação de 2, UTF-8 sem BOM)."""
import json, os
from modinfo import MOD, RESOURCES

ROOT = RESOURCES  # init(outra_pasta) troca


def init(root):
    global ROOT
    ROOT = root


def write(rel, data):
    p = os.path.join(ROOT, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write("\n")


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8-sig") as f:
        return json.load(f)


def lang(entries_en, entries_pt):
    for name, entries in (("en_us", entries_en), ("pt_br", entries_pt)):
        rel = f"assets/{MOD}/lang/{name}.json"
        data = read(rel)
        data.update(entries)
        write(rel, data)


def tag_add(rel, values):
    p = os.path.join(ROOT, rel)
    data = read(rel) if os.path.exists(p) else {"replace": False, "values": []}
    for v in values:
        if v not in data["values"]:
            data["values"].append(v)
    write(rel, data)


def sounds_add(entries):
    rel = f"assets/{MOD}/sounds.json"
    data = read(rel)
    data.update(entries)
    write(rel, data)


def simple_drop(block):
    write(f"data/{MOD}/loot_table/blocks/{block}.json", {
        "type": "minecraft:block",
        "pools": [{"rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{block}"}],
                   "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


def item_generated(name, texture=None):
    write(f"assets/{MOD}/models/item/{name}.json",
          {"parent": "minecraft:item/generated", "textures": {"layer0": texture or f"{MOD}:item/{name}"}})
