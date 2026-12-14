"""Ossos, blocos e meshes em coordenadas de mundo (unidades; frente = -Z, direita do personagem = +X)."""
import math

import numpy as np


def V(*a): return np.array(a, float)


def rot_mat(r):
    """Ordem do Blockbench (three.js 'ZYX'): Rz * Ry * Rx."""
    x, y, z = (math.radians(a) for a in r)
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return rz @ ry @ rx


def euler(m):
    sy = max(-1.0, min(1.0, -m[2, 0]))
    y = math.asin(sy)
    if abs(sy) < 0.99999:
        x, z = math.atan2(m[2, 1], m[2, 2]), math.atan2(m[1, 0], m[0, 0])
    else:
        x, z = math.atan2(-m[1, 2], m[1, 1]), 0.0
    return [round(math.degrees(a), 3) for a in (x, y, z)]


def normal_of(pts):
    """normal de Newell (polígono no sentido anti-horário visto de fora)."""
    n = np.zeros(3)
    for i, a in enumerate(pts):
        b = pts[(i + 1) % len(pts)]
        n += V((a[1] - b[1]) * (a[2] + b[2]), (a[2] - b[2]) * (a[0] + b[0]), (a[0] - b[0]) * (a[1] + b[1]))
    ln = np.linalg.norm(n)
    return n / ln if ln > 1e-9 else V(0, 1, 0)


BOX_FACES = {  # índices dos cantos (bits x, y, z), anti-horário visto de fora
    "north": (2, 0, 1, 3), "south": (7, 5, 4, 6), "east": (3, 1, 5, 7),
    "west": (6, 4, 0, 2), "up": (6, 2, 3, 7), "down": (0, 4, 5, 1),
}
# cada face do cubo em (u0v0, u1v0, u1v1, u0v1), igual à UV por face do Blockbench
BOX_UV_CORNERS = {
    "north": (6, 2, 0, 4), "south": (3, 7, 5, 1), "east": (7, 6, 4, 5),
    "west": (2, 3, 1, 0), "up": (2, 6, 7, 3), "down": (1, 5, 4, 0),
}


class Model:
    def __init__(self):
        self.bones = {}
        self.order = []
        self.parts = []  # {"kind": "mesh"|"cube", "bone", "name", "mat", "faces": [face]}

    def bone(self, name, parent, pivot, rot=(0, 0, 0)):
        pr, pt = self.world(parent) if parent else (np.eye(3), np.zeros(3))
        self.bones[name] = {"parent": parent, "origin": pr.T @ (np.array(pivot, float) - pt), "rotation": list(rot)}
        self.order.append(name)
        return name

    def world(self, name, pose=None):
        if name is None:
            return np.eye(3), np.zeros(3)
        b = self.bones[name]
        pr, pt = self.world(b["parent"], pose)
        r = rot_mat((pose or {}).get(name, b["rotation"]))
        o = b["origin"]
        return pr @ r, pr @ (o - r @ o) + pt

    # ------------------------------------------------------------ primitivas
    def mesh(self, bone, name, verts, faces, mat, double=False, **meta):
        """verts em mundo; faces = listas de índices (3 ou 4), anti-horário visto de fora."""
        part = {"kind": "mesh", "bone": bone, "name": name, "mat": mat, "verts": [V(*v) for v in verts], "faces": [], "meta": meta}
        for idx in faces:
            pts = [part["verts"][i] for i in idx]
            part["faces"].append({"idx": list(idx), "n": normal_of(pts), "double": double})
        self.parts.append(part)
        return part

    def cube(self, bone, name, center, size, mat, rot=(0, 0, 0), only=None, **meta):
        """bloco definido em mundo (centro, tamanho, rotação)."""
        R = rot_mat(rot)
        c = V(*center)
        h = V(*[max(1, math.ceil(v - 0.3)) for v in size]) / 2  # faces inteiras: 1 pixel = 1 unidade
        corners = [c + R @ (V((i >> 2 & 1) * 2 - 1, (i >> 1 & 1) * 2 - 1, (i & 1) * 2 - 1) * h) for i in range(8)]
        br, bt = self.world(bone)
        local_c = br.T @ (c - bt)
        part = {"kind": "cube", "bone": bone, "name": name, "mat": mat, "verts": corners, "faces": [], "meta": meta,
                "from": local_c - h, "to": local_c + h, "origin": local_c, "rotation": euler(br.T @ R)}
        for face, idx in BOX_UV_CORNERS.items():
            if only and face not in only:
                continue
            pts = [corners[i] for i in idx]
            # BOX_UV_CORNERS está no sentido horário: a normal de Newell sai invertida
            part["faces"].append({"idx": list(idx), "n": -normal_of(pts), "double": False, "face": face})
        self.parts.append(part)
        return part

    def box(self, bone, name, x0, y0, z0, x1, y1, z1, mat, **kw):
        return self.cube(bone, name, ((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2),
                         (abs(x1 - x0), abs(y1 - y0), abs(z1 - z0)), mat, **kw)
