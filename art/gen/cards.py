"""Exact pictures that an image model gets wrong: numbers, flags, languages, calendars, clocks, compasses, lengths and shapes.

    <ComfyUI python> art/gen/cards.py [out dir]      default: composeResources/files/pics

Text on the cards is digits or short Polish day names only, so a card never gives the English or Spanish word away.
"""
import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "composeApp" / "src" / "commonMain" / "composeResources"
S = 2048  # drawn four times larger, then scaled down
NAVY, ORANGE, TEAL, GOLD, CREAM, WHITE = "#2B2F4B", "#D9652B", "#2E8C82", "#EDB34B", "#FBF6EC", "#FFFFFF"
GROUNDS = ["#F3DDCB", "#D5E7E2", "#F5E7C6", "#DCE3EF", "#EADDE9"]


def font(size, weight=900):
    f = ImageFont.truetype(str(RES / "font" / "nunito.ttf"), size)
    try:
        f.set_variation_by_axes([weight])
    except OSError:
        pass
    return f


def canvas(ground):
    im = Image.new("RGB", (S, S), ground)
    d = ImageDraw.Draw(im)
    pale = Image.new("RGB", (S, S), WHITE)
    mask = Image.new("L", (S, S), 0)
    m = ImageDraw.Draw(mask)
    m.ellipse([S * .55, -S * .25, S * 1.3, S * .5], fill=70)
    m.ellipse([-S * .3, S * .62, S * .45, S * 1.35], fill=70)
    im.paste(pale, (0, 0), mask)
    return im, ImageDraw.Draw(im)


def center(d, xy, text, size, fill, weight=900):
    d.text(xy, text, font=font(size, weight), fill=fill, anchor="mm")


# ---------- numbers ----------
def number(n):
    im, d = canvas(GROUNDS[n % len(GROUNDS)])
    dots = n <= 10
    text = f"{n // 1000} 000" if n >= 1000 else str(n)
    center(d, (S / 2, S * (.36 if dots else .5)), text, {1: 1100, 2: 1000, 3: 860}.get(len(text), 620) if not dots else 900, NAVY)
    if dots:
        rows = [n] if n <= 5 else [5, n - 5]
        r, step = 78, 250
        for ri, count in enumerate(rows):
            y = S * .8 + (ri - (len(rows) - 1) / 2) * 220
            for i in range(count):
                x = S / 2 + (i - (count - 1) / 2) * step
                d.ellipse([x - r, y - r, x + r, y + r], fill=ORANGE)
    return im


