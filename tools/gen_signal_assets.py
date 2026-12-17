#!/usr/bin/env python3
"""把「津仔的交通灯」指示灯贴片转成本模组要用的方块资源。

做法（按用户要求）：
  * 贴图原样搬：用户发来的指示灯 png 一个像素都不改，连同 .mcmeta 动画一起复制；
  * 位置原样搬：灯位薄片的位置直接照用户文件里的坐标
      - 竖型三段：y 13~19 / 5~11 / -3~3（就是 indicator_hd1a/hd1/hd1b 里的位置）
      - 人行道两段：y 9~15 / 1~7（就是 indicator_hd6/hd6a 里的位置）
      - 横型三段：x 14~20 / 5~11 / -4~2（从 h8 灯壳的灯位量出来，y 5~11）
      - 纽约（美式）：r15 灯壳里那块 x 2~15、y 1.75~14.75 的显示面
    薄片尺寸 6x6、UV [0,0,6,6]，跟 indicator 模型里一模一样，不缩放、不重画。
  * 深度也照原文件：竖型 / 横型 / 人行道是 z 28.95~29.05，
    左右钛和纽约（美式）是 z 20.95~21.05。
    灯片方块放在灯壳方块北边一格时，灯面正好落在灯壳的灯位前面（方块外的部分照样渲染）。
  * 一个方块同一时间只亮一个灯位：只画亮着的那个，不亮的地方直接不画（等于全透明），
    不压暗、不调色。

「图案」管灯的样子（圆盘 / 左转 / 直行 / 右转 / 掉头 / 人行道 / 人行道（纽约）），
「形态」管它怎么摆（竖型 / 横型 / 左右钛 / 美式），
「颜色」管亮哪一格（红 / 黄 / 绿 / 黄闪 / 绿闪）。

旧版本的「左右人行道」「纽约人行道」两种图案已经并进形态里了，
枚举值还留着（老存档里的方块不能因为读不出来而崩），界面上不再显示。

本脚本生成：灯片贴图（原样复制 + 绿闪）、方块模型、blockstate、物品模型、lang、掉落表、配方。
"""
import base64
import json
import shutil
import zipfile
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
SRC_ZIP = Path("/workspace/uploads/指示灯_新增_.zip")
SRC_DIR = ROOT / "tools" / "src_models" / "指示灯（新增）"
# 用户发来的控制箱模型（Blockbench 工程），控制盒方块模型和贴图都由它转出来
CONTROLLER_BBMODEL = ROOT / "tools" / "src_models" / "timely_advance.bbmodel"
# 用户发来的纽约灯壳，只用来量「灯位在哪、多大」
NY_BBMODEL = ROOT / "tools" / "src_models" / "jinzai_traffic_light_r15.bbmodel"
# 用户发来的读秒灯位（j1）：整个显示盒子照原样搬过来，只挪 Z 轴
COUNTDOWN_BBMODEL = ROOT / "tools" / "src_models" / "jinzai_traffic_light_j1.bbmodel"
# 读秒数字：用户发的「88」样式，颜色也照抄，用来确认我们自己生成的 0~9 是同一个字形
COUNTDOWN_GLYPHS = {
    "countdown.png": (0, 162, 7),        # 绿
    "countdown_2.png": (255, 0, 0),      # 红
    "countdown_3.png": (255, 245, 0),    # 黄
}
DIGIT_ATLAS = "countdown_digits.png"
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "mtr_d74f"
DATA = ROOT / "src" / "main" / "resources" / "data" / "mtr_d74f"
MOD_ID = "mtr_d74f"

# 图案 -> (中文, 种类, {颜色: 源文件编号})
# 种类 vehicle = 车行灯（竖型/横型），ped = 人行道灯（竖型/左右钛/美式）
# 顺序跟 Java 里的 PlatePattern 一致，老存档的序号才不会错位。
PATTERNS = [
    ("circle", "圆盘", "vehicle", {"red": "indicator_hd1a", "yellow": "indicator_hd1", "green": "indicator_hd1b", "flash": "indicator_hd8"}),
    ("left", "左转", "vehicle", {"red": "indicator_hd2a", "yellow": "indicator_hd2", "green": "indicator_hd2b", "flash": "indicator_hd8a"}),
    ("straight", "直行", "vehicle", {"red": "indicator_hd3a", "yellow": "indicator_hd3", "green": "indicator_hd3b", "flash": "indicator_hd8b"}),
    ("right", "右转", "vehicle", {"red": "indicator_hd4a", "yellow": "indicator_hd4", "green": "indicator_hd4b", "flash": "indicator_hd8c"}),
    ("uturn", "掉头", "vehicle", {"red": "indicator_hd5a", "yellow": "indicator_hd5", "green": "indicator_hd5b", "flash": "indicator_hd8d"}),
    # 人行道灯只有红人和绿人，黄灯一律借用红灯图案（界面上不会再让人选黄灯）
    ("pedestrian", "人行道", "ped", {"red": "indicator_hd6", "yellow": "indicator_hd6", "green": "indicator_hd6a", "flash": "indicator_hd6a"}),
    # 老图案：并进「形态 = 左右钛」了，留在这里只为老存档还能读出来
    ("pedestrian_double", "左右人行道", "ped", {"red": "indicator_hd7", "yellow": "indicator_hd7", "green": "indicator_hd7a", "flash": "indicator_hd7a"}),
    # 纽约（美式）：红手 + 白色行人，贴图来自用户给的 light_y01 / light_y01a
    ("newyork", "人行道（纽约）", "ped", {"red": "light_y01a", "yellow": "light_y01a", "green": "light_y01", "flash": "light_y01"}),
    # 读秒：整块显示盒子来自用户给的 j1 模型，数字是渲染的时候现画的（见 Java 里的读秒渲染器）
    ("countdown", "读秒", "count", {}),
]

COLOURS = ["red", "yellow", "green", "flash", "green_flash"]

