#!/usr/bin/env python3
"""r47 新增资源：

1. 红闪（RED_FLASH）：每个图案的红色贴图复制出一份两帧动画（红 + 透明），
   复制所有引用了 red 的方块模型、在 blockstate 里补上 colour=red_flash；
2. 过街按钮：模型 / 贴图从「津仔的交通灯」源文件的 jinzai_traffic_annex_9 搬过来，
   配上 blockstate、物品模型、掉落表、配方；
3. 语言文件补上这一轮新增的文字。
"""
import json
import shutil
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "jinzai_timely_advance"
DATA = ROOT / "src" / "main" / "resources" / "data" / "jinzai_timely_advance"
SRC_BUTTON = ROOT / "tools" / "src_models" / "过街按钮"
MOD_ID = "jinzai_timely_advance"


def replace_red(value: str) -> str:
    return value.replace("_red", "_red_flash", 1)


def generate_red_flash():
    tex_dir = ASSETS / "textures" / "block"
    made_tex = 0
    for src in sorted(tex_dir.glob("*_red*.png")):
        if "_red_flash" in src.name:
            continue
        target = tex_dir / replace_red(src.name)
        frame = Image.open(src).convert("RGBA")
        blank = Image.new("RGBA", frame.size, (0, 0, 0, 0))
        strip = Image.new("RGBA", (frame.width, frame.height * 2), (0, 0, 0, 0))
        strip.paste(frame, (0, 0))
        strip.paste(blank, (0, frame.height))
        strip.save(target)
        target.with_name(target.name + ".mcmeta").write_text(
            json.dumps({"animation": {"frametime": 10}}, indent=1) + "\n")
        made_tex += 1

    blockstate_path = ASSETS / "blockstates" / "jinzai_timely_advance_plate.json"
    data = json.loads(blockstate_path.read_text(encoding="utf-8"))
    variants = data["variants"]
    model_dir = ASSETS / "models" / "block"
    made_models = set()
    for key in [k for k in variants if "colour=red," in k]:
        new_key = key.replace("colour=red,", "colour=red_flash,", 1)
        entry = dict(variants[key])
        old_model = entry["model"]
        new_model = replace_red(old_model)
        entry["model"] = new_model
        variants[new_key] = entry
        if new_model in made_models:
            continue
        made_models.add(new_model)
        old_file = model_dir / (old_model.split(":")[1].split("/", 1)[1] + ".json")
        new_file = model_dir / (new_model.split(":")[1].split("/", 1)[1] + ".json")
        model = json.loads(old_file.read_text(encoding="utf-8"))

        def patch(node):
            if isinstance(node, dict):
                return {k: patch(v) for k, v in node.items()}
            if isinstance(node, list):
                return [patch(v) for v in node]
            if isinstance(node, str) and node.startswith(MOD_ID + ":block/") and "_red" in node:
                return replace_red(node)
            return node

        model = patch(model)
        new_file.write_text(json.dumps(model, ensure_ascii=False, indent=2) + "\n")
    blockstate_path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n")
    print(f"红闪：贴图 {made_tex} 张，模型 {len(made_models)} 个，blockstate {len(variants)} 条")


