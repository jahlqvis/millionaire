#!/usr/bin/env python3
"""Generate original retro-TV artwork for Miljonaren TV (no third-party art).

Outputs:
  - drawable-xhdpi/tv_banner.png (640x360 Android TV home banner)
  - legacy square/round launcher icons (mipmap-*)
  - adaptive icon layers: background, foreground, monochrome (mipmap-*)
  - mipmap-anydpi-v26 adaptive icon XML

Run from any directory with: python3 tools/generate-tv-assets.py
"""
import math
import os
import struct
import zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app-tv", "src", "main", "res")

# ---- palette ---------------------------------------------------------------
NAVY_TOP = (9, 14, 32)
NAVY_BOTTOM = (16, 27, 60)
VIGNETTE = (4, 6, 14)
SCREEN_TOP = (38, 94, 180)
SCREEN_BOTTOM = (8, 22, 58)
BODY_TOP = (250, 219, 128)
BODY_BOTTOM = (158, 121, 33)
CASING_SHADOW = (4, 7, 17)
BEZEL = (74, 54, 14)
GOLD_LIGHT = (255, 236, 168)
GOLD = (238, 196, 78)
GOLD_DEEP = (186, 140, 36)
GOLD_SHADOW = (50, 32, 6)
WHITE = (245, 247, 255)
WARM_WHITE = (252, 253, 255)
COOL_WHITE = (198, 208, 232)
RED = (232, 66, 74)

# Proportional 5x7 pixel font used for the wordmark and the question mark.
GLYPHS = {
    "M": ["#...#", "##.##", "#.#.#", "#...#", "#...#", "#...#", "#...#"],
    "I": ["#", "#", "#", "#", "#", "#", "#"],
    "L": ["#...", "#...", "#...", "#...", "#...", "#...", "####"],
    "J": ["..##", "...#", "...#", "...#", "...#", "#..#", ".##."],
    "O": [".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."],
    "N": ["#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#"],
    "A": [".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"],
    "R": ["####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#"],
    "E": ["####", "#...", "#...", "###.", "#...", "#...", "####"],
    "T": ["#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."],
    "V": ["#...#", "#...#", "#...#", "#...#", "#...#", ".#.#.", "..#.."],
    "?": [".###.", "#...#", "....#", "...#.", "..#..", ".....", "..#.."],
}


def lerp(a, b, t):
    return a + (b - a) * t


def lerp_color(a, b, t):
    return (lerp(a[0], b[0], t), lerp(a[1], b[1], t), lerp(a[2], b[2], t))


