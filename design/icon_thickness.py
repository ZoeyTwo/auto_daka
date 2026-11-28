# -*- coding: utf-8 -*-
"""「勾号 B 细线墨勾」笔画粗细档位预览。

只改勾的粗细，其余（米白渐变底、勾形状、朱砂点位置）保持不变。
注意：这里按自适应图标「可见区 72dp」为准，1dp = 可见区宽度的 1/72。
输出到桌面「全勤 图标-粗细档位」。
"""
import math
import os

from PIL import Image, ImageDraw, ImageFont

from icon_options import W, S, gradient, radial_glow, squircle_mask, clip_squircle
from icon_options_v2 import draw_stroke, const

OUT_DIR = r"D:\MyFiles\Code\auto_daka\design\previews\4-勾粗细"
FONT_BOLD = r"C:\Windows\Fonts\msyhbd.ttc"
FONT_REG = r"C:\Windows\Fonts\msyh.ttc"

CHECK = [(0.255, 0.545), (0.435, 0.715), (0.765, 0.325)]
DOT = (0.825, 0.265)
DOT_R = 0.024          # 占可见区宽度的比例（1.728dp）
CURRENT_DP = 4.4       # 当前线上版本（第 3 档）


def render(stroke_dp):
    frac = stroke_dp / 72.0
    bg = gradient(W, [(0.0, (0xF7, 0xF4, 0xED)), (1.0, (0xEC, 0xE6, 0xDA))],
                  angle_deg=135).convert("RGBA")
    bg.alpha_composite(radial_glow(W, (W * 0.20, W * 0.05), W * 0.80, (255, 255, 255, 140)))
    pts = [(x * W, y * W) for x, y in CHECK]
    draw_stroke(bg, pts, const(frac * W), (0x17, 0x15, 0x1C))
    cx, cy, r = DOT[0] * W, DOT[1] * W, DOT_R * W
    ImageDraw.Draw(bg).ellipse([cx - r, cy - r, cx + r, cy + r], fill=(0xE5, 0x4B, 0x3C, 255))
    return clip_squircle(bg, squircle_mask(W)).resize((S, S), Image.LANCZOS)


def contact_sheet(items, path, cols=5):
    cell_w, cell_h = 224, 300
    pad = 34
    header = 66
    rows = (len(items) + cols - 1) // cols
    total_w = pad * 2 + cell_w * cols
    total_h = header + sum(r * cell_h + 26 for r in (rows, rows)) + pad
    sheet = Image.new("RGB", (total_w, total_h), (0xF2, 0xF2, 0xF5))
    d = ImageDraw.Draw(sheet)
    f_title = ImageFont.truetype(FONT_BOLD, 24)
    f_label = ImageFont.truetype(FONT_REG, 18)
    d.text((pad, 18), "全勤 · 勾的粗细档位（浅色背景 / 深色背景）", font=f_title, fill=(30, 30, 34))
    y = header
    for bg_color in ((0xF2, 0xF2, 0xF5), (0x1A, 0x1B, 0x24)):
        block_h = rows * cell_h + 26
        sheet.paste(Image.new("RGB", (total_w, block_h), bg_color), (0, y))
        text_color = (70, 70, 78) if bg_color[0] > 200 else (216, 216, 226)
        for i, (ic, label, sub) in enumerate(items):
            r, c = divmod(i, cols)
            cx = pad + cell_w * c
            cy = y + 16 + r * cell_h
            big = ic.resize((164, 164), Image.LANCZOS)
            sheet.paste(big, (cx + (cell_w - 164) // 2, cy), big)
            mid = ic.resize((72, 72), Image.LANCZOS)
            sheet.paste(mid, (cx + cell_w // 2 - 72 - 8, cy + 172), mid)
            small = ic.resize((44, 44), Image.LANCZOS)
            sheet.paste(small, (cx + cell_w // 2 + 8, cy + 183), small)
            d.text((cx + (cell_w - 164) // 2, cy + 246), label, font=f_label, fill=text_color)
            d.text((cx + (cell_w - 164) // 2, cy + 268), sub, font=f_label,
                   fill=text_color[:3] + (200,) if len(text_color) == 3 else text_color)
        y += block_h
    sheet.save(path)


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    levels = [
        (3.6, "档位1 3.6dp", "原细线（参考）"),
        (4.0, "档位2 4.0dp", "比原细线粗 11%"),
        (4.4, "档位3 4.4dp", "现在线上版"),
        (4.8, "档位4 4.8dp", "比现在粗 9%"),
        (5.2, "档位5 5.2dp", "比现在粗 18%"),
    ]
    items = []
    for dp, label, sub in levels:
        icon = render(dp)
        icon.save(os.path.join(OUT_DIR, f"{label}.png"))
        items.append((icon, label, sub))
    contact_sheet(items, os.path.join(OUT_DIR, "全部档位-预览.png"))
    print("已生成：", OUT_DIR)


if __name__ == "__main__":
    main()