def generate_crossing_button():
    src_model = json.loads((SRC_BUTTON / "jinzai_traffic_annex_9.json")
                           .read_text(encoding="utf-8"))
    new_texture = f"{MOD_ID}:block/crossing_button"
    src_model["credit"] = "过街按钮模型与贴图来自「津仔的交通灯」源文件的 jinzai_traffic_annex_9，未作改动"
    src_model["textures"] = {"0": new_texture, "particle": new_texture}
    (ASSETS / "models" / "block" / "crossing_button.json").write_text(
        json.dumps(src_model, ensure_ascii=False, indent=2) + "\n")

    shutil.copyfile(SRC_BUTTON / "jinzai_traffic_annex_9.png",
                    ASSETS / "textures" / "block" / "crossing_button.png")

    blockstate = {
        "variants": {
            "facing=north": {"model": f"{MOD_ID}:block/crossing_button"},
            "facing=east": {"model": f"{MOD_ID}:block/crossing_button", "y": 90},
            "facing=south": {"model": f"{MOD_ID}:block/crossing_button", "y": 180},
            "facing=west": {"model": f"{MOD_ID}:block/crossing_button", "y": 270},
        }
    }
    (ASSETS / "blockstates" / "jinzai_timely_advance_crossing_button.json").write_text(
        json.dumps(blockstate, ensure_ascii=False, indent=2) + "\n")

    (ASSETS / "models" / "item" / "jinzai_timely_advance_crossing_button.json").write_text(
        json.dumps({"parent": f"{MOD_ID}:block/crossing_button"}, indent=2) + "\n")

    loot_dir = DATA / "loot_tables" / "blocks"
    loot_dir.mkdir(parents=True, exist_ok=True)
    (loot_dir / "jinzai_timely_advance_crossing_button.json").write_text(
        json.dumps({
            "type": "minecraft:block",
            "pools": [{
                "rolls": 1,
                "bonus_rolls": 0,
                "entries": [{
                    "type": "minecraft:item",
                    "name": f"{MOD_ID}:jinzai_timely_advance_crossing_button",
                }],
                "conditions": [{"condition": "minecraft:survives_explosion"}],
            }],
        }, indent=2) + "\n")

    recipe_dir = DATA / "recipes"
    recipe_dir.mkdir(parents=True, exist_ok=True)
    (recipe_dir / "jinzai_timely_advance_crossing_button.json").write_text(
        json.dumps({
            "type": "minecraft:crafting_shaped",
            "pattern": [" I ", "RBR"],
            "key": {
                "I": {"item": "minecraft:iron_ingot"},
                "R": {"item": "minecraft:redstone"},
                "B": {"item": "minecraft:stone_button"},
            },
            "result": {
                "item": f"{MOD_ID}:jinzai_timely_advance_crossing_button",
                "count": 1,
            },
        }, indent=2) + "\n")
    print("过街按钮资源完成")


def update_lang():
    zh_add = {
        "block.jinzai_timely_advance.jinzai_timely_advance_crossing_button": "过街按钮",
        "item.jinzai_timely_advance.jinzai_timely_advance_crossing_button": "过街按钮",
        "gui.jinzai_timely_advance.crossing": "过街",
        "gui.jinzai_timely_advance.infinite": "无限",
        "gui.jinzai_timely_advance.red_flash_5s": "红灯结束前5秒是否闪烁",
        "gui.jinzai_timely_advance.red_flash_5s.hint": "红灯最后 5 秒闪烁",
        "gui.jinzai_timely_advance.red_yellow_5s": "红灯结束前是否亮黄灯",
        "gui.jinzai_timely_advance.red_yellow_5s.hint": "开内置倒计时或红闪时不可用",
        "text.jinzai_timely_advance.lens.mixed": "混合",
        "text.jinzai_timely_advance.colour.red_flash": "红闪",
        "message.jinzai_timely_advance.crossing_button_bound": "已绑定过街按钮",
        "message.jinzai_timely_advance.crossing_button_unbound": "已解除过街按钮",
        "message.jinzai_timely_advance.crossing_button_already_bound": "此过街按钮已被其他控制箱绑定",
    }
    en_add = {
        "block.jinzai_timely_advance.jinzai_timely_advance_crossing_button": "Crossing Button",
        "item.jinzai_timely_advance.jinzai_timely_advance_crossing_button": "Crossing Button",
        "gui.jinzai_timely_advance.crossing": "Crossing",
        "gui.jinzai_timely_advance.infinite": "Infinite",
        "gui.jinzai_timely_advance.red_flash_5s": "Red flashes for its last 5 s",
        "gui.jinzai_timely_advance.red_flash_5s.hint": "Last 5 s of red flashes",
        "gui.jinzai_timely_advance.red_yellow_5s": "Yellow for last 5 s of red",
        "gui.jinzai_timely_advance.red_yellow_5s.hint": "Off when countdown or red flash is on",
        "text.jinzai_timely_advance.lens.mixed": "Mixed",
        "text.jinzai_timely_advance.colour.red_flash": "Flashing Red",
        "message.jinzai_timely_advance.crossing_button_bound": "Crossing button bound",
        "message.jinzai_timely_advance.crossing_button_unbound": "Crossing button unbound",
        "message.jinzai_timely_advance.crossing_button_already_bound": "This crossing button is bound to another controller",
    }
    for file_name, additions in (("zh_cn.json", zh_add), ("en_us.json", en_add)):
        path = ASSETS / "lang" / file_name
        data = json.loads(path.read_text(encoding="utf-8"))
        data.update(additions)
        path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n")
    print("语言文件更新完成")


if __name__ == "__main__":
    generate_red_flash()
    generate_crossing_button()
    update_lang()