class Raster:
    """Tiny RGBA rasterizer with supersampling. All coordinates are final pixels."""

    def __init__(self, w, h, ss=3, bg=(0, 0, 0, 0)):
        self.w = w
        self.h = h
        self.ss = ss
        self.W = w * ss
        self.H = h * ss
        self.buf = bytearray(self.W * self.H * 4)
        r, g, b, a = bg
        if a == 255:
            self.buf[:] = bytes((r, g, b, 255)) * (self.W * self.H)
        elif a:
            for i in range(0, len(self.buf), 4):
                self.buf[i] = r
                self.buf[i + 1] = g
                self.buf[i + 2] = b
                self.buf[i + 3] = a

    def _blend(self, idx, cr, cg, cb, alpha):
        buf = self.buf
        if alpha >= 0.999:
            buf[idx] = int(cr + 0.5)
            buf[idx + 1] = int(cg + 0.5)
            buf[idx + 2] = int(cb + 0.5)
            buf[idx + 3] = 255
            return
        da = buf[idx + 3] / 255.0
        out_a = alpha + da * (1.0 - alpha)
        if out_a <= 0.0:
            return
        back = da * (1.0 - alpha)
        buf[idx] = int((cr * alpha + buf[idx] * back) / out_a + 0.5)
        buf[idx + 1] = int((cg * alpha + buf[idx + 1] * back) / out_a + 0.5)
        buf[idx + 2] = int((cb * alpha + buf[idx + 2] * back) / out_a + 0.5)
        buf[idx + 3] = int(out_a * 255.0 + 0.5)

    def rounded_rect_grad(self, x0, y0, x1, y1, radius, top, bottom, alpha=1.0):
        if x1 <= x0 or y1 <= y0:
            return
        ss = self.ss
        W = self.W
        H = self.H
        buf = self.buf
        ix0 = max(0, int(math.floor(x0 * ss)))
        ix1 = min(W, int(math.ceil(x1 * ss)))
        iy0 = max(0, int(math.floor(y0 * ss)))
        iy1 = min(H, int(math.ceil(y1 * ss)))
        cx = (x0 + x1) * 0.5
        cy = (y0 + y1) * 0.5
        hx = (x1 - x0) * 0.5
        hy = (y1 - y0) * 0.5
        radius = max(0.0, min(radius, hx, hy))
        qx_base = hx - radius
        qy_base = hy - radius
        inv_ss = 1.0 / ss
        inv_h = 1.0 / (y1 - y0)
        r2 = radius * radius
        tr, tg, tb = top
        br, bgc, bb = bottom
        for iy in range(iy0, iy1):
            py = (iy + 0.5) * inv_ss
            t = (py - y0) * inv_h
            if t < 0.0:
                t = 0.0
            elif t > 1.0:
                t = 1.0
            cr = tr + (br - tr) * t
            cg = tg + (bgc - tg) * t
            cb = tb + (bb - tb) * t
            ry = abs(py - cy) - qy_base
            row = iy * W
            for ix in range(ix0, ix1):
                px = (ix + 0.5) * inv_ss
                rx = abs(px - cx) - qx_base
                if rx > 0.0 and ry > 0.0:
                    if rx * rx + ry * ry > r2:
                        continue
                elif rx > radius or ry > radius:
                    continue
                idx = (row + ix) * 4
                if alpha >= 0.999:
                    buf[idx] = int(cr + 0.5)
                    buf[idx + 1] = int(cg + 0.5)
                    buf[idx + 2] = int(cb + 0.5)
                    buf[idx + 3] = 255
                else:
                    self._blend(idx, cr, cg, cb, alpha)

    def rounded_rect(self, x0, y0, x1, y1, radius, color, alpha=1.0):
        self.rounded_rect_grad(x0, y0, x1, y1, radius, color, color, alpha)

    def rect(self, x0, y0, x1, y1, color, alpha=1.0):
        self.rounded_rect_grad(x0, y0, x1, y1, 0.0, color, color, alpha)

    def ellipse(self, cx, cy, rx, ry, color, alpha=1.0):
        if rx <= 0 or ry <= 0:
            return
        ss = self.ss
        W = self.W
        H = self.H
        ix0 = max(0, int(math.floor((cx - rx) * ss)))
        ix1 = min(W, int(math.ceil((cx + rx) * ss)))
        iy0 = max(0, int(math.floor((cy - ry) * ss)))
        iy1 = min(H, int(math.ceil((cy + ry) * ss)))
        inv_ss = 1.0 / ss
        inv_rx = 1.0 / rx
        inv_ry = 1.0 / ry
        cr, cg, cb = color
        for iy in range(iy0, iy1):
            dy = ((iy + 0.5) * inv_ss - cy) * inv_ry
            dy2 = dy * dy
            if dy2 > 1.0:
                continue
            row = iy * W
            for ix in range(ix0, ix1):
                dx = ((ix + 0.5) * inv_ss - cx) * inv_rx
                if dx * dx + dy2 <= 1.0:
                    self._blend((row + ix) * 4, cr, cg, cb, alpha)

    def capsule(self, x0, y0, x1, y1, thickness, color, alpha=1.0):
        r = thickness * 0.5
        if r <= 0:
            return
        ss = self.ss
        W = self.W
        H = self.H
        ix0 = max(0, int(math.floor((min(x0, x1) - r) * ss)))
        ix1 = min(W, int(math.ceil((max(x0, x1) + r) * ss)))
        iy0 = max(0, int(math.floor((min(y0, y1) - r) * ss)))
        iy1 = min(H, int(math.ceil((max(y0, y1) + r) * ss)))
        inv_ss = 1.0 / ss
        dx = x1 - x0
        dy = y1 - y0
        length2 = dx * dx + dy * dy
        r2 = r * r
        cr, cg, cb = color
        for iy in range(iy0, iy1):
            py = (iy + 0.5) * inv_ss
            row = iy * W
            for ix in range(ix0, ix1):
                px = (ix + 0.5) * inv_ss
                if length2 > 0:
                    t = ((px - x0) * dx + (py - y0) * dy) / length2
                    if t < 0.0:
                        t = 0.0
                    elif t > 1.0:
                        t = 1.0
                else:
                    t = 0.0
                qx = px - (x0 + t * dx)
                qy = py - (y0 + t * dy)
                if qx * qx + qy * qy <= r2:
                    self._blend((row + ix) * 4, cr, cg, cb, alpha)

    def polygon(self, points, color, alpha=1.0):
        ss = self.ss
        W = self.W
        H = self.H
        xs = [p[0] for p in points]
        ys = [p[1] for p in points]
        ix0 = max(0, int(math.floor(min(xs) * ss)))
        ix1 = min(W, int(math.ceil(max(xs) * ss)))
        iy0 = max(0, int(math.floor(min(ys) * ss)))
        iy1 = min(H, int(math.ceil(max(ys) * ss)))
        inv_ss = 1.0 / ss
        n = len(points)
        cr, cg, cb = color
        for iy in range(iy0, iy1):
            py = (iy + 0.5) * inv_ss
            row = iy * W
            for ix in range(ix0, ix1):
                px = (ix + 0.5) * inv_ss
                inside = False
                j = n - 1
                for i in range(n):
                    xi, yi = points[i]
                    xj, yj = points[j]
                    if ((yi > py) != (yj > py)) and (
                        px < (xj - xi) * (py - yi) / (yj - yi) + xi
                    ):
                        inside = not inside
                    j = i
                if inside:
                    self._blend((row + ix) * 4, cr, cg, cb, alpha)

    def glow(self, cx, cy, radius, color, strength, power=2.0, clip=None):
        if radius <= 0 or strength <= 0:
            return
        ss = self.ss
        W = self.W
        H = self.H
        ix0 = max(0, int(math.floor((cx - radius) * ss)))
        ix1 = min(W, int(math.ceil((cx + radius) * ss)))
        iy0 = max(0, int(math.floor((cy - radius) * ss)))
        iy1 = min(H, int(math.ceil((cy + radius) * ss)))
        inv_ss = 1.0 / ss
        inv_r = 1.0 / radius
        cr, cg, cb = color
        for iy in range(iy0, iy1):
            py = (iy + 0.5) * inv_ss
            if clip is not None and (py < clip[1] or py > clip[3]):
                continue
            dy = (py - cy) * inv_r
            dy2 = dy * dy
            if dy2 >= 1.0:
                continue
            row = iy * W
            for ix in range(ix0, ix1):
                px = (ix + 0.5) * inv_ss
                if clip is not None and (px < clip[0] or px > clip[2]):
                    continue
                dx = (px - cx) * inv_r
                d2 = dx * dx + dy2
                if d2 >= 1.0:
                    continue
                f = 1.0 - math.sqrt(d2)
                a = strength * (f * f if power == 2.0 else f ** power)
                if a < 0.002:
                    continue
                if a > 1.0:
                    a = 1.0
                self._blend((row + ix) * 4, cr, cg, cb, a)

    def scanlines(self, x0, y0, x1, y1, period, line_height, color=(0, 0, 0), alpha=0.1):
        if period <= 0 or alpha <= 0:
            return
        ss = self.ss
        W = self.W
        H = self.H
        ix0 = max(0, int(math.floor(x0 * ss)))
        ix1 = min(W, int(math.ceil(x1 * ss)))
        iy0 = max(0, int(math.floor(y0 * ss)))
        iy1 = min(H, int(math.ceil(y1 * ss)))
        inv_ss = 1.0 / ss
        cr, cg, cb = color
        for iy in range(iy0, iy1):
            py = (iy + 0.5) * inv_ss
            if (py % period) >= line_height:
                continue
            row = iy * W
            for ix in range(ix0, ix1):
                self._blend((row + ix) * 4, cr, cg, cb, alpha)

    def erase_rounded_rect(self, x0, y0, x1, y1, radius):
        self._erase_rounded(x0, y0, x1, y1, radius, keep_inside=False)

    def erase_outside_rounded_rect(self, x0, y0, x1, y1, radius):
        self._erase_rounded(x0, y0, x1, y1, radius, keep_inside=True)

    def _erase_rounded(self, x0, y0, x1, y1, radius, keep_inside):
        ss = self.ss
        W = self.W
        H = self.H
        buf = self.buf
        if keep_inside:
            ix0, ix1, iy0, iy1 = 0, W, 0, H
        else:
            ix0 = max(0, int(math.floor(x0 * ss)))
            ix1 = min(W, int(math.ceil(x1 * ss)))
            iy0 = max(0, int(math.floor(y0 * ss)))
            iy1 = min(H, int(math.ceil(y1 * ss)))
        cx = (x0 + x1) * 0.5
        cy = (y0 + y1) * 0.5
        hx = (x1 - x0) * 0.5
        hy = (y1 - y0) * 0.5
        radius = max(0.0, min(radius, hx, hy))
        qx_base = hx - radius
        qy_base = hy - radius
        r2 = radius * radius
        inv_ss = 1.0 / ss
        for iy in range(iy0, iy1):
            py = (iy + 0.5) * inv_ss
            ry = abs(py - cy) - qy_base
            row = iy * W
            for ix in range(ix0, ix1):
                px = (ix + 0.5) * inv_ss
                rx = abs(px - cx) - qx_base
                if rx > 0.0 and ry > 0.0:
                    inside = rx * rx + ry * ry <= r2
                else:
                    inside = rx <= radius and ry <= radius
                # keep_inside erases everything OUTSIDE; otherwise erases inside.
                if inside != keep_inside:
                    buf[(row + ix) * 4 : (row + ix) * 4 + 4] = b"\x00\x00\x00\x00"

    def erase_ellipse(self, cx, cy, rx, ry):
        if rx <= 0 or ry <= 0:
            return
        ss = self.ss
        W = self.W
        H = self.H
        buf = self.buf
        ix0 = max(0, int(math.floor((cx - rx) * ss)))
        ix1 = min(W, int(math.ceil((cx + rx) * ss)))
        iy0 = max(0, int(math.floor((cy - ry) * ss)))
        iy1 = min(H, int(math.ceil((cy + ry) * ss)))
        inv_ss = 1.0 / ss
        inv_rx = 1.0 / rx
        inv_ry = 1.0 / ry
        for iy in range(iy0, iy1):
            dy = ((iy + 0.5) * inv_ss - cy) * inv_ry
            dy2 = dy * dy
            if dy2 > 1.0:
                continue
            row = iy * W
            for ix in range(ix0, ix1):
                dx = ((ix + 0.5) * inv_ss - cx) * inv_rx
                if dx * dx + dy2 <= 1.0:
                    buf[(row + ix) * 4 : (row + ix) * 4 + 4] = b"\x00\x00\x00\x00"

    def erase_outside_ellipse(self, cx, cy, rx, ry):
        if rx <= 0 or ry <= 0:
            return
        ss = self.ss
        W = self.W
        H = self.H
        buf = self.buf
        inv_ss = 1.0 / ss
        inv_rx = 1.0 / rx
        inv_ry = 1.0 / ry
        for iy in range(H):
            dy = ((iy + 0.5) * inv_ss - cy) * inv_ry
            dy2 = dy * dy
            row = iy * W
            for ix in range(W):
                dx = ((ix + 0.5) * inv_ss - cx) * inv_rx
                if dx * dx + dy2 > 1.0:
                    buf[(row + ix) * 4 : (row + ix) * 4 + 4] = b"\x00\x00\x00\x00"

    def to_rows(self):
        ss = self.ss
        W = self.W
        buf = self.buf
        area = ss * ss
        rows = []
        for y in range(self.h):
            row = []
            base_y = y * ss
            for x in range(self.w):
                sr = sg = sb = sa = 0
                base_x = x * ss
                for sy in range(ss):
                    idx = ((base_y + sy) * W + base_x) * 4
                    for _ in range(ss):
                        a = buf[idx + 3]
                        if a:
                            sr += buf[idx] * a
                            sg += buf[idx + 1] * a
                            sb += buf[idx + 2] * a
                            sa += a
                        idx += 4
                if sa == 0:
                    row.append((0, 0, 0, 0))
                else:
                    row.append(
                        (
                            int(sr / sa + 0.5),
                            int(sg / sa + 0.5),
                            int(sb / sa + 0.5),
                            int(sa / area + 0.5),
                        )
                    )
            rows.append(row)
        return rows


