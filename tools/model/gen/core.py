"""Pintor, atlas, .bbmodel offline e envio ao Blockbench, para qualquer modelo feito com geom.py.

paint(model, ramps, shade, ...)  -> (atlas, glow); shade(texel, caixa_do_elemento) devolve (rampa, luz 0..7)
write_bbmodel(path, ...)         -> arquivo que compare.py/qa.py leem sem abrir o Blockbench
push(projeto, ...)               -> substitui o conteúdo da aba aberta com esse nome (e só dela)

Planos recortados: meta cut=("xy"|"zy", [polígono em unidades]). Densidade: 1 texel por unidade.
"""
import base64
import io
import json
import math
import os
import sys
import uuid
from collections import Counter

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from materials import grade  # noqa: E402
from solids import Grid  # noqa: E402

from geom import V  # noqa: E402

KEY = V(0.45, 0.72, -0.52)
KEY /= np.linalg.norm(KEY)


class Texel:
    __slots__ = ("p", "n", "part", "i", "j", "w", "h", "edges", "ao", "lock", "cut_dist")


def noise(x, y, z, seed):
    ix, iy, iz = math.floor(x), math.floor(y), math.floor(z)
    f = [a - b for a, b in ((x, ix), (y, iy), (z, iz))]
    f = [a * a * (3 - 2 * a) for a in f]
    total = 0.0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                h = ((ix + dx) * 374761393 + (iy + dy) * 668265263 + (iz + dz) * 1442695041 + seed * 69069) & 0xFFFFFFFF
                h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
                w = (f[0] if dx else 1 - f[0]) * (f[1] if dy else 1 - f[1]) * (f[2] if dz else 1 - f[2])
                total += w * (((h ^ (h >> 16)) & 0xFFFF) / 65535.0)
    return total


def inside(poly, x, y):
    hit = False
    for (x0, y0), (x1, y1) in zip(poly, poly[1:] + poly[:1]):
        if (y0 > y) != (y1 > y) and x < x0 + (y - y0) * (x1 - x0) / (y1 - y0):
            hit = not hit
    return hit


def seg_dist(px, py, a, b):
    dx, dy = b[0] - a[0], b[1] - a[1]
    t = max(0.0, min(1.0, ((px - a[0]) * dx + (py - a[1]) * dy) / (dx * dx + dy * dy + 1e-9)))
    return math.hypot(px - a[0] - dx * t, py - a[1] - dy * t)


def poly_dist(px, py, pts):
    return min(seg_dist(px, py, a, b) for a, b in zip(pts, pts[1:] + pts[:1]))


def ambient_occlusion(model, texels):
    grid = Grid(model.parts)
    pos = np.array([t.p for t in texels])
    nor = np.array([t.n for t in texels])
    k = 40
    golden = math.pi * (3 - math.sqrt(5))
    dirs = np.array([(math.cos(golden * i) * math.sqrt(1 - z * z), math.sin(golden * i) * math.sqrt(1 - z * z), z)
                     for i, z in enumerate(np.linspace(0.98, -0.98, k * 2))])
    order = np.argsort(-(nor @ dirs.T), axis=1)[:, :k]
    rays = dirs[order]
    occ = np.zeros(rays.shape[:2])
    for dist, weight in ((0.6, 1.0), (1.3, 0.85), (2.4, 0.66), (4.2, 0.46), (7.0, 0.28)):
        occ = np.maximum(occ, grid.filled(pos[:, None, :] + nor[:, None, :] * 0.25 + rays * dist) * weight)
    for t, value in zip(texels, occ.mean(axis=1)):
        t.ao = float(value)


def lit(t, box, base, soft=False, ao=4.0):
    """luz comum a todo material: chave, degradê do elemento, AO e quina de dois pixels."""
    lo, hi = box
    rel = (t.p - lo) / np.maximum(hi - lo, 1.0)
    v = base + float(t.n @ KEY) * (0.8 if soft else 1.25) + (rel[1] - 0.5) * (1.0 if soft else 1.5)
    v -= min(1.0, t.ao * 1.25) ** 0.9 * ao
    for dist, kind in t.edges:
        gain = {"top": (1.8, 0.65), "side": (0.75, 0.2), "bottom": (-1.5, -0.6)}[kind]
        if dist < 2.0:
            v += gain[int(dist >= 1.0)] * (0.6 if soft else 1.0)
    return v


