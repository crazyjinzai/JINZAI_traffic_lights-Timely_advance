#!/usr/bin/env python3
"""提示语灯位（图案 = prompt）的贴图 / 模型 / blockstate / 物品图标。

按用户这一轮的要求做的：
  * 贴图原样搬：提示语__2_.zip 里的四张字（trompt_01 红、trompt_02a 绿、
    trompt_02 绿闪动画、trompt_03 黄）一个像素都不改，.mcmeta 也一起带过来；
  * 只加「灯位图案」，不加 r12a 的模型灯壳：显示面照 r12a 灯壳里那块竖牌
    （x 5~11、y 0.5~31，就是 r12a 的 50814a00 那个 cube），
    深度整体挪到 Z 轴 21.79（用户要求的数值），薄片 0.1 厚；
  * 文字按原图长宽比放在竖牌中间，不变形：128 宽的图取文字实际占的像素框，
    换算成模型 UV，方块的宽度按这个比例算出来。
    所以每种颜色牌子上的字数不一样、字的大小也不一样，但都填满整块竖牌的高度。

生成的东西：
  textures/block/signal_plate_prompt_*.png（+ 绿闪的 .mcmeta）
  models/block/signal_plate_prompt_*.json
  models/item/signal_plate_icon_prompt.json、models/item/jinzai_timely_advances_prompt.json
  blockstates 里 pattern=prompt 的条目（其它图案的条目原样保留）
"""
import json
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
SRC_DIR = ROOT / "tools" / "src_models" / "提示语"
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "jinzai_timely_advance"
BLOCKSTATES = ASSETS / "blockstates" / "jinzai_timely_advance_plate.json"
MOD_ID = "jinzai_timely_advance"

# 颜色 -> (源文件, 目标贴图名)；绿闪用用户给的动画文件，不再自己压暗做闪烁
TEXTURES = {
    "red": ("trompt_01.png", "signal_plate_prompt_red"),
    "yellow": ("trompt_03.png", "signal_plate_prompt_yellow"),
    "green": ("trompt_02a.png", "signal_plate_prompt_green"),
    "green_flash": ("trompt_02.png", "signal_plate_prompt_green_flash"),
}
# 黄闪：提示语没有专门的黄闪字，装到控制盒上轮到黄闪时就用黄灯那张（静态）
FLASH_SOURCE = "yellow"

# r12a 灯壳里那块竖显示面（50814a00-0c80-25d9-a9da-d8d7e79675f7）
PANEL_X1, PANEL_X2 = 5.0, 11.0
PANEL_Y1, PANEL_Y2 = 0.5, 31.0
# 用户要求：模型位置移动到 Z 轴 21.79
FACE_Z = 21.79
PLATE_DEPTH = 0.1
# 物品栏图标贴在方块南面（跟别的灯片图标一样，不跑出方块）
ICON_Z = (15.85, 15.95)
ICON_Y1, ICON_Y2 = 1.0, 15.0

FACINGS = [("north", {}), ("east", {"y": 90}), ("south", {"y": 180}),
           ("west", {"y": 270}), ("up", {"x": 270}), ("down", {"x": 90})]
# blockstate 里六种形态都要有条目（老存档可能存着别的形态），没模型的回落到提示语形态
FORM_IDS = ["vertical", "horizontal", "pedestrian", "pedestrian_side",
            "left_right", "american", "countdown", "prompt"]
COLOUR_IDS = ["red", "yellow", "green", "flash", "green_flash"]

DISPLAY = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.6, 0.6, 0.6]},
    "ground": {"translation": [0, 3, 0], "scale": [0.3, 0.3, 0.3]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.4, 0.4, 0.4]},
}


def text_box(name: str):
    """取一张字图里文字实际占的像素框（去掉四周透明边）。

    绿闪是一竖条动画帧（128x512 = 四帧 128x128，带 .mcmeta），按第一帧算长宽比；
    别的图（比如 12x65 的注意安全）本身就是一张完整的字牌，不能当动画去裁。
    """
    image = Image.open(SRC_DIR / name).convert("RGBA")
    width, height = image.size
    animated = (SRC_DIR / (name + ".mcmeta")).exists()
    frame = image.crop((0, 0, width, width)) if animated and height > width else image
    box = frame.split()[3].getbbox()
    if box is None:
        raise SystemExit(f"{name} 是空的")
    return frame.size, box


def panel_geometry(name: str):
    """算出这块牌子在模型里的位置和 UV。

    高度占满 r12a 的竖显示面，宽度按文字本身的长宽比算，居中摆放，字不会被拉扁拉长。
    """
    (tex_w, tex_h), (bx1, by1, bx2, by2) = text_box(name)
    height = PANEL_Y2 - PANEL_Y1
    width = height * (bx2 - bx1) / (by2 - by1)
    center = (PANEL_X1 + PANEL_X2) / 2.0
    x1, x2 = center - width / 2.0, center + width / 2.0
    uv = [round(bx1 / tex_w * 16.0, 4), round(by1 / tex_h * 16.0, 4),
          round(bx2 / tex_w * 16.0, 4), round(by2 / tex_h * 16.0, 4)]
    return (round(x1, 4), round(x2, 4)), uv, (bx2 - bx1) / (by2 - by1)