def resize_rows(rows, dw, dh):
    sh = len(rows)
    sw = len(rows[0])
    if sw == dw and sh == dh:
        return rows

    def spans(src, dst):
        result = []
        scale = src / dst
        for i in range(dst):
            start = i * scale
            end = (i + 1) * scale
            s0 = int(math.floor(start))
            s1 = int(math.ceil(end))
            items = []
            for s in range(max(0, s0), min(src, s1)):
                overlap = min(end, s + 1) - max(start, s)
                if overlap > 0:
                    items.append((s, overlap))
            result.append(items)
        return result

    x_spans = spans(sw, dw)
    y_spans = spans(sh, dh)
    total_w = (sw / dw) * (sh / dh)
    out = []
    for ys in y_spans:
        row = []
        for xs in x_spans:
            sr = sg = sb = sa = 0
            for sy, wy in ys:
                src_row = rows[sy]
                for sx, wx in xs:
                    r, g, b, a = src_row[sx]
                    if a:
                        w = wx * wy
                        sr += r * a * w
                        sg += g * a * w
                        sb += b * a * w
                        sa += a * w
            if sa <= 0:
                row.append((0, 0, 0, 0))
            else:
                row.append(
                    (
                        int(sr / sa + 0.5),
                        int(sg / sa + 0.5),
                        int(sb / sa + 0.5),
                        int(sa / total_w + 0.5),
                    )
                )
        out.append(row)
    return out


