#!/usr/bin/env python3
"""自行车道 / 公交车道两种新图案的贴图、模型、blockstate、物品模型、语言文件。

用户这一轮的要求：
  * 自行车道（bike_lane）：1 绿、2 黄、3 红；
  * 公交车道（bus_lane / brt）：1 红、2 黄、3 绿；
  * 灯位与「圆盘」完全一样（竖型上红中黄下绿，横型左红中黄右绿），
    模型位置按 Z 轴 28.95 对齐（跟圆盘那套薄片一模一样，0.1 厚）；
  * 形态包含竖型、横型，以及它们的「（计时）」版（计时版模型跟普通版同一个）。

贴图处理：
  * 用户给的三张 png 一个像素不改，直接复制当红 / 黄 / 绿；
  * 黄闪、绿闪照现有做法：亮的那一帧 + 一帧全透明，.mcmeta frametime=10，
    就是亮一下灭一下的闪，不另画暗色。

只做「新增」，已经存在的文件（圆盘、左转、提示语等）一个都不碰，
blockstate 与语言文件是在现有的基础上往里加条目。
"""
import json
import shutil
import zipfile
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
UPLOADS = Path("/workspace/uploads")
SRC_ROOT = ROOT / "tools" / "src_models"
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "jinzai_timely_advance"
BLOCKSTATES = ASSETS / "blockstates" / "jinzai_timely_advance_plate.json"
LANG_DIR = ASSETS / "lang"
MOD_ID = "jinzai_timely_advance"

# 图案 id -> (中文, 英文, 源码压缩包, 源文件目录名, {颜色: 源文件名})
PATTERNS = [
    ("bike_lane", "自行车道", "Bike Lane", "自行车道.zip", "自行车道",
     {"green": "bike_lane_1.png", "yellow": "bike_lane_2.png", "red": "bike_lane_3.png"}),
    ("bus_lane", "公交车道", "Bus Lane", "公交车道.zip", "公交车道",
     {"red": "brt_1.png", "yellow": "brt_2.png", "green": "brt_3.png"}),
]

COLOURS = ["red", "yellow", "green", "flash", "green_flash"]
# 闪烁贴图由哪张静态图派生
FLASH_FROM = {"flash": "yellow", "green_flash": "green"}

# 灯位（跟圆盘一模一样，坐标照用户文件，未缩放）
SLOTS_VERTICAL = {"red": (5, 13, 11, 19), "yellow": (5, 5, 11, 11), "green": (5, -3, 11, 3)}
SLOTS_HORIZONTAL = {"red": (14, 5, 20, 11), "yellow": (5, 5, 11, 11), "green": (-4, 5, 2, 11)}
# 用户要求：模型位置按 Z 轴 28.95 对齐
FAR_Z = (28.95, 29.05)
# 物品栏图标贴在方块南面，不跑出方块
ICON_Z = (15.85, 15.95)
LENS_UV = [0, 0, 6, 6]

FACINGS = [("north", {}), ("east", {"y": 90}), ("south", {"y": 180}),
           ("west", {"y": 270}), ("up", {"x": 270}), ("down", {"x": 90})]
# blockstate 里八种形态都要有条目（老存档可能存着别的形态），没模型的回落到竖型
FORM_IDS = ["vertical", "horizontal", "pedestrian", "pedestrian_side",
            "left_right", "american", "countdown", "prompt"]

DISPLAY = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.6, 0.6, 0.6]},
    "ground": {"translation": [0, 3, 0], "scale": [0.3, 0.3, 0.3]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.4, 0.4, 0.4]},
}
CREDIT = "图案贴图来自用户提供的自行车道 / 公交车道 png，灯位与深度照圆盘（Z 轴 28.95）对齐，未缩放"


def unpack(pattern_id: str, zip_name: str, dir_name: str) -> Path:
    """把用户上传的压缩包解到 tools/src_models/ 下（跟其它图案的源文件放一起）。"""
    target = SRC_ROOT / dir_name
    target.mkdir(parents=True, exist_ok=True)
    archive = UPLOADS / zip_name
    if archive.exists():
        with zipfile.ZipFile(archive) as z:
            for name in z.namelist():
                if name.endswith("/"):
                    continue
                (target / Path(name).name).write_bytes(z.read(name))
    if not any(target.glob("*.png")):
        raise SystemExit(f"缺源贴图：{target}")
    return target


def flash_frames(source: Path, target: Path):
    """闪烁贴图：第一帧亮着，第二帧整张透明，两帧循环（跟现有的黄闪 / 绿闪一个做法）。"""
    frame = Image.open(source).convert("RGBA")
    blank = Image.new("RGBA", frame.size, (0, 0, 0, 0))
    strip = Image.new("RGBA", (frame.width, frame.height * 2), (0, 0, 0, 0))
    strip.paste(frame, (0, 0))
    strip.paste(blank, (0, frame.height))
    strip.save(target)
    target.with_name(target.name + ".mcmeta").write_text(
        json.dumps({"animation": {"frametime": 10}}, indent=1) + "\n")