def _basis(n):
    up = V(0, 1, 0) if abs(n[1]) < 0.92 else V(0, 0, -1)
    v = -(up - n * (up @ n))
    v /= np.linalg.norm(v)
    u = np.cross(n, v)
    return u / np.linalg.norm(u), v


def _despeckle(values, locked):
    h, w = len(values), len(values[0])
    out = [row[:] for row in values]
    for y in range(h):
        for x in range(w):
            v = values[y][x]
            if v is None or locked[y][x]:
                continue
            around = [values[j][i] for j in range(max(0, y - 1), min(h, y + 2)) for i in range(max(0, x - 1), min(w, x + 2))
                      if (i, j) != (x, y) and values[j][i] is not None]
            if len(around) >= 5 and v not in around:
                out[y][x] = Counter(around).most_common(1)[0][0]
    return out


def _element(part):
    return (part["bone"], part["name"].rstrip("_0123456789"))


def paint(model, ramps, shade, glow=(), violet=0.2, atlas_w=256):
    colours = {k: grade(v, violet) for k, v in ramps.items()}
    boxes = {}
    for part in model.parts:
        verts = np.array(part["verts"])
        part["mid"] = verts.mean(axis=0)
        edges = {}
        for face in part["faces"]:
            for a, b in zip(face["idx"], face["idx"][1:] + face["idx"][:1]):
                edges.setdefault(frozenset((a, b)), []).append(face["n"])
        part["hard"] = {e for e, ns in edges.items() if len(ns) < 2 or min(ns[0] @ x for x in ns[1:]) < 0.83}
        lo, hi = verts.min(axis=0), verts.max(axis=0)
        key = _element(part)
        if key in boxes:
            lo, hi = np.minimum(lo, boxes[key][0]), np.maximum(hi, boxes[key][1])
        boxes[key] = (lo, hi)

    jobs, texels = [], []
    for part in model.parts:
        cut = part["meta"].get("cut")
        mask = part["meta"].get("mask")  # recorte próprio da peça (pontas serrilhadas)
        for face in part["faces"]:
            pts = [part["verts"][i] for i in face["idx"]]
            if part["kind"] == "cube":
                u, v = pts[1] - pts[0], pts[3] - pts[0]
                u, v = u / np.linalg.norm(u), v / np.linalg.norm(v)
            else:
                u, v = _basis(face["n"])
            us, vs = [p @ u for p in pts], [p @ v for p in pts]
            u0, v0 = min(us), min(vs)
            w = max(1, int(math.ceil(max(us) - u0 - 0.3)))
            h = max(1, int(math.ceil(max(vs) - v0 - 0.3)))
            poly = [(a - u0, b - v0) for a, b in zip(us, vs)]
            origin = pts[0] - u * poly[0][0] - v * poly[0][1]
            cy = sum(q[1] for q in poly) / len(poly)
            hard = []
            for k, (a, b) in enumerate(zip(face["idx"], face["idx"][1:] + face["idx"][:1])):
                if frozenset((a, b)) in part["hard"]:
                    pa, pb = poly[k], poly[(k + 1) % len(poly)]
                    flat = abs(pb[0] - pa[0]) > abs(pb[1] - pa[1])
                    hard.append((pa, pb, ("top" if (pa[1] + pb[1]) / 2 < cy else "bottom") if flat else "side"))
            grid = [[None] * w for _ in range(h)]
            for j in range(h):
                for i in range(w):
                    p = origin + u * (i + 0.5) + v * (j + 0.5)
                    t = Texel()
                    if mask and not mask(p):
                        continue
                    if cut:
                        a, b = (p[0], p[1]) if cut[0] == "xy" else (p[2], p[1])
                        if not inside(cut[1], a, b):
                            continue
                        t.cut_dist = poly_dist(a, b, cut[1])
                    t.p, t.n, t.part, t.i, t.j, t.w, t.h, t.lock = p, face["n"], part, i, j, w, h, False
                    nearest = {}
                    for pa, pb, kind in hard:
                        nearest[kind] = min(seg_dist(i + 0.5, j + 0.5, pa, pb), nearest.get(kind, 9.0))
                    t.edges = [(d, kind) for kind, d in nearest.items()]
                    grid[j][i] = t
                    texels.append(t)
            jobs.append((part, face, poly, w, h, grid))

    ambient_occlusion(model, texels)

    tiles = []
    for part, face, poly, w, h, grid in jobs:
        box = boxes[_element(part)]
        values = [[None] * w for _ in range(h)]
        for j in range(h):
            for i in range(w):
                if grid[j][i] is not None:
                    ramp, value = shade(grid[j][i], box)
                    values[j][i] = (ramp, int(max(1, min(7, round(value)))))  # piso 1: nada de preto chapado
        values = _despeckle(values, [[t is not None and t.lock for t in row] for row in grid])
        arr, emit = np.zeros((h, w, 4), np.uint8), np.zeros((h, w, 4), np.uint8)
        for j in range(h):
            for i in range(w):
                if values[j][i] is not None:
                    ramp, tone = values[j][i]
                    arr[j, i] = (*colours[ramp][tone].astype(np.uint8), 255)
                    if ramp in glow:
                        emit[j, i] = arr[j, i]
        tiles.append((face, arr, emit, poly))

    tiles.sort(key=lambda t: (-t[1].shape[0], -t[1].shape[1]))
    atlas = np.zeros((4096, atlas_w, 4), np.uint8)
    mask = np.zeros_like(atlas)
    x = y = shelf = 0
    seen = {}
    for face, arr, emit, poly in tiles:
        h, w = arr.shape[:2]
        key = (arr.shape, arr.tobytes(), emit.tobytes())
        if key not in seen:
            if x + w + 2 > atlas_w:
                x, y, shelf = 0, y + shelf, 0
            border = ((1, 1), (1, 1), (0, 0))  # 1 texel repetido contra vazamento
            atlas[y:y + h + 2, x:x + w + 2] = np.pad(arr, border, mode="edge")
            mask[y:y + h + 2, x:x + w + 2] = np.pad(emit, border, mode="edge")
            seen[key] = (x + 1, y + 1)
            x += w + 2
            shelf = max(shelf, h + 2)
        ox, oy = seen[key]
        face["uv"] = [(ox + a, oy + b) for a, b in poly]
    height = 64
    while height < y + shelf:
        height *= 2
    return atlas[:height], mask[:height]