def vignette(rows, strength):
    h = len(rows)
    w = len(rows[0])
    vr, vg, vb = VIGNETTE
    out = []
    for y, row in enumerate(rows):
        py = (y + 0.5) / h * 2.0 - 1.0
        new_row = []
        for x, (r, g, b, a) in enumerate(row):
            px = (x + 0.5) / w * 2.0 - 1.0
            d = math.sqrt((px * px + py * py) * 0.5)
            t = (d - 0.45) / 0.55
            if t <= 0.0:
                new_row.append((r, g, b, a))
                continue
            if t > 1.0:
                t = 1.0
            f = strength * t * t * (3.0 - 2.0 * t)
            new_row.append(
                (
                    int(lerp(r, vr, f) + 0.5),
                    int(lerp(g, vg, f) + 0.5),
                    int(lerp(b, vb, f) + 0.5),
                    a,
                )
            )
        out.append(new_row)
    return out


def write_png(path, rows):
    height = len(rows)
    width = len(rows[0])
    raw = bytearray()
    for row in rows:
        raw.append(0)
        for (r, g, b, a) in row:
            raw.extend((r, g, b, a))

    def chunk(kind, data):
        return (
            struct.pack(">I", len(data))
            + kind
            + data
            + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)
        )

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(bytes(raw), 9))
    png += chunk(b"IEND", b"")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as file:
        file.write(png)


