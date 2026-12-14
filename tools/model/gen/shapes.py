"""Formas em mesh: lofts entre anéis, prismas chanfrados, engrenagens e lâminas."""
import math

import numpy as np

from geom import V, rot_mat, normal_of, euler


def orient(verts, faces, center):
    """garante que cada face aponte para fora de `center`."""
    out = []
    for f in faces:
        pts = [verts[i] for i in f]
        mid = sum(pts) / len(pts)
        out.append(list(f) if normal_of(pts) @ (mid - center) >= 0 else list(reversed(f)))
    return out


def loft(m, bone, name, rings, mat, caps=(True, True), double=False, **meta):
    """liga anéis de mesmo tamanho; tampas viram quadriláteros em leque."""
    n = len(rings[0])
    verts = [V(*p) for r in rings for p in r]
    faces = []
    for k in range(len(rings) - 1):
        a, b = k * n, (k + 1) * n
        side = [[a + i, a + (i + 1) % n, b + (i + 1) % n, b + i] for i in range(n)]
        center = (sum(V(*p) for p in rings[k]) + sum(V(*p) for p in rings[k + 1])) / (2 * n)
        faces += orient(verts, side, center)
    body = sum(verts) / len(verts)
    for k, cap in zip((0, len(rings) - 1), caps):
        if not cap:
            continue
        base = k * n
        i = 1
        fan = []
        while i < n - 1:
            fan.append([base, base + i, base + i + 1, base + i + 2] if i + 2 < n else [base, base + i, base + i + 1])
            i += 2
        faces += orient(verts, fan, body)
    return m.mesh(bone, name, verts, faces, mat, double=double, **meta)


def octagon(cx, y, cz, hx, hz, c):
    """anel horizontal: retângulo com os cantos chanfrados."""
    cx_, cz_ = min(c, hx * 0.9), min(c, hz * 0.9)
    pts = [(-hx + cx_, -hz), (hx - cx_, -hz), (hx, -hz + cz_), (hx, hz - cz_),
           (hx - cx_, hz), (-hx + cx_, hz), (-hx, hz - cz_), (-hx, -hz + cz_)]
    return [V(cx + x, y, cz + z) for x, z in pts]


def column(m, bone, name, levels, mat, **meta):
    """levels = [(cx, y, cz, meia_largura, meia_profundidade, chanfro)]."""
    return loft(m, bone, name, [octagon(*l) for l in levels], mat, **meta)


def limb(m, bone, name, a, b, sections, mat, yaw=0.0, **meta):
    """coluna chanfrada ao longo do eixo a->b; sections = [(t, meia_largura, meia_profundidade, chanfro)]."""
    a, b = V(*a), V(*b)
    d = b - a
    d /= np.linalg.norm(d)
    ref = rot_mat((0, yaw, 0)) @ V(1, 0, 0)
    u = ref - d * (ref @ d)
    u /= np.linalg.norm(u)
    w = np.cross(u, d)
    if w[2] < 0:
        w = -w
    rings = []
    for t, hx, hz, c in sections:
        o = a + (b - a) * t
        ring = octagon(0, 0, 0, hx, hz, c)
        rings.append([o + u * p[0] + w * p[2] for p in ring])
    return loft(m, bone, name, rings, mat, **meta)


def _area(poly):
    return sum(a[0] * b[1] - b[0] * a[1] for a, b in zip(poly, poly[1:] + poly[:1])) / 2


def inset(poly, d):
    """encolhe o polígono 2D em d (aproximação por bissetrizes)."""
    ccw = _area(poly) > 0
    out = []
    for i, p in enumerate(poly):
        a, b = np.array(poly[i - 1]), np.array(poly[(i + 1) % len(poly)])
        p = np.array(p, float)
        e1, e2 = p - a, b - p
        n1 = np.array((-e1[1], e1[0])) / (np.linalg.norm(e1) + 1e-9)
        n2 = np.array((-e2[1], e2[0])) / (np.linalg.norm(e2) + 1e-9)
        if not ccw:
            n1, n2 = -n1, -n2
        n = (n1 + n2) / max(0.35, 1 + n1 @ n2)
        out.append(tuple(p + n * d))
    return out