# 横型专用贴图（按用户文件「指示灯（新增）」）：
#   横型红灯 = hdXc，横型绿灯 = hdXd，直行绿灯单独叫 hd3e；
#   横型黄灯、黄闪跟竖型共用同一张（用户说「黄灯共用 hdx，黄闪与竖版相同」）。
HORIZONTAL_SRC = {
    "circle": {"red": "indicator_hd1c", "green": "indicator_hd1d"},
    "left": {"red": "indicator_hd2c", "green": "indicator_hd2d"},
    "straight": {"red": "indicator_hd3c", "green": "indicator_hd3e"},
    "right": {"red": "indicator_hd4c", "green": "indicator_hd4d"},
    "uturn": {"red": "indicator_hd5c", "green": "indicator_hd5d"},
}

# ---------------------------------------------------------------- 灯位排列
# 坐标直接取自用户文件，没做任何缩放：
#   竖型   indicator_hd1a / hd1 / hd1b 三个模型的元素位置 -> x 5~11，y 13~19 / 5~11 / -3~3
#   人行道 indicator_hd6 / hd6a 两个模型的元素位置       -> x 5~11，y 9~15 / 1~7
#   横型   h8 灯壳里三个灯位的中心（-1 / 8 / 17）        -> x -4~2 / 5~11 / 14~20，y 5~11
# slots 里的颜色就是「这个灯位本身是什么颜色」，灯片元素贴的是该颜色的原贴图。
VEHICLE_VERTICAL = {
    "slots": {
        "red": (5, 13, 11, 19),      # 上：红
        "yellow": (5, 5, 11, 11),    # 中：黄
        "green": (5, -3, 11, 3),     # 下：绿
    },
    "lit": {"red": "red", "yellow": "yellow", "green": "green",
            "flash": "yellow", "green_flash": "green"},
}
VEHICLE_HORIZONTAL = {
    "slots": {
        "red": (14, 5, 20, 11),      # 玩家视角左：红
        "yellow": (5, 5, 11, 11),    # 中：黄
        "green": (-4, 5, 2, 11),     # 玩家视角右：绿
    },
    "lit": {"red": "red", "yellow": "yellow", "green": "green",
            "flash": "yellow", "green_flash": "green"},
}
# 人行道两段：上红人、下绿人（左右钛也是这两段，只是装在不同深度的灯壳上）
PED_TWO = {
    "slots": {
        "red": (5, 9, 11, 15),
        "green": (5, 1, 11, 7),
    },
    "lit": {"red": "red", "yellow": "red", "green": "green",
            "flash": "green", "green_flash": "green"},
}

# (种类, 形态) -> 灯位排列；没列出来的组合在 blockstate 里回落到该图案的默认形态
LAYOUTS = {
    "vehicle": {
        "vertical": VEHICLE_VERTICAL,
        "horizontal": VEHICLE_HORIZONTAL,
    },
    "ped": {
        "vertical": PED_TWO,
        "pedestrian": PED_TWO,        # 老形态名
        "left_right": PED_TWO,
        "pedestrian_side": PED_TWO,   # 老形态名
        "american": None,             # 美式单独按 r15 量，见下面 ny_symbol()
    },
    # 读秒：只有一个形态，整块显示盒子照 j1 模型搬
    "count": {
        "countdown": None,
    },
}

# 灯片薄片自己的 Z（深度）坐标，直接照用户文件里的值：
#   竖型 / 横型 / 人行道              28.95~29.05
#   左右钛 / 美式（纽约）             20.95~21.05
FAR_Z = (28.95, 29.05)
NEAR_Z = (20.95, 21.05)
FORM_Z = {
    "vertical": FAR_Z,
    "horizontal": FAR_Z,
    "pedestrian": FAR_Z,
    "pedestrian_side": NEAR_Z,
    "left_right": NEAR_Z,
    "american": NEAR_Z,
    "countdown": FAR_Z,
}
# 读秒（j1）显示面在模型里的 Z，按用户要求挪到 28.95 跟竖型对齐
COUNTDOWN_FACE_Z = 28.95
# Java 方块模型元素坐标只允许 -16~32，超出的部分裁掉（j1 后面那根安装杆就没了）
MODEL_Z_LIMIT = 32.0
ICON_Z = (15.85, 15.95)   # 物品栏图标仍用贴在南面那版，图标不会跑到一边去
LENS_UV = [0, 0, 6, 6]    # 原模型 north 面 UV，resolution 16 -> 0..24 像素，各行原样

# 纽约（美式）显示面：r15 灯壳里那块黑色灯面 cube [2, 1.75, 6] -> [15, 14.75, 7]
NY_PANEL = (2.0, 1.75, 15.0, 14.75)
# 贴图里符号的像素范围（64x64，1 格 = 4 像素）
NY_SYMBOLS = {
    "red": (1, 2, 14, 23),      # light_y01a：红手（禁止通行）
    "green": (14, 3, 25, 23),   # light_y01：白色行人（可通行）
}
NY_SYMBOL_HEIGHT = 12.0         # 符号在 13 高的显示面里占 12，四周留一点黑边

FACINGS = [("north", {}), ("east", {"y": 90}), ("south", {"y": 180}),
           ("west", {"y": 270}), ("up", {"x": 270}), ("down", {"x": 90})]

DISPLAY = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.6, 0.6, 0.6]},
    "ground": {"translation": [0, 3, 0], "scale": [0.3, 0.3, 0.3]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.4, 0.4, 0.4]},
}


def unpack_sources():
    if not SRC_ZIP.exists():
        return
    SRC_DIR.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(SRC_ZIP) as z:
        for name in z.namelist():
            if name.endswith("/"):
                continue
            (SRC_DIR / Path(name).name).write_bytes(z.read(name))


def src(prefix: str) -> Path:
    return SRC_DIR / f"jinzai_traffic_{prefix}.png"


def clean():
    """只清掉本脚本自己生成的灯片贴图与模型，别的东西（控制盒、调试棒的贴图）留着。"""
    for sub in ("models/block", "models/item", "blockstates"):
        path = ASSETS / sub
        if path.exists():
            for f in path.iterdir():
                f.unlink()
        path.mkdir(parents=True, exist_ok=True)
    tex = ASSETS / "textures" / "block"
    tex.mkdir(parents=True, exist_ok=True)
    for f in tex.iterdir():
        name = f.name
        if name.startswith("signal_controller"):
            continue
        if name.startswith("signal_plate"):
            f.unlink()
    for sub in ("loot_tables/blocks", "recipes"):
        path = DATA / sub
        if path.exists():
            for f in path.iterdir():
                f.unlink()
        path.mkdir(parents=True, exist_ok=True)


