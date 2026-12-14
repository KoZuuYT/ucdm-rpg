"""Troca trechos num arquivo mantendo o fim de linha original (LF ou CRLF)."""


class Patch:
    def __init__(self, path):
        self.path = path
        raw = open(path, encoding='utf-8', newline='').read()
        self.crlf = '\r\n' in raw
        self.s = raw.replace('\r\n', '\n')

    def rep(self, a, b, count=1):
        assert a in self.s, "NOT FOUND in " + self.path + ": " + a[:90]
        self.s = self.s.replace(a, b, count)
        return self

    def save(self):
        out = self.s.replace('\n', '\r\n') if self.crlf else self.s
        open(self.path, 'w', encoding='utf-8', newline='').write(out)