# ---- drawing helpers -------------------------------------------------------

def text_width(text, cell, gap):
    widths = [len(GLYPHS[ch][0]) for ch in text]
    return sum(widths) * cell + max(0, len(text) - 1) * gap


def color_at(stops, t):
    if t <= 0.5:
        return lerp_color(stops[0], stops[1], t * 2.0)
    return lerp_color(stops[1], stops[2], (t - 0.5) * 2.0)


def draw_pixel_text(r, text, x, y, cell, gap, stops, shadow=None, shadow_alpha=0.0,
                    shadow_dx=0.0, shadow_dy=0.0):
    blocks = []
    cursor = x
    for ch in text:
        glyph = GLYPHS[ch]
        gw = len(glyph[0])
        for gy, row in enumerate(glyph):
            for gx, cell_value in enumerate(row):
                if cell_value == "#":
                    blocks.append((cursor + gx * cell, y + gy * cell, gy))
        cursor += gw * cell + gap
    if shadow is not None and shadow_alpha > 0:
        for bx, by, _ in blocks:
            r.rect(bx + shadow_dx, by + shadow_dy, bx + shadow_dx + cell, by + shadow_dy + cell,
                   shadow, shadow_alpha)
    colors = [color_at(stops, gy / 6.0) for gy in range(7)]
    for bx, by, gy in blocks:
        r.rect(bx, by, bx + cell, by + cell, colors[gy], 1.0)


def draw_diamond(r, cx, cy, half, color, shadow=None, shadow_alpha=0.0, shadow_dx=0.0,
                 shadow_dy=0.0):
    def points(ox, oy):
        return [
            (cx + ox, cy - half + oy),
            (cx + half + ox, cy + oy),
            (cx + ox, cy + half + oy),
            (cx - half + ox, cy + oy),
        ]

    if shadow is not None and shadow_alpha > 0:
        r.polygon(points(shadow_dx, shadow_dy), shadow, shadow_alpha)
    r.polygon(points(0.0, 0.0), color)


def draw_background(r, size, center_x=None, center_y=None):
    r.rounded_rect_grad(0, 0, size, size, 0.0, NAVY_TOP, NAVY_BOTTOM)
    if center_x is None:
        center_x = size * 0.5
    if center_y is None:
        center_y = size * 0.52
    r.glow(center_x, center_y, size * 0.50, (58, 108, 225), 0.42, 2.0)
    r.glow(center_x, center_y, size * 0.32, (255, 196, 84), 0.10, 2.2)
    r.scanlines(0, 0, size, size, max(2.0, size * 0.024), max(1.0, size * 0.007),
                (0, 0, 0), 0.08)


