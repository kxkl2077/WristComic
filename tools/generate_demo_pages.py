#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Generate the 8-page Chinese demo comic 《星尘快递员》 for the Wear OS reader.

Everything is drawn procedurally with Pillow (vector-style geometry only, no photos,
no bitmap assets).  Deterministic: fixed seeds, identical bytes on every run.

Outputs:
  app/src/main/assets/demo/001.png ... 008.png   (900x1350 RGB)
  samples/星尘快递员.cbz                          (the same 8 pages, stored zip)
"""

import math
import os
import random
import sys
import zipfile

import numpy as np
from PIL import Image, ImageDraw, ImageFont

# ----------------------------------------------------------------------------
# Paths / palette
# ----------------------------------------------------------------------------

ROOT = os.environ.get(
    "WRISTCOMIC_ROOT",
    r"C:\Users\q1571\Documents\deepseek-harness\default-workspace\WristComic",
)
ASSET_DIR = os.path.join(ROOT, "app", "src", "main", "assets", "demo")
SAMPLE_DIR = os.path.join(ROOT, "samples")
CBZ_PATH = os.path.join(SAMPLE_DIR, "星尘快递员.cbz")

FONT_BOLD = r"C:\Windows\Fonts\msyhbd.ttc"
FONT_REG = r"C:\Windows\Fonts\msyh.ttc"
FONT_HEI = r"C:\Windows\Fonts\simhei.ttf"

W, H = 900, 1350
S = 2                       # supersampling factor
M = 56                      # safe margin

INK = (11, 14, 26)          # #0B0E1A
DEEP = (20, 27, 51)         # #141B33
ULTRA = (35, 46, 85)        # #232E55
CREAM = (246, 235, 216)     # #F6EBD8
AMBER = (255, 180, 84)      # #FFB454
CORAL = (255, 122, 107)     # #FF7A6B
CYAN = (127, 209, 255)      # #7FD1FF
MINT = (159, 227, 194)      # #9FE3C2

RUST = (184, 112, 66)       # rusty orange body (shade of amber/coral)
RUST_D = (122, 68, 42)
RUST_L = (222, 152, 100)

PAGE_NUMBER_Y = 1294
NO_LINE_START = "，。、；：？！）」』】…·%,.!?;:)]}"
NO_LINE_END = "（「『【(["


# ----------------------------------------------------------------------------
# Small helpers
# ----------------------------------------------------------------------------

def A(color, alpha):
    return (color[0], color[1], color[2], int(alpha))


def mix(c1, c2, t):
    return tuple(int(round(c1[i] * (1 - t) + c2[i] * t)) for i in range(3))


def vgrad(size, top, bottom):
    w, h = size
    t = np.linspace(0.0, 1.0, h)[:, None, None]
    arr = np.array(top, dtype=np.float64)[None, None, :] * (1 - t) + \
        np.array(bottom, dtype=np.float64)[None, None, :] * t
    arr = np.repeat(arr, w, axis=1)
    return Image.fromarray(arr.astype(np.uint8), "RGB")


def glow(img, cx, cy, r, color, alpha, power=2.0):
    """Radial glow composited onto an RGB image (design coords)."""
    if r <= 0 or alpha <= 0:
        return
    px, py, pr = cx * S, cy * S, r * S
    x0 = max(0, int(px - pr)); y0 = max(0, int(py - pr))
    x1 = min(img.width, int(px + pr) + 1); y1 = min(img.height, int(py + pr) + 1)
    if x1 <= x0 or y1 <= y0:
        return
    w, h = x1 - x0, y1 - y0
    yy, xx = np.mgrid[0:h, 0:w]
    dist = np.sqrt((xx + x0 - px) ** 2 + (yy + y0 - py) ** 2) / pr
    a = np.clip(1.0 - dist, 0.0, 1.0) ** power * alpha
    patch = np.zeros((h, w, 4), np.uint8)
    patch[..., 0] = color[0]; patch[..., 1] = color[1]; patch[..., 2] = color[2]
    patch[..., 3] = a.astype(np.uint8)
    region = img.crop((x0, y0, x1, y1)).convert("RGBA")
    merged = Image.alpha_composite(region, Image.fromarray(patch, "RGBA")).convert("RGB")
    img.paste(merged, (x0, y0))


def P(pts):
    return [(float(x) * S, float(y) * S) for x, y in pts]


def rr(d, box, radius, fill=None, outline=None, width=0):
    x0, y0, x1, y1 = box
    radius = max(0.0, min(radius, abs(x1 - x0) / 2, abs(y1 - y0) / 2))
    d.rounded_rectangle(
        [x0 * S, y0 * S, x1 * S, y1 * S],
        radius=radius * S,
        fill=fill,
        outline=outline,
        width=max(1, int(round(width * S))) if (outline and width) else 0,
    )


def el(d, box, fill=None, outline=None, width=0):
    d.ellipse(
        [box[0] * S, box[1] * S, box[2] * S, box[3] * S],
        fill=fill,
        outline=outline,
        width=max(1, int(round(width * S))) if (outline and width) else 0,
    )


def circle(d, cx, cy, r, fill=None, outline=None, width=0):
    el(d, (cx - r, cy - r, cx + r, cy + r), fill, outline, width)


def pl(d, pts, fill=None, outline=None, width=0):
    d.polygon(P(pts), fill=fill, outline=outline,
              width=max(1, int(round(width * S))) if (outline and width) else 0)


def ln(d, pts, fill, width=1.0):
    d.line(P(pts), fill=fill, width=max(1, int(round(width * S))))


def arc(d, box, a0, a1, fill, width=1.0):
    d.arc([box[0] * S, box[1] * S, box[2] * S, box[3] * S], a0, a1,
          fill=fill, width=max(1, int(round(width * S))))


def band(p1, p2, half, extend=0.0):
    """Four corners of a thick segment (a board)."""
    dx, dy = p2[0] - p1[0], p2[1] - p1[1]
    L = math.hypot(dx, dy) or 1.0
    ux, uy = dx / L, dy / L
    nx, ny = -uy, ux
    x0, y0 = p1[0] - ux * extend, p1[1] - uy * extend
    x1, y1 = p2[0] + ux * extend, p2[1] + uy * extend
    return [
        (x0 + nx * half, y0 + ny * half),
        (x1 + nx * half, y1 + ny * half),
        (x1 - nx * half, y1 - ny * half),
        (x0 - nx * half, y0 - ny * half),
    ]


_font_cache = {}


def font(size, kind="bold"):
    key = (size, kind)
    if key not in _font_cache:
        path = {"bold": FONT_BOLD, "reg": FONT_REG, "hei": FONT_HEI}[kind]
        _font_cache[key] = ImageFont.truetype(path, max(1, int(round(size * S))), index=0)
    return _font_cache[key]


def text(d, xy, s, size, fill, kind="bold", anchor="la", stroke=0.0, stroke_fill=None):
    d.text((xy[0] * S, xy[1] * S), s, font=font(size, kind), fill=fill, anchor=anchor,
           stroke_width=int(round(stroke * S)), stroke_fill=stroke_fill)


def spaced(d, xy, s, size, fill, tracking, kind="bold", anchor="ls"):
    """Letter-spaced latin text; returns the right edge in design px."""
    f = font(size, kind)
    x = xy[0]
    for ch in s:
        d.text((x * S, xy[1] * S), ch, font=f, fill=fill, anchor=anchor)
        x += f.getlength(ch) / S + tracking
    return x - tracking


def wrap_text(s, f, max_w):
    """Wrap CJK text by measured width; keeps punctuation off line starts."""
    max_px = max_w * S
    lines, cur = [], ""
    for ch in s:
        if ch == "\n":
            lines.append(cur); cur = ""; continue
        if f.getlength(cur + ch) <= max_px or not cur:
            cur += ch
        else:
            if (ch in NO_LINE_START or cur[-1] in NO_LINE_END) and len(cur) > 1:
                lines.append(cur[:-1])
                cur = cur[-1] + ch
            else:
                lines.append(cur)
                cur = ch
    if cur:
        lines.append(cur)
    return lines


def bubble(img, s, size, xy, max_w, tail_to=None, kind="bold", padx=26, pady=18,
           radius=24, line_mul=1.42, outline_w=3.2, fill=CREAM, tcol=INK,
           shadow=0.35, bounds=None, align="left"):
    """Cream rounded speech bubble with ink outline and a triangular tail.

    xy = top-left of the text box; bounds = safe rectangle to clamp inside.
    Returns the bubble rectangle in design coords.
    """
    d = ImageDraw.Draw(img, "RGBA")
    f = font(size, kind)
    lines = wrap_text(s, f, max_w - 2 * padx)
    tw = max(f.getlength(line) / S for line in lines)
    bw = min(max_w, tw + 2 * padx)
    lh = size * line_mul
    bh = len(lines) * lh + 2 * pady
    x0, y0 = xy
    if bounds:
        x0 = max(bounds[0], min(x0, bounds[2] - bw))
        y0 = max(bounds[1], min(y0, bounds[3] - bh))
    x1, y1 = x0 + bw, y0 + bh

    if shadow:
        rr(d, (x0 + 4, y0 + 8, x1 + 4, y1 + 8), radius, A(INK, 255 * shadow))

    # tail first (so the bubble body covers its base), then the body
    if tail_to:
        tx, ty = tail_to
        cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
        dx, dy = tx - cx, ty - cy
        hw, hh = (x1 - x0) / 2, (y1 - y0) / 2
        if abs(dx) * hh > abs(dy) * hw:      # left / right edge
            if dx > 0:
                ex = x1
                ey = min(max(ty, y0 + 40), y1 - 40)
                b1, b2 = (ex - 11, ey - 30), (ex - 11, ey + 30)
            else:
                ex = x0
                ey = min(max(ty, y0 + 40), y1 - 40)
                b1, b2 = (ex + 11, ey - 30), (ex + 11, ey + 30)
        else:                                 # top / bottom edge
            if dy > 0:
                ey = y1
                ex = min(max(tx, x0 + 44), x1 - 44)
                b1, b2 = (ex - 30, ey - 11), (ex + 30, ey - 11)
            else:
                ey = y0
                ex = min(max(tx, x0 + 44), x1 - 44)
                b1, b2 = (ex - 30, ey + 11), (ex + 30, ey + 11)
        apex = (min(max(tx, 8), W - 8), min(max(ty, 8), H - 8))
        pl(d, [b1, apex, b2], fill=fill)
        ln(d, [b1, apex], A(INK, 255), outline_w)
        ln(d, [apex, b2], A(INK, 255), outline_w)

    rr(d, (x0, y0, x1, y1), radius, fill=fill, outline=A(INK, 255), width=outline_w)

    for i, line in enumerate(lines):
        cy = y0 + pady + lh * (i + 0.5)
        if align == "center":
            d.text(((x0 + x1) / 2 * S, cy * S), line, font=f, fill=tcol, anchor="mm")
        else:
            d.text(((x0 + padx) * S, cy * S), line, font=f, fill=tcol, anchor="lm")
    return (x0, y0, x1, y1)


def caption(img, s, xy, size=32, max_w=700, bounds=None, padx=22, pady=14):
    return bubble(img, s, size, xy, max_w, tail_to=None, padx=padx, pady=pady,
                  radius=16, outline_w=0, fill=A(CREAM, 245), shadow=0.22,
                  bounds=bounds, line_mul=1.35)


def page_number(d, i, color=A(CREAM, 120)):
    text(d, (844, PAGE_NUMBER_Y), f"{i:02d}", 26, color, kind="bold", anchor="rb")


def rot_text(img, center, s, size, fill, kind="hei", angle=0, stroke=0.0,
             stroke_fill=None):
    f = font(size, kind)
    bbox = f.getbbox(s, stroke_width=int(round(stroke * S)))
    pad = int(size * 0.35 * S)
    w = bbox[2] - bbox[0] + 2 * pad
    h = bbox[3] - bbox[1] + 2 * pad
    layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    dl = ImageDraw.Draw(layer, "RGBA")
    dl.text((pad - bbox[0], pad - bbox[1]), s, font=f, fill=fill,
            stroke_width=int(round(stroke * S)), stroke_fill=stroke_fill)
    if angle:
        layer = layer.rotate(angle, expand=True, resample=Image.BICUBIC)
    img.paste(layer, (int(center[0] * S - layer.width / 2),
                      int(center[1] * S - layer.height / 2)), layer)


# ----------------------------------------------------------------------------
# Scenery primitives
# ----------------------------------------------------------------------------

def stars(d, rng, n, box, avoid=None, dim=1.0):
    avoid = avoid or []
    x0, y0, x1, y1 = box
    for _ in range(n):
        x = rng.uniform(x0, x1); y = rng.uniform(y0, y1)
        if any((x - ax) ** 2 + (y - ay) ** 2 < ar ** 2 for ax, ay, ar in avoid):
            continue
        r = rng.choice([0.9, 1.1, 1.4, 1.8, 2.3, 2.9])
        col = rng.choice([CREAM, CREAM, CREAM, CYAN, AMBER])
        a = rng.randint(50, 230) * dim
        circle(d, x, y, r, A(col, a))
        if r > 2.4:
            ln(d, [(x - 5, y), (x + 5, y)], A(col, a * 0.55), 1.0)
            ln(d, [(x, y - 5), (x, y + 5)], A(col, a * 0.55), 1.0)


def moon(d, cx, cy, r, rng, limb=True):
    circle(d, cx, cy, r, CREAM)
    for _ in range(3):
        a = rng.uniform(0, math.tau); dist = rng.uniform(0.15, 0.55) * r
        r2 = rng.uniform(0.22, 0.40) * r
        el(d, (cx + dist * math.cos(a) - r2, cy + dist * math.sin(a) - r2 * 0.8,
               cx + dist * math.cos(a) + r2, cy + dist * math.sin(a) + r2 * 0.8),
           A((228, 212, 188), 70))
    for _ in range(11):
        a = rng.uniform(0, math.tau); dist = rng.uniform(0.0, 0.78) * r
        cr = rng.uniform(0.055, 0.16) * r
        px, py = cx + dist * math.cos(a), cy + dist * math.sin(a)
        el(d, (px - cr, py - cr * 0.9, px + cr, py + cr * 0.9), A((223, 205, 178), 150))
        arc(d, (px - cr * 0.9, py - cr * 0.9, px + cr * 0.9, py + cr * 0.9),
            200, 340, A(CREAM, 130), 1.6)
    if limb:
        arc(d, (cx - r, cy - r, cx + r, cy + r), 60, 200, A((214, 198, 174), 120), 2.2)


def star_poly(cx, cy, r, rot=-90, inner=0.42, n=5):
    pts = []
    for i in range(n * 2):
        ang = math.radians(rot + i * 180.0 / n)
        rad = r if i % 2 == 0 else r * inner
        pts.append((cx + rad * math.cos(ang), cy + rad * math.sin(ang)))
    return pts


def star_face(d, cx, cy, r, mode="open", ink=None):
    ink = ink or A(INK, 255)
    ex = r * 0.17
    ey = cy - r * 0.02
    er = r * 0.075
    for side in (-1, 1):
        x = cx + side * ex
        if mode == "blink":
            ln(d, [(x - er * 1.2, ey), (x + er * 1.2, ey)], ink, max(2.0, er * 0.55))
        elif mode == "happy":
            arc(d, (x - er * 1.3, ey - er * 1.1, x + er * 1.3, ey + er * 1.3),
                200, 340, ink, max(2.0, er * 0.5))
        else:
            circle(d, x, ey, er, ink)
            circle(d, x + er * 0.35, ey - er * 0.35, er * 0.32, A(CREAM, 235))
    if mode == "blink":
        arc(d, (cx - r * 0.09, cy + r * 0.10, cx + r * 0.09, cy + r * 0.24),
            20, 160, ink, max(2.0, r * 0.035))


def sparkle(d, cx, cy, r, color=CREAM, alpha=200):
    pts = []
    for i in range(8):
        ang = math.radians(i * 45 - 90)
        rad = r if i % 2 == 0 else r * 0.22
        pts.append((cx + rad * math.cos(ang), cy + rad * math.sin(ang)))
    pl(d, pts, A(color, alpha))


def city(d, rng, w, base_y, min_h=150, max_h=350, alpha_windows=1.0):
    x = -40
    while x < w + 40:
        bw = rng.randint(54, 116)
        bh = rng.randint(min_h, max_h)
        top = base_y - bh
        col = rng.choice([DEEP, ULTRA, mix(DEEP, ULTRA, 0.55)])
        rr(d, (x, top, x + bw, base_y), 3, col)
        wcol = rng.choice([(AMBER, 225), (CREAM, 165), (CYAN, 130)])
        for wy in range(int(top) + 16, int(base_y) - 12, 26):
            for wx in range(int(x) + 13, int(x + bw) - 11, 22):
                if rng.random() < 0.30:
                    rr(d, (wx, wy, wx + 7, wy + 11), 1, A(wcol[0], wcol[1] * alpha_windows))
        if rng.random() < 0.45:
            ax = x + bw * 0.5
            ln(d, [(ax, top), (ax, top - 20)], A(ULTRA, 255), 2.2)
            circle(d, ax, top - 24, 3.2, A(CORAL, 210))
        x += bw + rng.randint(-4, 12)


def cloud(d, cx, cy, w, h, body=A(ULTRA, 235), rim=A(CREAM, 26)):
    puffs = [(-0.34, 0.08, 0.18), (-0.16, -0.04, 0.25), (0.05, -0.12, 0.30),
             (0.25, -0.02, 0.23), (0.40, 0.09, 0.16)]
    el(d, (cx - w * 0.50, cy - h * 0.02, cx + w * 0.50, cy + h * 0.34), body)
    for dx, dy, r in puffs:
        circle(d, cx + dx * w, cy + dy * h, r * w, body)
    for dx, dy, r in puffs:
        px, py, pr = cx + dx * w, cy + dy * h, r * w
        arc(d, (px - pr * 0.94, py - pr * 0.94, px + pr * 0.94, py + pr * 0.94),
            188, 340, rim, max(1.6, w * 0.026))


# ----------------------------------------------------------------------------
# Robot sprite (小铁)
# ----------------------------------------------------------------------------

def robot_sprite(u, facing=1, arm="down", package=True, silhouette=False,
                 star_on_head=False, eye="open", thumb=False):
    """Upright 小铁 on transparent RGBA, supersampled. Feet at 0.80 of canvas height."""
    cw, ch = u * 2.35, u * 1.80
    sp = Image.new("RGBA", (int(cw * S), int(ch * S)), (0, 0, 0, 0))
    d = ImageDraw.Draw(sp, "RGBA")

    cx = cw / 2
    feet = ch * 0.80
    bw, bh, leg = u * 0.62, u * 0.50, u * 0.15
    body_bot = feet - leg
    body_top = body_bot - bh
    outline = None if silhouette else A(mix(RUST_D, INK, 0.45), 255)
    bcol = A((5, 7, 15), 255) if silhouette else A(RUST, 255)
    bcol_d = A((5, 7, 15), 255) if silhouette else A(RUST_D, 255)
    ow = max(1.6, u * 0.012)

    # --- glowing parcel on the back
    if package:
        pw, ph = bw * 0.62, bh * 0.66
        px = cx - facing * (bw * 0.42 + pw * 0.5)
        py = body_top + bh * 0.10
        for k in range(6, 0, -1):
            rad = u * (0.14 + 0.075 * k)
            circle(d, px + pw / 2, py + ph / 2, rad, A(AMBER, 7))
        rr(d, (px, py, px + pw, py + ph), u * 0.03, A(AMBER, 255),
           None if silhouette else A(mix(RUST_D, INK, 0.3), 255), max(1.4, u * 0.009))
        rr(d, (px + pw * 0.18, py + ph * 0.22, px + pw * 0.46, py + ph * 0.42), u * 0.02,
           A(CREAM, 230))
        ln(d, [(px + pw * 0.5, py + 2), (px + pw * 0.5, py + ph - 2)],
           A(mix(AMBER, RUST_D, 0.45), 200), max(1.2, u * 0.008))

    # --- legs
    for side in (-1, 1):
        lx = cx + side * bw * 0.24
        rr(d, (lx - u * 0.065, body_bot - 4, lx + u * 0.065, feet), u * 0.05,
           bcol_d, outline, ow)

    # --- arms
    sh_y = body_top + bh * 0.34
    arm_w = max(2.0, u * 0.085)
    poses = {
        "wave": [(-0.64, 0.70), (0.80, -0.52)],
        "reach": [(-0.62, 0.66), (0.98, 0.24)],
        "thumbsup": [(-0.62, 0.68), (0.58, 0.30)],
        "open": [(-0.86, -0.30), (0.86, -0.30)],
        "up": [(-0.58, 0.58), (0.52, -0.42)],
        "down": [(-0.60, 0.70), (0.60, 0.70)],
    }
    for side, (hx, hy) in zip((-1, 1), poses.get(arm, poses["down"])):
        sx = cx + side * bw * 0.46
        ex_ = cx + hx * bw
        ey_ = body_top + hy * bh
        ln(d, [(sx, sh_y), (ex_, ey_)], bcol_d, arm_w)
        hr = u * (0.098 if (thumb and side == 1) else 0.075)
        circle(d, ex_, ey_, hr, bcol_d, outline, ow)
        if thumb and side == 1:
            rr(d, (ex_ - u * 0.028, ey_ - u * 0.15, ex_ + u * 0.028, ey_ + u * 0.01),
               u * 0.024, bcol_d, outline, ow)

    # --- body
    rr(d, (cx - bw / 2, body_top, cx + bw / 2, body_bot), u * 0.10,
       bcol, outline, ow)
    if not silhouette:
        rr(d, (cx - bw * 0.30, body_top + bh * 0.52, cx + bw * 0.30, body_bot - bh * 0.10),
           u * 0.035, A(mix(RUST, CREAM, 0.10), 255))
        ln(d, [(cx - bw * 0.30, body_top + bh * 0.52),
               (cx + bw * 0.30, body_top + bh * 0.52)], A(RUST_D, 220), max(1.2, u * 0.01))
        for i in range(3):
            ln(d, [(cx - bw * 0.18 + i * bw * 0.18, body_bot - bh * 0.16),
                   (cx - bw * 0.18 + i * bw * 0.18, body_bot - bh * 0.10)],
               A(RUST_D, 170), max(1.2, u * 0.008))

    # --- single eye
    eye_r = bh * 0.30
    ex = cx + facing * bw * 0.06
    ey = body_top + bh * 0.38
    circle(d, ex, ey, eye_r * 1.22, A(INK, 255))
    if eye == "blink":
        ln(d, [(ex - eye_r * 0.7, ey), (ex + eye_r * 0.7, ey)],
           A(CYAN, 235), max(2.4, u * 0.025))
    elif silhouette:
        circle(d, ex, ey, eye_r, A(CYAN, 130))
        circle(d, ex, ey, eye_r * 0.45, A((214, 244, 255), 120))
    else:
        circle(d, ex, ey, eye_r, A(CYAN, 255))
        circle(d, ex, ey, eye_r * 0.55, A((200, 240, 255), 235))
        circle(d, ex + eye_r * 0.34, ey - eye_r * 0.34, eye_r * 0.28, A(CREAM, 235))

    # --- antennas
    for side, tip_col, ln_ in ((-1, MINT, 0.85), (1, CORAL, 1.0)):
        ax = cx + side * bw * 0.30
        ex2 = cx + side * bw * (0.42 if side < 0 else 0.52)
        ey2 = body_top - u * 0.18 * ln_
        ln(d, [(ax, body_top + 2), (ex2, ey2)],
           A((5, 7, 15), 255) if silhouette else A(mix(RUST_D, INK, 0.3), 255),
           max(1.6, u * 0.014))
        circle(d, ex2, ey2, u * 0.042, A(tip_col, 90 if silhouette else 255))

    # --- little star riding on the head
    if star_on_head:
        sx, sy, sr = cx, body_top - u * 0.30, u * 0.20
        pl(d, star_poly(sx, sy, sr), A(AMBER, 255))
        star_face(d, sx, sy + sr * 0.12, sr * 0.9, "open")
    return sp


def paste_feet(img, sp, cx, feet_y, u):
    left = int(cx * S - sp.width / 2)
    top = int(feet_y * S - u * 1.80 * 0.80 * S)
    img.paste(sp, (left, top), sp)


def robot(img, u, cx, feet_y, **kw):
    sp = robot_sprite(u, **kw)
    paste_feet(img, sp, cx, feet_y, u)
    return sp


def robot_tilted(img, u, cx, cy, angle, **kw):
    sp = robot_sprite(u, **kw).rotate(angle, expand=True, resample=Image.BICUBIC)
    img.paste(sp, (int(cx * S - sp.width / 2), int(cy * S - sp.height / 2)), sp)


# ----------------------------------------------------------------------------
# Panel
# ----------------------------------------------------------------------------

class Panel:
    def __init__(self, main, box, radius=20, top=INK, bottom=DEEP,
                 outline=A(CREAM, 34), ow=2.0):
        self.main = main
        self.box = box
        self.x0, self.y0 = box[0], box[1]
        self.w = int(round((box[2] - box[0]) * S))
        self.h = int(round((box[3] - box[1]) * S))
        self.img = vgrad((self.w, self.h), top, bottom)
        self.d = ImageDraw.Draw(self.img, "RGBA")
        self.radius = radius
        self.outline = outline
        self.ow = ow

    @property
    def dw(self):
        return self.box[2] - self.box[0]

    @property
    def dh(self):
        return self.box[3] - self.box[1]

    def finish(self):
        mask = Image.new("L", (self.w, self.h), 0)
        ImageDraw.Draw(mask).rounded_rectangle(
            [0, 0, self.w - 1, self.h - 1], radius=self.radius * S, fill=255)
        self.main.paste(self.img, (int(round(self.x0 * S)), int(round(self.y0 * S))), mask)
        if self.outline:
            d = ImageDraw.Draw(self.main, "RGBA")
            d.rounded_rectangle(
                [self.x0 * S, self.y0 * S, (self.x0 * S + self.w - 1), (self.y0 * S + self.h - 1)],
                radius=self.radius * S, outline=self.outline, width=max(1, int(self.ow * S)))


# ----------------------------------------------------------------------------
# Page 1 — cover
# ----------------------------------------------------------------------------

def page1(img, rng):
    img.paste(vgrad((W * S, H * S), (8, 10, 20), (21, 28, 54)))
    d = ImageDraw.Draw(img, "RGBA")
    glow(img, 790, 296, 540, CREAM, 18, 2.4)
    stars(d, rng, 260, (0, 0, W, H),
          avoid=[(790, 296, 300), (270, 340, 270)])
    moon(d, 790, 296, 262, rng)

    text(d, (80, 112), "星尘", 124, A(CREAM, 255), anchor="la")
    text(d, (80, 250), "快递员", 124, A(CREAM, 255), anchor="la")
    ln(d, [(84, 404), (236, 404)], A(CORAL, 235), 5)
    spaced(d, (84, 442), "STARDUST COURIER", 28, A(CYAN, 235), 4.2)
    text(d, (82, 476), "第 1 话", 34, A(AMBER, 255), anchor="la")
    text(d, (82, 526), "寄往月亮的包裹", 34, A(AMBER, 235), anchor="la")

    pl(d, [(-10, 1186), (600, 1214), (600, 1360), (-10, 1360)], A((6, 8, 15), 255))
    ln(d, [(-10, 1186), (600, 1214)], A(CREAM, 60), 2.2)
    glow(img, 250, 1000, 190, AMBER, 24, 3.0)
    robot(img, 300, 292, 1206, facing=1, arm="down", silhouette=True)

    page_number(d, 1)


# ----------------------------------------------------------------------------
# Page 2 — city / rooftop / parcel
# ----------------------------------------------------------------------------

def page2(img, rng):
    # ---- panel 1: skyline
    p1 = Panel(img, (56, 56, 844, 436), top=(10, 13, 26), bottom=(24, 32, 60))
    stars(p1.d, rng, 90, (0, 0, 788, 320), dim=0.85)
    city(p1.d, rng, 788, 380, min_h=150, max_h=330)
    glow(p1.img, 700, 30, 200, CYAN, 18, 2.0)
    caption(p1.img, "晚上十一点，城市把声音调成了静音。", (24, 22), 32, max_w=690,
            bounds=(10, 10, 778, 370))
    p1.finish()

    # ---- panel 2: rooftop, looking up
    p2 = Panel(img, (56, 462, 844, 842), top=(10, 13, 28), bottom=(26, 35, 66))
    stars(p2.d, rng, 100, (0, 0, 788, 300), dim=0.9)
    glow(p2.img, 636, 104, 160, CREAM, 22, 2.4)
    moon(p2.d, 636, 104, 48, rng, limb=False)
    for bx, bw_, bh_ in [(0, 120, 70), (110, 90, 110), (200, 140, 60), (350, 100, 96),
                         (460, 150, 74), (620, 120, 100), (740, 80, 66)]:
        rr(p2.d, (bx, 330 - bh_, bx + bw_, 384), 2, A((11, 15, 31), 255))
    p2.d.rectangle([0, 330 * S, 788 * S, 384 * S], fill=A((7, 9, 16), 255))
    p2.d.rectangle([0, 330 * S, 788 * S, 336 * S], fill=A((9, 11, 21), 255))
    ln(p2.d, [(0, 330), (788, 330)], A(CREAM, 70), 2.2)
    glow(p2.img, 336, 250, 100, CYAN, 14, 2.4)
    robot(p2.img, 205, 336, 330, facing=1)
    p2.finish()

    # ---- panel 3: parcel close-up
    p3 = Panel(img, (56, 868, 844, 1248), top=(9, 12, 24), bottom=(20, 27, 51))
    glow(p3.img, 380, 210, 330, AMBER, 40, 2.2)
    box = (150, 40, 660, 440)
    rr(p3.d, box, 36, A(mix(AMBER, RUST_D, 0.52), 255))
    for k in range(4):
        rr(p3.d, (box[0] + 10 + k * 6, box[1] + 12 + k * 6,
                  box[2] - 10 - k * 6, box[1] + 22 + k * 6), 6, A(CREAM, 40))
    # seam + leaking light
    ln(p3.d, [(392, 44), (388, 430)], A(mix(AMBER, INK, 0.6), 220), 3)
    ln(p3.d, [(428, 44), (432, 430)], A(mix(AMBER, INK, 0.6), 220), 3)
    pl(p3.d, [(400, 44), (420, 44), (422, 430), (402, 430)], A(AMBER, 255))
    pl(p3.d, [(407, 44), (413, 44), (414, 430), (406, 430)], A((255, 232, 196), 240))
    glow(p3.img, 410, 200, 180, AMBER, 80, 2.0)
    for y, L in [(74, 78), (150, 96), (238, 70), (320, 88)]:
        ln(p3.d, [(420, y), (420 + L, y + 6)], A(AMBER, 120), 2.2)
        ln(p3.d, [(400, y), (400 - L * 0.8, y + 6)], A(AMBER, 100), 2.2)
    rr(p3.d, (box[0], 190, box[0] + 96, 232), 8, A(ULTRA, 235))
    rr(p3.d, (box[2] - 96, 190, box[2], 232), 8, A(ULTRA, 235))
    ln(p3.d, [(box[0], 190), (box[0] + 96, 190)], A(INK, 180), 2)
    rr(p3.d, (250, 300, 340, 400), 10, A(CREAM, 240))
    for i in range(3):
        rr(p3.d, (264, 316 + i * 26, 264 + (54 if i == 1 else 62), 322 + i * 26), 3, A(INK, 210))
    p3.finish()

    page_number(ImageDraw.Draw(img, "RGBA"), 2)


# ----------------------------------------------------------------------------
# Page 3 — the last parcel
# ----------------------------------------------------------------------------

def page3(img, rng):
    p1 = Panel(img, (56, 56, 844, 704), top=(9, 12, 26), bottom=(22, 30, 58))
    stars(p1.d, rng, 130, (0, 0, 788, 560), dim=0.95)
    glow(p1.img, 602, 292, 330, CREAM, 26, 2.0)
    moon(p1.d, 602, 292, 208, rng)
    for i in range(15):
        bx = i * 54 - 12
        bh_ = rng.randint(46, 126)
        rr(p1.d, (bx, 604 - bh_, bx + rng.randint(38, 54), 648), 2, A((10, 13, 27), 255))
        for k in range(4):
            if rng.random() < 0.55:
                rr(p1.d, (bx + 9 + k * 12, 604 - bh_ + 14, bx + 13 + k * 12, 604 - bh_ + 19),
                   1, A(AMBER, 160))
    p1.d.rectangle([0, 600 * S, 788 * S, 648 * S], fill=A((6, 8, 16), 255))
    ln(p1.d, [(0, 600), (788, 600)], A(CREAM, 55), 2)
    glow(p1.img, 262, 545, 80, CYAN, 12, 2.6)
    robot(p1.img, 124, 262, 600)
    caption(p1.img, "没有地址，也没有门牌号。", (24, 22), 32, max_w=560,
            bounds=(10, 10, 778, 500))
    p1.finish()

    p2 = Panel(img, (56, 730, 844, 1248), top=(10, 14, 28), bottom=(24, 32, 60))
    glow(p2.img, 300, 210, 290, AMBER, 20, 2.6)
    p2.d.rectangle([0, 470 * S, 788 * S, 518 * S], fill=A((8, 11, 23), 255))
    ln(p2.d, [(0, 470), (788, 470)], A(CREAM, 50), 2)
    robot(p2.img, 286, 300, 470, facing=1)
    bubble(p2.img, "最后一个包裹……\n收件人：月亮。", 40, (330, 24), 380,
           tail_to=(360, 300), bounds=(10, 10, 778, 430))
    p2.finish()

    page_number(ImageDraw.Draw(img, "RGBA"), 3)


# ----------------------------------------------------------------------------
# Page 4 — launch
# ----------------------------------------------------------------------------

def page4(img, rng):
    p = Panel(img, (56, 56, 844, 1248), top=(9, 12, 26), bottom=(19, 26, 50))
    glow(p.img, 644, 150, 240, CREAM, 26, 2.0)
    stars(p.d, rng, 150, (0, 0, 788, 1192), avoid=[(644, 150, 130)], dim=0.9)
    moon(p.d, 644, 150, 92, rng)

    pl(p.d, [(0, 800), (150, 838), (330, 1192), (0, 1192)], A((6, 8, 15), 255))
    ln(p.d, [(0, 800), (150, 838), (330, 1192)], A(CREAM, 70), 2.2)

    # speed lines
    for _ in range(36):
        x = rng.uniform(60, 720); y = rng.uniform(360, 1150)
        L = rng.uniform(80, 300)
        ang = math.radians(-34 + rng.uniform(-4, 4))
        x2, y2 = x + L * math.cos(ang), y + L * math.sin(ang)
        ln(p.d, [(x, y), (x2, y2)], A(CREAM, rng.randint(16, 70)), rng.uniform(1.2, 3.6))
    for _ in range(12):
        x = rng.uniform(120, 620); y = rng.uniform(500, 1100)
        circle(p.d, x, y, rng.uniform(1.6, 3.4), A(AMBER, rng.randint(60, 160)))

    # exhaust
    glow(p.img, 270, 860, 200, AMBER, 55, 2.0)
    glow(p.img, 250, 880, 120, CORAL, 55, 2.0)
    pl(p.d, [(336, 780), (330, 824), (196, 902)], A(CORAL, 235))
    pl(p.d, [(330, 794), (328, 820), (238, 884)], A(AMBER, 245))
    pl(p.d, [(324, 806), (324, 816), (274, 862)], A(CREAM, 235))

    # rocket board
    pl(p.d, band((330, 800), (556, 630), 17, extend=6), A(ULTRA, 255), A(CREAM, 150), 2.0)
    pl(p.d, band((360, 780), (540, 650), 4), A(CYAN, 200))
    robot_tilted(p.img, 236, 414, 634, -33, facing=1, arm="reach")

    # SFX
    glow(p.img, 556, 950, 210, AMBER, 26, 2.4)
    rot_text(p.img, (556, 950), "嗖——", 112, A(AMBER, 255), kind="hei", angle=-30,
             stroke=6, stroke_fill=A(INK, 255))

    bubble(p.img, "可是月亮……\n没有门牌号啊。", 40, (44, 300), 360,
           tail_to=(452, 585), bounds=(10, 10, 778, 1182))
    p.finish()
    page_number(ImageDraw.Draw(img, "RGBA"), 4)


# ----------------------------------------------------------------------------
# Page 5 — the star
# ----------------------------------------------------------------------------

def page5(img, rng):
    # panel 1: the parcel opens
    p1 = Panel(img, (56, 56, 844, 446), top=(10, 13, 27), bottom=(22, 29, 56))
    glow(p1.img, 394, 214, 260, AMBER, 30, 2.2)
    # light shaft out of the box
    for w0, w1, a in [(150, 330, 12), (108, 236, 13), (70, 150, 15)]:
        pl(p1.d, [(394 - w0, 248), (394 + w0, 248), (394 + w1, 6), (394 - w1, 6)],
           A(CREAM, a))
    glow(p1.img, 394, 240, 150, AMBER, 50, 2.0)
    # box: front face, open lid standing behind
    pl(p1.d, [(306, 246), (512, 246), (524, 174), (294, 174)],
       A(mix(AMBER, CREAM, 0.24), 255), A(INK, 205), 2.2)
    ln(p1.d, [(312, 238), (516, 238)], A(mix(AMBER, RUST_D, 0.4), 200), 2)
    p1.d.rectangle([300 * S, 238 * S, 518 * S, 264 * S], fill=A(INK, 245))
    glow(p1.img, 394, 252, 95, AMBER, 110, 1.6)
    rr(p1.d, (296, 252, 520, 392), 10, A(mix(AMBER, RUST, 0.45), 255))
    pl(p1.d, [(520, 252), (556, 272), (556, 392), (520, 392)],
       A(mix(AMBER, RUST_D, 0.6), 255))
    ln(p1.d, [(520, 254), (520, 392)], A(mix(AMBER, RUST_D, 0.35), 190), 2)
    # label on the front
    rr(p1.d, (330, 302, 410, 366), 8, A(CREAM, 240))
    for i in range(2):
        rr(p1.d, (344, 318 + i * 20, 344 + (44 if i else 34), 324 + i * 20), 3, A(INK, 190))
    # the little star floats out
    glow(p1.img, 394, 128, 120, AMBER, 55, 2.0)
    pl(p1.d, star_poly(394, 112, 58), A(AMBER, 255))
    star_face(p1.d, 394, 118, 54, "open")
    for sx, sy, sr in [(300, 92, 13), (486, 108, 10), (318, 186, 8), (474, 196, 12)]:
        sparkle(p1.d, sx, sy, sr, CREAM, 210)
    p1.finish()

    # panel 2: star close-up, blinking
    p2 = Panel(img, (56, 470, 844, 838), top=(11, 15, 30), bottom=(20, 27, 51))
    glow(p2.img, 394, 184, 300, AMBER, 44, 2.0)
    pl(p2.d, star_poly(394, 184, 158), A(AMBER, 255), A(mix(AMBER, RUST_D, 0.4), 255), 3)
    pl(p2.d, star_poly(394, 184, 94), A(mix(AMBER, CREAM, 0.16), 255))
    star_face(p2.d, 394, 196, 150, "blink")
    for sx, sy, sr, a in [(176, 96, 16, 190), (618, 128, 20, 170), (610, 300, 12, 150),
                          (168, 300, 10, 140)]:
        sparkle(p2.d, sx, sy, sr, CREAM, a)
    p2.finish()

    # panel 3: reaching out
    p3 = Panel(img, (56, 862, 844, 1248), top=(10, 13, 27), bottom=(24, 32, 62))
    glow(p3.img, 520, 250, 230, AMBER, 26, 2.2)
    p3.d.rectangle([0, 352 * S, 788 * S, 386 * S], fill=A((8, 11, 22), 255))
    ln(p3.d, [(0, 352), (788, 352)], A(CREAM, 45), 2)
    robot(p3.img, 230, 300, 352, facing=1, arm="reach")
    glow(p3.img, 612, 226, 120, AMBER, 32, 2.2)
    pl(p3.d, star_poly(612, 226, 54), A(AMBER, 255))
    star_face(p3.d, 612, 230, 50, "open")
    bubble(p3.img, "喂，你还好吗？", 42, (36, 20), 348,
           tail_to=(300, 198), bounds=(8, 8, 380, 340))
    bubble(p3.img, "……嗯。", 42, (556, 20), 224,
           tail_to=(614, 166), bounds=(408, 8, 780, 340))
    p3.finish()

    page_number(ImageDraw.Draw(img, "RGBA"), 5)


# ----------------------------------------------------------------------------
# Page 6 — passenger
# ----------------------------------------------------------------------------

def page6(img, rng):
    p1 = Panel(img, (56, 56, 844, 704), top=(9, 12, 26), bottom=(23, 31, 60))
    stars(p1.d, rng, 120, (0, 0, 788, 420), dim=0.9)
    glow(p1.img, 660, 120, 160, CREAM, 22, 2.0)
    moon(p1.d, 660, 120, 58, rng, limb=False)
    cloud(p1.d, 120, 560, 190, 80, A(ULTRA, 200), A(CREAM, 22))
    cloud(p1.d, 640, 600, 240, 96, A(ULTRA, 190), A(CREAM, 20))
    cloud(p1.d, 300, 190, 150, 60, A(ULTRA, 150), A(CREAM, 16))
    glow(p1.img, 400, 380, 330, CYAN, 9, 2.6)
    robot(p1.img, 250, 380, 480, facing=1, arm="down", star_on_head=True)
    caption(p1.img, "于是，我多了一位乘客。", (24, 22), 32, max_w=520,
            bounds=(10, 10, 778, 660))
    p1.finish()

    p2 = Panel(img, (56, 730, 844, 1248), top=(11, 14, 30), bottom=(20, 27, 51))
    glow(p2.img, 400, 200, 360, AMBER, 20, 2.2)
    rr(p2.d, (170, 330, 200, 470), 6, A(ULTRA, 255))
    rr(p2.d, (600, 330, 630, 470), 6, A(ULTRA, 255))
    rr(p2.d, (74, 46, 726, 336), 24, A(CREAM, 250), A(CREAM, 255), 2)
    rr(p2.d, (74, 46, 726, 336), 24, None, A(AMBER, 90), 6)
    glow(p2.img, 400, 190, 300, CREAM, 16, 2.4)
    text(p2.d, (400, 120), "月球快递", 88, A(INK, 255), anchor="mm")
    text(p2.d, (400, 218), "使命必达", 58, A(CORAL, 255), anchor="mm")
    pl(p2.d, star_poly(128, 96, 30, inner=0.44), A(AMBER, 255))
    pl(p2.d, star_poly(672, 268, 24, inner=0.44), A(AMBER, 255))
    glow(p2.img, 400, 470, 260, AMBER, 16, 2.6)
    p2.d.rectangle([0, 462 * S, 788 * S, 518 * S], fill=A((8, 11, 22), 255))
    ln(p2.d, [(0, 462), (788, 462)], A(CREAM, 45), 2)
    robot(p2.img, 250, 176, 462, facing=1, arm="thumbsup", thumb=True)
    p2.finish()

    page_number(ImageDraw.Draw(img, "RGBA"), 6)


# ----------------------------------------------------------------------------
# Page 7 — the moon
# ----------------------------------------------------------------------------

def page7(img, rng):
    p = Panel(img, (56, 56, 844, 1248), top=(9, 12, 24), bottom=(19, 26, 48))
    sky = vgrad((p.w, int(374 * S)), (9, 12, 24), (22, 30, 58))
    p.img.paste(sky, (0, 0))
    stars(p.d, rng, 120, (0, 0, 788, 356), dim=0.9)

    glow(p.img, 604, 174, 190, CYAN, 30, 2.0)
    circle(p.d, 604, 174, 92, A((96, 160, 205), 255))
    pl(p.d, [(540, 130), (568, 118), (600, 132), (586, 156), (552, 152)], A(MINT, 200))
    pl(p.d, [(608, 110), (646, 122), (650, 150), (620, 158)], A(MINT, 180))
    pl(p.d, [(560, 196), (596, 186), (628, 206), (600, 224), (566, 220)], A(CREAM, 160))
    arc(p.d, (512, 82, 696, 266), 120, 320, A(CREAM, 150), 2.4)

    # moon surface
    el(p.d, (-700, 374, 1400, 2400), A(CREAM, 255))
    arc(p.d, (-700, 374, 1400, 2400), 200, 340, A((226, 210, 185), 200), 3)
    for gx, gy, rx_, ry_, a in [(120, 640, 90, 34, 150), (700, 540, 54, 22, 130),
                                (150, 1090, 130, 46, 160), (520, 980, 80, 30, 140),
                                (740, 1140, 66, 26, 140), (420, 1160, 40, 16, 120)]:
        el(p.d, (gx - rx_, gy - ry_, gx + rx_, gy + ry_), A((230, 214, 190), a))
        arc(p.d, (gx - rx_, gy - ry_, gx + rx_, gy + ry_), 180, 330,
            A((214, 197, 172), 200), 2.4)
    for _ in range(60):
        circle(p.d, rng.uniform(0, 788), rng.uniform(390, 1192), rng.uniform(1.2, 2.6),
               A((222, 205, 180), rng.randint(40, 110)))

    # open hatch
    dx, dy, dr = 274, 654, 116
    glow(p.img, dx, dy, 240, AMBER, 34, 2.4)
    circle(p.d, dx, dy, dr + 14, A(CREAM, 255))
    circle(p.d, dx, dy, dr, A((26, 22, 34), 255))
    glow(p.img, dx, dy - 6, 120, AMBER, 80, 1.9)
    # soft light spill on the ground
    for half, extra, a in [(100, 210, 20), (74, 130, 22), (50, 66, 26)]:
        pl(p.d, [(dx - half, dy + 52), (dx + half, dy + 52),
                 (dx + half + extra, dy + 330), (dx - half - extra, dy + 330)],
           A(CREAM, a))
    glow(p.img, dx, dy + 90, 190, AMBER, 34, 2.2)
    # hatch door swung fully open, seen edge-on at the left
    el(p.d, (dx - 206, dy - 100, dx - 150, dy + 100), A((202, 184, 158), 255),
       A(mix(CREAM, INK, 0.4), 255), 3)
    el(p.d, (dx - 196, dy - 104, dx - 140, dy + 104), A((240, 224, 200), 255),
       A(mix(CREAM, INK, 0.45), 255), 3.2)
    for yy in (dy - 86, dy + 86):
        rr(p.d, (dx - 148, yy - 9, dx - 116, yy + 9), 5, A(mix(CREAM, INK, 0.32), 255))
    circle(p.d, dx - 168, dy + 12, 7, A(CORAL, 255))

    # big star, arms open
    bx, by, br = 286, 646, 138
    for side in (-1, 1):
        ln(p.d, [(bx + side * br * 0.62, by + br * 0.06),
                 (bx + side * br * 1.02, by - br * 0.44)],
           A(mix(AMBER, RUST_D, 0.35), 255), 15)
        circle(p.d, bx + side * br * 1.02, by - br * 0.44, 15,
               A(mix(AMBER, RUST_D, 0.35), 255))
        circle(p.d, bx + side * br * 1.02, by - br * 0.44, 15, None,
               A(mix(AMBER, INK, 0.45), 255), 2.2)
    pl(p.d, star_poly(bx, by, br), A(AMBER, 255), A(mix(AMBER, RUST_D, 0.4), 255), 2.6)
    star_face(p.d, bx, by + br * 0.10, br * 0.9, "happy", A(mix(AMBER, INK, 0.55), 255))

    # tiny star flying home
    sx, sy, sr = 566, 770, 62
    for i in range(3):
        ln(p.d, [(sx + 70 + i * 26, sy - 14 + i * 10), (sx + 132 + i * 26, sy - 14 + i * 10)],
           A(CREAM, 150 - i * 30), 3)
    pl(p.d, star_poly(sx, sy, sr), A(AMBER, 255))
    star_face(p.d, sx, sy + 4, sr * 0.9, "blink")

    glow(p.img, 654, 1000, 150, CYAN, 10, 2.4)
    robot(p.img, 186, 654, 1060, facing=1, arm="wave")

    p.finish()
    bubble(img, "谢谢你，邮差。", 42, (414, 424), 360, tail_to=(388, 574),
           bounds=(10, 10, 778, 1180))
    bubble(img, "签收成功。", 42, (322, 902), 268, tail_to=(608, 936),
           bounds=(10, 10, 778, 1180))
    page_number(ImageDraw.Draw(img, "RGBA"), 7, A((60, 52, 44), 150))


# ----------------------------------------------------------------------------
# Page 8 — goodnight
# ----------------------------------------------------------------------------

def rounded_rect_points(x0, y0, x1, y1, r, n=2):
    pts = []
    for cx0, cy0, a0 in [(x0 + r, y0 + r, 180), (x1 - r, y0 + r, 270),
                         (x1 - r, y1 - r, 0), (x0 + r, y1 - r, 90)]:
        for i in range(n + 1):
            a = math.radians(a0 + 90.0 * i / n)
            pts.append((cx0 + r * math.cos(a), cy0 + r * math.sin(a)))
    return pts


def constellation(img, cx, cy, sc, rng):
    d = ImageDraw.Draw(img, "RGBA")
    w, h, rad = 148 * sc, 126 * sc, 42 * sc
    pts = rounded_rect_points(cx - w, cy - h, cx + w, cy + h, rad, 2)
    for i in range(len(pts)):
        x1, y1 = pts[i]
        x2, y2 = pts[(i + 1) % len(pts)]
        ln(d, [(x1, y1), (x2, y2)], A(CYAN, 85), 1.5)
    for x, y in pts:
        circle(d, x, y, 3.8 * sc, A(CREAM, 248))
        glow(img, x, y, 17 * sc, CREAM, 30, 2.2)
    # antennae, like 小铁's
    for side, tip in ((-1, (cx - 96 * sc, cy - h - 62 * sc)),
                      (1, (cx + 86 * sc, cy - h - 54 * sc))):
        base = (cx + side * 58 * sc, cy - h)
        ln(d, [base, tip], A(CYAN, 85), 1.5)
        circle(d, tip[0], tip[1], 4.6 * sc, A(CREAM, 250))
        glow(img, tip[0], tip[1], 22 * sc, CREAM, 36, 2.2)
    # the single eye
    sparkle(d, cx, cy - 6 * sc, 30 * sc, CREAM, 250)
    glow(img, cx, cy - 6 * sc, 54 * sc, CYAN, 26, 2.4)
    for _ in range(10):
        circle(d, cx + rng.uniform(-250, 250), cy + rng.uniform(-200, 200),
               rng.uniform(1.0, 3.0), A(CREAM, rng.randint(60, 160)))


def page8(img, rng):
    img.paste(vgrad((W * S, H * S), (8, 10, 20), (14, 20, 42)))
    d = ImageDraw.Draw(img, "RGBA")
    stars(d, rng, 230, (0, 0, W, 1140), dim=0.8)
    glow(img, 450, 760, 320, CYAN, 7, 2.8)

    constellation(img, 450, 330, 1.0, rng)

    el(d, (-260, 1156, 1160, 1920), A(CREAM, 255))
    arc(d, (-260, 1156, 1160, 1920), 200, 340, A((226, 210, 185), 160), 3)
    el(d, (-40, 1216, 210, 1312), A((230, 214, 190), 130))
    el(d, (640, 1246, 830, 1342), A((230, 214, 190), 120))

    glow(img, 450, 760, 190, AMBER, 7, 3.0)
    robot(img, 230, 450, 820, facing=1, arm="wave")

    text(d, (450, 950), "明天见。", 122, A(CREAM, 255), anchor="mm")
    text(d, (450, 1064), "完", 40, A(CORAL, 235), anchor="mm")
    text(d, (450, 1122), "左右轻点 / 转动表冠翻页", 26, A(CREAM, 145), kind="reg",
         anchor="mm")
    page_number(d, 8, A((60, 52, 44), 150))


# ----------------------------------------------------------------------------
# Render
# ----------------------------------------------------------------------------

PAGES = [page1, page2, page3, page4, page5, page6, page7, page8]


def render_page(index):
    img = Image.new("RGB", (W * S, H * S), INK)
    rng = random.Random(1500 + index)
    PAGES[index](img, rng)
    out = img.resize((W, H), Image.LANCZOS)

    arr = np.asarray(out).astype(np.int16)
    noise_rng = np.random.default_rng(7000 + index)
    arr = np.clip(arr + noise_rng.normal(0.0, 3.0, (H, W, 1)), 0, 255).astype(np.uint8)
    return Image.fromarray(arr, "RGB")


def main():
    os.makedirs(ASSET_DIR, exist_ok=True)
    os.makedirs(SAMPLE_DIR, exist_ok=True)
    paths = []
    for i in range(8):
        img = render_page(i)
        path = os.path.join(ASSET_DIR, f"{i + 1:03d}.png")
        img.save(path, "PNG", optimize=True)
        paths.append(path)
        a = np.asarray(img)
        print(f"page {i + 1}: {img.size} {img.mode} bytes={os.path.getsize(path)} "
              f"mean={a.mean():.1f} std={a.std():.1f} uniq={len(np.unique(a))}")

    with zipfile.ZipFile(CBZ_PATH, "w", zipfile.ZIP_STORED) as zf:
        for i, path in enumerate(paths):
            zf.write(path, arcname=f"{i + 1:03d}.png")
    with zipfile.ZipFile(CBZ_PATH) as zf:
        names = zf.namelist()
        bad = zf.testzip()
    print(f"cbz: {CBZ_PATH} entries={len(names)} {names[0]}..{names[-1]} bad={bad} "
          f"bytes={os.path.getsize(CBZ_PATH)}")


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    main()