# ---------------------------------------------------------------- 贴图：原样复制
def copy_one(prefix: str, name: str, made: list):
    source = src(prefix)
    if not source.exists():
        raise SystemExit(f"缺源贴图：{source}")
    target = ASSETS / "textures" / "block" / f"{name}.png"
    shutil.copyfile(source, target)
    meta = source.with_name(source.name + ".mcmeta")
    target_meta = target.with_name(target.name + ".mcmeta")
    if meta.exists():
        shutil.copyfile(meta, target_meta)
    elif target_meta.exists():
        target_meta.unlink()
    made.append(name)


def copy_textures():
    """把源 png 一个像素不改地复制过来，.mcmeta 也一起带过去（黄闪/绿人的走路动画）。"""
    made = []
    for pattern, _zh, _kind, colours in PATTERNS:
        for colour, prefix in colours.items():
            copy_one(prefix, f"signal_plate_{pattern}_{colour}", made)
        # 横型红/绿单独一张（竖向的是 hdXa/hdXb，横版是 hdXc/hdXd）
        for colour, prefix in HORIZONTAL_SRC.get(pattern, {}).items():
            copy_one(prefix, f"signal_plate_{pattern}_{colour}_h", made)
    return made


def make_green_flash():
    """绿闪：拿绿灯那张贴图的第一帧，做「亮 / 暗」两帧来回闪（约每秒一下）。

    红灯不闪，所以只给绿灯做。横型那张（_h）也各做一份。
    """
    tex = ASSETS / "textures" / "block"
    made = 0
    for path in sorted(tex.glob("signal_plate_*_green*.png")):
        stem = path.stem
        if "green_flash" in stem:
            continue
        base = Image.open(path).convert("RGBA")
        w = base.width                     # 动画贴图是竖着排的，一帧就是 w x w
        frame = base.crop((0, 0, w, w))
        dim = frame.copy()
        pixels = []
        for r, g, b, a in dim.getdata():
            pixels.append((int(r * 0.3), int(g * 0.3), int(b * 0.3), a))
        dim.putdata(pixels)

        strip = Image.new("RGBA", (w, w * 2), (0, 0, 0, 0))
        strip.paste(frame, (0, 0))
        strip.paste(dim, (0, w))
        target = tex / f"{stem.replace('green', 'green_flash')}.png"
        strip.save(target)
        target.with_name(target.name + ".mcmeta").write_text(
            json.dumps({"animation": {"frametime": 10}}, indent=1) + "\n")
        made += 1
    return made


# ---------------------------------------------------------------- 模型
def kind_of(pattern: str) -> str:
    return next(p[2] for p in PATTERNS if p[0] == pattern)


def layouts_for(kind: str):
    return LAYOUTS[kind]


def valid_forms(pattern: str):
    """这个图案真正有模型的形态（blockstate 里别的形态都回落到默认形态）。"""
    kind = kind_of(pattern)
    forms = [f for f in LAYOUTS[kind] if f != "american"]
    if pattern == "newyork":
        forms.append("american")
    return forms


def forms_for_kind(kind: str):
    return list(LAYOUTS[kind].keys())


def default_form(pattern: str) -> str:
    """每种图案默认用哪个形态（也决定了物品栏图标长什么样）。"""
    if pattern == "newyork":
        return "american"
    if pattern == "pedestrian_double":
        return "pedestrian_side"
    if pattern == "countdown":
        return "countdown"
    return "vertical"


def texture_for(pattern: str, colour: str, form_id: str) -> str:
    """某个形态某个颜色该用哪张贴图：横型红/绿/绿闪用横版，其它跟竖型共用。"""
    if form_id == "horizontal":
        if colour in HORIZONTAL_SRC.get(pattern, {}):
            return f"signal_plate_{pattern}_{colour}_h"
        if colour == "green_flash":
            return f"signal_plate_{pattern}_green_flash_h"
    return f"signal_plate_{pattern}_{colour}"


def ny_symbol(colour: str):
    """美式灯位：把 r15 显示面里那块区域按符号本身的长宽比摆好，返回 (box, uv)。"""
    key = "green" if colour in ("green", "green_flash") else "red"
    px = NY_SYMBOLS[key]
    w_px, h_px = px[2] - px[0], px[3] - px[1]
    x1, y1, x2, y2 = NY_PANEL
    cx, cy = (x1 + x2) / 2, (y1 + y2) / 2
    h = NY_SYMBOL_HEIGHT
    w = h * w_px / h_px
    box = (round(cx - w / 2, 4), round(cy - h / 2, 4),
           round(cx + w / 2, 4), round(cy + h / 2, 4))
    uv = [round(v / 4, 4) for v in px]      # 贴图 64 像素 -> 16 单位
    return box, uv


def lens_of(pattern: str, colour: str, form_id: str):
    """这个图案 / 形态 / 颜色 该亮在哪一格：返回 (box, uv)。"""
    if form_id == "american":
        return ny_symbol(colour)
    layout = LAYOUTS[kind_of(pattern)][form_id]
    return layout["slots"][layout["lit"][colour]], LENS_UV


def plate_model(pattern: str, colour: str, form_id: str) -> dict:
    """一块灯片：只画正在亮的那一个灯位，位置照原文件摆。

    不亮的灯位不画（等于透明），所以既不用压暗也不用调色。
    """
    z1, z2 = FORM_Z[form_id]
    (x1, y1, x2, y2), uv = lens_of(pattern, colour, form_id)
    tex_name = texture_for(pattern, colour, form_id)
    credit = ("灯面位置照用户给的 r15 纽约灯壳；贴图原样搬，未作改动"
              if form_id == "american"
              else "灯面贴图与灯位位置均来自「津仔的交通灯」指示灯/灯壳模型文件，未作改动")
    return {
        "credit": credit,
        "ambientocclusion": False,
        "textures": {
            "lens": f"{MOD_ID}:block/{tex_name}",
            "particle": f"{MOD_ID}:block/{tex_name}",
        },
        "elements": [{
            "from": [x1, y1, z1],
            "to": [x2, y2, z2],
            "faces": {
                "north": {"uv": uv, "texture": "#lens"},
                "south": {"uv": uv, "texture": "#lens"},
            },
        }],
        "display": DISPLAY,
    }


