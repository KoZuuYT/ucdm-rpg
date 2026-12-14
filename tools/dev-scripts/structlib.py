"""Monta estruturas .nbt (formato de structure block) a partir de um dicionário {(x,y,z): bloco}."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from modinfo import MOD
import nbt

DATA_VERSION = 3955  # 1.21.1


def parse(block):
    """'minecraft:stone_stairs[facing=north,half=top]' -> (nome, {props})"""
    if "[" in block:
        name, rest = block.split("[", 1)
        props = dict(p.split("=") for p in rest.rstrip("]").split(","))
        return name, props
    return block, {}


class Structure:
    def __init__(self):
        self.blocks = {}
        self.nbt = {}  # dados de block entity por posição

    def set(self, pos, block, data=None):
        self.blocks[tuple(pos)] = block
        if data is not None:
            self.nbt[tuple(pos)] = data
        elif tuple(pos) in self.nbt:
            del self.nbt[tuple(pos)]

    def get(self, pos):
        return self.blocks.get(tuple(pos))

    def save(self, path):
        xs = [p[0] for p in self.blocks]; ys = [p[1] for p in self.blocks]; zs = [p[2] for p in self.blocks]
        mn = (min(xs), min(ys), min(zs))
        size = (max(xs) - mn[0] + 1, max(ys) - mn[1] + 1, max(zs) - mn[2] + 1)
        palette, index = [], {}
        blocks = []
        for pos in sorted(self.blocks, key=lambda p: (p[1], p[2], p[0])):
            b = self.blocks[pos]
            if b not in index:
                name, props = parse(b)
                entry = {"Name": (nbt.STRING, name)}
                if props:
                    entry["Properties"] = (nbt.COMPOUND, {k: (nbt.STRING, v) for k, v in props.items()})
                index[b] = len(palette)
                palette.append(entry)
            rel = [pos[0] - mn[0], pos[1] - mn[1], pos[2] - mn[2]]
            e = {"pos": (nbt.LIST, (nbt.INT, rel)), "state": (nbt.INT, index[b])}
            if pos in self.nbt:
                e["nbt"] = (nbt.COMPOUND, self.nbt[pos])
            blocks.append(e)
        root = {
            "size": (nbt.LIST, (nbt.INT, list(size))),
            "entities": (nbt.LIST, (nbt.COMPOUND, [])),
            "blocks": (nbt.LIST, (nbt.COMPOUND, blocks)),
            "palette": (nbt.LIST, (nbt.COMPOUND, palette)),
            "DataVersion": (nbt.INT, DATA_VERSION),
        }
        os.makedirs(os.path.dirname(path), exist_ok=True)
        nbt.save(path, root)
        return size


def chest_nbt(loot_table, seed=0):
    d = {"LootTable": (nbt.STRING, loot_table)}
    if seed:
        d["LootTableSeed"] = (nbt.LONG, seed)
    return d


def jigsaw_files(J, name, biomes, spacing, separation, salt, step="surface_structures", start_height=0,
                 heightmap="WORLD_SURFACE_WG", adaptation="beard_thin", extra=None):
    """Escreve structure + structure_set + template_pool para uma estrutura de uma peça só."""
    s = {
        "type": "minecraft:jigsaw",
        "biomes": biomes,
        "step": step,
        "spawn_overrides": {},
        "terrain_adaptation": adaptation,
        "start_pool": f"{MOD}:{name}/start",
        "size": 1,
        "start_height": {"absolute": start_height},
        "max_distance_from_center": 80,
        "use_expansion_hack": False,
    }
    if heightmap:
        s["project_start_to_heightmap"] = heightmap
    if extra:
        s.update(extra)
    J.write(f"data/{MOD}/worldgen/structure/{name}.json", s)
    J.write(f"data/{MOD}/worldgen/structure_set/{name}.json", {
        "structures": [{"structure": f"{MOD}:{name}", "weight": 1}],
        "placement": {"type": "minecraft:random_spread", "spacing": spacing, "separation": separation, "salt": salt}})
    J.write(f"data/{MOD}/worldgen/template_pool/{name}/start.json", {
        "fallback": "minecraft:empty",
        "elements": [{"weight": 1, "element": {"element_type": "minecraft:single_pool_element", "location": f"{MOD}:{name}",
                                               "projection": "rigid", "processors": "minecraft:empty"}}]})
