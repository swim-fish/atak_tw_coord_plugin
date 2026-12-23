#!/usr/bin/env python3
"""Subset Noto Sans TC to the characters of the zh-TW user manual.

The zh-TW manual (docs/user_manual/usermanual-zh.typ) is compiled by TPP on a
Linux machine without CJK fonts, so the font travels with the source: a subset
of Noto Sans TC Regular and Bold (SIL Open Font License 1.1, see
docs/user_manual/fonts/OFL-NotoSansTC.txt) holding every character of the
manual and its template. Run this after changing the manual's text.

Usage:
  python scripts/subset-manual-font.py [--src <folder with NotoSansTC-Regular.ttf and -Bold.ttf>]

Needs fontTools (pip install fonttools). The full fonts come from
https://fonts.google.com/noto/specimen/Noto+Sans+TC; by default the script looks
in the Windows per-user and system font folders. --src may also hold the variable
font NotoSansTC-VF.ttf, which Windows 11 ships; its two weights are cut out first.
"""
import argparse
import os
import sys

from fontTools import subset, ttLib
from fontTools.varLib import instancer

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MANUAL = os.path.join(ROOT, "docs", "user_manual")
SOURCES = ["usermanual-zh.typ", "usermanual.typ", "formatting.typ"]
WEIGHTS = {"Regular": 400, "Bold": 700}
# Kept even if the text does not use them yet: ASCII, CJK and fullwidth punctuation.
EXTRA = "".join(chr(c) for c in range(0x20, 0x7F)) + "，。、；：？！「」『』（）《》〈〉【】—…～·／＋－＝％"


def default_src():
    for d in (os.path.expandvars(r"%LOCALAPPDATA%\Microsoft\Windows\Fonts"), r"C:\Windows\Fonts"):
        for name in ("NotoSansTC-Regular.ttf", "NotoSansTC-VF.ttf"):
            if os.path.exists(os.path.join(d, name)):
                return d
    return None


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--src", default=default_src(), help="folder holding NotoSansTC-Regular.ttf and NotoSansTC-Bold.ttf")
    args = ap.parse_args()
    if not args.src:
        sys.exit("Noto Sans TC not found; pass --src")

    text = EXTRA
    for name in SOURCES:
        with open(os.path.join(MANUAL, name), encoding="utf-8") as f:
            text += f.read()
    chars = sorted(set(text))

    for weight, value in WEIGHTS.items():
        src = os.path.join(args.src, f"NotoSansTC-{weight}.ttf")
        out = os.path.join(MANUAL, "fonts", f"NotoSansTC-{weight}-subset.ttf")
        options = subset.Options()
        options.layout_features = ["*"]
        options.name_IDs = ["*"]
        options.name_languages = ["*"]
        options.notdef_outline = True
        if os.path.exists(src):
            font = subset.load_font(src, options)
        else:
            font = ttLib.TTFont(os.path.join(args.src, "NotoSansTC-VF.ttf"))
            font = instancer.instantiateVariableFont(font, {"wght": value}, updateFontNames=True)
        sub = subset.Subsetter(options)
        sub.populate(text="".join(chars))
        sub.subset(font)
        subset.save_font(font, out, options)
        print(f"{out}: {len(chars)} characters, {os.path.getsize(out):,} bytes")


if __name__ == "__main__":
    main()
