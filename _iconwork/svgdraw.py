# -*- coding: utf-8 -*-
"""把 Lucide 的 SVG 线稿渲染成 PNG，用于图标预览。

只支持 Lucide 用到的那几条命令：M m L l H h V v A a C c Q q Z。
弧按 SVG 规范的端点参数化转成圆心参数化后细分成折线。
"""

import math
import re
from pathlib import Path

from PIL import Image, ImageDraw

NUM = re.compile(r"[-+]?(?:\d*\.\d+|\d+)(?:[eE][-+]?\d+)?")


def tokens(d: str):
    i = 0
    out = []
    while i < len(d):
        c = d[i]
        if c.isalpha():
            out.append(c)
            i += 1
        elif c in " ,\t\n\r":
            i += 1
        else:
            m = NUM.match(d, i)
            if not m:
                i += 1
                continue
            out.append(float(m.group()))
            i = m.end()
    return out


def arc_points(x0, y0, rx, ry, rot, large, sweep, x1, y1, seg=32):
    if rx == 0 or ry == 0:
        return [(x1, y1)]
    phi = math.radians(rot)
    cosp, sinp = math.cos(phi), math.sin(phi)
    dx2, dy2 = (x0 - x1) / 2.0, (y0 - y1) / 2.0
    x1p = cosp * dx2 + sinp * dy2
    y1p = -sinp * dx2 + cosp * dy2
    rx, ry = abs(rx), abs(ry)
    lam = (x1p ** 2) / (rx ** 2) + (y1p ** 2) / (ry ** 2)
    if lam > 1:
        s = math.sqrt(lam)
        rx *= s
        ry *= s
    num = rx ** 2 * ry ** 2 - rx ** 2 * y1p ** 2 - ry ** 2 * x1p ** 2
    den = rx ** 2 * y1p ** 2 + ry ** 2 * x1p ** 2
    coef = 0.0 if den == 0 else math.sqrt(max(0.0, num / den))
    if large == sweep:
        coef = -coef
    cxp = coef * (rx * y1p / ry)
    cyp = coef * (-ry * x1p / rx)
    cx = cosp * cxp - sinp * cyp + (x0 + x1) / 2.0
    cy = sinp * cxp + cosp * cyp + (y0 + y1) / 2.0

    def ang(ux, uy, vx, vy):
        dot = ux * vx + uy * vy
        n = math.hypot(ux, uy) * math.hypot(vx, vy)
        if n == 0:
            return 0.0
        a = math.acos(max(-1.0, min(1.0, dot / n)))
        return -a if ux * vy - uy * vx < 0 else a

    th1 = ang(1, 0, (x1p - cxp) / rx, (y1p - cyp) / ry)
    dth = ang((x1p - cxp) / rx, (y1p - cyp) / ry,
              (-x1p - cxp) / rx, (-y1p - cyp) / ry)
    if not sweep and dth > 0:
        dth -= 2 * math.pi
    elif sweep and dth < 0:
        dth += 2 * math.pi
    pts = []
    for i in range(1, seg + 1):
        t = th1 + dth * i / seg
        x = cx + rx * math.cos(t) * cosp - ry * math.sin(t) * sinp
        y = cy + rx * math.cos(t) * sinp + ry * math.sin(t) * cosp
        pts.append((x, y))
    return pts


