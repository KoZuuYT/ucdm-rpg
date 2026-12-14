"""Ajudante de sons provisórios: confere se o som vanilla existe e monta a entrada do sounds.json."""
import os

_HERE = os.path.dirname(os.path.abspath(__file__))
with open(os.path.join(_HERE, "vanilla_sounds.txt"), encoding="utf-8-sig") as f:
    VANILLA = set(l.strip() for l in f if l.strip())


def find(pattern):
    import re
    return sorted(n for n in VANILLA if re.search(pattern, n))


def entry(subtitle, *sounds):
    """sounds = (nome, pitch, volume[, stream]) — nome sem 'minecraft:'; aceita 'nome*' para todas as variações numeradas."""
    out = []
    for s in sounds:
        name, pitch, vol = s[0], s[1], s[2]
        if name.endswith("*"):
            base = name[:-1]
            names = sorted(n for n in VANILLA if n.startswith(base) and n[len(base):].isdigit())
            if not names:
                raise SystemExit(f"som vanilla não existe: {name}")
        else:
            if name not in VANILLA:
                raise SystemExit(f"som vanilla não existe: {name}")
            names = [name]
        for n in names:
            out.append({"name": f"minecraft:{n}", "pitch": pitch, "volume": vol})
    data = {"sounds": out}
    if subtitle:
        data = {"subtitle": subtitle, **data}
    return data