def triangulate(poly):
    """ear clipping de um polígono simples; devolve triângulos de índices."""
    idx = list(range(len(poly)))
    if _area(poly) < 0:
        idx.reverse()
    tris = []
    guard = 0
    while len(idx) > 3 and guard < 500:
        guard += 1
        for k in range(len(idx)):
            i, j, l = idx[k - 1], idx[k], idx[(k + 1) % len(idx)]
            a, b, c = np.array(poly[i]), np.array(poly[j]), np.array(poly[l])
            if (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]) <= 1e-9:
                continue

            def inside(p):
                for s, e in ((a, b), (b, c), (c, a)):
                    if (e[0] - s[0]) * (p[1] - s[1]) - (e[1] - s[1]) * (p[0] - s[0]) < -1e-9:
                        return False
                return True

            if any(inside(np.array(poly[o])) for o in idx if o not in (i, j, l)):
                continue
            tris.append([i, j, l])
            idx.pop(k)
            break
        else:
            break
    if len(idx) == 3:
        tris.append(idx)
    return tris


def prism(m, bone, name, poly, plane, d0, d1, mat, bevel=0.0, **meta):
    """polígono 2D extrudado com quina chanfrada.
    plane 'xy' (profundidade Z), 'zy' (profundidade X) ou 'xz' (profundidade Y)."""
    def p3(p, d):
        if plane == "xy":
            return V(p[0], p[1], d)
        if plane == "zy":
            return V(d, p[1], p[0])
        return V(p[0], d, p[1])

    poly = [tuple(map(float, p)) for p in poly]
    if _area(poly) < 0:
        poly.reverse()
    d0, d1 = min(d0, d1), max(d0, d1)
    if bevel > 0:
        small = inset(poly, bevel)
        layers = [(small, d0), (poly, d0 + bevel), (poly, d1 - bevel), (small, d1)]
    else:
        layers = [(poly, d0), (poly, d1)]
    n = len(poly)
    verts = [p3(p, d) for ring, d in layers for p in ring]
    faces = []
    normal_axis = p3((0, 0), 1) - p3((0, 0), 0)
    for k in range(len(layers) - 1):
        a, b = k * n, (k + 1) * n
        for i in range(n):
            j = (i + 1) % n
            f = [a + i, a + j, b + j, b + i]
            # normal para fora do contorno 2D
            e = np.array(poly[j]) - np.array(poly[i])
            out2 = np.array((e[1], -e[0]))
            out3 = p3(out2, 0) - p3((0, 0), 0)
            pts = [verts[v] for v in f]
            faces.append(f if normal_of(pts) @ out3 >= 0 else f[::-1])
    for ring_i, sign in ((0, -1), (len(layers) - 1, 1)):
        base = ring_i * n
        for t in triangulate(layers[ring_i][0]):
            f = [base + i for i in t]
            pts = [verts[v] for v in f]
            faces.append(f if normal_of(pts) @ (normal_axis * sign) >= 0 else f[::-1])
    return m.mesh(bone, name, verts, faces, mat, **meta)


