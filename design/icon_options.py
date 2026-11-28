# -*- coding: utf-8 -*-
"""生成「全勤」图标候选方案（512 自适应图标预览 + 汇总预览图）。

输出到桌面「全勤 图标方案」文件夹。纯几何自绘，无第三方素材许可问题。
"""
import math
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

S = 512          # 最终边长
SS = 3           # 超采样倍数
W = S * SS

OUT_DIR = r"D:\MyFiles\Code\auto_daka\design\previews\1-渐变勾"
FONT_BOLD = r"C:\Windows\Fonts\msyhbd.ttc"
FONT_REG = r"C:\Windows\Fonts\msyh.ttc"


# ---------- 基础工具 ----------

def squircle_mask(size, n=4.0, inset=0.0):
    """超椭圆（squircle）蒙版；inset 为 0~1 的向内收缩比例。"""
    R = size / 2.0 * (1.0 - inset)
    cx = cy = size / 2.0
    pts = []
    steps = 1440
    for i in range(steps):
        t = 2 * math.pi * i / steps
        ct, st = math.cos(t), math.sin(t)
        x = math.copysign(abs(ct) ** (2.0 / n), ct) * R
        y = math.copysign(abs(st) ** (2.0 / n), st) * R
        pts.append((cx + x, cy + y))
    m = Image.new("L", (size, size), 0)
    ImageDraw.Draw(m).polygon(pts, fill=255)
    return m


def gradient(size, stops, angle_deg=135.0):
    """线性渐变。stops: [(0.0, (r,g,b)), ..., (1.0, (r,g,b))]，angle 为方向角。"""
    y, x = np.mgrid[0:size, 0:size].astype(np.float32)
    a = math.radians(angle_deg)
    proj = x * math.cos(a) + y * math.sin(a)
    proj = (proj - proj.min()) / max(float(proj.max() - proj.min()), 1e-6)
    arr = np.zeros((size, size, 3), np.float32)
    ts = [s[0] for s in stops]
    for i in range(len(stops) - 1):
        t0, c0 = stops[i]
        t1, c1 = stops[i + 1]
        lo, hi = (proj >= t0) & (proj <= t1), None
        k = np.clip((proj - t0) / max(t1 - t0, 1e-6), 0, 1)[..., None]
        seg = np.array(c0, np.float32) * (1 - k) + np.array(c1, np.float32) * k
        arr[lo] = seg[lo]
    arr[proj < ts[0]] = stops[0][1]
    arr[proj > ts[-1]] = stops[-1][1]
    return Image.fromarray(arr.clip(0, 255).astype(np.uint8), "RGB")


def radial_glow(size, center, radius, color, peak=1.0):
    """径向柔和光晕，返回 RGBA 图层。"""
    cy, cx = np.mgrid[0:size, 0:size].astype(np.float32)
    d = np.sqrt((cx - center[0]) ** 2 + (cy - center[1]) ** 2) / radius
    a = np.clip(1 - d, 0, 1) ** 2 * peak * color[3]
    rgba = np.zeros((size, size, 4), np.uint8)
    rgba[..., 0], rgba[..., 1], rgba[..., 2] = color[0], color[1], color[2]
    rgba[..., 3] = a.astype(np.uint8)
    return Image.fromarray(rgba, "RGBA")


def check_points(size, pts_norm):
    return [(x * size, y * size) for x, y in pts_norm]


def draw_check(img, size, pts_norm, width, fill, alpha=255):
    """带圆头圆角的折线；自动适配 L / RGB / RGBA 图层。"""
    draw = ImageDraw.Draw(img)
    pts = check_points(size, pts_norm)
    if img.mode == "L":
        f = fill[0] if isinstance(fill, tuple) else fill
        if alpha < 255:
            f = int(f * alpha / 255)
        ink = f
    elif img.mode == "RGB":
        ink = tuple(fill[:3])
    else:
        ink = tuple(fill[:3]) + (alpha,)
    draw.line(pts, fill=ink, width=int(width), joint="curve")
    r = width / 2.0
    for p in (pts[0], pts[-1]):
        draw.ellipse([p[0] - r, p[1] - r, p[0] + r, p[1] + r], fill=ink)


CHECK = [(0.255, 0.545), (0.435, 0.715), (0.765, 0.325)]


def clip_squircle(img, mask):
    out = img.copy()
    out.putalpha(mask)
    return out


def inner_ring(size, color, width, inset, n=4.0):
    """内描边（超椭圆轮廓）。color 为 (r,g,b,a)，返回 RGBA 图层。"""
    rgb, alpha = tuple(color[:3]), color[3]
    outer = squircle_mask(size, n=n, inset=inset)
    inner = squircle_mask(size, n=n, inset=inset + width / (size / 2.0))
    ring = Image.fromarray(
        np.clip(np.array(outer, np.int16) - np.array(inner, np.int16), 0, 255).astype(np.uint8)
    )
    layer = Image.new("RGBA", (size, size), (*rgb, 0))
    layer.putalpha(ring.point(lambda v: int(v * alpha / 255)))
    return layer


