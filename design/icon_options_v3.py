# -*- coding: utf-8 -*-
"""「全勤」图标第三组：不用勾号，改用时钟/日历/定位等象征图形，10 个候选。

输出到桌面「全勤 图标方案3」文件夹。纯几何自绘，无第三方素材。
"""
import math
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

from icon_options import (
    W, S, SS,
    squircle_mask, gradient, radial_glow, inner_ring, clip_squircle, base_canvas,
)
from icon_options_v2 import draw_stroke, stroke_mask, bezier, const

OUT_DIR = r"D:\MyFiles\Code\auto_daka\design\previews\3-象征图形"
FONT_BOLD = r"C:\Windows\Fonts\msyhbd.ttc"
FONT_REG = r"C:\Windows\Fonts\msyh.ttc"

INK = (0x1D, 0x1B, 0x2B)


# ---------- 小工具 ----------

def ring(img, center, r, width, color, alpha=255):
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    c = (center[0] * W, center[1] * W) if center[0] < 1.5 else center
    rr = r * W if r < 1.5 else r
    d.ellipse([c[0] - rr, c[1] - rr, c[0] + rr, c[1] + rr],
              outline=(*color[:3], alpha), width=int(width * (W if width < 1.5 else 1)))
    img.alpha_composite(layer)


def pt(x, y):
    return (x * W, y * W)


def fill_mask(img, mask, color, alpha=255):
    layer = Image.new("RGBA", img.size, (*color[:3], 0))
    layer.putalpha(mask.point(lambda v: int(v * alpha / 255)))
    img.alpha_composite(layer)


def grad_mask(img, mask, stops, angle=135.0):
    g = gradient(W, stops, angle).convert("RGBA")
    g.putalpha(mask)
    img.alpha_composite(g)


def circle_mask(center, r):
    m = Image.new("L", (W, W), 0)
    c = (center[0] * W, center[1] * W)
    rr = r * W
    ImageDraw.Draw(m).ellipse([c[0] - rr, c[1] - rr, c[0] + rr, c[1] + rr], fill=255)
    return m


def rounded_mask(box, radius):
    m = Image.new("L", (W, W), 0)
    b = [box[0] * W, box[1] * W, box[2] * W, box[3] * W]
    ImageDraw.Draw(m).rounded_rectangle(b, radius=radius * W, fill=255)
    return m


def star_points(cx, cy, r_out, r_in, n=5, rot=-math.pi / 2):
    pts = []
    for i in range(n * 2):
        r = r_out if i % 2 == 0 else r_in
        a = rot + i * math.pi / n
        pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    return pts


def line(img, a, b, width, color, alpha=255):
    draw_stroke(img, [pt(*a), pt(*b)], const(width * W), color, alpha)


# ---------- 10 个候选 ----------

def icon_k_alarm():
    """K 闹钟：晨蓝渐变 + 白色闹钟线稿。"""
    bg = base_canvas([(0.0, (0x35, 0xC8, 0xFF)), (1.0, (0x2B, 0x4B, 0xFF))], 135)
    bg.alpha_composite(radial_glow(W, (W * 0.2, W * 0.05), W * 0.8, (255, 255, 255, 60)))
    cx, cy, r = 0.5, 0.565, 0.245
    ring(bg, (cx, cy), r, 0.058, (255, 255, 255))
    # 指针
    line(bg, (cx, cy), (cx, cy - 0.145), 0.050, (255, 255, 255))
    line(bg, (cx, cy), (cx + 0.125, cy + 0.055), 0.056, (255, 255, 255))
    # 闹铃
    line(bg, (0.335, 0.325), (0.275, 0.265), 0.095, (255, 255, 255))
    line(bg, (0.665, 0.325), (0.725, 0.265), 0.095, (255, 255, 255))
    # 脚
    line(bg, (0.355, 0.775), (0.30, 0.845), 0.055, (255, 255, 255))
    line(bg, (0.645, 0.775), (0.70, 0.845), 0.055, (255, 255, 255))
    return clip_squircle(bg, squircle_mask(W))


