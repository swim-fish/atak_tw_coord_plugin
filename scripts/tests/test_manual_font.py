"""The bundled CJK fonts must hold every character of the PDF manuals.

TPP compiles the manuals on a machine without CJK fonts, so a character missing
from the subset would be printed as an empty box. Fix: run subset-manual-font.py.
"""
import struct
import unittest
from pathlib import Path

MANUAL = Path(__file__).resolve().parents[2] / "docs" / "user_manual"


def code_points(path):
    """Characters mapped by the font's format 4 and 12 cmap subtables."""
    data = path.read_bytes()
    tables = struct.unpack_from(">H", data, 4)[0]
    records = [struct.unpack_from(">4sLLL", data, 12 + 16 * i) for i in range(tables)]
    cmap = next(offset for tag, _, offset, _ in records if tag == b"cmap")
    found = set()
    for i in range(struct.unpack_from(">H", data, cmap + 2)[0]):
        sub = cmap + struct.unpack_from(">HHL", data, cmap + 4 + 8 * i)[2]
        kind = struct.unpack_from(">H", data, sub)[0]
        if kind == 4:
            count = struct.unpack_from(">H", data, sub + 6)[0] // 2
            ends = struct.unpack_from(f">{count}H", data, sub + 14)
            starts = struct.unpack_from(f">{count}H", data, sub + 16 + 2 * count)
            for start, end in zip(starts, ends):
                found.update(range(start, end + 1))
        elif kind == 12:
            for g in range(struct.unpack_from(">L", data, sub + 12)[0]):
                start, end, _ = struct.unpack_from(">LLL", data, sub + 16 + 12 * g)
                found.update(range(start, end + 1))
    return found


class ManualFontTest(unittest.TestCase):
    def test_subset_fonts_cover_the_manual_text(self):
        text = "".join(p.read_text(encoding="utf-8") for p in MANUAL.glob("*.typ"))
        cjk = {c for c in text if ord(c) >= 0x2E80}
        fonts = sorted((MANUAL / "fonts").glob("NotoSansTC-*-subset.ttf"))
        self.assertEqual(2, len(fonts))
        for font in fonts:
            covered = code_points(font)
            missing = "".join(sorted(c for c in cjk if ord(c) not in covered))
            self.assertEqual("", missing, f"{font.name}: run scripts/subset-manual-font.py")


if __name__ == "__main__":
    unittest.main()