def icon_model(pattern: str) -> dict:
    """物品栏图标：整排灯位都亮着各自的颜色，一眼能看出是哪种灯。"""
    z1, z2 = ICON_Z
    form_id = default_form(pattern)
    textures = {}
    elements = []
    if form_id == "american":
        (x1, y1, x2, y2), uv = ny_symbol("red")
        tex_name = texture_for(pattern, "red", form_id)
        textures["lens"] = f"{MOD_ID}:block/{tex_name}"
        elements.append({
            "from": [x1, y1, z1],
            "to": [x2, y2, z2],
            "faces": {
                "north": {"uv": uv, "texture": "#lens"},
                "south": {"uv": uv, "texture": "#lens"},
            },
        })
        textures["particle"] = textures["lens"]
    else:
        layout = LAYOUTS[kind_of(pattern)][form_id]
        for slot, (x1, y1, x2, y2) in layout["slots"].items():
            tex_name = texture_for(pattern, slot, form_id)
            textures[f"lens_{slot}"] = f"{MOD_ID}:block/{tex_name}"
            elements.append({
                "from": [x1, y1, z1],
                "to": [x2, y2, z2],
                "faces": {
                    "north": {"uv": LENS_UV, "texture": f"#lens_{slot}"},
                    "south": {"uv": LENS_UV, "texture": f"#lens_{slot}"},
                },
            })
        textures["particle"] = f"{MOD_ID}:block/{texture_for(pattern, 'red', form_id)}"
    credit = ("灯面位置照用户给的 r15 纽约灯壳；贴图原样搬，未作改动"
              if form_id == "american"
              else "灯面贴图与灯位位置均来自「津仔的交通灯」指示灯/灯壳模型文件，未作改动")
    return {
        "credit": credit,
        "ambientocclusion": False,
        "textures": textures,
        "elements": elements,
        "display": DISPLAY,
    }


def generate_models():
    for pattern, _zh, _kind, _colours in PATTERNS:
        if pattern == "countdown":
            continue
        for colour in COLOURS:
            for form_id in valid_forms(pattern):
                path = ASSETS / "models" / "block" / f"signal_plate_{pattern}_{colour}_{form_id}.json"
                path.write_text(json.dumps(plate_model(pattern, colour, form_id),
                                           ensure_ascii=False, indent=2) + "\n")
    generate_countdown_assets()


# ---------------------------------------------------------------- 读秒（j1）
def countdown_elements(dz: float, limit_z: float):
    """把 j1 的 8 个方块整块搬过来，只加一个 Z 偏移。

    j1 后面那根安装杆（z 16.1~24.4）在方块模型里会戳到方块外面好几格，
    超过 Java 模型允许的 -16~32 就直接不要了；剩下的零件超出 32 的部分裁到 32。
    """
    data = json.loads(COUNTDOWN_BBMODEL.read_text(encoding="utf-8"))
    resolution = int(data.get("resolution", {}).get("width", 16) or 16)
    uv_scale = 16.0 / resolution
    elements = []
    for cube in data.get("elements", []):
        z1 = float(cube["from"][2])
        if z1 >= 16.0:
            continue                     # 安装杆：装在灯壳里面，看不到，也不要
        faces = {}
        for side, face in cube.get("faces", {}).items():
            entry = {
                "uv": [round(float(v) * uv_scale, 4) for v in face["uv"]],
                "texture": "#body",
            }
            if face.get("rotation"):
                entry["rotation"] = int(face["rotation"])
            faces[side] = entry
        box_from = [round(float(cube["from"][0]), 4), round(float(cube["from"][1]), 4),
                    min(round(z1 + dz, 4), limit_z)]
        box_to = [round(float(cube["to"][0]), 4), round(float(cube["to"][1]), 4),
                  min(round(float(cube["to"][2]) + dz, 4), limit_z)]
        if box_to[2] - box_from[2] < 0.01:
            continue
        elements.append({"from": box_from, "to": box_to, "faces": faces})
    return elements


def generate_countdown_assets():
    """读秒灯位的方块模型 + 物品图标 + 数字图集 + 用户给的三张「88」贴图。"""
    data = json.loads(COUNTDOWN_BBMODEL.read_text(encoding="utf-8"))
    tex_name = "signal_plate_countdown"
    # 方块模型：显示面（j1 里正对镜头的 z=13）挪到 28.95
    elements = countdown_elements(COUNTDOWN_FACE_Z - 13.0, MODEL_Z_LIMIT)
    model = {
        "credit": "读秒显示盒模型与贴图来自用户提供的 jinzai_traffic_light_j1.bbmodel，"
                  "只把显示面挪到 Z 轴 28.95，其余未作改动",
        "ambientocclusion": False,
        "textures": {"particle": f"{MOD_ID}:block/{tex_name}", "body": f"{MOD_ID}:block/{tex_name}"},
        "elements": elements,
        "display": DISPLAY,
    }
    (ASSETS / "models" / "block" / "signal_plate_countdown.json").write_text(
        json.dumps(model, ensure_ascii=False, indent=2) + "\n")

    # 物品图标：同一个盒子往方块中间挪，显示面上盖一张用户给的「88」
    icon_elements = countdown_elements(-6.75, MODEL_Z_LIMIT)
    face = 13.0 - 6.75
    icon = {
        "credit": model["credit"],
        "ambientocclusion": False,
        "textures": {
            "particle": f"{MOD_ID}:block/{tex_name}",
            "body": f"{MOD_ID}:block/{tex_name}",
            "digits": f"{MOD_ID}:block/countdown",
        },
        "elements": icon_elements + [{
            "from": [3.2, 4.0, round(face - 0.05, 4)],
            "to": [13.0, 11.9, round(face, 4)],
            "faces": {
                "north": {"uv": [0.25, 0.25, 4.75, 3.5], "texture": "#digits"},
                "south": {"uv": [0.25, 0.25, 4.75, 3.5], "texture": "#digits"},
            },
        }],
        "display": DISPLAY,
    }
    (ASSETS / "models" / "item" / "signal_plate_icon_countdown.json").write_text(
        json.dumps(icon, ensure_ascii=False, indent=2) + "\n")

    # 方块贴图 + 用户发来的三张「88」原样复制
    texture = data["textures"][0]["source"]
    png = base64.b64decode(texture.split(",", 1)[1])
    (ASSETS / "textures" / "block" / f"{tex_name}.png").write_bytes(png)
    for name in COUNTDOWN_GLYPHS:
        source = ROOT / "tools" / "src_models" / name
        if source.exists():
            shutil.copyfile(source, ASSETS / "textures" / "block" / name)
    make_digit_atlas()