def draw_tv(r, x, y, w, h, silhouette=False):
    white = (255, 255, 255)
    cx = x + w * 0.5

    # Ground shadow.
    if not silhouette:
        r.ellipse(cx, y + h * 1.085, w * 0.44, h * 0.052, (3, 6, 15), 0.45)

    # Rabbit-ear antenna.
    ant_base = (cx, y + h * 0.04)
    ant_left = (x + w * 0.205, y - h * 0.33)
    ant_right = (x + w * 0.795, y - h * 0.33)
    if silhouette:
        for tip in (ant_left, ant_right):
            r.capsule(ant_base[0], ant_base[1], tip[0], tip[1], w * 0.045, white)
            r.ellipse(tip[0], tip[1], w * 0.05, w * 0.05, white)
    else:
        for tip in (ant_left, ant_right):
            r.capsule(ant_base[0], ant_base[1], tip[0], tip[1], w * 0.052, (74, 54, 16))
        for tip in (ant_left, ant_right):
            r.capsule(ant_base[0], ant_base[1], tip[0], tip[1], w * 0.034, (224, 186, 92))
        for tip in (ant_left, ant_right):
            r.ellipse(tip[0], tip[1], w * 0.056, w * 0.056, (74, 54, 16))
            r.ellipse(tip[0], tip[1], w * 0.038, w * 0.038, (250, 220, 132))

    # Feet.
    foot_color = white if silhouette else (88, 66, 22)
    r.rounded_rect(x + w * 0.15, y + h * 0.96, x + w * 0.33, y + h * 1.075, w * 0.018, foot_color)
    r.rounded_rect(x + w * 0.67, y + h * 0.96, x + w * 0.85, y + h * 1.075, w * 0.018, foot_color)

    # Casing.
    if silhouette:
        r.rounded_rect(x, y, x + w, y + h, w * 0.115, white)
    else:
        r.rounded_rect(x + w * 0.018, y + h * 0.035, x + w * 1.018, y + h * 1.035,
                       w * 0.115, CASING_SHADOW, 0.42)
        r.rounded_rect_grad(x, y, x + w, y + h, w * 0.115, BODY_TOP, BODY_BOTTOM)
        r.rounded_rect(x + w * 0.035, y + h * 0.03, x + w * 0.965, y + h * 0.30,
                       w * 0.08, (255, 244, 200), 0.16)

    # Screen.
    sx0 = x + w * 0.085
    sy0 = y + h * 0.13
    sx1 = x + w * 0.775
    sy1 = y + h * 0.87
    sw = sx1 - sx0
    sh = sy1 - sy0
    screen_r = w * 0.055

    cell = max(1, int(round(min(sw * 0.50 / 5.0, sh * 0.85 / 7.0))))
    qw = 5 * cell
    qh = 7 * cell
    qx = (sx0 + sx1) * 0.5 - qw * 0.5
    qy = (sy0 + sy1) * 0.5 - qh * 0.5

    if silhouette:
        r.erase_rounded_rect(sx0, sy0, sx1, sy1, screen_r)
        draw_pixel_text(r, "?", qx, qy, cell, 0, (white, white, white))
    else:
        r.rounded_rect(sx0 - w * 0.018, sy0 - h * 0.022, sx1 + w * 0.018, sy1 + h * 0.022,
                       screen_r + w * 0.012, BEZEL)
        r.rounded_rect_grad(sx0, sy0, sx1, sy1, screen_r, SCREEN_TOP, SCREEN_BOTTOM)
        r.glow((sx0 + sx1) * 0.5, (sy0 + sy1) * 0.5, min(sw, sh) * 1.0,
               (100, 180, 255), 0.42, 2.0, clip=(sx0, sy0, sx1, sy1))
        r.scanlines(sx0 + sw * 0.075, sy0 + sh * 0.075, sx1 - sw * 0.075, sy1 - sh * 0.075,
                    max(2.0, h * 0.032), max(1.0, h * 0.012), (0, 0, 0), 0.14)
        r.ellipse(sx0 + sw * 0.27, sy0 + sh * 0.15, sw * 0.22, sh * 0.055,
                  (255, 255, 255), 0.10)
        draw_pixel_text(r, "?", qx, qy, cell, 0, (GOLD_LIGHT, GOLD, GOLD_DEEP),
                        shadow=GOLD_SHADOW, shadow_alpha=0.75,
                        shadow_dx=cell * 0.28, shadow_dy=cell * 0.28)

    # Right-hand control panel: two knobs and a power LED.
    pcx = x + w * 0.88
    knob_r = w * 0.050
    if silhouette:
        for ky in (0.32, 0.56):
            r.erase_ellipse(pcx, y + h * ky, knob_r * 1.12, knob_r * 1.12)
        r.erase_ellipse(pcx, y + h * 0.79, w * 0.032, w * 0.032)
    else:
        for ky, angle in ((0.32, -55.0), (0.56, -20.0)):
            cyk = y + h * ky
            r.ellipse(pcx, cyk, knob_r * 1.15, knob_r * 1.15, (92, 70, 20))
            r.ellipse(pcx, cyk, knob_r, knob_r, (246, 212, 118))
            r.ellipse(pcx - knob_r * 0.3, cyk - knob_r * 0.3, knob_r * 0.42,
                      knob_r * 0.42, (255, 244, 200), 0.65)
            rad = math.radians(angle)
            r.capsule(pcx, cyk, pcx + math.cos(rad) * knob_r * 0.62,
                      cyk + math.sin(rad) * knob_r * 0.62, w * 0.014, (96, 72, 18))
        r.glow(pcx, y + h * 0.79, w * 0.075, (255, 96, 96), 0.45, 2.0)
        r.ellipse(pcx, y + h * 0.79, w * 0.022, w * 0.022, RED)
        r.ellipse(pcx - w * 0.006, y + h * 0.79 - w * 0.006, w * 0.008, w * 0.008,
                  (255, 190, 190), 0.8)

    # Speaker slots under the screen.
    if not silhouette:
        for frac, length in ((0.905, 0.19), (0.935, 0.15), (0.965, 0.11)):
            yy = y + h * frac
            r.capsule(x + w * 0.11, yy, x + w * (0.11 + length), yy, h * 0.014,
                      (92, 70, 20), 0.5)


