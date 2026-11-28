# -*- coding: utf-8 -*-
"""「全勤」图标第二组：勾号本身也重新设计，10 个候选。

输出到桌面「全勤 图标方案2」文件夹。纯几何自绘，无第三方素材。
"""
import math
import os

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

from icon_options import (
    W, S, SS,
    squircle_mask, gradient, radial_glow, inner_ring, clip_squircle,
    base_canvas,
)

OUT_DIR = r"D:\MyFiles\Code\auto_daka\design\previews\2-勾号造型"
FONT_BOLD = r"C:\Windows\Fonts\msyhbd.ttc"
FONT_REG = r"C:\Windows\Fonts\msyh.ttc"

CHECK = [(0.255, 0.545), (0.435, 0.715), (0.765, 0.325)]


# ---------- 笔画工具 ----------

def resample(points, n):
    segs = []
    total = 0.0
    for i in range(len(points) - 1):
        p, q = points[i], points[i + 1]
        L = math.dist(p, q)
        segs.append((L, p, q))
        total += L
    out = []
    for k in range(n):
        target = total * k / (n - 1)
        acc = 0.0
        for L, p, q in segs:
            if acc + L >= target - 1e-9:
                t = 0.0 if L == 0 else (target - acc) / L
                out.append((p[0] + (q[0] - p[0]) * t, p[1] + (q[1] - p[1]) * t))
                break
            acc += L
        else:
            out.append(points[-1])
    return out


def stroke_poly(points, width_at, n=400, extend=0.0):
    line = resample(points, n)
    if extend > 0:
        # 沿端点的切线方向延长，形成方头
        for idx in (0, n - 1):
            p = line[idx]
            q = line[1] if idx == 0 else line[n - 2]
            dx, dy = p[0] - q[0], p[1] - q[1]
            L = math.hypot(dx, dy) or 1
            line[idx] = (p[0] + dx / L * extend, p[1] + dy / L * extend)
    left, right = [], []
    for i, p in enumerate(line):
        pp, pn = line[max(i - 1, 0)], line[min(i + 1, n - 1)]
        dx, dy = pn[0] - pp[0], pn[1] - pp[1]
        L = math.hypot(dx, dy) or 1
        nx, ny = -dy / L, dx / L
        w = width_at(i / (n - 1)) / 2.0
        left.append((p[0] + nx * w, p[1] + ny * w))
        right.append((p[0] - nx * w, p[1] - ny * w))
    return left + right[::-1]


def miter_poly(points, w, cap="round"):
    """三点折线的描边多边形（尖角 miter 连接，避免内角缺口）。"""
    def unit(a, b):
        dx, dy = b[0] - a[0], b[1] - a[1]
        L = math.hypot(dx, dy) or 1.0
        return dx / L, dy / L

    d0, d1 = unit(points[0], points[1]), unit(points[1], points[2])
    n0, n1 = (-d0[1], d0[0]), (-d1[1], d1[0])
    denom = 1 + (n0[0] * n1[0] + n0[1] * n1[1])
    if abs(denom) < 1e-3:
        denom = 1e-3
    mv = ((w / 2) * (n0[0] + n1[0]) / denom, (w / 2) * (n0[1] + n1[1]) / denom)
    left = [
        (points[0][0] + n0[0] * w / 2, points[0][1] + n0[1] * w / 2),
        (points[1][0] + mv[0], points[1][1] + mv[1]),
        (points[2][0] + n1[0] * w / 2, points[2][1] + n1[1] * w / 2),
    ]
    right = [
        (points[2][0] - n1[0] * w / 2, points[2][1] - n1[1] * w / 2),
        (points[1][0] - mv[0], points[1][1] - mv[1]),
        (points[0][0] - n0[0] * w / 2, points[0][1] - n0[1] * w / 2),
    ]
    if cap == "square":
        e0 = (d0[0] * w / 2, d0[1] * w / 2)
        e2 = (d1[0] * w / 2, d1[1] * w / 2)
        left[0] = (left[0][0] - e0[0], left[0][1] - e0[1])
        right[-1] = (right[-1][0] - e0[0], right[-1][1] - e0[1])
        left[-1] = (left[-1][0] + e2[0], left[-1][1] + e2[1])
        right[0] = (right[0][0] + e2[0], right[0][1] + e2[1])
    return left + right