def gear(m, bone, name, c, r, inner, t, teeth, mat="gold", arc=(0.0, 360.0), tooth=None, **meta):
    """engrenagem no plano XY com dentes trapezoidais; arc em graus, 0 = topo, anti-horário."""
    c = V(*c)
    th = tooth if tooth is not None else r * 0.2
    step = 360.0 / teeth
    profile = []
    for i in range(teeth):
        a = i * step
        for off, rad in ((-0.27, r), (-0.23, r + th), (0.23, r + th), (0.27, r)):
            profile.append((a + off * step, rad))
    full = arc[1] - arc[0] >= 359.9
    if not full:
        pts = [(a - 360 if a > 180 else a, rad) for a, rad in profile]
        pts = sorted(p for p in pts if arc[0] <= p[0] <= arc[1])
        profile = [(arc[0], r)] + pts + [(arc[1], r)]

    def at(a, rad, z):
        return c + V(-math.sin(math.radians(a)) * rad, math.cos(math.radians(a)) * rad, z)

    n = len(profile)
    verts = []
    for a, rad in profile:
        verts += [at(a, rad, -t / 2), at(a, rad, t / 2), at(a, inner, -t / 2), at(a, inner, t / 2)]
    faces = []
    for i in range(n if full else n - 1):
        j = (i + 1) % n
        o0, o1, i0, i1 = (4 * i + k for k in range(4))
        p0, p1, q0, q1 = (4 * j + k for k in range(4))
        mid = (verts[o0] + verts[p0]) / 2
        outward = mid - c
        outward[2] = 0
        for f, want in (([o0, p0, q0, i0], V(0, 0, -1)), ([o1, i1, q1, p1], V(0, 0, 1)),
                        ([o0, o1, p1, p0], outward), ([i0, q0, q1, i1], -outward)):
            pts = [verts[v] for v in f]
            faces.append(f if normal_of(pts) @ want >= 0 else f[::-1])
    if not full:
        for i, sign in ((0, -1), (n - 1, 1)):
            f = [4 * i, 4 * i + 1, 4 * i + 3, 4 * i + 2]
            a = profile[i][0]
            tangent = V(-math.cos(math.radians(a)), -math.sin(math.radians(a)), 0) * sign
            pts = [verts[v] for v in f]
            faces.append(f if normal_of(pts) @ tangent >= 0 else f[::-1])
    return m.mesh(bone, name, verts, faces, mat, center=c, **meta)


def plane(m, bone, name, quads, mat, **meta):
    """lista de quadriláteros soltos (planos de recorte), visíveis dos dois lados."""
    verts, faces = [], []
    for q in quads:
        base = len(verts)
        verts += [V(*p) for p in q]
        faces.append([base, base + 1, base + 2, base + 3])
    return m.mesh(bone, name, verts, faces, mat, double=True, **meta)


def bar(m, bone, name, a, b, w, d, mat, extra=0.0, **kw):
    """bloco alinhado ao eixo a->b (membros, costelas, segmentos). w = largura, d = profundidade, em unidades."""
    a, b = V(*a), V(*b)
    v = b - a
    ln = np.linalg.norm(v)
    down = v if v[1] <= 0 else -v
    rz = math.degrees(math.atan2(down[0], -down[1]))
    rx = math.degrees(math.atan2(-down[2], math.hypot(down[0], down[1])))
    return m.cube(bone, name, (a + b) / 2, (w, ln + extra, d), mat, rot=(rx, 0, rz), **kw)


def taper(m, bone, name, path, mat, **meta):
    """pontas e garras: path = [(ponto, meia_largura_x, meia_largura_z)], loft de retângulos."""
    rings = []
    for p, hx, hz in path:
        p = V(*p)
        rings.append([p + V(-hx, 0, -hz), p + V(hx, 0, -hz), p + V(hx, 0, hz), p + V(-hx, 0, hz)])
    return loft(m, bone, name, rings, mat, **meta)


def frame(forward, right=(1, 0, 0)):
    """matriz com colunas (direita, cima, frente); frente = eixo longo da peça (+z local)."""
    f = V(*forward)
    f = f / np.linalg.norm(f)
    r = V(*right) - f * (V(*right) @ f)
    if np.linalg.norm(r) < 0.2:
        r = V(0, 1, 0) - f * f[1]
    r = r / np.linalg.norm(r)
    return np.column_stack((r, np.cross(f, r), f))


def block(m, bone, name, center, size, R, mat, **meta):
    """bloco com eixos R; meta guarda centre/axes/half para pintar ou recortar em coordenadas da peça."""
    c = V(*center)
    return m.cube(bone, name, c, size, mat, rot=euler(R), centre=c, axes=R,
                  half=V(*[max(1, math.ceil(s - 0.3)) / 2 for s in size]), **meta)


def beam(m, bone, name, a, b, w, h, mat, extra=0.0, right=(1, 0, 0), **meta):
    """bloco de a até b (qualquer direção)."""
    a, b = V(*a), V(*b)
    return block(m, bone, name, (a + b) / 2, (w, h, np.linalg.norm(b - a) + extra), frame(b - a, right), mat, **meta)
