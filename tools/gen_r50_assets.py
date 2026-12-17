#!/usr/bin/env python3
"""r50 新增资源：红黄同亮（RED_YELLOW）。

用户这一轮的要求：
  * 「红灯最后 5 秒亮黄灯」改成红灯和黄灯同时亮起（类似英国），而不是只亮黄灯；
  * 所以新增一种灯色 red_yellow：模型里红灯格和黄灯格一起画出来，贴图分别沿用
    现有的红灯贴图和黄灯贴图，不新画 png。

做法：
  * 从现有全部 colour=red 的方块模型出发，拼上对应 colour=yellow 模型的那几格
    （黄灯格元素），得到 xxx_red_yellow_xxx 模型；
  * 人行道 / 读秒 / 提示语这些不是车行灯的图案不会出现红黄同亮，它们的
    colour=red_yellow 直接沿用红灯模型，保证 blockstate 里每个组合都不缺；
  * 在 blockstate 里为每个 colour=red 的变体补一条 colour=red_yellow。
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "jinzai_timely_advance"
BLOCKSTATES = ASSETS / "blockstates" / "jinzai_timely_advance_plate.json"
MODEL_DIR = ASSETS / "models" / "block"

# 车行灯图案（跟 Java 里 PlatePattern 的 vehicle = true 一致）
VEHICLE_PATTERNS = {
    "circle", "left", "straight", "right", "uturn", "bike_lane", "bus_lane",
    "straight_right", "straight_left", "uturn_left", "bike_lane_left",
    "four_light_sl", "four_light_sr", "four_light_ul", "four_light_us",
    "dual_combo_ls", "dual_combo_lr", "dual_combo_sr",
    "dual_combo_ul", "dual_combo_us", "dual_combo_ss",
    "five_light_lsr", "five_light_uls",
}

CREDIT = ("红黄同亮：红灯格与黄灯格同时画出来，贴图分别沿用红灯、黄灯原贴图，未新画贴图；"
          "灯位位置与原模型一致")


def model_file(ref: str) -> Path:
    # "jinzai_timely_advance:block/signal_plate_circle_red_vertical" -> models/block/...json
    name = ref.split(":", 1)[1].split("/", 1)[1]
    return MODEL_DIR / (name + ".json")


def yellow_ref(ref: str) -> str:
    return ref.replace("_red", "_yellow", 1)


def red_yellow_ref(ref: str) -> str:
    return ref.replace("_red", "_red_yellow", 1)


def merge_models(red_ref: str, yellow_ref_: str, new_ref: str) -> dict:
    red_model = json.loads(model_file(red_ref).read_text(encoding="utf-8"))
    yellow_model = json.loads(model_file(yellow_ref_).read_text(encoding="utf-8"))

    textures = dict(red_model.get("textures", {}))
    yellow_tex = yellow_model.get("textures", {})
    # 黄灯模型里除 particle 之外的贴图都加 _y 后缀，免得和红灯的贴图键撞名
    rename = {}
    for key, value in yellow_tex.items():
        if key == "particle":
            continue
        rename[key] = key + "_y"
        textures[key + "_y"] = value
    if "particle" not in textures and "particle" in yellow_tex:
        textures["particle"] = yellow_tex["particle"]

    elements = list(red_model.get("elements", []))
    for element in yellow_model.get("elements", []):
        cloned = json.loads(json.dumps(element))
        for face in cloned.get("faces", {}).values():
            tex = face.get("texture", "")
            if tex.startswith("#"):
                key = tex[1:]
                if key in rename:
                    face["texture"] = "#" + rename[key]
        elements.append(cloned)

    merged = dict(red_model)
    merged["textures"] = textures
    merged["elements"] = elements
    merged["credit"] = CREDIT

    target = model_file(new_ref)
    target.write_text(json.dumps(merged, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return merged


def main():
    blockstate_path = BLOCKSTATES
    data = json.loads(blockstate_path.read_text(encoding="utf-8"))
    variants = data["variants"]

    made_models = set()
    reused = 0
    for key in [k for k in variants if "colour=red," in k]:
        new_key = key.replace("colour=red,", "colour=red_yellow,", 1)
        entry = dict(variants[key])
        old_ref = entry["model"]
        props = dict(part.split("=", 1) for part in key.split(","))
        pattern = props.get("pattern", "")
        if pattern in VEHICLE_PATTERNS and "_red" in old_ref:
            new_ref = red_yellow_ref(old_ref)
            entry["model"] = new_ref
            if new_ref not in made_models:
                made_models.add(new_ref)
                merge_models(old_ref, yellow_ref(old_ref), new_ref)
        else:
            # 非车行灯不会红黄同亮；沿用红灯模型，blockstate 里不缺组合
            reused += 1
        variants[new_key] = entry

    # 这个 blockstate 有一万多条变体，写成紧凑 JSON 才不会超过 2 MB
    blockstate_path.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")),
                               encoding="utf-8")
    print(f"红黄同亮：新模型 {len(made_models)} 个，沿用红灯模型 {reused} 条，"
          f"blockstate 共 {len(variants)} 条")


if __name__ == "__main__":
    main()
