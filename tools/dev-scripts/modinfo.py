"""Dados do projeto para os ajudantes Python: raiz do template, mod_id e versão (lidos do gradle.properties)."""
import os

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))


def prop(key, default=None):
    with open(os.path.join(ROOT, "gradle.properties"), encoding="utf-8") as f:
        for line in f:
            if line.startswith(key + "="):
                return line.split("=", 1)[1].strip()
    return default


MOD = prop("mod_id")
VERSION = prop("mod_version")
RESOURCES = os.path.join(ROOT, "src", "main", "resources")