def path_points(d: str):
    """返回若干条子路径，每条是点列表。"""
    tk = tokens(d)
    i = 0
    cx = cy = 0.0
    sx = sy = 0.0
    cmd = None
    subs, cur = [], []

    def flush():
        nonlocal cur
        if len(cur) > 1:
            subs.append(cur)
        cur = []

    while i < len(tk):
        t = tk[i]
        if isinstance(t, str):
            cmd = t
            i += 1
            if cmd in "Zz":
                if cur:
                    cur.append((sx, sy))
                flush()
                cx, cy = sx, sy
                continue
        rel = cmd.islower()
        c = cmd.upper()
        try:
            if c == "M":
                x, y = tk[i], tk[i + 1]
                i += 2
                if cur:                      # M 后面的额外坐标按 L 处理
                    cx, cy = (cx + x, cy + y) if rel else (x, y)
                    cur.append((cx, cy))
                    continue
                cx, cy = (cx + x, cy + y) if rel else (x, y)
                cur = [(cx, cy)]
                sx, sy = cx, cy
            elif c == "L":
                x, y = tk[i], tk[i + 1]
                i += 2
                cx, cy = (cx + x, cy + y) if rel else (x, y)
                cur.append((cx, cy))
            elif c == "H":
                x = tk[i]
                i += 1
                cx = cx + x if rel else x
                cur.append((cx, cy))
            elif c == "V":
                y = tk[i]
                i += 1
                cy = cy + y if rel else y
                cur.append((cx, cy))
            elif c == "A":
                rx, ry, rot, la, sw, x, y = tk[i:i + 7]
                i += 7
                nx, ny = (cx + x, cy + y) if rel else (x, y)
                for p in arc_points(cx, cy, rx, ry, rot, int(la), int(sw), nx, ny):
                    cur.append(p)
                cx, cy = nx, ny
            elif c == "C":
                x1, y1, x2, y2, x, y = tk[i:i + 6]
                i += 6
                if rel:
                    x1, y1, x2, y2, x, y = cx + x1, cy + y1, cx + x2, cy + y2, cx + x, cy + y
                for k in range(1, 17):
                    u = k / 16
                    bx = (1 - u) ** 3 * cx + 3 * (1 - u) ** 2 * u * x1 + 3 * (1 - u) * u ** 2 * x2 + u ** 3 * x
                    by = (1 - u) ** 3 * cy + 3 * (1 - u) ** 2 * u * y1 + 3 * (1 - u) * u ** 2 * y2 + u ** 3 * y
                    cur.append((bx, by))
                cx, cy = x, y
            elif c == "Q":
                x1, y1, x, y = tk[i:i + 4]
                i += 4
                if rel:
                    x1, y1, x, y = cx + x1, cy + y1, cx + x, cy + y
                for k in range(1, 13):
                    u = k / 12
                    qx = (1 - u) ** 2 * cx + 2 * (1 - u) * u * x1 + u ** 2 * x
                    qy = (1 - u) ** 2 * cy + 2 * (1 - u) * u * y1 + u ** 2 * y
                    cur.append((qx, qy))
                cx, cy = x, y
            else:
                i += 1
        except (IndexError, TypeError, ValueError):
            break
    flush()
    return subs


def draw_icon(svg_path: Path, color: str, size: int, target: tuple, box: float,
              stroke: float):
    """把 svg 的线稿画进 size×size 的画布，target 是 24 视口内的目标左上角，box 是边长。"""
    subs = []
    for m in re.finditer(r'd="([^"]+)"', svg_path.read_text(encoding="utf-8")):
        subs.extend(path_points(m.group(1)))
    ox, oy = target
    k = box / 24.0

    def tr(p):
        return (ox + p[0] * k, oy + p[1] * k)

    for pts in subs:
        if len(pts) < 2:
            continue
        pts2 = [tr(p) for p in pts]
        xs = [p[0] for p in pts2]
        ys = [p[1] for p in pts2]
        # 用加粗的多边形近似描边：沿线取点做圆，再整体合成
        for (x, y) in pts2:
            r = stroke / 2
            pass
    return subs, k, (ox, oy), tr


def render_layer(svg: Path, color, size, target, box, stroke, ss=4):
    """返回一张带 alpha 的图层，用于叠加。"""
    layer = Image.new("RGBA", (size * ss, size * ss), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    ox, oy = target[0] * ss, target[1] * ss
    k = box * ss / 24.0
    subs = []
    for m in re.finditer(r'd="([^"]+)"', svg.read_text(encoding="utf-8")):
        subs.extend(path_points(m.group(1)))
    w = int(round(stroke * ss))
    for pts in subs:
        if len(pts) < 2:
            continue
        pts2 = [(ox + x * k, oy + y * k) for (x, y) in pts]
        d.line(pts2, fill=color, width=w, joint="curve")
        r = w / 2
        for (x, y) in (pts2[0], pts2[-1]):
            d.ellipse([x - r, y - r, x + r, y + r], fill=color)
    return layer


def shapes_from_svg(text: str):
    """返回 [(kind, 参数 dict)]，用于 rect/circle/line 这类基本形状。"""
    out = []
    for m in re.finditer(r"<rect([^>]*)/>", text):
        a = dict(re.findall(r'(\w+)="([^"]*)"', m.group(1)))
        out.append(("rect", a))
    for m in re.finditer(r"<circle([^>]*)/>", text):
        a = dict(re.findall(r'(\w+)="([^"]*)"', m.group(1)))
        out.append(("circle", a))
    for m in re.finditer(r"<line([^>]*)/>", text):
        a = dict(re.findall(r'(\w+)="([^"]*)"', m.group(1)))
        out.append(("line", a))
    return out
