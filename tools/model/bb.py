"""Ponte com o Blockbench aberto (MCP em localhost:3000).

  bb.py shots OUT.png [--zoom 0.105] [--target 0,62,0]   quatro vistas em uma imagem
  bb.py close OUT.png "px,py,pz:tx,ty,tz:zoom" ...       recortes aproximados
  bb.py diff ARQUIVO.bbmodel                             o projeto aberto tem ajuste manual? (rode antes de substituir)
  bb.py export PASTA NOME                                grava NOME.bbmodel e as texturas
"""
import base64
import io
import json
import os
import sys

from PIL import Image, ImageDraw

import bbmcp


def ev(code):
    return bbmcp.tool("risky_eval", {"code": code})["content"][0]["text"]


def project():
    data = json.loads(ev("Codecs.project.compile()"))
    return json.loads(data) if isinstance(data, str) else data


def capture(shots, out, labels=()):
    try:
        bbmcp.tool("create_offscreen_view", {"id": "ref", "width": 700, "height": 800, "antialias": True})
    except Exception:
        pass  # a vista já existe
    sheet = Image.new("RGB", (700 * len(shots), 800), (200, 206, 212))
    for i, (pos, target, zoom) in enumerate(shots):
        bbmcp.tool("set_camera_angle", {"view": "ref", "position": pos, "target": target, "projection": "orthographic", "zoom": zoom})
        for c in bbmcp.tool("capture_screenshot", {"view": "ref"})["content"]:
            if c["type"] == "image":
                im = Image.open(io.BytesIO(base64.b64decode(c["data"]))).convert("RGBA")
                sheet.paste(im, (i * 700, 0), im)
        if labels:
            ImageDraw.Draw(sheet).text((i * 700 + 10, 10), labels[i], fill=(0, 0, 0))
    sheet.save(out)
    print(out)


def geometry(data):
    out = []
    for e in data["elements"]:
        if e.get("type") == "mesh":
            out.append((e["name"], sorted(tuple(round(c, 2) for c in v) for v in e["vertices"].values()), e.get("origin")))
        else:
            out.append((e["name"], [round(c, 2) for c in e["from"] + e["to"]], e.get("rotation")))
    return set(map(str, out))


def main():
    cmd, args = sys.argv[1], sys.argv[2:]
    opt = {args[i][2:]: args[i + 1] for i in range(len(args) - 1) if args[i].startswith("--")}
    if cmd == "shots":
        t = [float(v) for v in opt.get("target", "0,62,0").split(",")]
        zoom = float(opt.get("zoom", 0.105))
        dirs = ((0, -1, -300), (300, -1, 0), (0, -1, 300), (170, 68, -250))
        capture([([t[0] + d[0], t[1] + d[1], t[2] + d[2]], t, zoom) for d in dirs], args[0], ("frente", "lado", "costas", "3/4"))
    elif cmd == "close":
        shots = []
        for item in args[1:]:
            pos, target, zoom = item.split(":")
            shots.append(([float(v) for v in pos.split(",")], [float(v) for v in target.split(",")], float(zoom)))
        capture(shots, args[0])
    elif cmd == "diff":
        live, disk = project(), json.load(open(args[0], encoding="utf-8"))
        a, b = geometry(live), geometry(disk)
        same_tex = [t["source"] for t in live["textures"]] == [t["source"] for t in disk["textures"]]
        print(f"elementos só no aberto {len(a - b)}, só no arquivo {len(b - a)}, texturas {'iguais' if same_tex else 'DIFERENTES'}")
    elif cmd == "export":
        folder, name = args[0], args[1]
        text = json.loads(ev("Codecs.project.compile()"))
        text = text if isinstance(text, str) else json.dumps(text)
        open(os.path.join(folder, name + ".bbmodel"), "w", encoding="utf-8", newline="\n").write(text)
        for t in json.loads(text)["textures"]:
            open(os.path.join(folder, t["name"]), "wb").write(base64.b64decode(t["source"].split(",", 1)[1]))
            frame = t.get("uv_height"), t.get("uv_width")
            if t.get("height") and frame[0] and t["height"] > frame[0] * t.get("width", 0) / frame[1]:
                meta = {"animation": {"frametime": t.get("frame_time", 2), "width": t["width"],
                                      "height": int(frame[0] * t["width"] / frame[1])}}
                json.dump(meta, open(os.path.join(folder, t["name"] + ".mcmeta"), "w"))
        print(f"exportado {name}.bbmodel e {len(json.loads(text)['textures'])} textura(s) em {folder}")
    else:
        print(__doc__)


if __name__ == "__main__":
    main()
