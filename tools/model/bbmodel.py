"""Lê um .bbmodel (blocos e meshes, grupos com rotação) e desenha vistas ortográficas sem abrir o Blockbench.

  bbmodel.py MODELO.bbmodel --out vistas.png [--scale 6] [--neutral] [--skip sword,fx_]
"""
import argparse
import base64
import io
import json
import math

import numpy as np
from PIL import Image

VIEWS = {"front": ((0, 0, 1), (-1, 0, 0)), "back": ((0, 0, -1), (1, 0, 0)), "side": ((-1, 0, 0), (0, 0, -1)),
         "side2": ((1, 0, 0), (0, 0, 1)), "q34": ((0.5, -0.28, 0.82), (-0.854, 0, 0.52))}
# cantos do cubo (bits x, y, z) de cada face, na ordem (u0v0, u1v0, u1v1, u0v1) da UV por face
CORNERS = {"north": (6, 2, 0, 4), "south": (3, 7, 5, 1), "east": (7, 6, 4, 5), "west": (2, 3, 1, 0),
           "up": (2, 6, 7, 3), "down": (1, 5, 4, 0)}


def rot_mat(r):
    """ordem do Blockbench: Rz * Ry * Rx."""
    x, y, z = (math.radians(a) for a in r)
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    return (np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
            @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]))


def newell(pts):
    n = np.zeros(3)
    for a, b in zip(pts, pts[1:] + pts[:1]):
        n += ((a[1] - b[1]) * (a[2] + b[2]), (a[2] - b[2]) * (a[0] + b[0]), (a[0] - b[0]) * (a[1] + b[1]))
    ln = np.linalg.norm(n)
    return n / ln if ln > 1e-9 else np.array((0.0, 1.0, 0.0))


def _sort_loop(pts):
    """ordem dos vértices de uma face de mesh ao redor do centro (evita quadrilátero em gravata)."""
    centre = sum(pts) / len(pts)
    axis = int(np.argmin(np.ptp(np.array(pts), axis=0)))
    n = np.cross(pts[1] - pts[0], pts[2] - pts[0])
    if np.linalg.norm(n) < 1e-9:
        n = np.eye(3)[axis]
    n = n / np.linalg.norm(n)
    u = pts[0] - centre
    u /= np.linalg.norm(u) + 1e-12
    w = np.cross(n, u)
    return sorted(range(len(pts)), key=lambda i: math.atan2((pts[i] - centre) @ w, (pts[i] - centre) @ u))