def draw_stroke(img, points, width_at, color, alpha=255, caps="round", extend=0.0, n=400, miter=True):
    if miter and len(points) == 3:
        poly = miter_poly(points, width_at(0.5), cap=caps)
    else:
        poly = stroke_poly(points, width_at, n=n, extend=extend)
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.polygon(poly, fill=(*color[:3], alpha))
    if caps == "round":
        for t, p in ((0.0, points[0]), (1.0, points[-1])):
            r = width_at(t) / 2.0
            d.ellipse([p[0] - r, p[1] - r, p[0] + r, p[1] + r], fill=(*color[:3], alpha))
    img.alpha_composite(layer)
    return layer


def stroke_mask(points, width_at, n=400, extend=0.0, miter=True):
    if miter and len(points) == 3:
        poly = miter_poly(points, width_at(0.5), cap="round")
    else:
        poly = stroke_poly(points, width_at, n=n, extend=extend)
    m = Image.new("L", (W, W), 0)
    ImageDraw.Draw(m).polygon(poly, fill=255)
    for t, p in ((0.0, points[0]), (1.0, points[-1])):
        r = width_at(t) / 2.0
        ImageDraw.Draw(m).ellipse([p[0] - r, p[1] - r, p[0] + r, p[1] + r], fill=255)
    return m


def bezier(p0, p1, p2, n=200):
    pts = []
    for i in range(n):
        t = i / (n - 1)
        x = (1 - t) ** 2 * p0[0] + 2 * (1 - t) * t * p1[0] + t * t * p2[0]
        y = (1 - t) ** 2 * p0[1] + 2 * (1 - t) * t * p1[1] + t * t * p2[1]
        pts.append((x, y))
    return pts


def pts_px(pts):
    return [(x * W, y * W) for x, y in pts]


def scale_pts(pts, k, center=(0.5, 0.52), offset=(0.0, 0.0)):
    cx, cy = center
    return [((x - cx) * k + cx + offset[0], (y - cy) * k + cy + offset[1]) for x, y in pts]


def const(w):
    return lambda t: w


# ---------- 10 个候选 ----------

def icon_a_square():
    """A 方头几何：亮蓝底 + 方头直角粗勾。"""
    bg = base_canvas([(0.0, (0x3B, 0x7C, 0xFF)), (1.0, (0x09, 0x1A, 0x66))], 135)
    bg.alpha_composite(radial_glow(W, (W * 0.5, -W * 0.05), W * 0.95, (255, 255, 255, 60)))
    draw_stroke(bg, pts_px(CHECK), const(W * 0.145), (255, 255, 255),
                caps="square", extend=W * 0.0725, n=120)
    return clip_squircle(bg, squircle_mask(W))


def icon_b_ink():
    """B 细线墨勾：米白纸感 + 细墨线勾 + 一点朱砂。"""
    bg = base_canvas([(0.0, (0xF7, 0xF4, 0xED)), (1.0, (0xEC, 0xE6, 0xDA))], 120)
    bg.alpha_composite(radial_glow(W, (W * 0.18, W * 0.02), W * 0.85, (255, 255, 255, 170)))
    draw_stroke(bg, pts_px(CHECK), const(W * 0.050), (0x17, 0x15, 0x1C))
    d = ImageDraw.Draw(bg)
    r = W * 0.024
    cx, cy = W * 0.825, W * 0.265
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(0xE5, 0x4B, 0x3C, 255))
    return clip_squircle(bg, squircle_mask(W))


def icon_c_double():
    """C 双勾已读：绿色渐变 + 并排双勾（已读/完成感）。"""
    bg = base_canvas([(0.0, (0x18, 0xD1, 0x8B)), (1.0, (0x04, 0x6B, 0x4F))], 135)
    bg.alpha_composite(radial_glow(W, (W * 0.2, W * 0.05), W * 0.9, (255, 255, 255, 55)))
    for off in ((0.185, -0.02), (-0.170, 0.03)):
        pts = pts_px(scale_pts(CHECK, 0.585, offset=off))
        draw_stroke(bg, pts, const(W * 0.082), (255, 255, 255))
    return clip_squircle(bg, squircle_mask(W))


