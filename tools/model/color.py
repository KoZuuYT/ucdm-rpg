"""Transições de cor para pintura de modelos: rampas com meios-tons em OKLab, fronteiras orgânicas e luz rebatida.

Aprendido nas edições do usuário no Espírito Amaldiçoado (ver pintura.md): 7 tons-chave com degraus inteiros ficam
chapados e "em blocos". A rampa fina tem um meio-tom entre cada par, a sombra esfria e a luz esquenta, e as
fronteiras entre tons seguem manchas largas, nunca chuvisco.

    fine = color.fine_ramp(["130829", ..., "cc66d4"])     # 13 tons
    rgb  = color.tone(fine, v, wobble)                    # v na escala 0..6 da rampa de 7
    rgb  = color.bounce(rgb, (150, 225, 70), 0.3)         # luz rebatida de um vizinho colorido
"""
import numpy as np


def _rgb(c):
    if isinstance(c, str):
        return np.array([int(c[i:i + 2], 16) for i in (0, 2, 4)], float)
    return np.array(c[:3], float)


def to_lab(c):
    x = _rgb(c) / 255.0
    x = np.where(x <= 0.04045, x / 12.92, ((x + 0.055) / 1.055) ** 2.4)
    lms = np.array([[0.4122214708, 0.5363325363, 0.0514459929], [0.2119034982, 0.6806995451, 0.1073969566],
                    [0.0883024619, 0.2817188376, 0.6299787005]]) @ x
    lms = np.cbrt(lms)
    return np.array([[0.2104542553, 0.7936177850, -0.0040720468], [1.9779984951, -2.4285922050, 0.4505937099],
                     [0.0259040371, 0.7827717662, -0.8086757660]]) @ lms


def from_lab(lab):
    lms = np.array([[1.0, 0.3963377774, 0.2158037573], [1.0, -0.1055613458, -0.0638541728],
                    [1.0, -0.0894841775, -1.2914855480]]) @ lab
    lms = lms ** 3
    x = np.array([[4.0767416621, -3.3077115913, 0.2309699292], [-1.2684380046, 2.6097574011, -0.3413193965],
                  [-0.0041960863, -0.7034186147, 1.7076147010]]) @ lms
    x = np.clip(x, 0, 1)
    x = np.where(x <= 0.0031308, x * 12.92, 1.055 * x ** (1 / 2.4) - 0.055)
    return tuple(int(round(v)) for v in np.clip(x * 255, 0, 255))


def mix(a, b, t):
    """mistura perceptual (sem o cinza lamacento da média em RGB)."""
    t = max(0.0, min(1.0, t))
    return from_lab(to_lab(a) * (1 - t) + to_lab(b) * t)


def fine_ramp(keys, cool=0.012, warm=0.010):
    """rampa com um meio-tom entre cada par; `cool` puxa os escuros para o azul e `warm` os claros para o amarelo."""
    out = []
    for n, key in enumerate(keys):
        out.append(to_lab(key))
        if n + 1 < len(keys):
            out.append((to_lab(key) + to_lab(keys[n + 1])) / 2)
    top = len(out) - 1
    shifted = []
    for n, lab in enumerate(out):
        k = n / top * 2 - 1  # -1 no mais escuro, +1 no mais claro
        lab = lab.copy()
        lab[2] += -cool * -k if k < 0 else warm * k
        shifted.append(from_lab(lab))
    return shifted


def tone(fine, v, wobble=0.0):
    """v na escala da rampa de tons-chave (0..n-1); wobble (-1..1, de um ruído largo) ondula a fronteira."""
    return fine[int(np.clip(np.rint(v * 2 + wobble * 0.7), 0, len(fine) - 1))]


def bounce(rgb, source, amount):
    """luz rebatida: o tom puxa para a cor do vizinho sem perder o próprio valor."""
    base, other = to_lab(rgb), to_lab(source)
    t = max(0.0, min(1.0, amount))
    out = base.copy()
    out[1:] = base[1:] * (1 - t) + other[1:] * t
    out[0] = base[0] * (1 - 0.25 * t) + other[0] * 0.25 * t
    return from_lab(out)