# 七段数字：1 像素线宽，8x13 一格，跟用户给的「88」是同一个字形
DIGIT_SEGMENTS = {
    "a": (1, 0, 7, 1),    # 上横
    "b": (7, 1, 8, 6),    # 右上竖
    "c": (7, 7, 8, 12),   # 右下竖
    "d": (1, 12, 7, 13),  # 下横
    "e": (0, 7, 1, 12),   # 左下竖
    "f": (0, 1, 1, 6),    # 左上竖
    "g": (1, 6, 7, 7),    # 中横
}
DIGIT_SHAPES = {
    0: "abcdef",
    1: "bc",
    2: "abged",
    3: "abgcd",
    4: "fgbc",
    5: "afgcd",
    6: "afgecd",
    7: "abc",
    8: "abcdefg",
    9: "abcdfg",
}


def make_digit_atlas():
    """0~9 的白字图集（一格 16x16，字占 8x13）：渲染时再用灯的颜色染成红/黄/绿。"""
    cell, count, glyph_w, glyph_h = 16, 10, 8, 13
    image = Image.new("RGBA", (cell * count, cell), (0, 0, 0, 0))
    pixels = image.load()
    for digit, segments in DIGIT_SHAPES.items():
        ox, oy = digit * cell + 4, 1
        for name in segments:
            x1, y1, x2, y2 = DIGIT_SEGMENTS[name]
            for y in range(y1, y2):
                for x in range(x1, x2):
                    pixels[ox + x, oy + y] = (255, 255, 255, 255)
    image.save(ASSETS / "textures" / "block" / DIGIT_ATLAS)
    return glyph_w, glyph_h


def generate_blockstate():
    variants = {}
    for pattern, _zh, _kind, _colours in PATTERNS:
        valid = valid_forms(pattern)
        fallback = default_form(pattern)
        for colour in COLOURS:
            # 六种形态都要出条目：老存档里可能是任何形态，缺一条就读不出来了
            for form_id in FORM_Z:
                model_form = form_id if form_id in valid else fallback
                for facing, rotation in FACINGS:
                    # 读秒只有一个模型（数字是渲染时画上去的，不分颜色）
                    if pattern == "countdown":
                        model_name = "signal_plate_countdown"
                    else:
                        model_name = f"signal_plate_{pattern}_{colour}_{model_form}"
                    entry = {"model": f"{MOD_ID}:block/{model_name}"}
                    entry.update(rotation)
                    variants[f"colour={colour},facing={facing},form={form_id},pattern={pattern}"] = entry
    (ASSETS / "blockstates" / "signal_plate.json").write_text(
        json.dumps({"variants": variants}, ensure_ascii=False, indent=2) + "\n")


def generate_controller():
    """控制盒模型：直接照用户给的 timely_advance.bbmodel 转，元素、UV、贴图都不改。

    Blockbench 的 uv 是按贴图像素算的（64x64），Minecraft 方块模型是 0~16，
    所以这里统一乘 16/64 换算；模型坐标本身就是 0~16 单位，原样搬。
    方块可以朝前后左右四个方向摆，blockstate 里靠 y 旋转转过去。
    """
    tex = f"{MOD_ID}:block/signal_controller"
    data = json.loads(CONTROLLER_BBMODEL.read_text(encoding="utf-8"))
    resolution = int(data.get("resolution", {}).get("width", 16) or 16)
    uv_scale = 16.0 / resolution
    side_names = {"north": "north", "east": "east", "south": "south",
                  "west": "west", "up": "up", "down": "down"}

    elements = []
    for cube in data.get("elements", []):
        faces = {}
        for side, face in cube.get("faces", {}).items():
            if side not in side_names:
                continue
            uv = [round(float(v) * uv_scale, 4) for v in face["uv"]]
            faces[side] = {"uv": uv, "texture": "#body"}
        element = {
            "from": [float(v) for v in cube["from"]],
            "to": [float(v) for v in cube["to"]],
            "faces": faces,
        }
        rotation = cube.get("rotation")
        if rotation:
            element["rotation"] = {
                "origin": [float(v) for v in rotation.get("origin", cube["from"])],
                "axis": rotation.get("axis", "y"),
                "angle": float(rotation.get("angle", 0)),
                "rescale": bool(rotation.get("rescale", False)),
            }
        elements.append(element)

    model = {
        "credit": "控制盒模型与贴图来自用户提供的 timely_advance.bbmodel，未作改动",
        "ambientocclusion": bool(data.get("ambientocclusion", False)),
        "textures": {"particle": tex, "body": tex},
        "elements": elements,
        "display": DISPLAY,
    }
    model_path = f"{MOD_ID}:block/signal_controller"
    (ASSETS / "models" / "block" / "signal_controller.json").write_text(
        json.dumps(model, ensure_ascii=False, indent=2) + "\n")
    (ASSETS / "blockstates" / "signal_controller.json").write_text(
        json.dumps({"variants": {
            f"facing={facing}": {"model": model_path, **rotation}
            for facing, rotation in FACINGS[:4]
        }}, ensure_ascii=False, indent=2) + "\n")

    # bbmodel 里内嵌的那张贴图导出来当方块贴图
    texture = data["textures"][0]["source"]
    png = base64.b64decode(texture.split(",", 1)[1])
    (ASSETS / "textures" / "block" / "signal_controller.png").write_bytes(png)


def item_model(name: str, parent: str):
    (ASSETS / "models" / "item" / f"{name}.json").write_text(
        json.dumps({"parent": parent}, indent=2) + "\n")


