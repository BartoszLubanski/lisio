"""Contact sheets of the newest picture of every key, for review: sheet.py <out prefix> [from] [to] (order of pictures.tsv)."""
import csv
import sys
from pathlib import Path

from PIL import Image, ImageDraw

ART = Path(__file__).resolve().parent.parent
COLS, ROWS, SIZE = 6, 4, 300


def main():
    prefix, start, end = sys.argv[1], int(sys.argv[2]) if len(sys.argv) > 2 else 0, int(sys.argv[3]) if len(sys.argv) > 3 else 9999
    keys = [r[0] for r in csv.reader(open(ART / "pictures.tsv", encoding="utf-8"), delimiter="\t") if r and r[0] != "key"]
    found = []
    for k in keys[start:end]:
        files = sorted((ART / "gen" / "out" / k).glob("*.png"), key=lambda f: f.stat().st_mtime)
        if files:
            found.append((k, files[-1]))
    per = COLS * ROWS
    for p in range(0, len(found), per):
        sheet = Image.new("RGB", (COLS * SIZE, ROWS * (SIZE + 22)), "white")
        d = ImageDraw.Draw(sheet)
        for i, (k, f) in enumerate(found[p:p + per]):
            x, y = i % COLS * SIZE, i // COLS * (SIZE + 22)
            sheet.paste(Image.open(f).convert("RGB").resize((SIZE, SIZE)), (x, y + 22))
            d.text((x + 4, y + 4), f"{k}  ({f.stem})", fill="black")
        sheet.save(f"{prefix}{p // per}.png")
    print(len(found), "pictures,", (len(found) + per - 1) // per, "sheets")


main()
