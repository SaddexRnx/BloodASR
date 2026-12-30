"""Makes the icon and the two weights of the typeface that go into BloodASR.exe.

usage: windows_parts.py OUT
"""
import io, os, struct, sys, zlib
from fontTools.merge import Merger
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont

here = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
out = sys.argv[1]

for weight, name in ((400, "regular"), (600, "bold")):
    parts = []
    for part in ("onest", "onest-ext", "onest-cyrillic"):
        font = instantiateVariableFont(TTFont(os.path.join(here, "docs/fonts", part + ".woff2")), {"wght": weight})
        font.flavor = None
        path = os.path.join(out, "%s-%s.ttf" % (part, name))
        font.save(path)
        parts.append(path)
    font = Merger().merge(parts)
    for record in list(font["name"].names):
        if record.nameID not in (1, 2, 4, 6, 16, 17): continue
        text = {1: "Onest", 2: "Regular", 4: "Onest " + name, 6: "Onest-" + name, 16: "Onest", 17: name.title()}[record.nameID]
        font["name"].setName(text, record.nameID, record.platformID, record.platEncID, record.langID)
    font["OS/2"].usWeightClass = weight
    font["OS/2"].fsSelection = font["OS/2"].fsSelection & ~0x21 | 0x40
    font["head"].macStyle = 0
    font.save(os.path.join(out, name + ".ttf"))
    for path in parts: os.remove(path)


def picture(n):
    """The mark in white on a red square, as PNG. Each point is the mean of 16."""
    def inside(x, y, x0, y0, w, h, r):
        dx, dy = max(x0 + r - x, x - (x0 + w - r), 0), max(y0 + r - y, y - (y0 + h - r), 0)
        return x0 <= x <= x0 + w and y0 <= y <= y0 + h and dx * dx + dy * dy <= r * r
    # the same bars as docs/logo/icon.svg
    k = 0.62 / 111
    bars = [(4, 34, 11, 32), (21, 16, 11, 68), (38, 27, 11, 46), (59, 27, 56, 11), (59, 44.5, 41, 11), (59, 62, 50, 11)]
    bars = [(0.19 + (x - 4) * k, 0.5 + (y - 50) * k, w * k, h * k, 5.5 * k) for x, y, w, h in bars]
    rows = b""
    for j in range(n):
        rows += b"\0"
        for i in range(n):
            red = white = 0
            for s in range(16):
                x, y = (i + (s % 4 + 0.5) / 4) / n, (j + (s // 4 + 0.5) / 4) / n
                if inside(x, y, 0, 0, 1, 1, 0.22):
                    if any(inside(x, y, *b) for b in bars): white += 1
                    else: red += 1
            all_ = red + white
            rows += bytes((255 * white + c * red) // all_ if all_ else 0 for c in (212, 20, 47)) + bytes([all_ * 255 // 16])
    chunk = lambda kind, data: struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", n, n, 8, 6, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(rows, 9)) + chunk(b"IEND", b"")


sizes = (16, 20, 24, 32, 48, 256)
pictures = [picture(n) for n in sizes]
with open(os.path.join(out, "app.ico"), "wb") as f:
    f.write(struct.pack("<HHH", 0, 1, len(sizes)))
    at = 6 + 16 * len(sizes)
    for n, p in zip(sizes, pictures):
        f.write(struct.pack("<BBBBHHII", n % 256, n % 256, 0, 0, 1, 32, len(p), at))
        at += len(p)
    for p in pictures: f.write(p)