def save_icon(img, name):
    icon = img.resize((S, S), Image.LANCZOS)
    path = os.path.join(OUT_DIR, name)
    icon.save(path)
    return icon


def base_canvas(bg_stops, angle=135.0):
    return gradient(W, bg_stops, angle).convert("RGBA")


# ---------- 方案绘制 ----------

def icon_current():
    """当前线上图标：靛蓝→紫渐变 + 白色圆盘镂空勾。"""
    bg = base_canvas([(0.0, (0x5B, 0x6C, 0xFF)), (1.0, (0x9B, 0x4D, 0xFF))])
    disc = Image.new("L", (W, W), 0)
    d = ImageDraw.Draw(disc)
    r = int(W * 0.30)
    d.ellipse([W // 2 - r, W // 2 - r, W // 2 + r, W // 2 + r], fill=255)
    cut = Image.new("L", (W, W), 0)
    draw_check(cut, W, CHECK, W * 0.085, (255, 255, 255))
    disc = Image.fromarray(np.clip(np.array(disc, np.int16) - np.array(cut, np.int16), 0, 255).astype(np.uint8))
    white = Image.new("RGBA", (W, W), (255, 255, 255, 255))
    bg.paste(white, (0, 0), disc)
    return clip_squircle(bg, squircle_mask(W))


def icon_neon():
    """方案 1 极夜霓虹：近黑底 + 荧光绿勾 + 外发光。"""
    bg = base_canvas([(0.0, (0x16, 0x17, 0x22)), (1.0, (0x05, 0x06, 0x0C))], angle=120)
    bg.alpha_composite(radial_glow(W, (W * 0.28, W * 0.2), W * 0.55, (0x7C, 0x4D, 0xFF, 70)))
    glow = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    draw_check(glow, W, CHECK, W * 0.115, (0xC6, 0xFF, 0x3D, 255))
    glow = glow.filter(ImageFilter.GaussianBlur(W * 0.035))
    glow.putalpha(glow.getchannel("A").point(lambda v: int(v * 0.75)))
    bg.alpha_composite(glow)
    check = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    draw_check(check, W, CHECK, W * 0.115, (0xD4, 0xFF, 0x4F, 255))
    bg.alpha_composite(check)
    bg.alpha_composite(inner_ring(W, (255, 255, 255, 26), W * 0.006, 0.012))
    return clip_squircle(bg, squircle_mask(W))


def icon_spectrum():
    """方案 2 光谱渐变：紫→洋红→橙，白色勾带柔影。"""
    bg = base_canvas(
        [(0.0, (0x52, 0x2B, 0xFF)), (0.55, (0xD3, 0x2B, 0xD3)), (1.0, (0xFF, 0x6A, 0x3D))],
        angle=135,
    )
    # 左上柔和高光
    bg.alpha_composite(radial_glow(W, (W * 0.18, W * 0.12), W * 0.8, (255, 255, 255, 55)))
    shadow = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    draw_check(shadow, W, CHECK, W * 0.13, (0x20, 0x00, 0x40, 110))
    shadow = shadow.filter(ImageFilter.GaussianBlur(W * 0.020))
    bg.alpha_composite(shadow, (0, int(W * 0.012)))
    check = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    draw_check(check, W, CHECK, W * 0.13, (255, 255, 255, 255))
    bg.alpha_composite(check)
    return clip_squircle(bg, squircle_mask(W))


def icon_glass():
    """方案 3 珊瑚玻璃：珊瑚→紫渐变 + 磨砂玻璃圆盘。"""
    bg = base_canvas([(0.0, (0xFF, 0x8A, 0x5B)), (1.0, (0x7B, 0x61, 0xFF))], angle=125)
    bg.alpha_composite(radial_glow(W, (W * 0.75, W * 0.15), W * 0.9, (255, 255, 255, 90)))
    bg.alpha_composite(radial_glow(W, (W * 0.15, W * 0.9), W * 0.8, (0x40, 0x00, 0x80, 80)))
    # 玻璃盘
    disc = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    dd = ImageDraw.Draw(disc)
    r = int(W * 0.295)
    box = [W // 2 - r, W // 2 - r, W // 2 + r, W // 2 + r]
    dd.ellipse(box, fill=(255, 255, 255, 62))
    # 内高光（上部弧）
    hi = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    dh = ImageDraw.Draw(hi)
    dh.arc([box[0] + 10, box[1] + 10, box[2] - 10, box[3] - 10], 200, 340,
           fill=(255, 255, 255, 190), width=int(W * 0.007))
    hi = hi.filter(ImageFilter.GaussianBlur(W * 0.008))
    disc.alpha_composite(hi)
    dd.ellipse(box, outline=(255, 255, 255, 150), width=int(W * 0.006))
    bg.alpha_composite(disc)
    check = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    draw_check(check, W, CHECK, W * 0.085, (255, 255, 255, 255))
    bg.alpha_composite(check)
    return clip_squircle(bg, squircle_mask(W))


def icon_cream():
    """方案 4 奶白渐变勾：米白底 + 珊瑚→紫渐变粗勾。"""
    bg = base_canvas([(0.0, (0xF8, 0xF5, 0xEF)), (1.0, (0xEF, 0xE9, 0xDF))], angle=120)
    bg.alpha_composite(radial_glow(W, (W * 0.2, W * 0.05), W * 0.8, (255, 255, 255, 160)))
    mask = Image.new("L", (W, W), 0)
    draw_check(mask, W, CHECK, W * 0.115, (255, 255, 255))
    stroke = gradient(W, [(0.0, (0xFF, 0x5C, 0x7A)), (1.0, (0x6A, 0x5C, 0xFF))], angle_deg=135).convert("RGBA")
    stroke.putalpha(mask)
    # 轻微投影让勾浮起来
    sh_alpha = mask.filter(ImageFilter.GaussianBlur(W * 0.012)).point(lambda v: int(v * 0.16))
    sh = Image.new("RGBA", (W, W), (0x60, 0x30, 0x50, 0))
    sh.putalpha(sh_alpha)
    bg.alpha_composite(sh, (0, int(W * 0.010)))
    bg.alpha_composite(stroke)
    bg.alpha_composite(inner_ring(W, (0x00, 0x00, 0x00, 16), W * 0.005, 0.012))
    return clip_squircle(bg, squircle_mask(W))


def icon_layers():
    """方案 5 叠影对勾：蓝紫渐变 + 三重勾，表示连续全勤。"""
    bg = base_canvas([(0.0, (0x25, 0x3B, 0xFF)), (1.0, (0x84, 0x2B, 0xFF))], angle=135)
    bg.alpha_composite(radial_glow(W, (W * 0.8, W * 0.1), W * 0.8, (255, 255, 255, 50)))
    for off, alpha in (((0.175, -0.175), 34), ((0.085, -0.085), 70)):
        layer = Image.new("RGBA", (W, W), (0, 0, 0, 0))
        pts = [(x + off[0], y + off[1]) for x, y in CHECK]
        draw_check(layer, W, pts, W * 0.108, (255, 255, 255), alpha)
        layer = layer.filter(ImageFilter.GaussianBlur(W * 0.004))
        bg.alpha_composite(layer)
    # 主勾投影
    shadow = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    draw_check(shadow, W, CHECK, W * 0.125, (0x10, 0x00, 0x40), 90)
    shadow = shadow.filter(ImageFilter.GaussianBlur(W * 0.014))
    bg.alpha_composite(shadow, (0, int(W * 0.008)))
    check = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    draw_check(check, W, CHECK, W * 0.125, (255, 255, 255), 255)
    bg.alpha_composite(check)
    return clip_squircle(bg, squircle_mask(W))


# ---------- 汇总预览 ----------

def contact_sheet(icons, labels, path):
    cell_w, cell_h = 236, 300
    pad = 36
    cols = len(icons)
    light_h, dark_h = 330, 330
    total_w = pad * 2 + cell_w * cols
    total_h = pad * 2 + light_h + dark_h + 70
    sheet = Image.new("RGB", (total_w, total_h), (0xF2, 0xF2, 0xF5))
    d = ImageDraw.Draw(sheet)
    f_big = ImageFont.truetype(FONT_BOLD, 24)
    f_small = ImageFont.truetype(FONT_REG, 20)
    d.text((pad, 18), "全勤 · 图标候选（上：浅色背景 / 下：深色背景）", font=f_big, fill=(30, 30, 34))

    def row(y0, bg_color, text_color):
        band = Image.new("RGB", (total_w, light_h), bg_color)
        sheet.paste(band, (0, y0))
        for i, (ic, label) in enumerate(zip(icons, labels)):
            cx = pad + cell_w * i
            big = ic.resize((184, 184), Image.LANCZOS)
            sheet.paste(big, (cx + (cell_w - 184) // 2, y0 + 16), big)
            small = ic.resize((72, 72), Image.LANCZOS)
            sheet.paste(small, (cx + (cell_w - 184) // 2, y0 + 212), small)
            small2 = ic.resize((44, 44), Image.LANCZOS)
            sheet.paste(small2, (cx + (cell_w - 184) // 2 + 84, y0 + 226), small2)
            d.text((cx + (cell_w - 184) // 2, y0 + 296), label, font=f_small, fill=text_color)

    row(pad + 20, (0xF2, 0xF2, 0xF5), (70, 70, 78))
    row(pad + 20 + light_h, (0x1A, 0x1B, 0x24), (220, 220, 228))
    # 行内标签再次绘制（避免被覆盖）
    sheet.save(path)


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    icons = [
        ("current", "当前线上版", icon_current()),
        ("neon", "方案1 极夜霓虹", icon_neon()),
        ("spectrum", "方案2 光谱渐变", icon_spectrum()),
        ("glass", "方案3 珊瑚玻璃", icon_glass()),
        ("cream", "方案4 奶白渐变勾", icon_cream()),
        ("layers", "方案5 叠影对勾", icon_layers()),
    ]
    previews, labels = [], []
    for key, label, img in icons:
        previews.append(save_icon(img, f"{label}.png"))
        labels.append(label)
    contact_sheet(previews, labels, os.path.join(OUT_DIR, "全部方案-预览.png"))
    print("已生成：", OUT_DIR)


if __name__ == "__main__":
    main()