def generate_item_models():
    """物品栏图标单独做一份「贴在方块南面」的模型，别跟着世界里的灯片跑到方块外。"""
    for pattern, _zh, _kind, _colours in PATTERNS:
        # 读秒的图标模型在 generate_countdown_assets 里做好了，这里只补物品模型
        if pattern != "countdown":
            icon = icon_model(pattern)
            (ASSETS / "models" / "item" / f"signal_plate_icon_{pattern}.json").write_text(
                json.dumps(icon, ensure_ascii=False, indent=2) + "\n")
        name = "signal_plate" if pattern == "circle" else f"signal_plate_{pattern}"
        item_model(name, f"{MOD_ID}:item/signal_plate_icon_{pattern}")
    item_model("signal_controller", f"{MOD_ID}:block/signal_controller")
    for tool in ("signal_wand", "signal_wrench"):
        (ASSETS / "models" / "item" / f"{tool}.json").write_text(
            json.dumps({"parent": "item/handheld",
                        "textures": {"layer0": f"{MOD_ID}:item/{tool}"}}, indent=2) + "\n")


def generate_lang():
    zh = {
        "itemGroup.mtr_d74f.traffic": "津仔的交通灯：与时俱进",
        "block.mtr_d74f.signal_plate": "交通灯灯片",
        "block.mtr_d74f.signal_controller": "交通灯控制盒",
        "item.mtr_d74f.signal_plate": "交通灯灯片",
        "item.mtr_d74f.signal_controller": "交通灯控制盒",
        "item.mtr_d74f.signal_wand": "交通灯调试棒",
        "item.mtr_d74f.signal_wand.tip.1": "右键控制盒：开始绑定（再点它一次结束绑定）",
        "item.mtr_d74f.signal_wand.tip.2": "绑好以后右键灯位：把灯位绑到这个控制盒",
        "item.mtr_d74f.signal_wand.tip.3": "潜行右键控制盒：设相位数量与每相位秒数",
        "item.mtr_d74f.signal_wand.bound": "正在绑定控制盒：%s, %s, %s",
        "item.mtr_d74f.signal_wrench": "交通灯扳手",
        "item.mtr_d74f.signal_wrench.tip.1": "右键灯位：绑定的切相位，装饰模式的换颜色",
        "item.mtr_d74f.signal_wrench.tip.2": "潜行右键灯位：打开灯片设置（图案/形态/颜色）",
        "item.mtr_d74f.signal_controller.tip.1": "每个控制盒各管各的灯位，互不干扰",
        "item.mtr_d74f.signal_controller.tip.2": "拿调试棒右键它开始绑定灯位",
        "item.mtr_d74f.signal_plate.tip.1": "先放红绿灯灯壳，再把灯片贴在它前面",
        "item.mtr_d74f.signal_plate.tip.2": "形态：竖型/横型、左右钛、美式（纽约）",
        "screen.mtr_d74f.controller": "相位与时间设置",
        "screen.mtr_d74f.plate": "灯片设置",
        "gui.mtr_d74f.phases": "相位数量",
        "gui.mtr_d74f.phase": "相位 %s",
        "gui.mtr_d74f.cycle": "周期(现实秒)",
        "gui.mtr_d74f.green": "绿灯(现实秒)",
        "gui.mtr_d74f.yellow": "黄灯(现实秒)",
        "gui.mtr_d74f.hint": "秒数按现实时间算（60 秒就是现实 60 秒）；每相位绿灯 → 黄灯 → 红灯，走完轮到下一相位",
        "gui.mtr_d74f.pattern": "图案",
        "gui.mtr_d74f.form": "形态",
        "gui.mtr_d74f.phase_of": "第几相位",
        "gui.mtr_d74f.plates_count": "已绑定：%s 个灯位",
        "gui.mtr_d74f.plates_none": "未绑定灯位，请先用调试棒绑定灯位",
        "gui.mtr_d74f.round": "整轮 %s 秒",
        "gui.mtr_d74f.tip.1": "使用扳手可以调整灯片相位，如需使用相位功能，",
        "gui.mtr_d74f.tip.2": "请使用扳手在装饰模式下调整图案和形态后再用调试棒绑定",
        "gui.mtr_d74f.count_seconds": "读秒秒数",
        "gui.mtr_d74f.count_decoration": "装饰模式：读秒就显示这个数字，点保存生效",
        "gui.mtr_d74f.count_bound_hint": "读秒：绿灯/黄灯跟着相位倒数，红灯数到下一次绿灯",
        "gui.mtr_d74f.manual_colour": "装饰颜色",
        "gui.mtr_d74f.save": "保存",
        "gui.mtr_d74f.close": "关闭",
        "gui.mtr_d74f.bound": "已绑定控制盒：颜色跟着相位走，用扳手切相位",
        "gui.mtr_d74f.unbound": "装饰模式：颜色用扳手换，也可以点下面选",
        "message.mtr_d74f.saved": "已保存：%s 个相位，整轮 %s 秒",
        "message.mtr_d74f.manual_colour": "装饰颜色：%s",
        "message.mtr_d74f.plate_info": "相位 %s/%s · %s · 本相位剩 %s 秒",
        "message.mtr_d74f.no_controller": "装饰模式（还没绑定控制盒）",
        "message.mtr_d74f.applied": "灯片已更新：%s · %s · 第 %s 相位",
        "message.mtr_d74f.bind_start": "开始绑定：拿这根调试棒右键要接的灯位",
        "message.mtr_d74f.bind_end": "已结束绑定",
        "message.mtr_d74f.bind_need_controller": "请先用调试棒右键一个控制盒开始绑定",
        "message.mtr_d74f.bind_other": "请先解绑上一个控制箱",
        "message.mtr_d74f.bind_missing": "控制盒不在了，绑定已失效",
        "message.mtr_d74f.plate_bound": "灯位已绑到这个控制盒，用扳手设置第几相位",
        "message.mtr_d74f.plate_unbound": "灯位已解绑，现在是装饰模式",
        "message.mtr_d74f.already_bound": "这个灯位绑在别的控制箱上，请先解绑上一个控制箱",
        "message.mtr_d74f.phase_set": "灯位相位：第 %s / %s 个",
        "message.mtr_d74f.controller_removed": "控制盒没了，%s 个灯位回到装饰模式",
        "text.mtr_d74f.colour.red": "红灯",
        "text.mtr_d74f.colour.yellow": "黄灯",
        "text.mtr_d74f.colour.green": "绿灯",
        "text.mtr_d74f.colour.flash": "黄闪",
        "text.mtr_d74f.colour.green_flash": "绿闪",
    }
    for pattern, name, _kind, _colours in PATTERNS:
        zh[f"text.mtr_d74f.pattern.{pattern}"] = name
        if pattern != "circle":
            zh[f"item.mtr_d74f.signal_plate_{pattern}"] = f"交通灯灯片（{name}）"
    for form_id, name in FORMS_ZH:
        zh[f"text.mtr_d74f.form.{form_id}"] = name

    en = {
        "itemGroup.mtr_d74f.traffic": "JINZAI Traffic Lights: Timely Advance",
        "block.mtr_d74f.signal_plate": "Traffic Light Plate",
        "block.mtr_d74f.signal_controller": "Traffic Light Controller",
        "item.mtr_d74f.signal_plate": "Traffic Light Plate",
        "item.mtr_d74f.signal_controller": "Traffic Light Controller",
        "item.mtr_d74f.signal_wand": "Traffic Light Wand",
        "item.mtr_d74f.signal_wand.tip.1": "Right click a controller: start binding (click again to finish)",
        "item.mtr_d74f.signal_wand.tip.2": "Then right click a plate: bind it to that controller",
        "item.mtr_d74f.signal_wand.tip.3": "Sneak + right click a controller: set phases and timings",
        "item.mtr_d74f.signal_wand.bound": "Binding controller: %s, %s, %s",
        "item.mtr_d74f.signal_wrench": "Traffic Light Wrench",
        "item.mtr_d74f.signal_wrench.tip.1": "Right click a plate: bound = next phase, decorative = next colour",
        "item.mtr_d74f.signal_wrench.tip.2": "Sneak + right click a plate: open plate settings",
        "item.mtr_d74f.signal_controller.tip.1": "Every controller only drives its own plates",
        "item.mtr_d74f.signal_controller.tip.2": "Right click it with the wand to start binding",
        "item.mtr_d74f.signal_plate.tip.1": "Place the traffic light housing first, then stick the plate on its front",
        "item.mtr_d74f.signal_plate.tip.2": "Forms: vertical / horizontal, left-right, American (New York)",
        "screen.mtr_d74f.controller": "Phases & Timings",
        "screen.mtr_d74f.plate": "Plate Settings",
        "gui.mtr_d74f.phases": "Phases",
        "gui.mtr_d74f.phase": "Phase %s",
        "gui.mtr_d74f.cycle": "Cycle (real s)",
        "gui.mtr_d74f.green": "Green (real s)",
        "gui.mtr_d74f.yellow": "Yellow (real s)",
        "gui.mtr_d74f.hint": "Times are real seconds (60 s = 60 real seconds); each phase runs green -> yellow -> red",
        "gui.mtr_d74f.pattern": "Pattern",
        "gui.mtr_d74f.form": "Form",
        "gui.mtr_d74f.phase_of": "Phase",
        "gui.mtr_d74f.plates_count": "Bound plates: %s",
        "gui.mtr_d74f.plates_none": "No plate bound yet, bind one with the wand first",
        "gui.mtr_d74f.round": "Round: %s s",
        "gui.mtr_d74f.tip.1": "Use the wrench to change a plate's phase; for phases,",
        "gui.mtr_d74f.tip.2": "first set pattern and form in decorative mode, then bind with the wand",
        "gui.mtr_d74f.count_seconds": "Countdown",
        "gui.mtr_d74f.count_decoration": "Decorative mode: the plate shows this number, press Save",
        "gui.mtr_d74f.count_bound_hint": "Countdown: green/yellow count down with the phase, red counts to the next green",
        "gui.mtr_d74f.manual_colour": "Colour",
        "gui.mtr_d74f.save": "Save",
        "gui.mtr_d74f.close": "Close",
        "gui.mtr_d74f.bound": "Bound to a controller: colour follows the phase, use the wrench to switch",
        "gui.mtr_d74f.unbound": "Decorative mode: cycle the colour with the wrench or pick one below",
        "message.mtr_d74f.saved": "Saved: %s phases, %s s per full round",
        "message.mtr_d74f.manual_colour": "Decorative colour: %s",
        "message.mtr_d74f.plate_info": "Phase %s/%s · %s · %s s left in this phase",
        "message.mtr_d74f.no_controller": "Decorative mode (no controller bound yet)",
        "message.mtr_d74f.applied": "Plate updated: %s · %s · phase %s",
        "message.mtr_d74f.bind_start": "Binding started: right click the plates you want with this wand",
        "message.mtr_d74f.bind_end": "Binding finished",
        "message.mtr_d74f.bind_need_controller": "Right click a controller with the wand first",
        "message.mtr_d74f.bind_other": "Unbind the previous controller first",
        "message.mtr_d74f.bind_missing": "That controller is gone, binding cleared",
        "message.mtr_d74f.plate_bound": "Plate bound to this controller, use the wrench to pick its phase",
        "message.mtr_d74f.plate_unbound": "Plate unbound, back to decorative mode",
        "message.mtr_d74f.already_bound": "This plate belongs to another controller, unbind the previous one first",
        "message.mtr_d74f.phase_set": "Plate phase: %s / %s",
        "message.mtr_d74f.controller_removed": "Controller removed, %s plates went back to decorative mode",
        "text.mtr_d74f.colour.red": "Red",
        "text.mtr_d74f.colour.yellow": "Yellow",
        "text.mtr_d74f.colour.green": "Green",
        "text.mtr_d74f.colour.flash": "Flashing Yellow",
        "text.mtr_d74f.colour.green_flash": "Flashing Green",
    }
    for pattern, _name, _kind, _colours in PATTERNS:
        en[f"text.mtr_d74f.pattern.{pattern}"] = pattern.replace("_", " ").title()
        if pattern != "circle":
            en[f"item.mtr_d74f.signal_plate_{pattern}"] = f"Traffic Light Plate ({pattern.replace('_', ' ').title()})"
    for form_id, name in FORMS_EN:
        en[f"text.mtr_d74f.form.{form_id}"] = name

    for name, data in (("zh_cn", zh), ("en_us", en)):
        (ASSETS / "lang" / f"{name}.json").write_text(
            json.dumps(data, ensure_ascii=False, indent=2) + "\n")


