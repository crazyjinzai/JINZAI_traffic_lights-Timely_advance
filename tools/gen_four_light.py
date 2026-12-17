#!/usr/bin/env python3
"""四灯式与人行道（三灯式）两种新图案的模型、blockstate、物品模型和语言文件。

用户这一轮的要求：
  * 四灯式：第一格红灯、第二格黄灯、第三四格是两盏绿色箭头灯，
    箭头组合有 4 种：直行+左转、直行+右转、掉头+左转、掉头+直行；
  * 人行道（三灯式）：第一格红灯人、第二格绿灯人、第三格双位倒计时；
  * 只加图案，不加用户发来的模型灯壳；
  * 摆放参考上传的模型：四灯式按 Z 轴 28.95 对齐（h18 的四格从左到右 x -8~25、
    y 5~11），人行道三灯式按 Z 轴 20.95 对齐（r12 的三格 x 5~11、
    y 1~7 / 9~15 / 17~23，从上到下 红 / 绿 / 倒计时）；
  * 倒计时数字是渲染时现画的（CountdownPlateRenderer），这里只生成灯面薄片模型。

贴图全部复用现有的：红灯 / 黄灯圆盘、左右直行掉头箭头、行人红绿人，
不新增 png；只新增模型、blockstate 条目、物品模型和语言。
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "jinzai_timely_advance"
BLOCKSTATES = ASSETS / "blockstates" / "jinzai_timely_advance_plate.json"
LANG_DIR = ASSETS / "lang"
MOD_ID = "jinzai_timely_advance"

# 图案 id -> {颜色: [(灯位, 贴图)]}
# 四灯式按用户草图：红灯、黄灯、第三格、第四格（玩家视角从左到右）
FOUR_LIGHT_SLOTS = {
    "red": (19, 5, 25, 11),
    "yellow": (10, 5, 16, 11),
    "green1": (1, 5, 7, 11),
    "green2": (-8, 5, -2, 11),
}
# 箭头组合：第三格、第四格各画哪个箭头
FOUR_LIGHT_ARROWS = {
    "sl": ("left", "straight"),      # 直行+左转
    "sr": ("straight", "right"),     # 直行+右转
    "ul": ("uturn", "left"),         # 掉头+左转
    "us": ("uturn", "straight"),     # 掉头+直行
}
ARROW_TEX = {
    "left": "signal_plate_left",
    "straight": "signal_plate_straight",
    "right": "signal_plate_right",
    "uturn": "signal_plate_uturn",
}

# 人行道三灯式（r12）：从上到下 红人 / 绿人 / 倒计时
PED_THREE_SLOTS = {
    "red": (5, 17, 11, 23),
    "green": (5, 9, 11, 15),
    "count": (5, 1, 11, 7),
}

FOUR_Z = (28.95, 29.05)
PED_THREE_Z = (20.95, 21.05)
LENS_UV = [0, 0, 6, 6]

FACINGS = [("north", {}), ("east", {"y": 90}), ("south", {"y": 180}),
           ("west", {"y": 270}), ("up", {"x": 270}), ("down", {"x": 90})]
FORM_IDS = ["vertical", "horizontal", "pedestrian", "pedestrian_side",
            "left_right", "american", "countdown", "prompt", "four_light"]
COLOURS = ["red", "yellow", "green", "flash", "green_flash"]

DISPLAY = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.6, 0.6, 0.6]},
    "ground": {"translation": [0, 3, 0], "scale": [0.3, 0.3, 0.3]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.4, 0.4, 0.4]},
}
CREDIT = "四灯式 / 人行道三灯式灯位照用户上传的 h18 / r12 模型量取，只加灯面图案，不带灯壳；四灯式 Z 轴 28.95，人行道三灯式 Z 轴 20.95"


def element(box, z1, z2, tex):
    x1, y1, x2, y2 = box
    return {
        "from": [x1, y1, z1],
        "to": [x2, y2, z2],
        "faces": {
            "north": {"uv": LENS_UV, "texture": tex},
            "south": {"uv": LENS_UV, "texture": tex},
        },
    }


def model(elements, textures):
    return {
        "credit": CREDIT,
        "ambientocclusion": False,
        "textures": textures,
        "elements": elements,
        "display": DISPLAY,
    }


def write_model(name, data):
    path = ASSETS / "models" / "block" / name
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def generate_four_light_models():
    z1, z2 = FOUR_Z
    for arrow_id, (first, second) in FOUR_LIGHT_ARROWS.items():
        pattern_id = f"four_light_{arrow_id}"
        for colour in COLOURS:
            if colour == "red":
                tex = f"{MOD_ID}:block/signal_plate_circle_red"
                els = [element(FOUR_LIGHT_SLOTS["red"], z1, z2, "#lens")]
            elif colour == "yellow":
                tex = f"{MOD_ID}:block/signal_plate_circle_yellow"
                els = [element(FOUR_LIGHT_SLOTS["yellow"], z1, z2, "#lens")]
            elif colour == "flash":
                tex = f"{MOD_ID}:block/signal_plate_circle_flash"
                els = [element(FOUR_LIGHT_SLOTS["yellow"], z1, z2, "#lens")]
            else:
                suffix = "green" if colour == "green" else "green_flash"
                tex1 = f"{MOD_ID}:block/{ARROW_TEX[first]}_{suffix}"
                tex2 = f"{MOD_ID}:block/{ARROW_TEX[second]}_{suffix}"
                textures = {"lens1": tex1, "lens2": tex2, "particle": tex1}
                els = [
                    element(FOUR_LIGHT_SLOTS["green1"], z1, z2, "#lens1"),
                    element(FOUR_LIGHT_SLOTS["green2"], z1, z2, "#lens2"),
                ]
                write_model(f"signal_plate_{pattern_id}_{colour}_four_light.json",
                            model(els, textures))
                continue
            textures = {"lens": tex, "particle": tex}
            write_model(f"signal_plate_{pattern_id}_{colour}_four_light.json",
                        model(els, textures))


def generate_ped_three_models():
    z1, z2 = PED_THREE_Z
    for colour in COLOURS:
        if colour in ("red", "yellow", "flash"):
            tex = f"{MOD_ID}:block/signal_plate_pedestrian_red"
            els = [element(PED_THREE_SLOTS["red"], z1, z2, "#lens")]
        elif colour == "green":
            tex = f"{MOD_ID}:block/signal_plate_pedestrian_green"
            els = [element(PED_THREE_SLOTS["green"], z1, z2, "#lens")]
        else:
            tex = f"{MOD_ID}:block/signal_plate_pedestrian_green_flash"
            els = [element(PED_THREE_SLOTS["green"], z1, z2, "#lens")]
        textures = {"lens": tex, "particle": tex}
        write_model(f"signal_plate_pedestrian_three_{colour}_vertical.json",
                    model(els, textures))


def add_blockstate_entries():
    data = json.loads(BLOCKSTATES.read_text(encoding="utf-8"))
    variants = data["variants"]
    new_patterns = [f"four_light_{a}" for a in FOUR_LIGHT_ARROWS] + ["pedestrian_three"]
    for pattern_id in new_patterns:
        four = pattern_id.startswith("four_light")
        for colour in COLOURS:
            for form_id in FORM_IDS:
                model_form = "four_light" if four else "vertical"
                for facing, rotation in FACINGS:
                    key = f"colour={colour},facing={facing},form={form_id},pattern={pattern_id}"
                    entry = {"model": f"{MOD_ID}:block/signal_plate_{pattern_id}_{colour}_{model_form}"}
                    entry.update(rotation)
                    variants[key] = entry
    # 老图案也要有 form=four_light 的条目（状态属性是全局的，缺条目会紫黑块）：
    # 直接沿用它们 form=vertical 那个模型
    existing = sorted({k.split("pattern=")[1].split(",")[0] for k in variants
                       if "pattern=" in k} - set(new_patterns))
    for pattern_id in existing:
        for colour in COLOURS:
            for facing, rotation in FACINGS:
                vertical_key = f"colour={colour},facing={facing},form=vertical,pattern={pattern_id}"
                if vertical_key not in variants:
                    continue
                key = f"colour={colour},facing={facing},form=four_light,pattern={pattern_id}"
                entry = dict(variants[vertical_key])
                entry.update(rotation)
                variants[key] = entry
    BLOCKSTATES.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def generate_item_models():
    ids = [f"four_light_{a}" for a in FOUR_LIGHT_ARROWS] + ["pedestrian_three"]
    item_dir = ASSETS / "models" / "item"
    for pattern_id in ids:
        path = item_dir / f"jinzai_timely_advances_{pattern_id}.json"
        path.write_text(json.dumps({
            "parent": "item/generated",
            "textures": {"layer0": f"{MOD_ID}:item/customized_indicator_light"},
        }, indent=2) + "\n", encoding="utf-8")


def add_lang():
    zh = {
        f"text.{MOD_ID}.pattern.four_light": "四灯式",
        f"text.{MOD_ID}.pattern.four_light.with": "%s（%s）",
        f"text.{MOD_ID}.arrow.sl": "直行+左转",
        f"text.{MOD_ID}.arrow.sr": "直行+右转",
        f"text.{MOD_ID}.arrow.ul": "掉头+左转",
        f"text.{MOD_ID}.arrow.us": "掉头+直行",
        f"text.{MOD_ID}.pattern.pedestrian_three": "人行道（三灯式）",
        f"text.{MOD_ID}.form.four_light": "模型",
        f"text.{MOD_ID}.form.four_light_timed": "模型（计时）",
        f"gui.{MOD_ID}.arrow": "箭头",
    }
    en = {
        f"text.{MOD_ID}.pattern.four_light": "Four-Light",
        f"text.{MOD_ID}.pattern.four_light.with": "%s (%s)",
        f"text.{MOD_ID}.arrow.sl": "Straight + Left",
        f"text.{MOD_ID}.arrow.sr": "Straight + Right",
        f"text.{MOD_ID}.arrow.ul": "U-turn + Left",
        f"text.{MOD_ID}.arrow.us": "U-turn + Straight",
        f"text.{MOD_ID}.pattern.pedestrian_three": "Pedestrian (3-Lamp)",
        f"text.{MOD_ID}.form.four_light": "Model",
        f"text.{MOD_ID}.form.four_light_timed": "Model (countdown)",
        f"gui.{MOD_ID}.arrow": "Arrows",
    }
    ids = [f"four_light_{a}" for a in FOUR_LIGHT_ARROWS] + ["pedestrian_three"]
    for pattern_id in ids:
        zh[f"item.{MOD_ID}.jinzai_timely_advances_{pattern_id}"] = "自定义指示灯"
        en[f"item.{MOD_ID}.jinzai_timely_advances_{pattern_id}"] = "Custom Indicator Light"
    for file_name, updates in (("zh_cn.json", zh), ("en_us.json", en)):
        path = LANG_DIR / file_name
        data = json.loads(path.read_text(encoding="utf-8"))
        data.update(updates)
        path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def main():
    generate_four_light_models()
    generate_ped_three_models()
    add_blockstate_entries()
    generate_item_models()
    add_lang()
    print("four_light / pedestrian_three 资源生成完毕")


if __name__ == "__main__":
    main()
