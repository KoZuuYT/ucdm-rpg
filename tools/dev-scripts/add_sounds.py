"""Adiciona/atualiza eventos no sounds.json a partir de um spec compacto.
spec: {"event": {"sub": "subtitle key or null", "s": [["minecraft:path", pitch, volume], ...]}}
"""
import json, sys, collections

sounds_path, spec_path = sys.argv[1], sys.argv[2]
data = json.load(open(sounds_path, encoding="utf-8"), object_pairs_hook=collections.OrderedDict)
spec = json.load(open(spec_path, encoding="utf-8"))
for event, d in spec.items():
    entry = collections.OrderedDict()
    if d.get("sub"):
        entry["subtitle"] = d["sub"]
    entry["sounds"] = [collections.OrderedDict([("name", s[0]), ("pitch", s[1]), ("volume", s[2])]) for s in d["s"]]
    data[event] = entry
json.dump(data, open(sounds_path, "w", encoding="utf-8", newline="\n"), indent=2, ensure_ascii=False)
open(sounds_path, "a", encoding="utf-8").write("\n")
print("eventos:", len(data))
