#!/usr/bin/env python3
"""Generate the STO Engine Reviewer launcher icons (red brand).

Same design as the STO Deck Reviewer icon (rounded square, inner border,
stacked "STO / ENGINE / REVIEWER" text) but in this app's red palette.

Writes legacy, round and adaptive-foreground PNGs for every density, plus
the adaptive icon XMLs and the background color.

Usage: python tools/make_icons.py
"""
from __future__ import annotations

from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app" / "src" / "main" / "res"

BRAND = (179, 38, 30, 255)      # #B3261E, the app's primary red
BORDER = (255, 138, 128, 235)   # light red inner border
TEXT = (255, 255, 255, 255)

FONT_PATH = "C:/Windows/Fonts/arialbd.ttf"

# Launcher size per density; the adaptive foreground is 2.25x that.
DENSITIES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
SUPERSAMPLE = 4


def _font(px: float) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(FONT_PATH, max(1, round(px)))


def draw_design(img: Image.Image, box: tuple[float, float, float], round_bg: bool, background: bool) -> None:
    """Draw the icon design inside box=(x0, y0, side)."""
    x0, y0, side = box
    d = ImageDraw.Draw(img)
    if background:
        if round_bg:
            d.ellipse([x0, y0, x0 + side, y0 + side], fill=BRAND)
        else:
            d.rounded_rectangle([x0, y0, x0 + side, y0 + side], radius=side * 0.22, fill=BRAND)

    inset = side * 0.095
    d.rounded_rectangle(
        [x0 + inset, y0 + inset, x0 + side - inset, y0 + side - inset],
        radius=side * 0.16,
        outline=BORDER,
        width=max(1, round(side * 0.012)),
    )

    cx = x0 + side / 2
    d.text((cx, y0 + side * 0.40), "STO", font=_font(side * 0.335), fill=TEXT, anchor="mm")
    d.text((cx, y0 + side * 0.60), "ENGINE", font=_font(side * 0.125), fill=TEXT, anchor="mm")
    d.text((cx, y0 + side * 0.71), "REVIEWER", font=_font(side * 0.095), fill=TEXT, anchor="mm")


def render(size: int, round_bg: bool, background: bool, design_scale: float = 1.0) -> Image.Image:
    n = size * SUPERSAMPLE
    img = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    side = n * design_scale
    off = (n - side) / 2
    draw_design(img, (off, off, side), round_bg=round_bg, background=background)
    return img.resize((size, size), Image.LANCZOS)


def main() -> None:
    for density, size in DENSITIES.items():
        folder = RES / f"mipmap-{density}"
        folder.mkdir(parents=True, exist_ok=True)
        render(size, round_bg=False, background=True).save(folder / "ic_launcher.png")
        render(size, round_bg=True, background=True).save(folder / "ic_launcher_round.png")
        foreground = round(size * 2.25)
        # Keep the design inside the adaptive-icon safe zone (center ~2/3).
        render(foreground, round_bg=False, background=False, design_scale=0.66).save(
            folder / "ic_launcher_foreground.png"
        )
        print(f"{density}: legacy/round/foreground written")

    anydpi = RES / "mipmap-anydpi-v26"
    anydpi.mkdir(parents=True, exist_ok=True)
    adaptive = (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        '    <background android:drawable="@color/ic_launcher_background" />\n'
        '    <foreground android:drawable="@mipmap/ic_launcher_foreground" />\n'
        "</adaptive-icon>\n"
    )
    (anydpi / "ic_launcher.xml").write_text(adaptive, encoding="utf-8")
    (anydpi / "ic_launcher_round.xml").write_text(adaptive, encoding="utf-8")

    values = RES / "values"
    values.mkdir(parents=True, exist_ok=True)
    (values / "colors.xml").write_text(
        "<resources>\n    <color name=\"ic_launcher_background\">#B3261E</color>\n</resources>\n",
        encoding="utf-8",
    )
    print("adaptive icon XML and colors.xml written")


if __name__ == "__main__":
    main()
