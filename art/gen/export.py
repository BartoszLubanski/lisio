"""Export reviewed pictures to the app: <ComfyUI python> art/gen/export.py

art/picked.tsv lists the accepted seed of every picture (key, seed). Only pictures that passed the checklist
in art/STYLE.md belong there. Each one becomes a 512 px WebP in composeResources/files/pics.
A third column cuts out a square when the subject is too small for the word list: left, top and side in per cent, "22,36,54".
"""
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "composeApp" / "src" / "commonMain" / "composeResources" / "files" / "pics"


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    done = 0
    for line in (ROOT / "art" / "picked.tsv").read_text(encoding="utf-8").splitlines():
        key, seed, *cut = line.split("\t")
        src = ROOT / "art" / "gen" / "out" / key / f"{key}_{seed}.png"
        if src.exists():  # candidates are not in git; pictures exported earlier stay as they are
            image = Image.open(src).convert("RGB")
            if cut:
                left, top, side = (int(n) * image.width // 100 for n in cut[0].split(","))
                image = image.crop((left, top, left + side, top + side))
            image.resize((512, 512), Image.LANCZOS).save(OUT / f"{key}.webp", quality=82, method=6)
            done += 1
    files = list(OUT.glob("*.webp"))
    print(f"{done} exported, {len(files)} pictures, {sum(f.stat().st_size for f in files) / 1e6:.1f} MB")


if __name__ == "__main__":
    main()