def plate_element(box, uv, y1, y2, z1, z2):
    x1, x2 = box
    return {
        "from": [x1, y1, z1],
        "to": [x2, y2, z2],
        "faces": {
            "north": {"uv": uv, "texture": "#lens"},
            "south": {"uv": uv, "texture": "#lens"},
        },
    }


def copy_textures():
    made = []
    for colour, (source_name, target_name) in TEXTURES.items():
        source = SRC_DIR / source_name
        if not source.exists():
            raise SystemExit(f"缺源贴图：{source}")
        target = ASSETS / "textures" / "block" / f"{target_name}.png"
        target.write_bytes(source.read_bytes())
        meta = source.with_name(source.name + ".mcmeta")
        target_meta = target.with_name(target.name + ".mcmeta")
        if meta.exists():
            target_meta.write_bytes(meta.read_bytes())
        elif target_meta.exists():
            target_meta.unlink()
        made.append(target_name)
    return made


def generate_models():
    common = {
        "ambientocclusion": False,
        "display": DISPLAY,
    }
    for colour, (source_name, target_name) in TEXTURES.items():
        box, uv, _ratio = panel_geometry(source_name)
        texture = f"{MOD_ID}:block/{target_name}"
        model = {
            "credit": "提示语文字贴图来自用户提供的「提示语」压缩包，原样搬；"
                      "显示面照 r12a 灯壳那块竖牌（x 5~11、y 0.5~31），只把深度挪到 Z 轴 21.79，没有加灯壳本身",
            **common,
            "textures": {"lens": texture, "particle": texture},
            "elements": [plate_element(box, uv, PANEL_Y1, PANEL_Y2, FACE_Z, round(FACE_Z + PLATE_DEPTH, 4))],
        }
        (ASSETS / "models" / "block" / f"signal_plate_prompt_{colour}.json").write_text(
            json.dumps(model, ensure_ascii=False, indent=2) + "\n")

    # 黄闪：贴图借黄灯那张
    flash_source = TEXTURES[FLASH_SOURCE][0]
    box, uv, _ratio = panel_geometry(flash_source)
    texture = f"{MOD_ID}:block/{TEXTURES[FLASH_SOURCE][1]}"
    model = {
        "credit": "提示语没有专门的黄闪字，黄闪时用黄灯那张（跟相位走的时候会用到）",
        **common,
        "textures": {"lens": texture, "particle": texture},
        "elements": [plate_element(box, uv, PANEL_Y1, PANEL_Y2, FACE_Z, round(FACE_Z + PLATE_DEPTH, 4))],
    }
    (ASSETS / "models" / "block" / "signal_plate_prompt_flash.json").write_text(
        json.dumps(model, ensure_ascii=False, indent=2) + "\n")


def generate_item_models():
    """物品图标：同一块字牌缩到方块里，物品栏里能看出是一块竖牌。"""
    source_name, target_name = TEXTURES["red"]
    box, uv, _ratio = panel_geometry(source_name)
    center = (PANEL_X1 + PANEL_X2) / 2.0
    height = ICON_Y2 - ICON_Y1
    width = height * (box[1] - box[0]) / (PANEL_Y2 - PANEL_Y1)
    icon_box = (round(center - width / 2.0, 4), round(center + width / 2.0, 4))
    texture = f"{MOD_ID}:block/{target_name}"
    icon = {
        "credit": "提示语字牌（物品栏图标），贴图原样搬",
        "ambientocclusion": False,
        "textures": {"lens": texture, "particle": texture},
        "elements": [plate_element(icon_box, uv, ICON_Y1, ICON_Y2, ICON_Z[0], ICON_Z[1])],
        "display": DISPLAY,
    }
    (ASSETS / "models" / "item" / "signal_plate_icon_prompt.json").write_text(
        json.dumps(icon, ensure_ascii=False, indent=2) + "\n")
    item_model = {"parent": f"{MOD_ID}:item/signal_plate_icon_prompt"}
    (ASSETS / "models" / "item" / "jinzai_timely_advances_prompt.json").write_text(
        json.dumps(item_model, indent=2) + "\n")


def update_blockstate():
    data = json.loads(BLOCKSTATES.read_text(encoding="utf-8"))
    variants = data["variants"]
    for colour in COLOUR_IDS:
        for form_id in FORM_IDS:
            for facing, rotation in FACINGS:
                key = f"colour={colour},facing={facing},form={form_id},pattern=prompt"
                entry = {"model": f"{MOD_ID}:block/signal_plate_prompt_{colour}"}
                entry.update(rotation)
                variants[key] = entry
    BLOCKSTATES.write_text(json.dumps({"variants": variants}, ensure_ascii=False, indent=2) + "\n")
    return len(variants)


def main():
    copied = copy_textures()
    generate_models()
    generate_item_models()
    total = update_blockstate()
    print("贴图：", ", ".join(copied))
    for colour, (source_name, target_name) in TEXTURES.items():
        box, uv, ratio = panel_geometry(source_name)
        print(f"  {colour:11s} x {box[0]:>6}~{box[1]:<6} uv {uv}  (宽高比 {ratio:.4f})")
    print(f"blockstate 条目：{total}")


if __name__ == "__main__":
    main()