def draw_icon_tv(r, size, silhouette=False):
    u = size / 108.0
    w = 47.0 * u
    h = 0.70 * w
    antenna = 0.33 * h + 0.052 * w  # top of antenna balls above casing
    bottom = 1.075 * h
    x = size * 0.5 - w * 0.5
    y = size * 0.5 - (bottom - antenna) * 0.5
    draw_tv(r, x, y, w, h, silhouette=silhouette)


# ---- compositions ----------------------------------------------------------

def banner_pixels():
    r = Raster(640, 360, ss=3, bg=NAVY_TOP + (255,))
    r.rounded_rect_grad(0, 0, 640, 360, 0.0, NAVY_TOP, NAVY_BOTTOM)
    r.glow(154, 190, 250, (56, 104, 220), 0.40, 2.0)
    r.glow(154, 180, 165, (255, 196, 84), 0.10, 2.2)
    r.glow(444, 175, 235, (40, 78, 180), 0.16, 2.2)
    r.scanlines(0, 0, 640, 360, 4.0, 1.0, (0, 0, 0), 0.10)

    # Retro TV on the left.
    tv_w = 206.0
    tv_h = 0.70 * tv_w
    draw_tv(r, 48.0, 118.0, tv_w, tv_h)

    # Wordmark on the right.
    region_x0, region_x1 = 278.0, 616.0
    region_w = region_x1 - region_x0

    title = "MILJONAREN"
    title_cell = 6
    title_gap = 4
    title_w = text_width(title, title_cell, title_gap)
    title_x = region_x0 + (region_w - title_w) * 0.5
    title_y = 123.0
    draw_pixel_text(r, title, title_x, title_y, title_cell, title_gap,
                    (GOLD_LIGHT, GOLD, GOLD_DEEP),
                    shadow=(4, 7, 18), shadow_alpha=0.65,
                    shadow_dx=2.0, shadow_dy=2.0)

    tv_cell = 8
    tv_gap = 10
    tv_text_w = text_width("TV", tv_cell, tv_gap)
    tv_x = region_x0 + (region_w - tv_text_w) * 0.5
    tv_y = 181.0
    draw_pixel_text(r, "TV", tv_x, tv_y, tv_cell, tv_gap,
                    (WARM_WHITE, WHITE, COOL_WHITE),
                    shadow=(4, 7, 18), shadow_alpha=0.6,
                    shadow_dx=2.5, shadow_dy=2.5)

    mid_y = tv_y + 7 * tv_cell * 0.5
    for diamond_x in (tv_x - 34.0, tv_x + tv_text_w + 34.0):
        draw_diamond(r, diamond_x, mid_y, 6.5, GOLD,
                     shadow=(4, 7, 18), shadow_alpha=0.55, shadow_dx=1.5, shadow_dy=1.5)

    # Double gold frame with corner accents.
    r.rect(13, 13, 627, 16, GOLD, 0.92)
    r.rect(13, 344, 627, 347, GOLD, 0.92)
    r.rect(13, 13, 16, 347, GOLD, 0.92)
    r.rect(624, 13, 627, 347, GOLD, 0.92)
    r.rect(21, 21, 619, 22, (150, 120, 35), 0.55)
    r.rect(21, 338, 619, 339, (150, 120, 35), 0.55)
    r.rect(21, 21, 22, 339, (150, 120, 35), 0.55)
    r.rect(618, 21, 619, 339, (150, 120, 35), 0.55)
    for cx, cy in ((14.5, 14.5), (625.5, 14.5), (14.5, 345.5), (625.5, 345.5)):
        draw_diamond(r, cx, cy, 7.0, GOLD_LIGHT)

    return vignette(r.to_rows(), 0.55)


