"""
Leitor/gravador mínimo de NBT (formato das estruturas .nbt do Minecraft, compactado com gzip).
Usado pelas ferramentas do projeto (ex.: preparar estruturas para geração de mundo).

Representação: cada tag vira uma tupla (tipo, valor). Compounds são dicts {nome: (tipo, valor)},
listas são (TAG_LIST, (tipo_dos_itens, [valores])).
"""
import gzip
import struct

END, BYTE, SHORT, INT, LONG, FLOAT, DOUBLE, BYTE_ARRAY, STRING, LIST, COMPOUND, INT_ARRAY, LONG_ARRAY = range(13)


class _Reader:
    def __init__(self, data):
        self.data = data
        self.pos = 0

    def take(self, n):
        chunk = self.data[self.pos:self.pos + n]
        self.pos += n
        return chunk

    def unpack(self, fmt):
        size = struct.calcsize(fmt)
        return struct.unpack(fmt, self.take(size))[0]

    def string(self):
        return self.take(self.unpack(">H")).decode("utf-8", errors="surrogatepass")

    def payload(self, tag):
        if tag == BYTE: return self.unpack(">b")
        if tag == SHORT: return self.unpack(">h")
        if tag == INT: return self.unpack(">i")
        if tag == LONG: return self.unpack(">q")
        if tag == FLOAT: return self.unpack(">f")
        if tag == DOUBLE: return self.unpack(">d")
        if tag == BYTE_ARRAY: return list(self.take(self.unpack(">i")))
        if tag == STRING: return self.string()
        if tag == LIST:
            item = self.unpack(">b")
            count = self.unpack(">i")
            return (item, [self.payload(item) for _ in range(count)])
        if tag == COMPOUND:
            out = {}
            while True:
                t = self.unpack(">b")
                if t == END:
                    return out
                name = self.string()
                out[name] = (t, self.payload(t))
        if tag == INT_ARRAY:
            n = self.unpack(">i")
            return list(struct.unpack(f">{n}i", self.take(4 * n)))
        if tag == LONG_ARRAY:
            n = self.unpack(">i")
            return list(struct.unpack(f">{n}q", self.take(8 * n)))
        raise ValueError(f"tag desconhecida {tag}")


def load(path):
    data = gzip.open(path).read()
    r = _Reader(data)
    tag = r.unpack(">b")
    name = r.string()
    return name, r.payload(tag)


def _string(s):
    b = s.encode("utf-8", errors="surrogatepass")
    return struct.pack(">H", len(b)) + b


def _payload(tag, v):
    if tag == BYTE: return struct.pack(">b", v)
    if tag == SHORT: return struct.pack(">h", v)
    if tag == INT: return struct.pack(">i", v)
    if tag == LONG: return struct.pack(">q", v)
    if tag == FLOAT: return struct.pack(">f", v)
    if tag == DOUBLE: return struct.pack(">d", v)
    if tag == BYTE_ARRAY: return struct.pack(">i", len(v)) + bytes(b & 0xFF for b in v)
    if tag == STRING: return _string(v)
    if tag == LIST:
        item, values = v
        if not values:
            item = END if item is None else item
        return struct.pack(">bi", item, len(values)) + b"".join(_payload(item, x) for x in values)
    if tag == COMPOUND:
        return b"".join(struct.pack(">b", t) + _string(k) + _payload(t, x) for k, (t, x) in v.items()) + struct.pack(">b", END)
    if tag == INT_ARRAY: return struct.pack(f">i{len(v)}i", len(v), *v)
    if tag == LONG_ARRAY: return struct.pack(f">i{len(v)}q", len(v), *v)
    raise ValueError(f"tag desconhecida {tag}")


def save(path, root, name=""):
    with gzip.open(path, "wb") as f:
        f.write(struct.pack(">b", COMPOUND) + _string(name) + _payload(COMPOUND, root))


def get(compound, key, default=None):
    """Valor de uma chave de compound (sem o tipo)."""
    return compound[key][1] if key in compound else default
