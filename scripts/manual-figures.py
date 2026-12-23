#!/usr/bin/env python3
"""Crop the user-manual screenshots and place their numbered callouts.

Reads a capture run from build/manual-shots/<en|zh>/<shot>.png with a uiautomator dump
(<shot>.xml) of the same moment, taken on a 2400x1080 screen. Writes the cropped images
to docs/user_manual/img/<en|zh>/<figure>.jpg and marks.json, which holds every callout
("marks": x, y, number) and tap frame ("taps": x1, y1, x2, y2) as fractions of the image.
Callouts are found by the text of the UI element, so a new capture only needs a rerun.

The crops leave out the status bar, the callsign and own-position panel, and the
"DEVELOPER BUILD" watermark. New images carry no metadata.

Usage: python scripts/manual-figures.py [--shots build/manual-shots]
Needs Pillow.
"""
import argparse
import json
import re
import xml.etree.ElementTree as ET
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "docs" / "user_manual" / "img"
WIDTH = 1000  # px of an image; JPEG keeps the PDF inside the APK small
QUALITY = 80
PAD = 4  # px between an element and its tap frame

GOTO = (406, 84, 1716, 920)
MAP = (700, 110, 1360, 590)

# figure -> (shot, crop, marks, taps). crop is (x, y, w, h), or one per language.
# marks are (number, locator, anchor); taps are locators. A locator is a regex for the
# whole text of a UI element, or ("px", x, y) in screen pixels. Anchors: L left of the
# element, TL inside its top-left corner, C centre, R inside its right end.
FIGURES = {
    "tools": ("tools", (1644, 194, 756, 823), [], [r"TW Coordinates"]),
    "page_top": ("page", {"en": (1290, 210, 1090, 772), "zh": (1290, 86, 1090, 880)}, [
        (1, r"TW Coordinates settings|TW Coordinates 設定", "TL"),
        (2, r"Show house numbers on map.*|在地圖上顯示門牌號碼.*", "R"),
        (3, r"Yellow|黃色", "L"),
        (4, r"✓", "TL"),
        (5, r"Total: .*|共佔用 .*", "R"),
    ], []),
    "page_data": ("page2", {"en": (1290, 210, 1090, 807), "zh": (1290, 140, 1090, 830)}, [
        (1, r"Total: .*|共佔用 .*", "R"),
        (2, r"台中市", "R+"),
        (3, r"⋮", "TL"),
        (4, r"Import…|匯入…", "TL"),
    ], []),
    "page_switch": ("page", {"en": (1290, 470, 1090, 340), "zh": (1290, 346, 1090, 340)}, [],
                    [r"Show house numbers on map.*|在地圖上顯示門牌號碼.*"]),
    "house_map": ("mapb", MAP, [
        (1, ("px", 1130, 343), "L"),
        (2, ("px", 866, 640), "L"),
        (3, ("px", 1901, 455), "L"),
    ], []),
    "house_tap": ("tap", (526, 262, 1476, 555), [
        (1, r"Addresses here.*|此處地址.*", "R"),
        (2, r"台中市中區大誠里大誠街２９號", "R"),
        (3, r"OK", "TL"),
    ], []),
    "goto_open": ("tw1", GOTO, [], [r"Taiwan|台灣"]),
    "goto_taipower": ("tw1", GOTO, [
        (1, r"Taiwan|台灣", "L"),
        (2, r"TWD97", "TL"),
        (3, r"G5842 .*", "R"),
        (4, r"Guided fields|分欄輸入", "TL"),
        (5, r"Auto Fill", "TL"),
        (6, r"Clear", "TL"),
        (7, ("px", 2020, 812), "C"),
        (8, r"OK", "TL"),
    ], []),
    "goto_guided": ("tw2", GOTO, [
        (1, r"G", "R"),
        (2, r"5842", "R"),
        (3, r"AC", "R"),
        (4, r"\d{4}", "R", 1),
        (5, r"Single field|單欄輸入", "TL"),
    ], []),
    "goto_twd97": ("tw3", GOTO, [
        (1, r"TWD97", "TL"),
        (2, r"Easting|東向座標", "TL"),
        (3, r"Northing|北向座標", "TL"),
    ], []),
    "goto_address": ("tw4", GOTO, [
        (1, r"Address|地址", "TL"),
        (2, r"台中市中區.*", "R"),
        (3, r"Structured fields|分欄輸入", "TL"),
    ], []),
    "goto_structured": ("tw5", GOTO, [
        (1, r"臺中市", "R"),
        (2, r"中區", "R"),
        (3, r"大誠里大誠街", "R"),
        (4, r"11巷\d+號", "R"),
        (5, r"Single field|單欄輸入", "TL"),
    ], []),
    "goto_ok": ("tw4", GOTO, [], [r"OK"]),
    "readout_map": ("mapb", (140, 815, 630, 144), [
        (1, ("px", 730, 848), "C"),
        (2, ("px", 730, 926), "C"),
    ], []),
    "readout_me": ("mapb", (1780, 702, 612, 142), [
        (1, ("px", 1868, 735), "L"),
        (2, ("px", 1920, 813), "L"),
    ], []),
    "settings_top": ("set1", (170, 176, 2190, 822), [
        (1, r"Display unit|顯示座標單位", "R+"),
        (2, r"UI language|介面語系", "R+"),
        (3, r"Show on-map readout|顯示地圖讀數", "R+"),
        (4, r"Address search result order|地址搜尋結果排序", "R+"),
    ], []),
    "settings_house": ("set5", {"en": (170, 280, 2190, 660), "zh": (170, 320, 2190, 690)}, [
        (1, r"Show house numbers on map.*|在地圖上顯示門牌號碼.*", "R+"),
        (2, r"House number outline color|門牌號碼外框顏色", "R+"),
        (3, r"Confidence indicator|信心指示器", "R+"),
    ], []),
}