def data_url(arr):
    buf = io.BytesIO()
    Image.fromarray(arr, "RGBA").save(buf, "PNG")
    return "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()


def _spec(model):
    def r3(v):
        return [round(float(a), 3) for a in v]

    bones = [{"name": n, "parent": model.bones[n]["parent"], "origin": r3(model.bones[n]["origin"]),
              "rotation": model.bones[n]["rotation"]} for n in model.order]
    cubes, meshes = [], []
    for p in model.parts:
        if p["kind"] == "cube":
            faces = {f["face"]: r3([f["uv"][0][0], f["uv"][0][1], f["uv"][2][0], f["uv"][2][1]]) for f in p["faces"]}
            cubes.append({"bone": p["bone"], "name": p["name"], "from": r3(p["from"]), "to": r3(p["to"]),
                          "origin": r3(p["origin"]), "rotation": p["rotation"], "faces": faces})
        else:
            br, bt = model.world(p["bone"])
            local = [br.T @ (v - bt) for v in p["verts"]]
            origin = sum(local) / len(local)
            meshes.append({"bone": p["bone"], "name": p["name"], "origin": r3(origin), "verts": [r3(v - origin) for v in local],
                           "faces": [{"idx": f["idx"], "uv": [r3(q) for q in f["uv"]]} for f in p["faces"]]})
    return bones, cubes, meshes


