"""Z-fighting: acha faces coplanares que se sobrepõem à vista e afasta uma delas uma fração de unidade.

Ganha (fica por cima) o detalhe: ouro, bronze e couro sobre ferro; entre iguais, a face menor. O empurrão é de
NUDGE unidades na direção da normal e não mexe na UV.
"""
import numpy as np

from solids import Grid

PLANE_GAP = 0.09   # planos mais próximos que isso brigam à distância
NUDGE = 0.11
MIN_AREA = 0.25    # unidades²
RANK = {"gold": 5, "fxgold": 5, "glow": 6, "ember": 6, "bronze": 4, "leather": 3, "red": 2, "steel": 2}


def _clip(poly, a, b):
    out = []
    for i, p in enumerate(poly):
        q = poly[(i + 1) % len(poly)]
        side = lambda s: (b[0] - a[0]) * (s[1] - a[1]) - (b[1] - a[1]) * (s[0] - a[0])
        sp, sq = side(p), side(q)
        if sp >= 0:
            out.append(p)
        if (sp >= 0) != (sq >= 0):
            out.append(p + (q - p) * (sp / (sp - sq)))
    return out


def _area(poly):
    return sum(a[0] * b[1] - b[0] * a[1] for a, b in zip(poly, poly[1:] + poly[:1])) / 2


def _tris(pts):
    for k in range(1, len(pts) - 1):
        t = [pts[0], pts[k], pts[k + 1]]
        if _area(t) < 0:
            t.reverse()
        yield t


def overlap(a, b):
    """(área, centros dos pedaços) da interseção de dois polígonos 2D."""
    total, centres = 0.0, []
    for ta in _tris(a):
        for tb in _tris(b):
            poly = ta
            for i in range(3):
                poly = _clip(poly, tb[i], tb[(i + 1) % 3])
                if not poly:
                    break
            if len(poly) > 2:
                area = abs(_area(poly))
                if area > 1e-4:
                    total += area
                    mid = sum(poly) / len(poly)
                    centres.append(mid)
                    centres += [mid + (p - mid) * 0.75 for p in poly]
    return total, centres


def _faces(model, pose):
    out = []
    for number, part in enumerate(model.parts):
        if part["bone"].startswith(("fx_", "temporal")):
            group = "fx"
        else:
            group = "body"
        nr, nt = model.world(part["bone"])
        pr, pt = model.world(part["bone"], pose)
        verts = [pr @ (nr.T @ (p - nt)) + pt for p in part["verts"]]
        for k, face in enumerate(part["faces"]):
            pts = [verts[i] for i in face["idx"]]
            n = pr @ nr.T @ face["n"]
            out.append({"part": number, "face": k, "pts": pts, "n": n, "d": float(n @ pts[0]), "double": face["double"],
                        "group": group, "name": part["name"], "bone": part["bone"], "mat": part["mat"],
                        "lo": np.min(pts, axis=0), "hi": np.max(pts, axis=0)})
    return out


def find(model, pose=None):
    """lista de (face_a, face_b, área visível)."""
    faces = _faces(model, pose)
    grid = Grid(model.parts)
    normals = np.array([f["n"] for f in faces])
    offsets = np.array([f["d"] for f in faces])
    lows = np.array([f["lo"] for f in faces])
    highs = np.array([f["hi"] for f in faces])
    found = []
    for i, a in enumerate(faces):
        dot = normals[i + 1:] @ a["n"]
        same = dot > 0.9995
        anti = dot < -0.9995
        near = np.all((lows[i + 1:] <= a["hi"] + 0.1) & (highs[i + 1:] >= a["lo"] - 0.1), axis=1)
        for j in np.nonzero((same | anti) & near)[0] + i + 1:
            b = faces[j]
            if a["group"] != b["group"] or a["part"] == b["part"]:
                continue
            sign = 1.0 if normals[j] @ a["n"] > 0 else -1.0
            # faces opostas só brigam se uma delas for um plano de dois lados
            if sign < 0 and not (a["double"] or b["double"]):
                continue
            gap = abs(float(np.mean([a["n"] @ p for p in b["pts"]])) - a["d"])
            if gap > PLANE_GAP:
                continue
            u = a["pts"][1] - a["pts"][0]
            u = u / np.linalg.norm(u)
            v = np.cross(a["n"], u)
            pa = [np.array((p @ u, p @ v)) for p in a["pts"]]
            pb = [np.array((p @ u, p @ v)) for p in b["pts"]]
            area, centres = overlap(pa, pb)
            if area < MIN_AREA:
                continue
            w = a["n"] * a["d"]
            samples = np.array([u * c[0] + v * c[1] + w for c in centres]) + a["n"] * 0.3
            visible = 1.0 - float(grid.filled(samples).mean())
            if a["double"] or b["double"]:
                behind = samples - a["n"] * 0.6
                visible = max(visible, 1.0 - float(grid.filled(behind).mean()))
            if visible * area >= MIN_AREA:
                found.append((a, b, area * visible))
    return found


def _push(model, face, amount):
    """move a face `amount` unidades para fora (no referencial neutro da peça)."""
    part = model.parts[face["part"]]
    target = part["faces"][face["face"]]
    n = target["n"]
    if part["kind"] == "cube":
        br, _ = model.world(part["bone"])
        r = np.array([part["verts"][i] for i in target["idx"]])
        # eixo local do bloco que corresponde à normal da face
        corners = part["verts"]
        axes = [corners[4] - corners[0], corners[2] - corners[0], corners[1] - corners[0]]
        axis = int(np.argmax([abs(n @ a) / np.linalg.norm(a) for a in axes]))
        outward = 1 if n @ axes[axis] > 0 else 0
        key = "to" if outward else "from"
        value = part[key].copy()
        value[axis] += amount if outward else -amount
        part[key] = value
        assert r.shape[0] == 4 and br is not None
    for i in target["idx"]:
        part["verts"][i] = part["verts"][i] + n * amount


def resolve(model, poses=(None,), rounds=6):
    """corrige até não sobrar par visível; devolve (antes, depois) por pose."""
    before = [len(find(model, p)) for p in poses]
    for step in range(rounds):
        moved = set()
        for pose in poses:
            for a, b, _ in find(model, pose):
                size = lambda f: abs(_area_3d(f["pts"]))
                rank = lambda f: (RANK.get(f["mat"], 1), -size(f), f["part"])
                top = a if rank(a) > rank(b) else b
                if a["double"] != b["double"]:
                    top = a if a["double"] else b  # o plano sai de cima do bloco
                key = (top["part"], top["face"])
                if key not in moved:
                    moved.add(key)
                    _push(model, top, NUDGE)
        if not moved:
            break
    return before, [len(find(model, p)) for p in poses]


def _area_3d(pts):
    total = np.zeros(3)
    for i in range(1, len(pts) - 1):
        total += np.cross(pts[i] - pts[0], pts[i + 1] - pts[0])
    return float(np.linalg.norm(total)) / 2

