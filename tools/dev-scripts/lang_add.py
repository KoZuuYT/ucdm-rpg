"""Adiciona/atualiza chaves nos dois idiomas. Uso: python lang_add.py <spec.json>
spec: {"chave": ["texto en_us", "texto pt_br"], ...}  (chave com valor null = remover)
"""
import collections
import json
import sys

import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from modinfo import MOD, ROOT
LANG = os.path.join(ROOT, "src", "main", "resources", "assets", MOD, "lang") + os.sep
spec = json.load(open(sys.argv[1], encoding="utf-8"))
for i, name in enumerate(("en_us", "pt_br")):
    path = LANG + name + ".json"
    data = json.load(open(path, encoding="utf-8"), object_pairs_hook=collections.OrderedDict)
    for key, texts in spec.items():
        if texts is None:
            data.pop(key, None)
        else:
            data[key] = texts[i]
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2, ensure_ascii=False)
        f.write("\n")
    print(name, len(data))