class Model:
    """parts: [{kind, name, bone, verts (mundo), faces: [{idx, n, uv (px), tex, double}], meta, mat}]"""

    def __init__(self, path, neutral=False, skip=()):
        data = json.load(open(path, encoding="utf-8"))
        self.textures = []
        sizes = []
        res = data.get("resolution", {"width": 16, "height": 16})
        for t in data.get("textures", []):
            img = np.asarray(Image.open(io.BytesIO(base64.b64decode(t["source"].split(",", 1)[1]))).convert("RGBA"))
            self.textures.append(img)
            # pixels de textura por unidade de UV
            sizes.append((img.shape[1] / (t.get("uv_width") or res["width"]),
                          (img.shape[1] / (t.get("uv_width") or res["width"]))))
        self._tex_id = {t.get("uuid"): i for i, t in enumerate(data.get("textures", []))}
        self._scale = sizes
        groups = {g["uuid"]: g for g in data.get("groups", [])}
        elements = {e["uuid"]: e for e in data["elements"]}
        self.parts, self.bones = [], {}

        def walk(node, chain, bone, parent):
            if isinstance(node, str):
                e = elements.get(node)
                if e and e.get("visibility", True) is not False and not bone.startswith(tuple(skip) or ("\0",)):
                    self._add(e, chain, bone)
                return
            g = {**groups.get(node.get("uuid"), {}), **{k: v for k, v in node.items() if k != "children"}}
            name = g.get("name", "?")
            rot = (0, 0, 0) if neutral else g.get("rotation", (0, 0, 0))
            self.bones[name] = parent
            step = (rot_mat(rot), np.array(g.get("origin", (0, 0, 0)), float))
            for child in node.get("children", []):
                walk(child, [step] + chain, name, name)

        for node in data.get("outliner", []):
            walk(node, [], "", None)

    def _add(self, e, chain, bone):
        def world(p):
            for r, o in chain:
                p = r @ (p - o) + o
            return p

        kind = e.get("type", "cube")
        part = {"name": e.get("name", "?"), "bone": bone, "faces": [], "meta": {}, "mat": "", "verts": []}
        if kind == "cube":
            inflate = e.get("inflate", 0)
            lo, hi = np.array(e["from"], float) - inflate, np.array(e["to"], float) + inflate
            o = np.array(e.get("origin", (0, 0, 0)), float)
            r = rot_mat(e.get("rotation", (0, 0, 0)))
            corners = [np.where([(i >> 2) & 1, (i >> 1) & 1, i & 1], hi, lo) for i in range(8)]
            part["kind"] = "cube"
            part["verts"] = [world(r @ (c - o) + o) for c in corners]
            for side, idx in CORNERS.items():
                f = e["faces"].get(side)
                if not f or f.get("texture") is None:
                    continue
                u0, v0, u1, v1 = f["uv"]
                uv = [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]
                k = int(f.get("rotation", 0) // 90) % 4
                uv = uv[-k:] + uv[:-k] if k else uv
                pts = [part["verts"][i] for i in idx]
                self._face(part, list(idx), -newell(pts), uv, f["texture"])
        elif kind == "mesh":
            o = np.array(e.get("origin", (0, 0, 0)), float)
            r = rot_mat(e.get("rotation", (0, 0, 0)))
            keys = list(e["vertices"])
            part["kind"] = "mesh"
            part["verts"] = [world(r @ np.array(e["vertices"][k], float) + o) for k in keys]
            for f in e["faces"].values():
                names = f["vertices"]
                if len(names) < 3 or f.get("texture") is None:
                    continue
                idx = [keys.index(k) for k in names]
                if len(idx) == 4:
                    order = _sort_loop([part["verts"][i] for i in idx])
                    idx, names = [idx[i] for i in order], [names[i] for i in order]
                pts = [part["verts"][i] for i in idx]
                self._face(part, idx, newell(pts), [f["uv"][k] for k in names], f["texture"])
        else:
            return
        # superfície aberta (plano, recorte) = visível dos dois lados
        edges = {}
        for face in part["faces"]:
            for a, b in zip(face["idx"], face["idx"][1:] + face["idx"][:1]):
                edges[frozenset((a, b))] = edges.get(frozenset((a, b)), 0) + 1
        if part["kind"] == "mesh" and any(n == 1 for n in edges.values()):
            for face in part["faces"]:
                face["double"] = True
        self.parts.append(part)

    def _face(self, part, idx, n, uv, texture):
        tex = texture if isinstance(texture, int) else self._tex_id.get(texture, 0)
        sx, sy = self._scale[tex]
        part["faces"].append({"idx": idx, "n": n, "uv": [(u * sx, v * sy) for u, v in uv], "tex": tex, "double": False})

    def world(self, name, pose=None):
        return np.eye(3), np.zeros(3)  # os vértices já estão no mundo

    def bounds(self):
        v = np.array([p for part in self.parts for p in part["verts"]])
        return v.min(axis=0), v.max(axis=0)


def render(model, view, scale, window, light_it=True):
    """window = (u0, u1, v0, v1) em unidades. Devolve RGBA."""
    d, right = (np.array(a, float) / np.linalg.norm(a) for a in VIEWS[view])
    up = np.cross(right, d)
    u0, u1, v0, v1 = window
    W, H = int(round((u1 - u0) * scale)), int(round((v1 - v0) * scale))
    depth = np.full((H, W), 1e9)
    out = np.zeros((H, W, 4), np.uint8)
    light = np.array((0.35, 0.8, -0.5)) / np.linalg.norm((0.35, 0.8, -0.5))
    for part in model.parts:
        for face in part["faces"]:
            if not face["double"] and face["n"] @ d > -1e-6:
                continue
            tex = model.textures[face["tex"]]
            shade = 0.86 + 0.16 * float(face["n"] @ light) if light_it else 1.0
            pts = [part["verts"][i] for i in face["idx"]]
            for k in range(1, len(pts) - 1):
                tri = (pts[0], pts[k], pts[k + 1])
                uvs = np.array((face["uv"][0], face["uv"][k], face["uv"][k + 1]), float)
                sx = np.array([(p @ right - u0) * scale for p in tri])
                sy = np.array([(v1 - p @ up) * scale for p in tri])
                sz = np.array([p @ d for p in tri])
                det = (sx[1] - sx[0]) * (sy[2] - sy[0]) - (sx[2] - sx[0]) * (sy[1] - sy[0])
                x0, x1 = max(0, int(sx.min())), min(W, int(sx.max()) + 2)
                y0, y1 = max(0, int(sy.min())), min(H, int(sy.max()) + 2)
                if abs(det) < 1e-9 or x0 >= x1 or y0 >= y1:
                    continue
                gx, gy = np.meshgrid(np.arange(x0, x1) + 0.5 - sx[0], np.arange(y0, y1) + 0.5 - sy[0])
                b = (gx * (sy[2] - sy[0]) - gy * (sx[2] - sx[0])) / det
                c = (gy * (sx[1] - sx[0]) - gx * (sy[1] - sy[0])) / det
                a = 1 - b - c
                inside = (a >= -1e-6) & (b >= -1e-6) & (c >= -1e-6)
                if not inside.any():
                    continue
                z = a * sz[0] + b * sz[1] + c * sz[2]
                uv = a[..., None] * uvs[0] + b[..., None] * uvs[1] + c[..., None] * uvs[2]
                tx = np.clip((uv[..., 0] - 1e-4).astype(int), 0, tex.shape[1] - 1)
                ty = np.clip((uv[..., 1] - 1e-4).astype(int), 0, tex.shape[0] - 1)
                col = tex[ty, tx]
                win = inside & (z < depth[y0:y1, x0:x1]) & (col[..., 3] > 100)
                if not win.any():
                    continue
                depth[y0:y1, x0:x1][win] = z[win]
                px = col[win].astype(float)
                px[:, :3] = np.clip(px[:, :3] * shade, 0, 255)
                out[y0:y1, x0:x1][win] = px.astype(np.uint8)
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("model")
    ap.add_argument("--out", required=True)
    ap.add_argument("--scale", type=float, default=6)
    ap.add_argument("--neutral", action="store_true")
    ap.add_argument("--skip", default="")
    a = ap.parse_args()
    m = Model(a.model, a.neutral, [s for s in a.skip.split(",") if s])
    lo, hi = m.bounds()
    shots = []
    for view in ("front", "q34", "side", "back"):
        d, right = (np.array(x, float) / np.linalg.norm(x) for x in VIEWS[view])
        up = np.cross(right, d)
        box = np.array([np.where([i & 4, i & 2, i & 1], hi, lo) for i in range(8)])
        us, vs = box @ right, box @ up
        rgba = Image.fromarray(render(m, view, a.scale, (us.min(), us.max(), vs.min(), vs.max())), "RGBA")
        bg = Image.new("RGB", rgba.size, (200, 206, 212))
        bg.paste(rgba, (0, 0), rgba)
        shots.append(bg)
    sheet = Image.new("RGB", (sum(s.width for s in shots), max(s.height for s in shots)), (200, 206, 212))
    x = 0
    for s in shots:
        sheet.paste(s, (x, sheet.height - s.height))
        x += s.width
    sheet.save(a.out)
    print(a.out, sheet.size, "peças", len(m.parts))


if __name__ == "__main__":
    main()