def write_bbmodel(path, model, atlas, texture_name, name):
    bones, cubes, meshes = _spec(model)
    elements, by_bone = [], {}
    for c in cubes:
        uid = str(uuid.uuid4())
        faces = {s: ({"uv": c["faces"][s], "texture": 0} if s in c["faces"] else {"uv": [0, 0, 0, 0], "texture": None})
                 for s in ("north", "south", "east", "west", "up", "down")}
        elements.append({"uuid": uid, "type": "cube", "name": c["name"], "from": c["from"], "to": c["to"],
                         "origin": c["origin"], "rotation": c["rotation"], "box_uv": False, "faces": faces})
        by_bone.setdefault(c["bone"], []).append(uid)
    for m in meshes:
        uid = str(uuid.uuid4())
        keys = [f"v{i:03d}" for i in range(len(m["verts"]))]
        faces = {f"f{k:03d}": {"vertices": [keys[i] for i in f["idx"]], "texture": 0,
                               "uv": {keys[i]: uv for i, uv in zip(f["idx"], f["uv"])}} for k, f in enumerate(m["faces"])}
        elements.append({"uuid": uid, "type": "mesh", "name": m["name"], "origin": m["origin"], "rotation": [0, 0, 0],
                         "vertices": dict(zip(keys, m["verts"])), "faces": faces})
        by_bone.setdefault(m["bone"], []).append(uid)
    nodes, outliner = {}, []
    for b in bones:
        nodes[b["name"]] = {"name": b["name"], "origin": b["origin"], "rotation": b["rotation"],
                            "children": list(by_bone.get(b["name"], []))}
        (nodes[b["parent"]]["children"] if b["parent"] else outliner).append(nodes[b["name"]])
    h, w = atlas.shape[:2]
    with open(path, "w", encoding="utf-8") as out:
        json.dump({"meta": {"format_version": "4.10", "model_format": "free", "box_uv": False}, "name": name,
                   "resolution": {"width": w, "height": h}, "elements": elements, "outliner": outliner,
                   "textures": [{"name": texture_name, "uv_width": w, "uv_height": h, "source": data_url(atlas)}]}, out)


JS = r"""
(async () => {
const S = __SPEC__;
if (Project.name !== S.project) throw new Error('aba aberta: ' + Project.name + ', esperado: ' + S.project);
const target = Project;
[...Outliner.root].forEach(n => n.remove(false));
[...Texture.all].forEach(t => t.remove(true));
const tx = new Texture({name: S.texture.name}).fromDataURL(S.texture.data).add(false);
tx.render_sides = 'double';
await new Promise(r => setTimeout(r, 900));
target.select();
if (Project !== target) throw new Error('não voltei para a aba ' + S.project + '; nada de geometria foi criado');
tx.uv_width = S.texture.w; tx.uv_height = S.texture.h;
Project.texture_width = S.texture.w; Project.texture_height = S.texture.h;
const groups = {};
for (const b of S.bones) {
  const g = new Group({name: b.name, origin: b.origin, rotation: b.rotation});
  g.addTo(b.parent ? groups[b.parent] : undefined).init();
  groups[b.name] = g;
}
for (const c of S.cubes) {
  const faces = {};
  for (const f of ['north','south','east','west','up','down']) {
    const d = c.faces[f];
    faces[f] = d ? {uv: d, texture: tx.uuid} : {uv: [0,0,0,0], texture: null};
  }
  new Cube({name: c.name, from: c.from, to: c.to, origin: c.origin, rotation: c.rotation,
            box_uv: false, autouv: 0, faces}).addTo(groups[c.bone]).init();
}
for (const m of S.meshes) {
  const mesh = new Mesh({name: m.name, origin: m.origin, rotation: [0,0,0], vertices: {}});
  const keys = mesh.addVertices(...m.verts);
  for (const f of m.faces) {
    const vk = f.idx.map(i => keys[i]);
    const uv = {};
    vk.forEach((k, i) => uv[k] = f.uv[i]);
    mesh.addFaces(new MeshFace(mesh, {vertices: vk, uv, texture: tx.uuid}));
  }
  mesh.addTo(groups[m.bone]).init();
}
Canvas.updateAll();
return {project: Project.name, cubes: Cube.all.length, meshes: Mesh.all.length, groups: Group.all.length};
})()
"""


def push(project, model, atlas, texture_name):
    import bbmcp
    bones, cubes, meshes = _spec(model)
    spec = {"project": project, "bones": bones, "cubes": cubes, "meshes": meshes,
            "texture": {"name": texture_name, "data": data_url(atlas), "w": atlas.shape[1], "h": atlas.shape[0]}}
    res = bbmcp.tool("risky_eval", {"code": JS.replace("__SPEC__", json.dumps(spec).replace("/", "\\/"))})
    print(res["content"][0].get("text"))