def icon_l_clockwindow():
    """L 时间窗：深底圆环 + 青柠色时间弧。"""
    bg = base_canvas([(0.0, (0x10, 0x12, 0x28)), (1.0, (0x1C, 0x12, 0x44))], 135)
    bg.alpha_composite(radial_glow(W, (W * 0.72, W * 0.2), W * 0.9, (0x6C, 0x4D, 0xFF, 70)))
    cx, cy, r = 0.5, 0.5, 0.285
    ring(bg, (cx, cy), r, 0.052, (255, 255, 255))
    # 时间弧（左下方一段）
    layer = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    box = [(cx - r) * W, (cy - r) * W, (cx + r) * W, (cy + r) * W]
    d.arc(box, 135, 235, fill=(0xD4, 0xFF, 0x3D, 255), width=int(0.052 * W))
    for a in (135, 235):
        x = (cx + r * math.cos(math.radians(a))) * W
        y = (cy + r * math.sin(math.radians(a))) * W
        rr = 0.026 * W
        d.ellipse([x - rr, y - rr, x + rr, y + rr], fill=(0xD4, 0xFF, 0x3D, 255))
    bg.alpha_composite(layer)
    ImageDraw.Draw(bg).ellipse([(cx - 0.035) * W, (cy - 0.035) * W,
                                (cx + 0.035) * W, (cy + 0.035) * W], fill=(255, 255, 255, 255))
    return clip_squircle(bg, squircle_mask(W))


def icon_m_calendar():
    """M 日历：珊瑚渐变 + 白色日历卡片。"""
    bg = base_canvas([(0.0, (0xFF, 0x6A, 0x88)), (1.0, (0xFF, 0x9A, 0x44))], 135)
    bg.alpha_composite(radial_glow(W, (W * 0.18, W * 0.05), W * 0.8, (255, 255, 255, 70)))
    # 卡片
    fill_mask(bg, rounded_mask((0.225, 0.30, 0.775, 0.745), 0.055), (255, 255, 255))
    # 装订环
    for x in (0.405, 0.595):
        line(bg, (x, 0.245), (x, 0.325), 0.032, (255, 255, 255))
    # 日期点阵 3x3，其中一个强调色
    d = ImageDraw.Draw(bg)
    for row in range(3):
        for col in range(3):
            cx = 0.5 + (col - 1) * 0.105
            cy = 0.455 + row * 0.105
            accent = (row == 1 and col == 1)
            color = (0xE5, 0x4B, 0x3C, 255) if accent else (*INK, 230)
            rr = 0.026 if not accent else 0.032
            d.ellipse([(cx - rr) * W, (cy - rr) * W, (cx + rr) * W, (cy + rr) * W], fill=color)
    return clip_squircle(bg, squircle_mask(W))


def icon_n_pin():
    """N 定位：蓝青渐变 + 白色定位图钉。"""
    bg = base_canvas([(0.0, (0x12, 0xC2, 0xE9)), (1.0, (0x3A, 0x47, 0xD5))], 135)
    bg.alpha_composite(radial_glow(W, (W * 0.2, W * 0.08), W * 0.8, (255, 255, 255, 55)))
    pin = circle_mask((0.5, 0.43), 0.178)
    poly = Image.new("L", (W, W), 0)
    ImageDraw.Draw(poly).polygon([pt(0.335, 0.485), pt(0.665, 0.485), pt(0.5, 0.815)], fill=255)
    pin = Image.fromarray(np.maximum(np.array(pin), np.array(poly)))
    hole = circle_mask((0.5, 0.43), 0.078)
    pin = Image.fromarray(np.clip(np.array(pin, np.int16) - np.array(hole, np.int16), 0, 255).astype(np.uint8))
    fill_mask(bg, pin, (255, 255, 255))
    return clip_squircle(bg, squircle_mask(W))


