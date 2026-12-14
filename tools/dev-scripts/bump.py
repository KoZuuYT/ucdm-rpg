"""Sobe a versão e registra a mudança nos arquivos de continuidade.

Uso:
  python -X utf8 tools/dev-scripts/bump.py VERSAO "Título" "tags" corpo.md "pendências" ["N passando"] ["English title" corpo_en.md]

- gradle.properties: mod_version=VERSAO
- CHANGELOG.md: entrada nova no topo (## VERSAO — Título, linha <!-- tags: ... --> se tags não for vazio, corpo)
- LOGS.md: linhas "| Versão atual |", "| Pendências abertas |" e "| Gametests |" da tabela de status
- CHANGELOG.en.md (só se existir e vierem os 2 argumentos em inglês)
A entrada não é duplicada se a versão já estiver lá (pode rodar de novo com segurança).
"""
import datetime
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))


def path(name):
    return os.path.join(ROOT, name)


def read(name):
    with open(path(name), encoding="utf-8-sig") as f:
        return f.read()


def write(name, s):
    with open(path(name), "w", encoding="utf-8", newline="\n") as f:
        f.write(s)


def insert_entry(s, entry):
    """Põe a entrada antes da primeira versão (## ...) ou no fim do cabeçalho."""
    i = s.find("\n## ")
    if i < 0:
        return s.rstrip("\n") + "\n\n" + entry
    return s[:i + 1] + entry + s[i + 1:]


def main():
    v, title, tags, bodyf, pend = sys.argv[1:6]
    tests = sys.argv[6] if len(sys.argv) > 6 else None
    with open(bodyf, encoding="utf-8") as f:
        body = f.read().strip()

    s = read("gradle.properties")
    write("gradle.properties", re.sub(r"(?m)^mod_version=.*$", f"mod_version={v}", s))

    if os.path.exists(path("CHANGELOG.md")):
        s = read("CHANGELOG.md")
        if f"## {v} " not in s:
            tag_line = f"<!-- tags: {tags} -->\n" if tags.strip() else ""
            write("CHANGELOG.md", insert_entry(s, f"## {v} — {title}\n{tag_line}\n{body}\n\n"))

    if os.path.exists(path("LOGS.md")):
        lines = read("LOGS.md").split("\n")
        for i, line in enumerate(lines):
            if line.startswith("| Versão atual |"):
                lines[i] = f"| Versão atual | **{v}** (exportada em {datetime.date.today()}) |"
            elif line.startswith("| Pendências abertas |"):
                lines[i] = f"| Pendências abertas | {pend} |"
            elif line.startswith("| Gametests |") and tests:
                lines[i] = f"| Gametests | {tests} |"
        write("LOGS.md", "\n".join(lines))
    print("ok", v)

    if len(sys.argv) > 8 and os.path.exists(path("CHANGELOG.en.md")):
        en_title = sys.argv[7]
        with open(sys.argv[8], encoding="utf-8") as f:
            en_body = f.read().strip()
        s = read("CHANGELOG.en.md")
        if f"## {v} " not in s:
            write("CHANGELOG.en.md", insert_entry(s, f"## {v} — {en_title}\n\n{en_body}\n\n"))
        print("en ok")


if __name__ == "__main__":
    main()
