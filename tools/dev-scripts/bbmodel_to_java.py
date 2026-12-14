"""
Converte um .bbmodel (formato "Modded Entity", Box UV) em código Java para NeoForge 1.21.1:
  - <Nome>ModelGeometry.java : createBodyLayer() com todas as partes e cubos
  - <Nome>Animations.java    : uma AnimationDefinition por animação do Blockbench
  - a textura embutida é salva como PNG

Uso:
  python tools/bbmodel_to_java.py <arquivo.bbmodel> <NomeDaClasse> <pacote> <pasta_java> <png_saida>
Exemplo (Espantalho):
  python tools/dev-scripts/bbmodel_to_java.py "<pasta do mod>/scarecrow.bbmodel" Scarecrow <pacote>.client.model.scarecrow
         src/main/java/<pacote>/client/model/scarecrow src/main/resources/assets/<modid>/textures/entity/scarecrow.png

Convenções (Blockbench -> Minecraft):
  - espaço do modelo: x e y invertidos (x_mc = -x_bb, y_mc = -y_bb), ossos raiz ganham +24 em y
  - rotação de ossos/cubos: (-rx, -ry, rz)
  - animações: rotação com x e y invertidos (igual à geometria); posição com x invertido (o posVec do vanilla
    já inverte y); escala sem mudança. Conferido comparando a pose idle do Espantalho no Blockbench e no jogo.
"""
import base64
import json
import math
import os
import re
import sys


