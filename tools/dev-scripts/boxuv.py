"""Pinta texturas de entidade no layout "box UV" do Minecraft (uma região por face de cada cubo)."""


def faces(u, v, w, h, d):
    """Retângulos (x, y, largura, altura) de cada face de um cubo com texOffs(u, v) e tamanho w x h x d."""
    w, h, d = int(w), int(h), int(d)
    return {
        "top": (u + d, v, w, d),
        "bottom": (u + d + w, v, w, d),
        "right": (u, v + d, d, h),
        "front": (u + d, v + d, w, h),
        "left": (u + d + w, v + d, d, h),
        "back": (u + 2 * d + w, v + d, w, h),
    }


def fill(img, rect, fn):
    """fn(x_local, y_local, w, h) -> cor RGBA (ou None para não pintar)."""
    x0, y0, w, h = rect
    px = img.load()
    for x in range(w):
        for y in range(h):
            c = fn(x, y, w, h)
            if c is not None and 0 <= x0 + x < img.width and 0 <= y0 + y < img.height:
                px[x0 + x, y0 + y] = c


def paint_box(img, u, v, w, h, d, fn_by_face):
    """fn_by_face: dict face -> fn, ou uma função só (face, x, y, w, h) -> cor."""
    for face, rect in faces(u, v, w, h, d).items():
        if callable(fn_by_face):
            fill(img, rect, lambda x, y, ww, hh, f=face: fn_by_face(f, x, y, ww, hh))
        elif face in fn_by_face:
            fill(img, rect, fn_by_face[face])
