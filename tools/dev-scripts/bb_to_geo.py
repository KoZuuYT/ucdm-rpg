"""Converte um .bbmodel do GeckoLib (box UV) no .geo.json que o mod lê (1.17.14).

Faz o mesmo que o "Export Geo Model" do Blockbench: X espelhado (origin = -to.x, pivô -x, rotação -x/-y), só os
cubos com export ligado (os "dontTouch" de referência ficam de fora), ossos na hierarquia do outliner.

Uso: python tools/dev-scripts/bb_to_geo.py <entrada.bbmodel> <saida.geo.json> <identificador> [w h]

Cubos achatados (uma medida 0, como os planos do cacho de banana) saem com UV por face e só uma das duas faces
grandes: o GeckoLib desenha sem culling, então as duas juntas no mesmo plano brigariam (z-fighting).
"""
import json
import sys


def r(v):
    return round(float(v), 5)


def main():
    src, dst, ident = sys.argv[1], sys.argv[2], sys.argv[3]
    vb = [float(sys.argv[4]), float(sys.argv[5])] if len(sys.argv) > 5 else [3.0, 3.5]
    m = json.load(open(src, encoding="utf-8"))
    elements = {e["uuid"]: e for e in m["elements"]}
    groups = {g["uuid"]: g for g in m["groups"]}
    bones = []

    def cube(e):
        f, t = e["from"], e["to"]
        size = [r(t[i] - f[i]) for i in range(3)]
        c = {"origin": [r(-t[0]), r(f[1]), r(f[2])], "size": size, "uv": e.get("uv_offset", [0, 0])}
        flat = [i for i in range(3) if size[i] == 0]
        if e.get("box_uv") is False or not m["meta"].get("box_uv", True):
            # UV por face, como o "Export Geo Model" do Blockbench: up/down saem invertidos (uv no canto oposto, tamanho negativo)
            uvs = {}
            for face, fd in e["faces"].items():
                if fd.get("texture") is None:
                    continue
                u1, v1, u2, v2 = fd["uv"]
                uv, us = [r(u1), r(v1)], [r(u2 - u1), r(v2 - v1)]
                if face in ("up", "down"):
                    uv = [r(uv[0] + us[0]), r(uv[1] + us[1])]
                    us = [r(-us[0]), r(-us[1])]
                d = {"uv": uv, "uv_size": us}
                if fd.get("rotation"):
                    d["uv_rotation"] = fd["rotation"]
                uvs[face] = d
            c["uv"] = uvs
        elif flat:
            face = {0: "east", 1: "up", 2: "north"}[flat[0]]
            u1, v1, u2, v2 = e["faces"][face]["uv"]
            c["uv"] = {face: {"uv": [r(u1), r(v1)], "uv_size": [r(u2 - u1), r(v2 - v1)]}}
        if e.get("inflate"):
            c["inflate"] = r(e["inflate"])
        rot = e.get("rotation") or [0, 0, 0]
        if any(rot):
            o = e.get("origin", [0, 0, 0])
            c["pivot"] = [r(-o[0]), r(o[1]), r(o[2])]
            c["rotation"] = [r(-rot[0]), r(-rot[1]), r(rot[2])]
        if e.get("mirror_uv"):
            c["mirror"] = True
        return c

    def walk(node, parent):
        g = groups[node["uuid"]]
        o = g.get("origin", [0, 0, 0])
        bone = {"name": g["name"]}
        if parent:
            bone["parent"] = parent
        bone["pivot"] = [r(-o[0]), r(o[1]), r(o[2])]
        rot = g.get("rotation") or [0, 0, 0]
        if any(rot):
            bone["rotation"] = [r(-rot[0]), r(-rot[1]), r(rot[2])]
        cubes = [cube(elements[c]) for c in node["children"] if isinstance(c, str) and elements[c].get("export", True)]
        cubes = [c for c in cubes if c["uv"] != {}]
        if cubes:
            bone["cubes"] = cubes
        bones.append(bone)
        for c in node["children"]:
            if isinstance(c, dict):
                walk(c, g["name"])

    for node in m["outliner"]:
        if isinstance(node, dict):
            walk(node, None)

    res = m["resolution"]
    out = {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry." + ident, "texture_width": res["width"], "texture_height": res["height"],
                        "visible_bounds_width": vb[0], "visible_bounds_height": vb[1], "visible_bounds_offset": [0, 1.25, 0]},
        "bones": bones}]}
    with open(dst, "w", encoding="utf-8", newline="\n") as fh:
        json.dump(out, fh, indent="\t")
        fh.write("\n")
    print("ok", len(bones), "ossos")


if __name__ == "__main__":
    main()