def icon_o_sunrise():
    """O 日出：黎明天空 + 半轮朝阳与地平线。"""
    bg = base_canvas([(0.0, (0x2E, 0x1A, 0x5E)), (1.0, (0xFF, 0x8A, 0x5B))], 100)
    bg.alpha_composite(radial_glow(W, (W * 0.5, W * 0.72), W * 0.8, (0xFF, 0xC3, 0x71, 90)))
    cx, cy, r = 0.5, 0.685, 0.195
    sun = circle_mask((cx, cy), r)
    upper = Image.new("L", (W, W), 0)
    ImageDraw.Draw(upper).rectangle([0, 0, W, cy * W], fill=255)
    sun = Image.fromarray(np.minimum(np.array(sun), np.array(upper)))
    grad_mask(bg, sun, [(0.0, (0xFF, 0xF1, 0xC0)), (1.0, (0xFF, 0xB3, 0x4D))], 90)
    # 地平线
    line(bg, (0.17, cy), (0.83, cy), 0.052, (255, 255, 255))
    # 光芒
    for a in (-90, -50, -130):
        x0 = cx + (r + 0.045) * math.cos(math.radians(a))
        y0 = cy + (r + 0.045) * math.sin(math.radians(a))
        x1 = cx + (r + 0.105) * math.cos(math.radians(a))
        y1 = cy + (r + 0.105) * math.sin(math.radians(a))
        line(bg, (x0, y0), (x1, y1), 0.030, (255, 255, 255), 220)
    return clip_squircle(bg, squircle_mask(W))


def icon_p_badge():
    """P 工牌：蓝青渐变 + 白色工牌。"""
    bg = base_canvas([(0.0, (0x4B, 0x6C, 0xFF)), (1.0, (0x00, 0xC8, 0xC0))], 135)
    bg.alpha_composite(radial_glow(W, (W * 0.15, W * 0.05), W * 0.8, (255, 255, 255, 55)))
    # 挂绳
    layer = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.arc([(0.5 - 0.115) * W, (0.20 - 0.115) * W, (0.5 + 0.115) * W, (0.20 + 0.115) * W],
          180, 360, fill=(255, 255, 255, 255), width=int(0.034 * W))
    bg.alpha_composite(layer)
    # 卡片（顶部开孔）
    card = rounded_mask((0.295, 0.335, 0.705, 0.795), 0.048)
    slot = rounded_mask((0.455, 0.372, 0.545, 0.398), 0.013)
    card = Image.fromarray(np.clip(np.array(card, np.int16) - np.array(slot, np.int16), 0, 255).astype(np.uint8))
    fill_mask(bg, card, (255, 255, 255))
    # 工牌内容
    d = ImageDraw.Draw(bg)
    d.rounded_rectangle([0.335 * W, 0.44 * W, 0.465 * W, 0.565 * W], radius=0.018 * W,
                        fill=(*INK, 235))
    d.rounded_rectangle([0.495 * W, 0.465 * W, 0.665 * W, 0.487 * W], radius=0.011 * W,
                        fill=(*INK, 225))
    d.rounded_rectangle([0.495 * W, 0.515 * W, 0.625 * W, 0.537 * W], radius=0.011 * W,
                        fill=(*INK, 150))
    d.rounded_rectangle([0.335 * W, 0.635 * W, 0.665 * W, 0.657 * W], radius=0.011 * W,
                        fill=(*INK, 110))
    d.rounded_rectangle([0.335 * W, 0.685 * W, 0.56 * W, 0.707 * W], radius=0.011 * W,
                        fill=(*INK, 80))
    return clip_squircle(bg, squircle_mask(W))


