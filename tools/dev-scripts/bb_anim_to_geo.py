"""Converte as animações de um .bbmodel no .animation.json do GeckoLib, como o "Export Animations" do Blockbench:
rotação com X e Y invertidos, posição com X invertido (o mesmo espelho de X do bb_to_geo.py), keyframes catmullrom.

Uso: python tools/dev-scripts/bb_anim_to_geo.py <entrada.bbmodel> <saida.animation.json>
"""
import json
import sys


def num(v):
    v = round(float(v), 4)
    return int(v) if v == int(v) else v


def main():
    src, dst = sys.argv[1], sys.argv[2]
    m = json.load(open(src, encoding="utf-8"))
    out = {"format_version": "1.8.0", "animations": {}, "geckolib_format_version": 2}
    for a in m.get("animations", []):
        anim = {}
        if a["loop"] == "loop":
            anim["loop"] = True
        elif a["loop"] == "hold":
            anim["loop"] = "hold_on_last_frame"
        anim["animation_length"] = num(a["length"])
        bones = {}
        for an in a["animators"].values():
            if an.get("type", "bone") != "bone" or not an["keyframes"]:
                continue
            chans = {}
            for k in sorted(an["keyframes"], key=lambda k: k["time"]):
                d = k["data_points"][0]
                x, y, z = (float(d[c]) for c in "xyz")
                if k["channel"] == "rotation":
                    x, y = -x, -y
                elif k["channel"] == "position":
                    x = -x
                frame = {"post": {"vector": [num(x), num(y), num(z)]}, "lerp_mode": k.get("interpolation", "linear")}
                if frame["lerp_mode"] == "linear":
                    frame = {"vector": [num(x), num(y), num(z)]}
                chans.setdefault(k["channel"], {})[str(num(k["time"])) if "." in str(num(k["time"])) else str(num(k["time"])) + ".0"] = frame
            bones[an["name"]] = chans
        anim["bones"] = bones
        out["animations"][a["name"]] = anim
    with open(dst, "w", encoding="utf-8", newline="\n") as fh:
        json.dump(out, fh, indent="\t")
        fh.write("\n")
    print("ok", list(out["animations"]))


if __name__ == "__main__":
    main()