def copy_textures(pattern_id: str, sources: dict, src_dir: Path):
    """红 / 黄 / 绿原样复制，黄闪 / 绿闪由它们派生。"""
    tex_dir = ASSETS / "textures" / "block"
    tex_dir.mkdir(parents=True, exist_ok=True)
    for colour, file_name in sources.items():
        shutil.copyfile(src_dir / file_name, tex_dir / f"signal_plate_{pattern_id}_{colour}.png")
    for flash, base in FLASH_FROM.items():
        flash_frames(tex_dir / f"signal_plate_{pattern_id}_{base}.png",
                     tex_dir / f"signal_plate_{pattern_id}_{flash}.png")


def plate_model(pattern_id: str, colour: str, form_id: str) -> dict:
    """一块灯片：只画该亮的那一格，位置跟圆盘一样。"""
    z1, z2 = FAR_Z
    slots = SLOTS_VERTICAL if form_id == "vertical" else SLOTS_HORIZONTAL
    # 黄闪亮的是黄灯那格，绿闪亮的是绿灯那格
    slot = {"flash": "yellow", "green_flash": "green"}.get(colour, colour)
    x1, y1, x2, y2 = slots[slot]
    tex = f"{MOD_ID}:block/signal_plate_{pattern_id}_{colour}"
    return {
        "credit": CREDIT,
        "ambientocclusion": False,
        "textures": {"lens": tex, "particle": tex},
        "elements": [{
            "from": [x1, y1, z1],
            "to": [x2, y2, z2],
            "faces": {
                "north": {"uv": LENS_UV, "texture": "#lens"},
                "south": {"uv": LENS_UV, "texture": "#lens"},
            },
        }],
        "display": DISPLAY,
    }


def icon_model(pattern_id: str) -> dict:
    """物品栏图标：竖型三个灯位都亮着各自的颜色。"""
    z1, z2 = ICON_Z
    textures = {}
    elements = []
    for slot, (x1, y1, x2, y2) in SLOTS_VERTICAL.items():
        textures[f"lens_{slot}"] = f"{MOD_ID}:block/signal_plate_{pattern_id}_{slot}"
        elements.append({
            "from": [x1, y1, z1],
            "to": [x2, y2, z2],
            "faces": {
                "north": {"uv": LENS_UV, "texture": f"#lens_{slot}"},
                "south": {"uv": LENS_UV, "texture": f"#lens_{slot}"},
            },
        })
    textures["particle"] = f"{MOD_ID}:block/signal_plate_{pattern_id}_red"
    return {
        "credit": CREDIT,
        "ambientocclusion": False,
        "textures": textures,
        "elements": elements,
        "display": DISPLAY,
    }


def generate_models(pattern_id: str):
    block_dir = ASSETS / "models" / "block"
    item_dir = ASSETS / "models" / "item"
    block_dir.mkdir(parents=True, exist_ok=True)
    item_dir.mkdir(parents=True, exist_ok=True)
    for colour in COLOURS:
        for form_id in ("vertical", "horizontal"):
            path = block_dir / f"signal_plate_{pattern_id}_{colour}_{form_id}.json"
            path.write_text(json.dumps(plate_model(pattern_id, colour, form_id),
                                       ensure_ascii=False, indent=2) + "\n")
    (item_dir / f"signal_plate_icon_{pattern_id}.json").write_text(
        json.dumps(icon_model(pattern_id), ensure_ascii=False, indent=2) + "\n")
    # 物品模型照现有的做法：统一用 item/generated + 那张通用图标
    (item_dir / f"jinzai_timely_advances_{pattern_id}.json").write_text(json.dumps({
        "parent": "item/generated",
        "textures": {"layer0": f"{MOD_ID}:item/customized_indicator_light"},
    }, indent=2) + "\n")


def generate_blockstate(pattern_id: str):
    data = json.loads(BLOCKSTATES.read_text(encoding="utf-8"))
    variants = data["variants"]
    for colour in COLOURS:
        for form_id in FORM_IDS:
            model_form = form_id if form_id in ("vertical", "horizontal") else "vertical"
            for facing, rotation in FACINGS:
                key = f"colour={colour},facing={facing},form={form_id},pattern={pattern_id}"
                entry = {"model": f"{MOD_ID}:block/signal_plate_{pattern_id}_{colour}_{model_form}"}
                entry.update(rotation)
                variants[key] = entry
    BLOCKSTATES.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n")


def add_lang(pattern_id: str, zh: str, en: str):
    updates = {
        "zh_cn.json": {
            f"text.{MOD_ID}.pattern.{pattern_id}": zh,
            f"item.{MOD_ID}.jinzai_timely_advances_{pattern_id}": "自定义指示灯",
        },
        "en_us.json": {
            f"text.{MOD_ID}.pattern.{pattern_id}": en,
            f"item.{MOD_ID}.jinzai_timely_advances_{pattern_id}": "Custom Indicator Light",
        },
    }
    for file_name, keys in updates.items():
        path = LANG_DIR / file_name
        data = json.loads(path.read_text(encoding="utf-8"))
        data.update(keys)
        path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n")


def main():
    for pattern_id, zh, en, zip_name, dir_name, sources in PATTERNS:
        src_dir = unpack(pattern_id, zip_name, dir_name)
        copy_textures(pattern_id, sources, src_dir)
        generate_models(pattern_id)
        generate_blockstate(pattern_id)
        add_lang(pattern_id, zh, en)
        print(f"{pattern_id}: 贴图 {len(COLOURS)} 张、模型 10 个、blockstate 条目已加")


if __name__ == "__main__":
    main()