def icon_d_swoosh():
    """D 飞勾弧线：日落渐变 + 曲线飞勾，两端收细。"""
    bg = base_canvas([(0.0, (0xFF, 0x8A, 0x00)), (1.0, (0xFF, 0x2D, 0x55))], 135)
    bg.alpha_composite(radial_glow(W, (W * 0.15, W * 0.1), W * 0.8, (255, 255, 255, 45)))
    curve = bezier((0.20, 0.50), (0.44, 0.92), (0.84, 0.25))
    base = W * 0.145
    width = lambda t: base * (0.30 + 0.70 * math.sin(math.pi * min(max(t, 0), 1)) ** 0.55)
    sh = stroke_mask([(x * W, y * W) for x, y in curve], width)
    sh_img = Image.new("RGBA", (W, W), (0x7A, 0x0E, 0x2A, 90))
    sh_img.putalpha(sh.filter(ImageFilter.GaussianBlur(W * 0.012)).point(lambda v: int(v * 0.35)))
    bg.alpha_composite(sh_img, (0, int(W * 0.012)))
    draw_stroke(bg, [(x * W, y * W) for x, y in curve], width, (255, 255, 255))
    return clip_squircle(bg, squircle_mask(W))


def icon_e_dash():
    """E 分段节奏：深底 + 三段短勾（节奏/渐进）。"""
    bg = base_canvas([(0.0, (0x14, 0x16, 0x1C)), (1.0, (0x05, 0x06, 0x09))], 120)
    bg.alpha_composite(radial_glow(W, (W * 0.3, W * 0.15), W * 0.8, (0x5B, 0x6C, 0xFF, 70)))
    line = resample(pts_px(CHECK), 400)
    for t0, t1 in ((0.0, 0.29), (0.375, 0.655), (0.74, 1.0)):
        seg = line[int(t0 * 399): int(t1 * 399) + 1]
        draw_stroke(bg, seg, const(W * 0.115), (0xD9, 0xFF, 0x4F))
    return clip_squircle(bg, squircle_mask(W))


def icon_f_poster():
    """F 海报大勾：酸性黄底 + 黑色超大勾，出血裁切。"""
    bg = base_canvas([(0.0, (0xFF, 0xE8, 0x1B)), (1.0, (0xFF, 0xCE, 0x00))], 120)
    pts = pts_px(scale_pts(CHECK, 1.62, center=(0.5, 0.50), offset=(0.0, 0.01)))
    draw_stroke(bg, pts, const(W * 0.175), (0x10, 0x10, 0x10))
    return clip_squircle(bg, squircle_mask(W))


def icon_g_3d():
    """G 立体厚勾：深靛蓝 + 白勾带厚度与投影。"""
    bg = base_canvas([(0.0, (0x24, 0x27, 0x66)), (1.0, (0x0A, 0x0C, 0x22))], 135)
    bg.alpha_composite(radial_glow(W, (W * 0.25, W * 0.1), W * 0.9, (0x7C, 0x6C, 0xFF, 70)))
    pts = pts_px(CHECK)
    base = W * 0.135
    shadow = stroke_mask(pts, const(base))
    sh = Image.new("RGBA", (W, W), (0x00, 0x00, 0x00, 0))
    sh.putalpha(shadow.filter(ImageFilter.GaussianBlur(W * 0.02)).point(lambda v: int(v * 0.55)))
    bg.alpha_composite(sh, (0, int(W * 0.022)))
    # 厚度面：向下偏移
    depth = int(W * 0.030)
    side = Image.new("RGBA", (W, W), (0x2A, 0x30, 0x8A, 255))
    side.putalpha(stroke_mask(pts, const(base)))
    bg.alpha_composite(side, (0, depth))
    draw_stroke(bg, pts, const(base), (255, 255, 255))
    return clip_squircle(bg, squircle_mask(W))


def icon_h_dots():
    """H 点阵勾：紫色渐变 + 圆点串成的勾。"""
    bg = base_canvas([(0.0, (0x7B, 0x2B, 0xFF)), (1.0, (0x2B, 0x0B, 0x5B))], 135)
    bg.alpha_composite(radial_glow(W, (W * 0.75, W * 0.1), W * 0.8, (255, 255, 255, 60)))
    line = resample(pts_px(CHECK), 400)
    count = 13
    for i in range(count):
        t = i / (count - 1)
        p = line[int(t * 399)]
        r = W * (0.026 + 0.016 * math.sin(math.pi * t))
        ImageDraw.Draw(bg).ellipse([p[0] - r, p[1] - r, p[0] + r, p[1] + r],
                                   fill=(255, 255, 255, 255))
    return clip_squircle(bg, squircle_mask(W))