def icon_q_medal():
    """Q 奖章：深蓝底 + 金色绶带与奖章（星星镂空）。"""
    bg = base_canvas([(0.0, (0x14, 0x1B, 0x3D)), (1.0, (0x0A, 0x0E, 0x22))], 135)
    bg.alpha_composite(radial_glow(W, (W * 0.5, W * 0.62), W * 0.7, (0xFF, 0xC1, 0x4D, 60)))
    # 绶带
    ribbon = Image.new("L", (W, W), 0)
    d = ImageDraw.Draw(ribbon)
    d.polygon([pt(0.5, 0.44), pt(0.315, 0.13), pt(0.415, 0.13), pt(0.53, 0.40)], fill=255)
    d.polygon([pt(0.5, 0.44), pt(0.685, 0.13), pt(0.585, 0.13), pt(0.47, 0.40)], fill=255)
    grad_mask(bg, ribbon, [(0.0, (0xFF, 0xE0, 0x7A)), (1.0, (0xF5, 0xA6, 0x23))], 90)
    # 奖章
    medal = circle_mask((0.5, 0.60), 0.185)
    grad_mask(bg, medal, [(0.0, (0xFF, 0xE9, 0x9A)), (1.0, (0xF0, 0x9B, 0x14))], 135)
    ring(bg, (0.5, 0.60), 0.155, 0.012, (0xFF, 0xF3, 0xC9), 120)
    # 星星
    star = Image.new("L", (W, W), 0)
    ImageDraw.Draw(star).polygon(
        [(x * W, y * W) for x, y in star_points(0.5, 0.60, 0.098, 0.040)], fill=255)
    fill_mask(bg, star, (0x14, 0x1B, 0x3D))
    return clip_squircle(bg, squircle_mask(W))


def icon_r_coffee():
    """R 咖啡：暖橙渐变 + 白色咖啡杯与热气。"""
    bg = base_canvas([(0.0, (0xFF, 0xA8, 0x6B)), (1.0, (0xFF, 0x5F, 0x6D))], 135)
    bg.alpha_composite(radial_glow(W, (W * 0.18, W * 0.05), W * 0.8, (255, 255, 255, 65)))
    # 杯身
    cup = Image.new("L", (W, W), 0)
    ImageDraw.Draw(cup).polygon(
        [pt(0.355, 0.435), pt(0.615, 0.435), pt(0.595, 0.71), pt(0.375, 0.71)], fill=255)
    cup = Image.fromarray(np.maximum(np.array(cup),
                                     np.array(rounded_mask((0.355, 0.66, 0.615, 0.735), 0.037))))
    fill_mask(bg, cup, (255, 255, 255))
    # 手柄
    ring(bg, (0.645, 0.545), 0.075, 0.034, (255, 255, 255))
    # 碟
    line(bg, (0.325, 0.775), (0.655, 0.775), 0.040, (255, 255, 255))
    # 热气
    for x in (0.435, 0.5, 0.565):
        curve = bezier((x, 0.415), (x - 0.035 if x != 0.5 else x + 0.04, 0.345),
                       (x, 0.29), n=80)
        draw_stroke(bg, [(px * W, py * W) for px, py in curve], const(0.022 * W),
                    (255, 255, 255), 200, miter=False)
    return clip_squircle(bg, squircle_mask(W))


def icon_s_hourglass():
    """S 沙漏：青绿渐变 + 白色沙漏。"""
    bg = base_canvas([(0.0, (0x00, 0xC6, 0xA9)), (1.0, (0x00, 0x72, 0xFF))], 135)
    bg.alpha_composite(radial_glow(W, (W * 0.18, W * 0.05), W * 0.8, (255, 255, 255, 55)))
    # 上下横梁
    line(bg, (0.315, 0.225), (0.685, 0.225), 0.058, (255, 255, 255))
    line(bg, (0.315, 0.775), (0.685, 0.775), 0.058, (255, 255, 255))
    # 两个三角
    tri = Image.new("L", (W, W), 0)
    d = ImageDraw.Draw(tri)
    d.polygon([pt(0.375, 0.275), pt(0.625, 0.275), pt(0.5, 0.50)], fill=255)
    d.polygon([pt(0.375, 0.725), pt(0.625, 0.725), pt(0.5, 0.50)], fill=255)
    fill_mask(bg, tri, (255, 255, 255))
    return clip_squircle(bg, squircle_mask(W))