# 形态名：顺序跟 Java 里的 PlateForm 一样（老的两个名字排前面，界面上已经不显示了）
FORMS_ZH = [
    ("vertical", "竖型"),
    ("horizontal", "横型"),
    ("pedestrian", "人行道"),
    ("pedestrian_side", "左右人行道"),
    ("left_right", "左右钛"),
    ("american", "美式"),
    ("countdown", "读秒"),
]
FORMS_EN = [
    ("vertical", "Vertical"),
    ("horizontal", "Horizontal"),
    ("pedestrian", "Pedestrian"),
    ("pedestrian_side", "Pedestrian Side"),
    ("left_right", "Left-Right"),
    ("american", "American"),
    ("countdown", "Countdown"),
]


def generate_data():
    for block in ("signal_plate", "signal_controller"):
        loot = {
            "type": "minecraft:block",
            "pools": [{
                "rolls": 1,
                "bonus_rolls": 0,
                "entries": [{"type": "minecraft:item", "name": f"{MOD_ID}:{block}"}],
                "conditions": [{"condition": "minecraft:survives_explosion"}],
            }],
        }
        (DATA / "loot_tables" / "blocks" / f"{block}.json").write_text(
            json.dumps(loot, ensure_ascii=False, indent=2) + "\n")

    plate = {
        "type": "minecraft:crafting_shapeless",
        "ingredients": [
            {"item": "minecraft:glass"},
            {"item": "minecraft:iron_ingot"},
            {"item": "minecraft:redstone"},
        ],
        "result": {"item": f"{MOD_ID}:signal_plate", "count": 4},
    }
    (DATA / "recipes" / "signal_plate.json").write_text(
        json.dumps(plate, ensure_ascii=False, indent=2) + "\n")

    controller = {
        "type": "minecraft:crafting_shaped",
        "pattern": ["IRI", "RGR", "IRI"],
        "key": {
            "I": {"item": "minecraft:iron_ingot"},
            "R": {"item": "minecraft:redstone"},
            "G": {"item": "minecraft:glass"},
        },
        "result": {"item": f"{MOD_ID}:signal_controller", "count": 1},
    }
    (DATA / "recipes" / "signal_controller.json").write_text(
        json.dumps(controller, ensure_ascii=False, indent=2) + "\n")

    wand = {
        "type": "minecraft:crafting_shapeless",
        "ingredients": [
            {"item": "minecraft:stick"},
            {"item": "minecraft:redstone"},
        ],
        "result": {"item": f"{MOD_ID}:signal_wand", "count": 1},
    }
    (DATA / "recipes" / "signal_wand.json").write_text(
        json.dumps(wand, ensure_ascii=False, indent=2) + "\n")

    wrench = {
        "type": "minecraft:crafting_shaped",
        "pattern": ["I ", "S ", " S"],
        "key": {
            "I": {"item": "minecraft:iron_ingot"},
            "S": {"item": "minecraft:stick"},
        },
        "result": {"item": f"{MOD_ID}:signal_wrench", "count": 1},
    }
    (DATA / "recipes" / "signal_wrench.json").write_text(
        json.dumps(wrench, ensure_ascii=False, indent=2) + "\n")