def icon_i_outline():
    """I 渐变描边勾：黑底 + 空心勾，描边渐变（青→青柠→紫）。"""
    bg = base_canvas([(0.0, (0x10, 0x10, 0x16)), (1.0, (0x05, 0x05, 0x08))], 120)
    pts = pts_px(CHECK)
    edge = W * 0.024
    outer = stroke_mask(pts, const(W * 0.125))
    inner = stroke_mask(pts, const(W * 0.125 - 2 * edge))
    ring = ImageChops.subtract(outer, inner)
    gcol = gradient(W, [(0.0, (0x35, 0xE0, 0xFF)), (0.55, (0xB8, 0xFF, 0x3D)), (1.0, (0xA8, 0x55, 0xF7))], 135).convert("RGBA")
    gcol.putalpha(ring)
    glow = gcol.filter(ImageFilter.GaussianBlur(W * 0.03))
    glow.putalpha(glow.getchannel("A").point(lambda v: int(v * 0.55)))
    bg.alpha_composite(glow)
    bg.alpha_composite(gcol)
    return clip_squircle(bg, squircle_mask(W))


def icon_j_sticker():
    """J 奶油贴纸：粉蓝底 + 白边贴纸勾（渐变芯）。"""
    bg = base_canvas([(0.0, (0xB8, 0xE0, 0xFF)), (1.0, (0xE7, 0xD6, 0xFF))], 125)
    bg.alpha_composite(radial_glow(W, (W * 0.2, W * 0.05), W * 0.8, (255, 255, 255, 150)))
    pts = pts_px(CHECK)
    # 白色贴纸边
    draw_stroke(bg, pts, const(W * 0.20), (255, 255, 255))
    # 渐变芯
    core = stroke_mask(pts, const(W * 0.115))
    gcol = gradient(W, [(0.0, (0xFF, 0x5C, 0x7A)), (1.0, (0x6A, 0x5C, 0xFF))], 135).convert("RGBA")
    gcol.putalpha(core)
    bg.alpha_composite(gcol)
    return clip_squircle(bg, squircle_mask(W))


# ---------- 预览拼图 ----------

def contact_sheet(items, path, cols=6):
    cell_w, cell_h = 210, 292
    pad = 34
    header = 64
    rows_bg = []
    for bg_color in ((0xF2, 0xF2, 0xF5), (0x1A, 0x1B, 0x24)):
        rows = (len(items) + cols - 1) // cols
        rows_bg.append((bg_color, rows))

    total_w = pad * 2 + cell_w * cols
    total_h = header + sum(r * cell_h + 26 for _, r in rows_bg) + pad
    sheet = Image.new("RGB", (total_w, total_h), (0xF2, 0xF2, 0xF5))
    d = ImageDraw.Draw(sheet)
    f_title = ImageFont.truetype(FONT_BOLD, 24)
    f_label = ImageFont.truetype(FONT_REG, 19)
    d.text((pad, 18), "全勤 · 勾号新设计（浅色背景 / 深色背景）", font=f_title, fill=(30, 30, 34))

    y = header
    for bg_color, rows in rows_bg:
        block_h = rows * cell_h + 26
        sheet.paste(Image.new("RGB", (total_w, block_h), bg_color), (0, y))
        text_color = (70, 70, 78) if bg_color[0] > 200 else (216, 216, 226)
        for i, (ic, label) in enumerate(items):
            r, c = divmod(i, cols)
            cx = pad + cell_w * c
            cy = y + 16 + r * cell_h
            big = ic.resize((156, 156), Image.LANCZOS)
            sheet.paste(big, (cx + (cell_w - 156) // 2, cy), big)
            # 下方：两个实际显示尺寸的小图
            center_x = cx + cell_w // 2
            s1 = ic.resize((52, 52), Image.LANCZOS)
            sheet.paste(s1, (center_x - 52 - 8, cy + 164), s1)
            s2 = ic.resize((36, 36), Image.LANCZOS)
            sheet.paste(s2, (center_x + 8, cy + 164 + 8), s2)
            d.text((cx + (cell_w - 172) // 2, cy + 228), label, font=f_label, fill=text_color)
        y += block_h
    sheet.save(path)


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    items = [
        ("勾号A 方头几何", icon_a_square()),
        ("勾号B 细线墨勾", icon_b_ink()),
        ("勾号C 双勾已读", icon_c_double()),
        ("勾号D 飞勾弧线", icon_d_swoosh()),
        ("勾号E 分段节奏", icon_e_dash()),
        ("勾号F 海报大勾", icon_f_poster()),
        ("勾号G 立体厚勾", icon_g_3d()),
        ("勾号H 点阵勾", icon_h_dots()),
        ("勾号I 渐变描边", icon_i_outline()),
        ("勾号J 奶油贴纸", icon_j_sticker()),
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
