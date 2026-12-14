import glob
import json
import os
import sys

index_dir, sounds_json = sys.argv[1], sys.argv[2]
idx = json.load(open(sorted(glob.glob(os.path.join(index_dir, "*.json")))[-1], encoding="utf-8"))["objects"]
sounds = json.load(open(sounds_json, encoding="utf-8"))
missing = []
for event, data in sounds.items():
    for s in data["sounds"]:
        name = s["name"].split(":", 1)[1]
        if f"minecraft/sounds/{name}.ogg" not in idx:
            missing.append((event, name))
print("arquivos inexistentes:", missing)