def print_shapes():
    """打印 Java 里要用的轮廓箱（朝北、贴在南面，超出格子的部分裁到 0~16）。

    注意：碰撞箱按用户要求「保持原位」，一直留在方块内（z 15.85~15.95），
    不跟着灯面模型跑到方块外的 28.95 / 20.95。
    """
    print('            // count / countdown')
    print('            case "countdown":\n'
          '                return new double[]{2.2, 3.0, 15.85, 14.0, 12.9, 15.95};')
    for kind, forms in LAYOUTS.items():
        if kind == "count":
            continue
        for form_id, layout in forms.items():
            if form_id == "american":
                boxes = [ny_symbol("red")[0], ny_symbol("green")[0]]
            else:
                boxes = [layout["slots"][name] for name in layout["slots"]]
            xs = [b[0] for b in boxes] + [b[2] for b in boxes]
            ys = [b[1] for b in boxes] + [b[3] for b in boxes]
            z1, z2 = ICON_Z
            box = (max(0.0, round(min(xs), 4)), max(0.0, round(min(ys), 4)), z1,
                   min(16.0, round(max(xs), 4)), min(16.0, round(max(ys), 4)), z2)
            print(f'            // {kind} / {form_id}')
            print(f'            case "{form_id}":\n'
                  f'                return new double[]{{{box[0]}, {box[1]}, {box[2]}, '
                  f'{box[3]}, {box[4]}, {box[5]}}};')


WAND_SRC = ROOT / "tools" / "src_models" / "traffic_baton_1.png"
WRENCH_SRC = ROOT / "tools" / "src_models" / "traffic_wrench_1.png"


def copy_tool_textures():
    """工具贴图：调试棒用 traffic_baton_1.png，扳手用 traffic_wrench_1.png，原样替换。"""
    target_dir = ASSETS / "textures" / "item"
    target_dir.mkdir(parents=True, exist_ok=True)
    for source, name in ((WAND_SRC, "signal_wand.png"), (WRENCH_SRC, "signal_wrench.png")):
        if source.exists():
            shutil.copyfile(source, target_dir / name)


def main():
    unpack_sources()
    clean()
    made = copy_textures()
    flashes = make_green_flash()
    generate_models()
    generate_blockstate()
    generate_controller()
    generate_item_models()
    generate_lang()
    generate_data()
    copy_tool_textures()
    print("原样复制贴图", len(made), "张；绿闪", flashes, "张；方块模型",
          sum(len(valid_forms(p[0])) for p in PATTERNS) * len(COLOURS),
          "个")
    print_shapes()


if __name__ == "__main__":
    main()