def icon_t_quan():
    """T 「全」字：橙红渐变 + 白色「全」。"""
    bg = base_canvas([(0.0, (0xFF, 0x51, 0x2F)), (1.0, (0x9B, 0x1E, 0x63))], 135)
    bg.alpha_composite(radial_glow(W, (W * 0.22, W * 0.05), W * 0.85, (255, 255, 255, 60)))
    font = ImageFont.truetype(FONT_BOLD, int(W * 0.60))
    layer = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.text((W * 0.5, W * 0.53), "全", font=font, fill=(255, 255, 255, 255), anchor="mm")
    sh = layer.filter(ImageFilter.GaussianBlur(W * 0.012))
    sh.putalpha(sh.getchannel("A").point(lambda v: int(v * 0.30)))
    bg.alpha_composite(sh, (0, int(W * 0.012)))
    bg.alpha_composite(layer)
    return clip_squircle(bg, squircle_mask(W))


# ---------- 预览拼图 ----------

def contact_sheet(items, path, cols=6):
    cell_w, cell_h = 210, 292
    pad = 34
    header = 64
    rows = (len(items) + cols - 1) // cols
    total_w = pad * 2 + cell_w * cols
    total_h = header + sum(r * cell_h + 26 for r in (rows, rows)) + pad
    sheet = Image.new("RGB", (total_w, total_h), (0xF2, 0xF2, 0xF5))
    d = ImageDraw.Draw(sheet)
    f_title = ImageFont.truetype(FONT_BOLD, 24)
    f_label = ImageFont.truetype(FONT_REG, 19)
    d.text((pad, 18), "全勤 · 非勾号方案（浅色背景 / 深色背景）", font=f_title, fill=(30, 30, 34))
    y = header
    for bg_color in ((0xF2, 0xF2, 0xF5), (0x1A, 0x1B, 0x24)):
        block_h = rows * cell_h + 26
        sheet.paste(Image.new("RGB", (total_w, block_h), bg_color), (0, y))
        text_color = (70, 70, 78) if bg_color[0] > 200 else (216, 216, 226)
        for i, (ic, label) in enumerate(items):
            r, c = divmod(i, cols)
            cx = pad + cell_w * c
            cy = y + 16 + r * cell_h
            big = ic.resize((156, 156), Image.LANCZOS)
            sheet.paste(big, (cx + (cell_w - 156) // 2, cy), big)
            center_x = cx + cell_w // 2
            s1 = ic.resize((52, 52), Image.LANCZOS)
            sheet.paste(s1, (center_x - 52 - 8, cy + 164), s1)
            s2 = ic.resize((36, 36), Image.LANCZOS)
            sheet.paste(s2, (center_x + 8, cy + 172), s2)
            d.text((cx + (cell_w - 172) // 2, cy + 228), label, font=f_label, fill=text_color)
        y += block_h
    sheet.save(path)


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    items = [
        ("方案K 闹钟", icon_k_alarm()),
        ("方案L 时间窗", icon_l_clockwindow()),
        ("方案M 日历", icon_m_calendar()),
        ("方案N 定位", icon_n_pin()),
        ("方案O 日出", icon_o_sunrise()),
        ("方案P 工牌", icon_p_badge()),
        ("方案Q 奖章", icon_q_medal()),
        ("方案R 咖啡", icon_r_coffee()),
        ("方案S 沙漏", icon_s_hourglass()),
        ("方案T 全字", icon_t_quan()),
    ]
    previews = []
    for label, img in items:
        icon = img.resize((S, S), Image.LANCZOS)
        icon.save(os.path.join(OUT_DIR, label + ".png"))
        previews.append((icon, label))
    contact_sheet(previews, os.path.join(OUT_DIR, "全部方案-预览.png"))
    print("已生成：", OUT_DIR)


if __name__ == "__main__":
    main()
