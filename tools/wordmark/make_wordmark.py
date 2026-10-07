"""Make the Remnas wordmark: one vector path from Bricolage Grotesque ExtraBold.

The app does not ship the font file. The wordmark is a path, and three files must agree on it:

- android/app/src/main/res/drawable/ic_wordmark_remna.xml  (the path and its canvas size)
- android/.../feature/splash/ui/SplashScreen.kt            (WORDMARK_WIDTH)
- landing/src/brand-shapes.ts                              (the same path for the web page)

Run without --write to print the numbers. Run with --write to update the three files.
Setup and examples: README.md in this folder.
"""

import argparse
import re
from pathlib import Path

from fontTools.pens.basePen import BasePen
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

REPO = Path(__file__).resolve().parents[2]
ANDROID_DRAWABLE = REPO / "android/app/src/main/res/drawable/ic_wordmark_remna.xml"
SPLASH_SCREEN = REPO / "android/app/src/main/java/com/dong/remna/feature/splash/ui/SplashScreen.kt"
LANDING_SHAPES = REPO / "landing/src/brand-shapes.ts"

# The approved design: weight 800, optical size 62, normal width, letter spacing -0.045em.
AXES = {"wght": 800, "opsz": 62, "wdth": 100}
LETTER_SPACING_EM = -0.045
# The path is written in units of 1/1000 em. On the splash the text size is 0.15 screen widths.
UNITS_PER_EM = 1000
SPLASH_TEXT_SIZE = 0.15


class SegmentPen(BasePen):
    """Records a glyph as absolute segments. BasePen splits TrueType curves into single quadratics."""

    def __init__(self, glyph_set):
        super().__init__(glyph_set)
        self.segments = []

    def _moveTo(self, pt):
        self.segments.append(("M", [pt]))

    def _lineTo(self, pt):
        self.segments.append(("L", [pt]))

    def _qCurveToOne(self, pt1, pt2):
        self.segments.append(("Q", [pt1, pt2]))

    def _curveToOne(self, pt1, pt2, pt3):
        self.segments.append(("C", [pt1, pt2, pt3]))

    def _closePath(self):
        self.segments.append(("Z", []))


def pair_kerning(font, left, right):
    """The kerning (extra x advance) the font's GPOS `kern` feature gives the pair left + right."""
    if "GPOS" not in font:
        return 0
    gpos = font["GPOS"].table
    lookups = set()
    for record in gpos.FeatureList.FeatureRecord:
        if record.FeatureTag == "kern":
            lookups.update(record.Feature.LookupListIndex)
    for index in sorted(lookups):
        for sub in gpos.LookupList.Lookup[index].SubTable:
            if sub.LookupType == 9:  # an extension lookup wraps the real subtable
                sub = sub.ExtSubTable
            if sub.LookupType != 2 or left not in sub.Coverage.glyphs:
                continue
            if sub.Format == 1:
                pair_set = sub.PairSet[sub.Coverage.glyphs.index(left)]
                for pair in pair_set.PairValueRecord:
                    if pair.SecondGlyph == right and pair.Value1 is not None:
                        return pair.Value1.XAdvance or 0
            else:
                class1 = sub.ClassDef1.classDefs.get(left, 0)
                class2 = sub.ClassDef2.classDefs.get(right, 0)
                value = sub.Class1Record[class1].Class2Record[class2].Value1
                if value is not None and (value.XAdvance or 0) != 0:
                    return value.XAdvance
    return 0


def number(value):
    """One decimal place, and no decimal place for a whole number: 14, 272.4."""
    text = f"{value:.1f}"
    return text[:-2] if text.endswith(".0") else text


def build_wordmark(word, font_path):
    """Returns (path, width, height). The ink starts at x = 0 and y = 0, and y points down."""
    font = instancer.instantiateVariableFont(TTFont(font_path), AXES)
    scale = UNITS_PER_EM / font["head"].unitsPerEm
    glyph_set = font.getGlyphSet()
    cmap = font.getBestCmap()
    missing = [char for char in word if ord(char) not in cmap]
    if missing:
        raise SystemExit(f"The font has no glyph for: {' '.join(missing)}")
    names = [cmap[ord(char)] for char in word]

    x = 0.0
    segments = []
    for index, name in enumerate(names):
        pen = SegmentPen(glyph_set)
        glyph_set[name].draw(pen)
        for command, points in pen.segments:
            segments.append((command, [((px + x) * scale, py * scale) for px, py in points]))
        kerning = pair_kerning(font, name, names[index + 1]) if index + 1 < len(names) else 0
        x += font["hmtx"][name][0] + kerning + LETTER_SPACING_EM * font["head"].unitsPerEm

    xs = [px for _, points in segments for px, _ in points]
    ys = [py for _, points in segments for _, py in points]
    left, top = min(xs), max(ys)
    width, height = max(xs) - left, top - min(ys)

    parts = []
    current = None
    for command, points in segments:
        if command == "Z":
            parts.append("Z")
            continue
        # A font has y pointing up. A vector drawable and an SVG have y pointing down.
        points = [(px - left, top - py) for px, py in points]
        if command == "L":
            px, py = points[0]
            same_x = number(px) == number(current[0])
            same_y = number(py) == number(current[1])
            if same_y and not same_x:
                parts.append(f"H{number(px)}")
            elif same_x:
                parts.append(f"V{number(py)}")
            else:
                parts.append(f"L{number(px)} {number(py)}")
        else:
            parts.append(command + " ".join(f"{number(px)} {number(py)}" for px, py in points))
        current = points[-1]
    return "".join(parts), width, height


