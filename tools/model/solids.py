"""Volume ocupado pelo modelo numa grade de voxels: usado pelo AO e pelo detector de z-fighting.

Cada peça fechada (bloco ou mesh) é preenchida por paridade de raios, então côncavas (elmo, engrenagens) contam.
Planos e efeitos ficam de fora.
"""
import numpy as np

RES = 4  # voxels por unidade
SKIP = ("fx_", "temporal")  # ossos de efeito não fazem sombra


def is_solid(part):
    if any(f["double"] for f in part["faces"]):
        return False
    return not part["bone"].startswith(SKIP)


def _triangles(part):
    for face in part["faces"]:
        pts = [part["verts"][i] for i in face["idx"]]
        for k in range(1, len(pts) - 1):
            yield pts[0], pts[k], pts[k + 1]


class Grid:
    def __init__(self, parts):
        verts = np.array([v for part in parts for v in part["verts"]])
        self.origin = np.floor(verts.min(axis=0)) - 2.0  # a grade acompanha o tamanho do modelo
        self.shape = tuple(int(c) for c in np.ceil((verts.max(axis=0) + 2.0 - self.origin) * RES))
        self.data = np.zeros(self.shape, bool)
        for part in parts:
            if is_solid(part):
                self._fill(part)

    def _fill(self, part):
        """preenche por colunas ao longo de Z: entre o 1º e o 2º cruzamento, 3º e 4º..."""
        verts = np.array(part["verts"])
        lo = np.maximum(np.floor((verts.min(axis=0) - self.origin) * RES).astype(int), 0)
        hi = np.minimum(np.ceil((verts.max(axis=0) - self.origin) * RES).astype(int) + 1, self.shape)
        if np.any(hi <= lo):
            return
        # centros das colunas, com um desvio mínimo para não cair em cima de uma aresta
        xs = self.origin[0] + (np.arange(lo[0], hi[0]) + 0.5) / RES + 1.3e-4
        ys = self.origin[1] + (np.arange(lo[1], hi[1]) + 0.5) / RES + 0.7e-4
        gx, gy = np.meshgrid(xs, ys, indexing="ij")
        hits = []
        for a, b, c in _triangles(part):
            det = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1])
            if abs(det) < 1e-9:
                continue
            u = ((gx - a[0]) * (c[1] - a[1]) - (gy - a[1]) * (c[0] - a[0])) / det
            v = ((gy - a[1]) * (b[0] - a[0]) - (gx - a[0]) * (b[1] - a[1])) / det
            inside = (u >= 0) & (v >= 0) & (u + v <= 1)
            hits.append(np.where(inside, a[2] + u * (b[2] - a[2]) + v * (c[2] - a[2]), np.inf))
        if len(hits) < 2:
            return
        z = np.sort(np.array(hits), axis=0)
        zs = self.origin[2] + (np.arange(lo[2], hi[2]) + 0.5) / RES
        crossed = np.sum(z[:, :, :, None] < zs[None, None, None, :], axis=0)
        self.data[lo[0]:hi[0], lo[1]:hi[1], lo[2]:hi[2]] |= crossed % 2 == 1

    def filled(self, points):
        """bool para cada ponto (N, 3)."""
        idx = np.floor((points - self.origin) * RES).astype(np.int32)
        ok = np.all((idx >= 0) & (idx < np.array(self.shape)), axis=-1)
        out = np.zeros(ok.shape, bool)
        i = idx[ok]
        out[ok] = self.data[i[:, 0], i[:, 1], i[:, 2]]
        return out