# ---------------------------------------------------------------- leitura
def load(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def java_name(name):
    name = re.sub(r"[^A-Za-z0-9_]", "_", name)
    return name if not name[0].isdigit() else "_" + name


def build_tree(model):
    """Devolve a lista de ossos raiz no espaço do Minecraft."""
    groups = {g["uuid"]: g for g in model["groups"]}
    elements = {e["uuid"]: e for e in model["elements"]}
    used_names = set()

    def unique(name):
        base, i = java_name(name), 1
        candidate = base
        while candidate in used_names:
            candidate = f"{base}_{i}"
            i += 1
        used_names.add(candidate)
        return candidate

    def cube_of(e, pivot):
        size = [e["to"][i] - e["from"][i] for i in range(3)]
        uv = e.get("uv_offset") or [0, 0]
        return {
            "u": int(uv[0]), "v": int(uv[1]),
            # canto mínimo no espaço MC, relativo ao pivô
            "x": pivot[0] - e["to"][0],
            "y": pivot[1] - e["to"][1],
            "z": e["from"][2] - pivot[2],
            "w": size[0], "h": size[1], "d": size[2],
            "inflate": float(e.get("inflate") or 0.0),
            "mirror": bool(e.get("mirror_uv")),
        }

    def node(group_node, parent_origin):
        g = groups[group_node["uuid"]]
        origin = g["origin"]
        rot = g.get("rotation") or [0, 0, 0]
        if parent_origin is None:
            offset = [-origin[0], 24 - origin[1], origin[2]]
        else:
            offset = [-(origin[0] - parent_origin[0]), -(origin[1] - parent_origin[1]), origin[2] - parent_origin[2]]
        part = {"name": unique(g["name"]), "bone": g["name"], "offset": offset,
                "rot": [-math.radians(rot[0]), -math.radians(rot[1]), math.radians(rot[2])],
                "cubes": [], "children": []}
        rotated_count = 0
        for child in group_node.get("children", []):
            if isinstance(child, str):
                e = elements.get(child)
                if not e or e.get("export") is False or e.get("type", "cube") != "cube":
                    continue
                crot = e.get("rotation") or [0, 0, 0]
                if any(abs(r) > 1e-6 for r in crot):
                    rotated_count += 1
                    co = e.get("origin") or origin
                    sub = {"name": unique(f"{g['name']}_r{rotated_count}"), "bone": None,
                           "offset": [-(co[0] - origin[0]), -(co[1] - origin[1]), co[2] - origin[2]],
                           "rot": [-math.radians(crot[0]), -math.radians(crot[1]), math.radians(crot[2])],
                           "cubes": [cube_of(e, co)], "children": []}
                    part["children"].append(sub)
                else:
                    part["cubes"].append(cube_of(e, origin))
            else:
                part["children"].append(node(child, origin))
        return part

    return [node(n, None) for n in model["outliner"] if not isinstance(n, str)]


# ---------------------------------------------------------------- Java: geometria
def f(v):
    v = 0.0 if abs(v) < 1e-7 else v
    s = f"{v:.6f}".rstrip("0")
    if s.endswith("."):
        s += "0"
    return s + "F"


def emit_geometry(tree, model, package, cls):
    w = model["resolution"]["width"]
    h = model["resolution"]["height"]
    lines = []

    def cubes_builder(cubes):
        if not cubes:
            return "CubeListBuilder.create()"
        parts = ["CubeListBuilder.create()"]
        for c in cubes:
            mirror = ".mirror()" if c["mirror"] else ""
            unmirror = ".mirror(false)" if c["mirror"] else ""
            parts.append(f".texOffs({c['u']}, {c['v']}){mirror}.addBox({f(c['x'])}, {f(c['y'])}, {f(c['z'])}, "
                         f"{f(c['w'])}, {f(c['h'])}, {f(c['d'])}, new CubeDeformation({f(c['inflate'])})){unmirror}")
        return "\n                ".join(parts)

    def pose(p):
        o, r = p["offset"], p["rot"]
        if any(abs(x) > 1e-7 for x in r):
            return f"PartPose.offsetAndRotation({f(o[0])}, {f(o[1])}, {f(o[2])}, {f(r[0])}, {f(r[1])}, {f(r[2])})"
        return f"PartPose.offset({f(o[0])}, {f(o[1])}, {f(o[2])})"

    def walk(p, parent_var):
        var = p["name"]
        lines.append(f"        PartDefinition {var} = {parent_var}.addOrReplaceChild(\"{p['name']}\", {cubes_builder(p['cubes'])},\n                {pose(p)});")
        for c in p["children"]:
            walk(c, var)

    for root in tree:
        walk(root, "root")

    body = "\n".join(lines)
    return f"""package {package};

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * GERADO AUTOMATICAMENTE por tools/bbmodel_to_java.py a partir de {os.path.basename(model.get('name', cls))}.bbmodel.
 * Não edite à mão: altere o modelo no Blockbench e rode o conversor de novo.
 */
@SuppressWarnings("unused")
public final class {cls}ModelGeometry {{
    private {cls}ModelGeometry() {{
    }}

    public static LayerDefinition createBodyLayer() {{
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

{body}

        return LayerDefinition.create(mesh, {w}, {h});
    }}
}}
"""


# ---------------------------------------------------------------- animações
def keyframes_by_bone(anim, groups_by_uuid):
    result = {}
    for uid, animator in anim.get("animators", {}).items():
        if animator.get("type", "bone") != "bone" or not animator.get("keyframes"):
            continue
        name = groups_by_uuid.get(uid, {}).get("name", animator.get("name"))
        chans = {}
        for k in animator["keyframes"]:
            chans.setdefault(k["channel"], []).append(k)
        for ch in chans:
            chans[ch].sort(key=lambda k: float(k["time"]))
        result[name] = chans
    return result


def num(v):
    try:
        return float(v)
    except (TypeError, ValueError):
        return 0.0  # expressões Molang não são suportadas pelo vanilla; viram 0


def channel_values(channel, k, point=0):
    dp = k["data_points"][min(point, len(k["data_points"]) - 1)]
    x, y, z = num(dp.get("x", 0)), num(dp.get("y", 0)), num(dp.get("z", 0))
    if channel == "position":
        return (-x, y, z)
    if channel == "rotation":
        return (-x, -y, z)
    return (x, y, z)


def emit_animations(model, package, cls):
    groups_by_uuid = {g["uuid"]: g for g in model["groups"]}
    defs = []
    names = []
    for anim in model.get("animations", []):
        const = java_name(anim["name"]).upper()
        method = "create" + "".join(part.capitalize() for part in java_name(anim["name"]).split("_"))
        names.append((const, anim["name"]))
        length = float(anim.get("length") or 0)
        # Cada animação num método próprio: um inicializador único estouraria o limite de 64 KB do Java
        builder = [f"    public static final AnimationDefinition {const} = {method}();\n",
                   f"    private static AnimationDefinition {method}() {{",
                   f"        return AnimationDefinition.Builder.withLength({f(length)})"]
        if anim.get("loop") == "loop":
            builder.append("            .looping()")
        for bone, chans in keyframes_by_bone(anim, groups_by_uuid).items():
            for ch, kfs in chans.items():
                target = {"rotation": "ROTATION", "position": "POSITION", "scale": "SCALE"}.get(ch)
                if not target:
                    continue
                vec = {"rotation": "degreeVec", "position": "posVec", "scale": "scaleVec"}[ch]
                frames = []
                for i, k in enumerate(kfs):
                    t = float(k["time"])
                    interp = "CATMULLROM" if k.get("interpolation") == "catmullrom" else "LINEAR"
                    if len(k["data_points"]) > 1:
                        # quadro com valor "antes" e "depois" (salto): emite os dois
                        pre = channel_values(ch, k, 0)
                        frames.append((max(0.0, t - 0.0001), pre, interp))
                        frames.append((t, channel_values(ch, k, 1), interp))
                    elif k.get("interpolation") == "step" and i + 1 < len(kfs):
                        v = channel_values(ch, k)
                        frames.append((t, v, "LINEAR"))
                        frames.append((max(t, float(kfs[i + 1]["time"]) - 0.0001), v, "LINEAR"))
                    else:
                        frames.append((t, channel_values(ch, k), interp))
                identity = (1.0, 1.0, 1.0) if ch == "scale" else (0.0, 0.0, 0.0)
                if all(all(abs(v[i] - identity[i]) < 1e-6 for i in range(3)) for _, v, _ in frames):
                    continue  # canal que não mexe em nada
                kf_code = ",\n                    ".join(
                    f"new Keyframe({f(t)}, KeyframeAnimations.{vec}({f(v[0])}, {f(v[1])}, {f(v[2])}), AnimationChannel.Interpolations.{interp})"
                    for t, v, interp in frames)
                builder.append(f"            .addAnimation(\"{java_name(bone)}\", new AnimationChannel(AnimationChannel.Targets.{target},\n                    {kf_code}))")
        builder.append("            .build();\n    }")
        defs.append("\n".join(builder))
    body = "\n\n".join(defs)
    return f"""package {package};

import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimations;

/**
 * GERADO AUTOMATICAMENTE por tools/bbmodel_to_java.py. Animações: {", ".join(n for _, n in names)}.
 * Não edite à mão: altere as animações no Blockbench e rode o conversor de novo.
 */
public final class {cls}Animations {{
    private {cls}Animations() {{
    }}

{body}
}}
"""


def save_texture(model, png_path):
    tex = model["textures"][0]
    data = base64.b64decode(tex["source"].split(",", 1)[1])
    os.makedirs(os.path.dirname(png_path), exist_ok=True)
    with open(png_path, "wb") as out:
        out.write(data)


def main():
    src, cls, package, java_dir, png = sys.argv[1:6]
    model = load(src)
    tree = build_tree(model)
    os.makedirs(java_dir, exist_ok=True)
    with open(os.path.join(java_dir, f"{cls}ModelGeometry.java"), "w", encoding="utf-8", newline="\n") as out:
        out.write(emit_geometry(tree, model, package, cls))
    with open(os.path.join(java_dir, f"{cls}Animations.java"), "w", encoding="utf-8", newline="\n") as out:
        out.write(emit_animations(model, package, cls))
    save_texture(model, png)
    print(f"ok: {len(model['elements'])} cubos, {len(model.get('animations', []))} animações")


if __name__ == "__main__":
    main()
