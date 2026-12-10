"""Bake the KYVERO menu font resources offline using Pillow and FreeType."""

import json
from pathlib import Path
import unicodedata

from PIL import Image, ImageFont


ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "core/src/main/resources/assets/kyvero"
SOURCE = ROOT / "development/fonts/SourceSans3-Semibold.ttf"
SIZES = (12, 14, 16, 18, 20, 22, 24, 26, 28, 30, 32, 36, 40, 44, 48, 56, 64)
COLUMNS = 16
SPACES = " \u00a0\u2009\u202f\u200b"
SYMBOLS = "‐–—‘’‚“”„•…‰′″‹›⁄€™←↑→↓↵↔↕✓✕★☆◆◇"


def visible_glyphs(font):
    # Pillow renders unsupported characters with the same missing glyph.
    missing, _ = font.getmask2("\U0010ffff", mode="L", anchor="ls")
    missing_pixels = bytes(missing)
    candidates = (chr(codepoint) for codepoint in range(0x20, 0x180))
    for character in dict.fromkeys((*candidates, *SYMBOLS, "ẞ")):
        if character in SPACES or unicodedata.category(character)[0] == "C":
            continue
        mask, offset = font.getmask2(character, mode="L", anchor="ls")
        pixels = bytes(mask)
        if not pixels or (mask.size == missing.size and pixels == missing_pixels):
            continue
        glyph = Image.frombytes("L", mask.size, pixels)
        bounds = glyph.getbbox()
        if bounds is None:
            continue
        left = offset[0] + bounds[0]
        top = offset[1] + bounds[1]
        advance = max(round(font.getlength(character)), left + bounds[2] - bounds[0] + 1)
        yield character, glyph.crop(bounds), left, top, advance


def bake(size):
    font = ImageFont.truetype(SOURCE, size)
    glyphs = list(visible_glyphs(font))
    # Keep the entire glyph even when a bearing is negative (for example j).
    ascent = max(-top for _, _, _, top, _ in glyphs)
    descent = max(top + glyph.height for _, glyph, _, top, _ in glyphs)
    width = max(max(0, left) + glyph.width for _, glyph, left, _, _ in glyphs)
    width = max(width, max(advance - 1 for _, _, _, _, advance in glyphs))
    # Separate the faint advance marker from the ink at the bottom of the cell.
    height = ascent + descent + 1
    rows = (len(glyphs) + COLUMNS - 1) // COLUMNS
    alpha = Image.new("L", (COLUMNS * width, rows * height))
    characters = []
    for index, (character, glyph, left, top, advance) in enumerate(glyphs):
        row, column = divmod(index, COLUMNS)
        x, y = column * width, row * height
        ink_right = max(0, left) + glyph.width
        alpha.paste(glyph, (x + max(0, left), y + ascent + top))
        # Bitmap providers calculate advance as the right-most nonzero alpha plus
        # one pixel of spacing. Preserve extra side bearing below visible alpha.
        if advance > ink_right + 1:
            alpha.putpixel((x + advance - 2, y + height - 1), 1)
        characters.append(character)

    atlas = Image.new("RGBA", alpha.size, "white")
    atlas.putalpha(alpha)
    atlas_directory = ASSETS / "textures/font"
    atlas_directory.mkdir(parents=True, exist_ok=True)
    atlas.save(atlas_directory / f"raster_{size}.png", optimize=True)

    characters += ["\0"] * (rows * COLUMNS - len(characters))
    definition = {"providers": [
        {"type": "space", "advances": {character: round(font.getlength(character)) for character in SPACES}},
        {"type": "bitmap", "file": f"kyvero:font/raster_{size}.png", "height": height, "ascent": ascent,
         "chars": ["".join(characters[start:start + COLUMNS]) for start in range(0, len(characters), COLUMNS)]},
        {"type": "reference", "id": "minecraft:default"},
    ]}
    (ASSETS / f"font/raster_{size}.json").write_text(json.dumps(definition, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    for size in SIZES:
        bake(size)