# ---------- flags (3:2, official proportions of the stripes) ----------
def flag(code, w):
    h = w * 2 // 3
    f = Image.new("RGB", (w, h), WHITE)
    d = ImageDraw.Draw(f)
    def rows(*parts):
        total, y = sum(p for _, p in parts), 0
        for c, p in parts:
            d.rectangle([0, h * y / total, w, h * (y + p) / total], fill=c); y += p
    def cols(*colors):
        for i, c in enumerate(colors):
            d.rectangle([w * i / len(colors), 0, w * (i + 1) / len(colors), h], fill=c)
    if code == "pl": rows(("#FFFFFF", 1), ("#DC143C", 1))
    if code == "de": rows(("#1A1A1A", 1), ("#DD0000", 1), ("#FFCC00", 1))
    if code == "es": rows(("#AA151B", 1), ("#F1BF00", 2), ("#AA151B", 1))
    if code == "fr": cols("#000091", "#FFFFFF", "#E1000F")
    if code == "it": cols("#008C45", "#F4F9FF", "#CD212A")
    if code == "us":
        for i in range(13):
            d.rectangle([0, h * i / 13, w, h * (i + 1) / 13], fill="#B31942" if i % 2 == 0 else "#FFFFFF")
        cw, ch = w * .4, h * 7 / 13
        d.rectangle([0, 0, cw, ch], fill="#0A3161")
        for r in range(9):
            for c in range(6 if r % 2 == 0 else 5):
                star(d, cw * ((c * 2 + (1 if r % 2 == 0 else 2)) / 12), ch * (r + 1) / 10, h * .0225)
    if code == "gb":
        # drawn in its real 2:1 proportions (units of 1/60 x 1/30), then fitted
        k = 40
        g = Image.new("RGB", (60 * k, 30 * k), "#012169")
        q = ImageDraw.Draw(g)
        def band(x1, y1, x2, y2, t, c, off=0.0):
            L = math.hypot(x2 - x1, y2 - y1); nx, ny = -(y2 - y1) / L, (x2 - x1) / L
            a, b = off - t / 2, off + t / 2
            q.polygon([((x1 + nx * a) * k, (y1 + ny * a) * k), ((x2 + nx * a) * k, (y2 + ny * a) * k),
                       ((x2 + nx * b) * k, (y2 + ny * b) * k), ((x1 + nx * b) * k, (y1 + ny * b) * k)], fill=c)
        for x1, y1, x2, y2 in [(-6, -3, 66, 33), (-6, 33, 66, -3)]:
            band(x1, y1, x2, y2, 6, "#FFFFFF")
        # red saltire: 2 wide, below the centre line at the hoist: upside down it means distress;
        # so on the anticlockwise side of the centre line in every arm
        for ex, ey in [(66, 33), (-6, 33), (-6, -3), (66, -3)]:
            band(30, 15, ex, ey, 2, "#C8102E", -1)
        q.rectangle([25 * k, 0, 35 * k, 30 * k], fill="#FFFFFF"); q.rectangle([0, 10 * k, 60 * k, 20 * k], fill="#FFFFFF")
        q.rectangle([27 * k, 0, 33 * k, 30 * k], fill="#C8102E"); q.rectangle([0, 12 * k, 60 * k, 18 * k], fill="#C8102E")
        f = g.resize((w, w // 2), Image.LANCZOS)
    return f


def star(d, x, y, r):
    d.polygon([(x + math.sin(math.pi * i / 5) * (r if i % 2 == 0 else r * .382), y - math.cos(math.pi * i / 5) * (r if i % 2 == 0 else r * .382)) for i in range(10)], fill=WHITE)


def paste_round(im, pic, x, y, r=50, border=0, color=NAVY):
    mask = Image.new("L", pic.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, pic.width - 1, pic.height - 1], r, fill=255)
    if border:
        ImageDraw.Draw(im).rounded_rectangle([x - border, y - border, x + pic.width + border, y + pic.height + border], r + border, fill=color)
    im.paste(pic, (int(x), int(y)), mask)


def country(code):
    im, d = canvas(GROUNDS[3] if code in ("es", "de") else GROUNDS[1])
    f = flag(code, 1250)
    x, y = 480, 420
    d.rounded_rectangle([x - 90, y - 90, x - 20, S * .93], 35, fill="#8A6A4C")
    d.ellipse([x - 115, y - 170, x + 5, y - 50], fill=GOLD)
    paste_round(im, f, x - 20, y, 24, 10, "#C9CCD6")
    return im


def language(code):
    im, d = canvas(GROUNDS[2])
    d.rounded_rectangle([230, 330, S - 230, 1470], 200, fill=NAVY)
    d.polygon([(560, 1400), (940, 1400), (520, 1830)], fill=NAVY)
    f = flag(code, 1180)
    paste_round(im, f, (S - f.width) / 2, 900 - f.height / 2, 60)
    return im


def countries():
    im, d = canvas(GROUNDS[1])
    for i, c in enumerate(["pl", "es", "it", "fr"]):
        f = flag(c, 780)
        paste_round(im, f, 200 + i % 2 * 870, 420 + i // 2 * 700, 40, 12, WHITE)
    return im


def word():
    im, d = canvas(GROUNDS[1])
    d.rounded_rectangle([230, 380, S - 230, 1420], 200, fill=WHITE)
    d.polygon([(560, 1350), (940, 1350), (520, 1780)], fill=WHITE)
    center(d, (S / 2, 890), "Aa", 760, NAVY)
    return im


# ---------- calendars ----------
DAYS = ["Pn", "Wt", "Śr", "Cz", "Pt", "So", "Nd"]


def sheet(ground, color=ORANGE):
    im, d = canvas(ground)
    d.rounded_rectangle([230, 330, S - 230, S - 230], 130, fill=WHITE)
    d.rounded_rectangle([230, 330, S - 230, 720], 130, fill=color)
    d.rectangle([230, 590, S - 230, 720], fill=color)
    for x in (620, S - 620):
        d.rounded_rectangle([x - 40, 210, x + 40, 470], 40, fill=NAVY)
    return im, d


def grid(d, on, today=None):
    """Five weeks with the cells for which on(row, col) is true filled."""
    for r in range(5):
        for c in range(7):
            x, y = 300 + c * 210, 800 + r * 200
            d.rounded_rectangle([x, y, x + 170, y + 160], 36, fill=ORANGE if on(r, c) else "#E4E1DA")


def weekday(i):
    im, d = canvas(GROUNDS[i % len(GROUNDS)])
    center(d, (S / 2, 560), DAYS[i], 760, NAVY)
    for c in range(7):
        x = 164 + c * 250
        d.rounded_rectangle([x, 1180, x + 220, 1640], 60, fill=ORANGE if c == i else WHITE)
        center(d, (x + 110, 1410), DAYS[c], 130, WHITE if c == i else NAVY)
    return im


def month_no(n):
    im, d = sheet(GROUNDS[n % len(GROUNDS)], [TEAL, ORANGE, "#4B73A8", "#8B5E9B"][(n % 12) // 3])
    center(d, (S / 2, 1240), str(n), 900, NAVY)
    return im


def calendar(kind):
    im, d = sheet(GROUNDS[{"week": 0, "month": 1, "weekend": 2}[kind]], TEAL)
    grid(d, {"week": lambda r, c: r == 2, "month": lambda r, c: True, "weekend": lambda r, c: c >= 5}[kind])
    if kind == "weekend":
        for c in range(7):
            center(d, (300 + c * 210 + 85, 620), DAYS[c], 110, WHITE)
    return im


def wall_calendar():
    """A calendar on the wall: a landscape on top, the days of one month below."""
    im, d = canvas(GROUNDS[3])
    d.line([S / 2, 150, 560, 330], fill=NAVY, width=18)
    d.line([S / 2, 150, S - 560, 330], fill=NAVY, width=18)
    d.ellipse([S / 2 - 40, 110, S / 2 + 40, 190], fill=ORANGE)
    d.rounded_rectangle([330, 310, S - 330, S - 130], 60, fill=WHITE)
    d.rectangle([400, 380, S - 400, 1060], fill="#F5D9A8")
    d.ellipse([1180, 470, 1400, 690], fill=ORANGE)
    d.polygon([(400, 940), (760, 560), (1130, 940)], fill=NAVY)
    d.polygon([(820, 1000), (1230, 690), (S - 400, 1000)], fill="#4B73A8")
    d.rectangle([400, 930, S - 400, 1060], fill=TEAL)
    for r in range(5):
        for c in range(7):
            if (r == 0 and c < 2) or (r == 4 and c > 4):
                continue
            x, y = 412 + c * 178, 1130 + r * 146
            d.rounded_rectangle([x, y, x + 150, y + 118], 30, fill=ORANGE if (r, c) == (2, 3) else "#E4E1DA")
    return im


def date():
    """A letter with the date at the top."""
    im, d = canvas(GROUNDS[2])
    d.rounded_rectangle([330, 190, S - 330, S - 130], 60, fill=WHITE)
    d.rounded_rectangle([800, 300, S - 410, 580], 140, outline=ORANGE, width=34)
    center(d, (1219, 440), "12.05.2027", 122, NAVY)
    for i, end in enumerate((900, 1638, 1560, 1638, 1480, 1600, 1100)):
        d.rounded_rectangle([430, 760 + i * 150, end, 804 + i * 150], 22, fill="#D9D5CC")
    return im


# ---------- time ----------
def clock(kind):
    im, d = canvas(GROUNDS[{"clock": 1, "hour": 2, "minute": 3, "exactly": 0}[kind]])
    cx, cy, r = S / 2, S / 2, 780
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=NAVY)
    d.ellipse([cx - r + 80, cy - r + 80, cx + r - 80, cy + r - 80], fill=CREAM)
    if kind == "hour":
        d.pieslice([cx - 640, cy - 640, cx + 640, cy + 640], -90, 270, fill="#F2BC9F")
    if kind == "minute":
        d.pieslice([cx - 640, cy - 640, cx + 640, cy + 640], -90, -84, fill=ORANGE)
    def hand(angle, length, width, color):
        a = math.radians(angle - 90)
        x, y = cx + math.cos(a) * length, cy + math.sin(a) * length
        d.line([cx, cy, x, y], fill=color, width=width)
        for px, py in ((cx, cy), (x, y)):
            d.ellipse([px - width / 2, py - width / 2, px + width / 2, py + width / 2], fill=color)
    for h in range(12):
        a = math.radians(h * 30 - 90)
        if kind in ("clock", "exactly"):
            center(d, (cx + math.cos(a) * 560, cy + math.sin(a) * 560), str(h or 12), 170, NAVY)
        else:
            d.line([cx + math.cos(a) * 590, cy + math.sin(a) * 590, cx + math.cos(a) * 660, cy + math.sin(a) * 660], fill=NAVY, width=34)
    if kind == "clock":
        hand(300 + 5, 330, 70, NAVY); hand(60, 470, 46, ORANGE)  # ten past ten
    elif kind == "exactly":
        hand(300, 360, 70, NAVY); hand(0, 440, 46, ORANGE)  # ten o'clock
    else:
        label = "1 h" if kind == "hour" else "1 min"
        center(d, (cx, cy + 210), label, 330, NAVY)
        d.line([cx, cy - 60, cx, cy - 640], fill=NAVY, width=30)
    return im


# ---------- directions, lengths and shapes ----------
def compass(angle):
    """A compass rose seen like a map, north at the top, with one direction marked. No letters: they would give the word away."""
    im, d = canvas(GROUNDS[1])
    cx, cy, r = S / 2, S / 2, 800
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=NAVY)
    d.ellipse([cx - r + 80, cy - r + 80, cx + r - 80, cy + r - 80], fill=CREAM)

    def at(a, length):
        a = math.radians(a - 90)
        return cx + math.cos(a) * length, cy + math.sin(a) * length

    for a in range(45, 360, 90):
        d.polygon([at(a, 400), at(a + 45, 130), at(a - 45, 130)], fill="#C9CCD6")
    for a in (0, 90, 180, 270, angle):  # the marked one again, so that it lies on top
        left, right = (ORANGE, "#B34F1F") if a == angle else ("#A9B2C6", "#8D97AE")
        d.polygon([at(a, 660), at(a - 45, 170), (cx, cy)], fill=left)
        d.polygon([at(a, 660), at(a + 45, 170), (cx, cy)], fill=right)
    d.ellipse([cx - 60, cy - 60, cx + 60, cy + 60], fill=NAVY)
    return im


def centimetre():
    im, d = canvas(GROUNDS[2])
    center(d, (S / 2, 520), "1 cm", 420, NAVY)
    x0, step, top = 164, 430, 1010
    d.rounded_rectangle([0, top, S, top + 620], 0, fill=GOLD)
    d.rectangle([x0 + step, top, x0 + 2 * step, top + 620], fill=ORANGE)
    for i in range(56):
        x = x0 - step + i * step / 10
        d.rectangle([x - 7, top, x + 7, top + (300 if i % 10 == 0 else 210 if i % 5 == 0 else 130)], fill=NAVY)
    for i in range(5):
        center(d, (x0 + i * step, top + 440), str(i), 200, NAVY)
    return im


def metre():
    """A table with its length above it."""
    im, d = canvas(GROUNDS[4])
    center(d, (S / 2, 440), "1 m", 420, NAVY)
    left, right, y = 300, S - 300, 800
    d.line([left + 60, y, right - 60, y], fill=ORANGE, width=36)
    for x, tip in ((left, 130), (right, -130)):
        d.polygon([(x, y), (x + tip, y - 90), (x + tip, y + 90)], fill=ORANGE)
        d.rectangle([x - 14, y - 130, x + 14, y + 130], fill=ORANGE)
    d.rounded_rectangle([left, 1040, right, 1180], 50, fill="#B07B4F")
    for x in (left + 110, right - 230):
        d.rounded_rectangle([x, 1150, x + 120, 1800], 40, fill="#8A5E3A")
    return im


def kilometre():
    """A signpost to the beach."""
    im, d = canvas("#DCE9F2")
    d.rectangle([0, 1330, S, 1560], fill="#7FB3C8")
    d.rectangle([0, 1540, S, S], fill="#F0DDB4")
    d.rounded_rectangle([560, 300, 680, 1860], 50, fill="#8A6A4C")
    d.polygon([(300, 430), (1500, 430), (1830, 760), (1500, 1090), (300, 1090)], fill=TEAL)
    center(d, (980, 765), "2 km", 480, WHITE)
    return im


def shape(kind):
    im, d = canvas(GROUNDS[{"circle": 0, "triangle": 3}[kind]])
    if kind == "circle":
        d.ellipse([400, 400, S - 400, S - 400], fill=TEAL)
    else:
        d.polygon([(S / 2, 380), (S - 330, 1620), (330, 1620)], fill=ORANGE)
    return im


NUMBERS = dict(zip("one two three four five six seven eight nine ten eleven twelve thirteen fifteen twenty thirty forty fifty sixty eighty hundred thousand".split(),
                   [1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 15, 20, 30, 40, 50, 60, 80, 100, 1000]))
CARDS = {k: (lambda n=n: number(n)) for k, n in NUMBERS.items()}
CARDS |= {k: (lambda c=c: country(c)) for k, c in {"poland": "pl", "great-britain": "gb", "germany": "de", "spain": "es", "france": "fr", "italy": "it", "the-usa": "us"}.items()}
CARDS |= {k: (lambda c=c: language(c)) for k, c in {"polish": "pl", "english": "gb", "german": "de", "spanish": "es", "french": "fr", "italian": "it", "american": "us"}.items()}
CARDS |= {k: (lambda i=i: weekday(i)) for i, k in enumerate("monday tuesday wednesday thursday friday saturday sunday".split())}
CARDS |= {k: (lambda i=i: month_no(i + 1)) for i, k in enumerate("january february march april may june july august september october november december".split())}
CARDS |= {k: (lambda k=k: calendar(k)) for k in ("week", "month", "weekend")}
CARDS |= {k: (lambda k=k: clock(k)) for k in ("clock", "hour", "minute", "exactly")}
CARDS |= {"word": word, "country": countries, "calendar": wall_calendar, "date": date}
CARDS |= {k: (lambda a=a: compass(a)) for k, a in {"north": 0, "east": 90, "south": 180, "west": 270}.items()}
CARDS |= {"centimetre": centimetre, "metre": metre, "kilometre": kilometre, "circle": lambda: shape("circle"), "triangle": lambda: shape("triangle")}


def main():
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else RES / "files" / "pics"
    out.mkdir(parents=True, exist_ok=True)
    for key, draw in CARDS.items():
        draw().resize((512, 512), Image.LANCZOS).save(out / f"{key}.webp", quality=82, method=6)
    print(len(CARDS), "cards")


if __name__ == "__main__":
    main()