def replace_once(text, pattern, replacement, file):
    """Replaces the single match of pattern. Fails loudly if the file no longer has it."""
    new_text, count = re.subn(pattern, lambda _match: replacement, text)
    if count != 1:
        raise SystemExit(f"{file}: expected 1 match for {pattern!r}, found {count}")
    return new_text


def write_files(word, path, width, height):
    canvas_width = f"{width:.2f}"
    canvas_height = number(height)

    xml = ANDROID_DRAWABLE.read_text()
    xml = replace_once(xml, r'The word "[^"]+" as a shape', f'The word "{word}" as a shape', ANDROID_DRAWABLE)
    xml = replace_once(xml, r'android:width="[^"]+"', f'android:width="{number(width / 10)}dp"', ANDROID_DRAWABLE)
    xml = replace_once(xml, r'android:height="[^"]+"', f'android:height="{number(height / 10)}dp"', ANDROID_DRAWABLE)
    xml = replace_once(
        xml, r'android:viewportWidth="[^"]+"', f'android:viewportWidth="{canvas_width}"', ANDROID_DRAWABLE
    )
    xml = replace_once(
        xml, r'android:viewportHeight="[^"]+"', f'android:viewportHeight="{canvas_height}"', ANDROID_DRAWABLE
    )
    xml = replace_once(xml, r'android:pathData="[^"]+"', f'android:pathData="{path}"', ANDROID_DRAWABLE)
    ANDROID_DRAWABLE.write_text(xml)

    splash_width = f"{width / UNITS_PER_EM * SPLASH_TEXT_SIZE:.4f}"
    kotlin = SPLASH_SCREEN.read_text()
    kotlin = replace_once(
        kotlin,
        r'the word "[^"]+"\n// is [0-9.]+ units wide \([0-9.]+ font units\)',
        f'the word "{word}"\n// is {splash_width} units wide ({canvas_width} font units)',
        SPLASH_SCREEN,
    )
    kotlin = replace_once(
        kotlin,
        r"private const val WORDMARK_WIDTH = [0-9.]+f",
        f"private const val WORDMARK_WIDTH = {splash_width}f",
        SPLASH_SCREEN,
    )
    SPLASH_SCREEN.write_text(kotlin)

    shapes = LANDING_SHAPES.read_text()
    shapes = replace_once(
        shapes, r'the word "[^"]+" as one path', f'the word "{word}" as one path', LANDING_SHAPES
    )
    shapes = replace_once(
        shapes,
        r'export const wordmarkViewBox = "[^"]+";',
        f'export const wordmarkViewBox = "0 0 {canvas_width} {canvas_height}";',
        LANDING_SHAPES,
    )
    shapes = replace_once(
        shapes, r'export const wordmarkPath =\n  "[^"]+";', f'export const wordmarkPath =\n  "{path}";', LANDING_SHAPES
    )
    LANDING_SHAPES.write_text(shapes)


def main():
    parser = argparse.ArgumentParser(description="Make the wordmark path from Bricolage Grotesque.")
    parser.add_argument("word", help='the word to draw, for example "remnas"')
    parser.add_argument("--font", required=True, help="path to the Bricolage Grotesque variable .ttf file")
    parser.add_argument("--write", action="store_true", help="update the Android and landing files")
    args = parser.parse_args()

    path, width, height = build_wordmark(args.word, args.font)
    print(f"word:          {args.word}")
    print(f"canvas:        {width:.2f} x {number(height)}")
    print(f"splash width:  {width / UNITS_PER_EM * SPLASH_TEXT_SIZE:.4f}")
    print(f"path length:   {len(path)} characters")
    if args.write:
        write_files(args.word, path, width, height)
        print("updated:       ic_wordmark_remna.xml, SplashScreen.kt, brand-shapes.ts")
    else:
        print(path)


if __name__ == "__main__":
    main()
