"""Draws `lisio_symbols.ttf`: the few characters of the app's texts that Nunito does not have.

    python scripts/make_symbols_font.py

Android, iOS and desktop take such characters from the fonts of the system. A browser has none for Compose, which would
download them from Google (#200), so the web version brings its own. `FontCoverageTest` names a character that is missing here.
"""
import struct
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "composeApp/src/wasmJsMain/composeResources/font/lisio_symbols.ttf"
UNITS, ASCENT, DESCENT = 1000, 1011, -353  # the same as in Nunito, so a line keeps its height

# character -> (width, outlines as clockwise lists of points)
GLYPHS = {
    "ʌ": (520, [[(15, 0), (215, 484), (305, 484), (505, 0), (411, 0), (260, 385), (109, 0)]]),
    "→": (900, [[(80, 285), (80, 365), (668, 365), (505, 528), (560, 583), (818, 325), (560, 67), (505, 122), (668, 285)]]),
    "✓": (760, [[(60, 330), (120, 390), (295, 215), (640, 640), (705, 588), (300, 90)]]),
}


def glyf(outlines):
    points = [p for outline in outlines for p in outline]
    xs, ys = [p[0] for p in points], [p[1] for p in points]
    data = struct.pack(">hhhhh", len(outlines), min(xs), min(ys), max(xs), max(ys))
    end = -1
    for outline in outlines:
        end += len(outline)
        data += struct.pack(">H", end)
    data += struct.pack(">H", 0) + bytes([1] * len(points))  # no instructions; every point is on the outline
    for axis in (xs, ys):
        data += b"".join(struct.pack(">h", b - a) for a, b in zip([0] + axis, axis))
    return data + b"\0" * (-len(data) % 4)


def build():
    chars = sorted(GLYPHS)
    glyphs = [(500, [[(50, 0), (50, 700), (450, 700), (450, 0)]])] + [GLYPHS[c] for c in chars]  # glyph 0: "missing"
    drawn = [glyf(outlines) for _, outlines in glyphs]
    offsets = [sum(map(len, drawn[:i])) for i in range(len(drawn) + 1)]
    points = [p for _, outlines in glyphs for outline in outlines for p in outline]
    x0, y0, x1, y1 = min(p[0] for p in points), min(p[1] for p in points), max(p[0] for p in points), max(p[1] for p in points)
    lefts = [min(p[0] for o in outlines for p in o) for _, outlines in glyphs]

    codes = [ord(c) for c in chars] + [0xFFFF]
    n = len(codes)
    power = 1 << (n.bit_length() - 1)
    sub = struct.pack(">HHHH", n * 2, power * 2, power.bit_length() - 1, (n - power) * 2)
    deltas = [(i + 1 - c) & 0xFFFF for i, c in enumerate(codes[:-1])] + [1]
    sub += struct.pack(f">{n}HH{n}H{n}H{n}H", *codes, 0, *codes, *deltas, *[0] * n)
    cmap = struct.pack(">HHHHI", 0, 1, 3, 1, 12) + struct.pack(">HHH", 4, len(sub) + 6, 0) + sub

    texts = {0: "Drawn for the Lisio app", 1: "Lisio Symbols", 2: "Regular", 3: "Lisio Symbols 1", 4: "Lisio Symbols", 5: "Version 1.000", 6: "LisioSymbols"}
    records, strings = b"", b""
    for i, text in texts.items():
        raw = text.encode("utf-16-be")
        records += struct.pack(">HHHHHH", 3, 1, 0x409, i, len(raw), len(strings))
        strings += raw
    name = struct.pack(">HHH", 0, len(texts), 6 + len(records)) + records + strings

    widths = [w for w, _ in glyphs]
    tables = {
        "OS/2": struct.pack(">HhHHH10hh10s4L4sHHHhhhHH2LhhHHH", 4, sum(widths) // len(widths), 400, 5, 0, 650, 600, 0, 75, 650, 600, 0, 350, 50, 300, 0,
                            b"\0" * 10, 0, 0, 0, 0, b"LISI", 0x40, min(codes), max(codes[:-1]), ASCENT, DESCENT, 0, ASCENT, -DESCENT, 1, 0, 484, 705, 0, 32, 1),
        "cmap": cmap,
        "glyf": b"".join(drawn),
        "head": struct.pack(">IIIIHHQQhhhhHHhhh", 0x10000, 0x10000, 0, 0x5F0F3CF5, 0b11, UNITS, 0, 0, x0, y0, x1, y1, 0, 8, 2, 1, 0),
        "hhea": struct.pack(">IhhhHhhhhhhhhhhhH", 0x10000, ASCENT, DESCENT, 0, max(widths), min(lefts), 0, x1, 1, 0, 0, 0, 0, 0, 0, 0, len(glyphs)),
        "hmtx": b"".join(struct.pack(">Hh", w, left) for w, left in zip(widths, lefts)),
        "loca": struct.pack(f">{len(offsets)}I", *offsets),
        "maxp": struct.pack(">IHHHHHHHHHHHHHH", 0x10000, len(glyphs), max(len(p) for _, o in glyphs for p in o), 1, 0, 0, 2, 0, 0, 0, 0, 0, 0, 0, 0),
        "name": name,
        "post": struct.pack(">IIhhIIIII", 0x30000, 0, -100, 50, 0, 0, 0, 0, 0),
    }

    total = lambda data: sum(struct.unpack(f">{(len(data) + 3) // 4}I", data + b"\0" * (-len(data) % 4))) & 0xFFFFFFFF
    count = len(tables)
    power = 1 << (count.bit_length() - 1)
    head = struct.pack(">IHHHH", 0x10000, count, power * 16, power.bit_length() - 1, (count - power) * 16)
    place, body, directory, head_at = 12 + 16 * count, b"", b"", 0
    for tag, data in tables.items():
        if tag == "head":
            head_at = place + len(body)
        directory += struct.pack(">4sIII", tag.encode(), total(data), place + len(body), len(data))
        body += data + b"\0" * (-len(data) % 4)
    font = bytearray(head + directory + body)
    struct.pack_into(">I", font, head_at + 8, (0xB1B0AFBA - total(bytes(font))) & 0xFFFFFFFF)
    return bytes(font)


if __name__ == "__main__":
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_bytes(build())
    print(OUT.name, OUT.stat().st_size, "bytes:", " ".join(sorted(GLYPHS)))