def adaptive_background_rows(master_size=432, ss=3):
    r = Raster(master_size, master_size, ss=ss, bg=NAVY_TOP + (255,))
    draw_background(r, master_size)
    return r.to_rows()


def adaptive_foreground_rows(master_size=432, ss=3):
    r = Raster(master_size, master_size, ss=ss, bg=(0, 0, 0, 0))
    draw_icon_tv(r, master_size)
    return r.to_rows()


def adaptive_monochrome_rows(master_size=432, ss=3):
    r = Raster(master_size, master_size, ss=ss, bg=(0, 0, 0, 0))
    draw_icon_tv(r, master_size, silhouette=True)
    return r.to_rows()


def legacy_icon_rows(master_size=192, ss=4, circle=False):
    r = Raster(master_size, master_size, ss=ss, bg=NAVY_TOP + (255,))
    draw_background(r, master_size)
    w = master_size * 0.60
    h = 0.70 * w
    antenna = 0.33 * h + 0.052 * w
    bottom = 1.075 * h
    x = master_size * 0.5 - w * 0.5
    y = master_size * 0.5 - (bottom - antenna) * 0.5
    draw_tv(r, x, y, w, h)
    if circle:
        r.erase_outside_ellipse(master_size * 0.5, master_size * 0.5,
                                master_size * 0.5, master_size * 0.5)
    else:
        r.erase_outside_rounded_rect(0, 0, master_size, master_size, master_size * 0.21)
    rows = r.to_rows()
    return vignette(rows, 0.25)


ADAPTIVE_XML = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@mipmap/ic_launcher_background" />
    <foreground android:drawable="@mipmap/ic_launcher_foreground" />
    <monochrome android:drawable="@mipmap/ic_launcher_monochrome" />
</adaptive-icon>
"""

LEGACY_DENSITIES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
ADAPTIVE_DENSITIES = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}


def main():
    print("Rendering TV banner...")
    write_png(os.path.join(RES, "drawable-xhdpi", "tv_banner.png"), banner_pixels())

    print("Rendering adaptive icon layers...")
    adaptive_sources = {
        "ic_launcher_background": adaptive_background_rows(),
        "ic_launcher_foreground": adaptive_foreground_rows(),
        "ic_launcher_monochrome": adaptive_monochrome_rows(),
    }
    for density, size in ADAPTIVE_DENSITIES.items():
        folder = os.path.join(RES, f"mipmap-{density}")
        for name, master in adaptive_sources.items():
            rows = resize_rows(master, size, size)
            write_png(os.path.join(folder, f"{name}.png"), rows)
            print(f"  mipmap-{density}/{name}.png ({size}x{size})")

    print("Rendering legacy launcher icons...")
    square_master = legacy_icon_rows(circle=False)
    round_master = legacy_icon_rows(circle=True)
    for density, size in LEGACY_DENSITIES.items():
        folder = os.path.join(RES, f"mipmap-{density}")
        write_png(os.path.join(folder, "ic_launcher.png"),
                  resize_rows(square_master, size, size))
        write_png(os.path.join(folder, "ic_launcher_round.png"),
                  resize_rows(round_master, size, size))
        print(f"  mipmap-{density}/ic_launcher(.round).png ({size}x{size})")

    anydpi = os.path.join(RES, "mipmap-anydpi-v26")
    os.makedirs(anydpi, exist_ok=True)
    for name in ("ic_launcher.xml", "ic_launcher_round.xml"):
        with open(os.path.join(anydpi, name), "w", encoding="utf-8") as file:
            file.write(ADAPTIVE_XML)
    print("Done.")


if __name__ == "__main__":
    main()
