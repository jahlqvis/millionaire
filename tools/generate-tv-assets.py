#!/usr/bin/env python3
"""Generate original pixel-art launcher icon and Android TV banner (no third-party art).
Run from any directory with: python3 tools/generate-tv-assets.py
"""
import os
import struct
import zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app-tv", "src", "main", "res")

NAVY = (11, 16, 32, 255)
NAVY_ALT = (14, 21, 48, 255)
GOLD = (212, 175, 55, 255)
GOLD_DARK = (150, 120, 35, 255)
WHITE = (245, 247, 255, 255)

GLYPHS = {
    "M": ["#...#", "##.##", "#.#.#", "#...#", "#...#", "#...#", "#...#"],
    "I": ["#####", "..#..", "..#..", "..#..", "..#..", "..#..", "#####"],
    "L": ["#....", "#....", "#....", "#....", "#....", "#....", "#####"],
    "J": ["..###", "....#", "....#", "....#", "#...#", "#...#", ".###."],
    "O": [".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."],
    "N": ["#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#"],
    "A": [".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"],
    "R": ["####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#"],
    "E": ["#####", "#....", "#....", "####.", "#....", "#....", "#####"],
    "T": ["#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."],
    "V": ["#...#", "#...#", "#...#", "#...#", "#...#", ".#.#.", "..#.."],
    "?": [".###.", "#...#", "....#", "...#.", "..#..", ".....", "..#.."],
    " ": [".....", ".....", ".....", ".....", ".....", ".....", "....."],
}


class Canvas:
    def __init__(self, width, height, color):
        self.width = width
        self.height = height
        self.px = [[color for _ in range(width)] for _ in range(height)]

    def set(self, x, y, color):
        if 0 <= x < self.width and 0 <= y < self.height:
            self.px[y][x] = color

    def rect(self, x0, y0, x1, y1, color):
        for y in range(y0, y1):
            for x in range(x0, x1):
                self.set(x, y, color)

    def outline(self, x0, y0, x1, y1, thickness, color):
        self.rect(x0, y0, x1, y0 + thickness, color)
        self.rect(x0, y1 - thickness, x1, y1, color)
        self.rect(x0, y0, x0 + thickness, y1, color)
        self.rect(x1 - thickness, y0, x1, y1, color)

    def circle(self, cx, cy, radius, color):
        r2 = radius * radius
        for y in range(int(cy - radius - 1), int(cy + radius + 2)):
            for x in range(int(cx - radius - 1), int(cx + radius + 2)):
                if (x - cx) ** 2 + (y - cy) ** 2 <= r2:
                    self.set(x, y, color)

    def glyph(self, ch, x, y, scale, color):
        for gy, row in enumerate(GLYPHS[ch]):
            for gx, cell in enumerate(row):
                if cell == "#":
                    for sy in range(scale):
                        for sx in range(scale):
                            self.set(x + gx * scale + sx, y + gy * scale + sy, color)

    def text_width(self, text, scale, spacing):
        return len(text) * 5 * scale + (len(text) - 1) * spacing

    def text(self, text, x, y, scale, spacing, color):
        cursor = x
        for ch in text:
            self.glyph(ch, cursor, y, scale, color)
            cursor += 5 * scale + spacing


def write_png(path, pixel_rows):
    height = len(pixel_rows)
    width = len(pixel_rows[0])
    raw = bytearray()
    for row in pixel_rows:
        raw.append(0)
        for (r, g, b, a) in row:
            raw.extend((r, g, b, a))

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(bytes(raw), 9))
    png += chunk(b"IEND", b"")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as file:
        file.write(png)


def icon_pixels():
    canvas = Canvas(24, 24, NAVY)
    canvas.outline(0, 0, 24, 24, 1, GOLD_DARK)
    canvas.circle(12, 12, 9, GOLD)
    canvas.glyph("?", 7, 5, 2, NAVY)
    return canvas.px


def banner_pixels():
    canvas = Canvas(640, 360, NAVY)
    # Subtle retro scanlines.
    for y in range(0, 360, 4):
        for x in range(640):
            canvas.set(x, y, NAVY_ALT)
    canvas.outline(18, 18, 622, 342, 6, GOLD)
    canvas.outline(30, 30, 610, 330, 1, GOLD_DARK)

    title = "MILJONAREN"
    title_scale = 8
    title_spacing = 8
    title_width = canvas.text_width(title, title_scale, title_spacing)
    canvas.text(title, (640 - title_width) // 2, 112, title_scale, title_spacing, GOLD)

    tv = "TV"
    tv_scale = 8
    tv_spacing = 10
    tv_width = canvas.text_width(tv, tv_scale, tv_spacing)
    tv_x = (640 - tv_width) // 2
    tv_y = 206
    canvas.text(tv, tv_x, tv_y, tv_scale, tv_spacing, WHITE)

    # Decorative pixel diamonds flanking "TV".
    mid_y = tv_y + (7 * tv_scale) // 2
    for center_x in (tv_x - 46, tv_x + tv_width + 46):
        for dy in range(-6, 7):
            half = 6 - abs(dy)
            for dx in range(-half, half + 1):
                canvas.set(center_x + dx, mid_y + dy, GOLD)
    return canvas.px


def main():
    icon = icon_pixels()
    for density, size in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
        factor = size // 24
        write_png(os.path.join(RES, f"mipmap-{density}", "ic_launcher.png"), _scale(icon, factor))
    write_png(os.path.join(RES, "drawable-xhdpi", "tv_banner.png"), banner_pixels())


def _scale(grid, factor):
    rows = []
    for row in grid:
        expanded = []
        for pixel in row:
            expanded.extend([pixel] * factor)
        for _ in range(factor):
            rows.append(list(expanded))
    return rows


if __name__ == "__main__":
    main()
