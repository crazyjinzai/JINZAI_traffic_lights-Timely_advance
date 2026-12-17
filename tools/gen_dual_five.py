#!/usr/bin/env python3
"""双组合 / 五灯式两个新图案的模型、blockstate、物品模型和语言文件。

用户这一轮的要求：
  * 双组合：两列三行（红 / 黄 / 绿三行，每行两盏箭头灯并排），
    六个箭头组合：左转和直行、左转和右转、直行和右转、掉头和左转、掉头和直行、双直行；
    形态：双组合 / 双组合（计时）；灯位和读秒跟车行灯一样（红/黄/绿/黄闪/绿闪）。
  * 五灯式：横排五格，第一格红圆盘、第二格黄圆盘、后三格绿灯箭头，
    两个箭头组合：左转+直行+右转、掉头+左转+直行；
    形态：横型 / 横型（计时）；灯位和读秒跟车行灯一样。
  * 只加图案，不加用户发来的模型灯壳；
  * 模型位置按 Z 轴 28.95 对齐（跟四灯式 / 圆盘那套薄片一样，0.1 厚）。

灯位坐标直接从用户上传的两个参考模型量出来（只取灯面方块的 x / y，Z 统一改到 28.95）：
  * 双组合参考 jinzai_traffic_light_c22.bbmodel：
    两列 x 11~17（第一 / 左列）和 x -1~5（第二 / 右列）；
    三行 y 13~19（红）、y 5~11（黄）、y -3~3（绿）。
  * 五灯式参考 jinzai_traffic_light_h38.bbmodel：
    五格 x 23~29、14~20、5~11、-4~2、-13~-7（玩家视角从左到右），y 5~11。

贴图全部复用现有的（箭头红/黄/绿/黄闪/绿闪、圆盘红/黄/黄闪），不新增 png；
只新增模型、blockstate 条目、物品模型和语言。
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "jinzai_timely_advance"
BLOCKSTATES = ASSETS / "blockstates" / "jinzai_timely_advance_plate.json"
LANG_DIR = ASSETS / "lang"
MOD_ID = "jinzai_timely_advance"

COLOURS = ["red", "red_flash", "yellow", "green", "flash", "green_flash"]
FACINGS = [("north", {}), ("east", {"y": 90}), ("south", {"y": 180}),
           ("west", {"y": 270}), ("up", {"x": 270}), ("down", {"x": 90})]
# blockstate 里现有全部基础形态都要有条目（状态属性是全局的，缺条目会紫黑块）
FORM_IDS = ["vertical", "horizontal", "pedestrian", "pedestrian_side",
            "left_right", "american", "countdown", "prompt", "four_light",
            "dual_combo"]

Z1, Z2 = 28.95, 29.05
LENS_UV = [0, 0, 6, 6]

DISPLAY = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.6, 0.6, 0.6]},
    "ground": {"translation": [0, 3, 0], "scale": [0.3, 0.3, 0.3]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.4, 0.4, 0.4]},
}
CREDIT = ("双组合 / 五灯式灯位照用户上传的 c22 / h38 模型量取，只加灯面图案，不带灯壳；"
          "Z 轴 28.95，贴图复用现有箭头与圆盘贴图")

# 箭头 id -> 现有贴图前缀
ARROW_TEX = {
    "left": "signal_plate_left",
    "straight": "signal_plate_straight",
    "right": "signal_plate_right",
    "uturn": "signal_plate_uturn",
}

# ---------------------------------------------------------------- 双组合 ----
# id -> (第一格 / 左列箭头, 第二格 / 右列箭头)
DUAL_COMBOS = {
    "dual_combo_ls": ("left", "straight"),    # 左转和直行
    "dual_combo_lr": ("left", "right"),       # 左转和右转
    "dual_combo_sr": ("straight", "right"),   # 直行和右转
    "dual_combo_ul": ("uturn", "left"),       # 掉头和左转
    "dual_combo_us": ("uturn", "straight"),   # 掉头和直行
    "dual_combo_ss": ("straight", "straight"),  # 双直行
}
# 玩家视角从左到右：第一列在 x 11~17，第二列在 x -1~5
DUAL_COLUMNS = [(11, 17), (-1, 5)]
DUAL_ROWS = {"red": (13, 19), "yellow": (5, 11), "green": (-3, 3)}
# 灯位颜色 -> (亮哪一行, 用哪套贴图颜色)
DUAL_COLOUR = {
    "red": ("red", "red"),
    "red_flash": ("red", "red_flash"),
    "yellow": ("yellow", "yellow"),
    "flash": ("yellow", "flash"),
    "green": ("green", "green"),
    "green_flash": ("green", "green_flash"),
}
DUAL_MODEL_FORM = "dual_combo"

# ---------------------------------------------------------------- 五灯式 ----
# id -> 后面三格（第 3 / 4 / 5 格）从左到右的箭头
FIVE_COMBOS = {
    "five_light_lsr": ("left", "straight", "right"),   # 左转+直行+右转
    "five_light_uls": ("uturn", "left", "straight"),   # 掉头+左转+直行
}
# 五格 x 范围（玩家视角从左到右），y 5~11
FIVE_X = [(23, 29), (14, 20), (5, 11), (-4, 2), (-13, -7)]
FIVE_Y = (5, 11)
FIVE_MODEL_FORM = "horizontal"

ZH = {
    "text." + MOD_ID + ".pattern.dual_combo": "双组合",
    "text." + MOD_ID + ".pattern.five_light": "五灯式",
    "text." + MOD_ID + ".form.dual_combo": "双组合",
    "text." + MOD_ID + ".form.dual_combo_timed": "双组合（计时）",
    "text." + MOD_ID + ".arrow.dual_ls": "左转和直行",
    "text." + MOD_ID + ".arrow.dual_lr": "左转和右转",
    "text." + MOD_ID + ".arrow.dual_sr": "直行和右转",
    "text." + MOD_ID + ".arrow.dual_ul": "掉头和左转",
    "text." + MOD_ID + ".arrow.dual_us": "掉头和直行",
    "text." + MOD_ID + ".arrow.dual_ss": "双直行",
    "text." + MOD_ID + ".arrow.five_lsr": "左转+直行+右转",
    "text." + MOD_ID + ".arrow.five_uls": "掉头+左转+直行",
    "gui." + MOD_ID + ".lamp_tab.hint": "黄闪只管黄灯，绿灯最后 5 秒固定闪绿",
}
EN = {
    "text." + MOD_ID + ".pattern.dual_combo": "Dual Combo",
    "text." + MOD_ID + ".pattern.five_light": "Five-Light",
    "text." + MOD_ID + ".form.dual_combo": "Dual Combo",
    "text." + MOD_ID + ".form.dual_combo_timed": "Dual Combo (countdown)",
    "text." + MOD_ID + ".arrow.dual_ls": "Left + Straight",
    "text." + MOD_ID + ".arrow.dual_lr": "Left + Right",
    "text." + MOD_ID + ".arrow.dual_sr": "Straight + Right",
    "text." + MOD_ID + ".arrow.dual_ul": "U-turn + Left",
    "text." + MOD_ID + ".arrow.dual_us": "U-turn + Straight",
    "text." + MOD_ID + ".arrow.dual_ss": "Straight + Straight",
    "text." + MOD_ID + ".arrow.five_lsr": "Left + Straight + Right",
    "text." + MOD_ID + ".arrow.five_uls": "U-turn + Left + Straight",
    "gui." + MOD_ID + ".lamp_tab.hint": "Green flashes for its last 5 s",
}


def element(box, tex):
    x1, y1, x2, y2 = box
    return {
        "from": [x1, y1, Z1],
        "to": [x2, y2, Z2],
        "faces": {
            "north": {"uv": LENS_UV, "texture": tex},
            "south": {"uv": LENS_UV, "texture": tex},
        },
    }


def model(elements, textures, particle):
    return {
        "credit": CREDIT,
        "ambientocclusion": False,
        "textures": {**textures, "particle": particle},
        "elements": elements,
        "display": DISPLAY,
    }


def write_model(name, data):
    path = ASSETS / "models" / "block" / name
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def generate_dual_models():
    for pattern_id, (first, second) in DUAL_COMBOS.items():
        for colour in COLOURS:
            row, tex_colour = DUAL_COLOUR[colour]
            y1, y2 = DUAL_ROWS[row]
            elements = []
            textures = {}
            for i, (arrow, (x1, x2)) in enumerate(zip((first, second), DUAL_COLUMNS)):
                key = f"lens{i + 1}"
                textures[key] = f"{MOD_ID}:block/{ARROW_TEX[arrow]}_{tex_colour}"
                elements.append(element((x1, y1, x2, y2), f"#{key}"))
            write_model(f"signal_plate_{pattern_id}_{colour}_{DUAL_MODEL_FORM}.json",
                        model(elements, textures, textures["lens1"]))


def generate_five_models():
    for pattern_id, arrows in FIVE_COMBOS.items():
        for colour in COLOURS:
            y1, y2 = FIVE_Y
            if colour in ("red", "red_flash", "yellow", "flash"):
                # 红灯 / 红闪画在第一格红圆盘，黄灯 / 黄闪画在第二格黄圆盘
                which = 0 if colour in ("red", "red_flash") else 1
                x1, x2 = FIVE_X[which]
                tex = f"{MOD_ID}:block/signal_plate_circle_{colour}"
                write_model(f"signal_plate_{pattern_id}_{colour}_{FIVE_MODEL_FORM}.json",
                            model([element((x1, y1, x2, y2), "#lens")], {"lens": tex}, tex))
                continue
            tex_colour = "green" if colour == "green" else "green_flash"
            elements = []
            textures = {}
            for i, arrow in enumerate(arrows):
                key = f"lens{i + 1}"
                textures[key] = f"{MOD_ID}:block/{ARROW_TEX[arrow]}_{tex_colour}"
                x1, x2 = FIVE_X[2 + i]
                elements.append(element((x1, y1, x2, y2), f"#{key}"))
            write_model(f"signal_plate_{pattern_id}_{colour}_{FIVE_MODEL_FORM}.json",
                        model(elements, textures, textures["lens1"]))


def generate_item_models():
    item_dir = ASSETS / "models" / "item"
    item_dir.mkdir(parents=True, exist_ok=True)
    for pattern_id in list(DUAL_COMBOS) + list(FIVE_COMBOS):
        (item_dir / f"jinzai_timely_advances_{pattern_id}.json").write_text(json.dumps({
            "parent": "item/generated",
            "textures": {"layer0": f"{MOD_ID}:item/customized_indicator_light"},
        }, indent=2) + "\n", encoding="utf-8")


def generate_blockstate():
    data = json.loads(BLOCKSTATES.read_text(encoding="utf-8"))
    variants = data["variants"]

    def existing_model(pattern_id, colour, facing, preferred_form):
        for form_id in (preferred_form, "vertical", "horizontal", "four_light",
                        "prompt", "pedestrian"):
            key = f"colour={colour},facing={facing},form={form_id},pattern={pattern_id}"
            if key in variants:
                return variants[key]["model"]
        return None

    existing_patterns = sorted({k.split("pattern=")[1].split(",")[0] for k in variants} -
                               set(DUAL_COMBOS) - set(FIVE_COMBOS))

    # 1) 新图案：所有颜色 × 所有基础形态 × 所有朝向都填上
    for pattern_id, model_form in [(p, DUAL_MODEL_FORM) for p in DUAL_COMBOS] + \
                                  [(p, FIVE_MODEL_FORM) for p in FIVE_COMBOS]:
        for colour in COLOURS:
            for form_id in FORM_IDS:
                for facing, rotation in FACINGS:
                    key = f"colour={colour},facing={facing},form={form_id},pattern={pattern_id}"
                    entry = {
                        "model": f"{MOD_ID}:block/signal_plate_{pattern_id}_{colour}_{model_form}"
                    }
                    entry.update(rotation)
                    variants[key] = entry

    # 2) 老图案也要补上新加的基础形态 dual_combo（缺条目会紫黑块），沿用竖型那个模型
    for pattern_id in existing_patterns:
        for colour in COLOURS:
            for facing, rotation in FACINGS:
                key = f"colour={colour},facing={facing},form=dual_combo,pattern={pattern_id}"
                if key in variants:
                    continue
                fallback = existing_model(pattern_id, colour, facing, "vertical")
                if fallback is None:
                    continue
                entry = {"model": fallback}
                entry.update(rotation)
                variants[key] = entry

    BLOCKSTATES.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def add_lang():
    zh = dict(ZH)
    en = dict(EN)
    for pattern_id in list(DUAL_COMBOS) + list(FIVE_COMBOS):
        zh[f"item.{MOD_ID}.jinzai_timely_advances_{pattern_id}"] = "自定义指示灯"
        en[f"item.{MOD_ID}.jinzai_timely_advances_{pattern_id}"] = "Custom Indicator Light"
    for file_name, updates in (("zh_cn.json", zh), ("en_us.json", en)):
        path = LANG_DIR / file_name
        data = json.loads(path.read_text(encoding="utf-8"))
        data.update(updates)
        path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def main():
    generate_dual_models()
    generate_five_models()
    generate_item_models()
    generate_blockstate()
    add_lang()
    print(f"双组合 {len(DUAL_COMBOS)} 组 / 五灯式 {len(FIVE_COMBOS)} 组：模型、blockstate、语言已生成")


if __name__ == "__main__":
    main()