def nodes(path):
    for n in ET.parse(path).getroot().iter("node"):
        text = n.get("text") or ""
        if text.strip():
            yield text, tuple(map(int, re.findall(r"\d+", n.get("bounds"))))


def locate(locator, dump, crop, occurrence=0):
    """The element's rectangle in screen pixels, clipped to the crop."""
    if isinstance(locator, tuple):
        return locator[1], locator[2], locator[1], locator[2]
    x, y, w, h = crop
    hits = [b for t, b in dump if re.fullmatch(locator, t, re.S)
            and b[2] > x and b[0] < x + w and b[3] > y and b[1] < y + h]
    if len(hits) <= occurrence:
        raise LookupError(f"no element {locator!r} #{occurrence}")
    x1, y1, x2, y2 = hits[occurrence]
    return max(x1, x), max(y1, y), min(x2, x + w), min(y2, y + h)


def anchor_point(box, anchor):
    x1, y1, x2, y2 = box
    mid = (y1 + y2) / 2
    return {"L": (x1 - 48, mid), "TL": (x1 + 30, y1 + 30), "C": ((x1 + x2) / 2, mid),
            "R": (x2 - 40, mid), "R+": (x2 + 50, mid)}[anchor]


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--shots", type=Path, default=ROOT / "build" / "manual-shots")
    args = parser.parse_args()
    for lang in ("en", "zh"):
        entries = {}
        (OUT / lang).mkdir(parents=True, exist_ok=True)
        for figure, (shot, crop, marks, taps) in FIGURES.items():
            crop = crop[lang] if isinstance(crop, dict) else crop
            x, y, w, h = crop
            source = args.shots / lang / f"{shot}.png"
            dump = [] if shot == "mapb" else list(nodes(source.with_suffix(".xml")))

            def fraction(px, py):
                return [round((px - x) / w, 4), round((py - y) / h, 4)]

            try:
                placed = [fraction(*anchor_point(locate(m[1], dump, crop, *m[3:]), m[2])) + [m[0]]
                          for m in marks]
                boxes = [locate(t, dump, crop) for t in taps]
            except LookupError as error:
                raise SystemExit(f"{lang}/{figure}: {error}")
            entries[figure] = {
                "marks": placed,
                "taps": [fraction(max(b[0] - PAD, x), max(b[1] - PAD, y))
                         + fraction(min(b[2] + PAD, x + w), min(b[3] + PAD, y + h))
                         for b in boxes],
            }
            image = Image.open(source).convert("RGB").crop((x, y, x + w, y + h))
            if image.width > WIDTH:
                image = image.resize((WIDTH, round(h * WIDTH / w)), Image.LANCZOS)
            image.save(OUT / lang / f"{figure}.jpg", "JPEG", quality=QUALITY, optimize=True)
        (OUT / lang / "marks.json").write_text(
            json.dumps(entries, indent=1) + "\n", encoding="utf-8", newline="\n")
        print(f"{lang}: {len(entries)} figures")


if __name__ == "__main__":
    main()
