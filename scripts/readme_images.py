"""Turns the pictures drawn by ReadmePicturesTest into the ones of the README (`docs/images`).

    ./gradlew :composeApp:desktopTest --tests pl.lisio.app.ReadmePicturesTest --tests pl.lisio.app.ReadmeEnglishPicturesTest
    python scripts/readme_images.py

Needs Pillow (`pip install pillow`). The corners are rounded and transparent, so the pictures fit the light and the dark theme of GitHub.
"""
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
SCREENS = ROOT / "composeApp/build/screens/readme"
OUT = ROOT / "docs/images"

PHONES = [
    "path", "topic", "pick", "done",
    "write", "conversation", "speak", "word",
    "text", "text-question", "own-text", "test",
    "stats", "courses", "path-dark", "english-path",
]
WIDE = ["wide-path-dark", "wide-pick"]
LINE = "#D9CDB9"


def framed(name: str, width: int, radius: int) -> Image.Image:
    """A screen of the given width with round corners and a thin line around it."""
    picture = Image.open(SCREENS / f"{name}.png").convert("RGBA")
    picture = picture.resize((width, round(picture.height * width / picture.width)), Image.LANCZOS)
    big = [side * 4 for side in picture.size]  # drawn four times larger, so the corners are smooth
    corners = Image.new("L", big, 0)
    ImageDraw.Draw(corners).rounded_rectangle((0, 0, big[0] - 1, big[1] - 1), radius * 4, fill=255)
    line = Image.new("RGBA", big, (0, 0, 0, 0))
    ImageDraw.Draw(line).rounded_rectangle((0, 0, big[0] - 1, big[1] - 1), radius * 4, outline=LINE, width=6)
    picture.alpha_composite(line.resize(picture.size, Image.LANCZOS))
    picture.putalpha(corners.resize(picture.size, Image.LANCZOS))
    return picture


def save(picture: Image.Image, name: str) -> int:
    path = OUT / f"{name}.webp"
    picture.save(path, quality=84, method=6)
    return path.stat().st_size


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    total = sum(save(framed(name, 480, 34), name) for name in PHONES)
    total += sum(save(framed(name, 1100, 20), name) for name in WIDE)
    # the first picture: a laptop window with a phone in front of it
    window, phone = framed("wide-path-light", 1360, 24), framed("text", 340, 34)
    cover = Image.new("RGBA", (1500, 900), (0, 0, 0, 0))
    cover.alpha_composite(window, (0, 0))
    cover.alpha_composite(phone, (cover.width - phone.width, cover.height - phone.height))
    total += save(cover, "cover")
    print(f"{len(PHONES) + len(WIDE) + 1} pictures, {total / 1024:.0f} KB")


if __name__ == "__main__":
    main()
