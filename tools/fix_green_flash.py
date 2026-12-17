#!/usr/bin/env python3
"""把绿闪（绿闪 / 步行绿闪 / 纽约绿闪）贴图里「暗色那一帧」改成全透明。

用户的草图（b130e4ff…jpg）：
    修改前  暗色的那一帧还画着暗绿/暗灰的图案
    修改后  那几格直接空掉（透明），只留亮起的那一帧

做法：两帧动画的第二帧整张都是「调暗版」的图案（RGB 最大分量 <= 80），
把这些像素的 alpha 清成 0；亮的那一帧颜色正常，不动。

只处理名字里带 green_flash 的贴图；黄闪（flash）按用户要求保持原样。
"""
import glob
import os

from PIL import Image

BASE = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                    "src", "main", "resources", "assets",
                    "jinzai_timely_advance", "textures", "block")
DIM_MAX = 80


def main():
    for path in sorted(glob.glob(os.path.join(BASE, "*green_flash*.png"))):
        image = Image.open(path).convert("RGBA")
        pixels = image.load()
        cleared = 0
        for y in range(image.height):
            for x in range(image.width):
                red, green, blue, alpha = pixels[x, y]
                if alpha > 0 and max(red, green, blue) <= DIM_MAX:
                    pixels[x, y] = (0, 0, 0, 0)
                    cleared += 1
        if cleared:
            image.save(path)
            print(f"{os.path.basename(path)}: 清掉 {cleared} 像素")


if __name__ == "__main__":
    main()
