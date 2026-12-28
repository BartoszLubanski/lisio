"""Turns the pictures drawn by ReadmePicturesTest into the ones of the README (`docs/images`).

    ./gradlew :composeApp:desktopTest --tests pl.lisio.app.ReadmePicturesTest --tests pl.lisio.app.ReadmeEnglishPicturesTest
    python scripts/readme_images.py

Needs Pillow (`pip install pillow`). The corners are rounded and transparent, so the pictures fit the light and the dark theme of GitHub.
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
SCREENS = ROOT / "composeApp/build/screens/readme"
OUT = ROOT / "docs/images"
FONT = ROOT / "composeApp/src/commonMain/composeResources/font/nunito.ttf"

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


def social(window: Image.Image, phone: Image.Image) -> int:
    """The picture that other pages show next to a link to the repository (Settings → Social preview, uploaded by hand)."""
    card = Image.new("RGBA", (1280, 640), "#F7F0E4")
    card.alpha_composite(window, (560, 96))
    card.alpha_composite(phone, (980, 160))
    fox = Image.open(SCREENS / "wide-path-light.png").convert("RGBA").crop((36, 34, 116, 114))
    tile = Image.new("L", (448, 448), 0)
    ImageDraw.Draw(tile).rounded_rectangle((0, 0, 447, 447), 104, fill=255)
    card.paste(fox.resize((112, 112), Image.LANCZOS), (64, 104), tile.resize((112, 112), Image.LANCZOS))
    draw = ImageDraw.Draw(card)

    def text(x: int, y: int, words: str, size: int, weight: int, color: str) -> None:
        font = ImageFont.truetype(str(FONT), size)
        font.set_variation_by_axes([weight])
        draw.text((x, y), words, font=font, fill=color)

    text(200, 102, "Lisio", 84, 900, "#26233A")
    text(64, 252, "A language-learning app", 36, 800, "#26233A")
    text(64, 298, "for Polish speakers", 36, 800, "#26233A")
    text(64, 384, "Kotlin Multiplatform", 29, 700, "#A23F10")
    text(64, 422, "Compose Multiplatform", 29, 700, "#A23F10")
    text(64, 494, "Android · Desktop · Web", 27, 700, "#625C70")
    path = OUT / "social-preview.png"
    card.convert("RGB").quantize(256, dither=Image.Dither.NONE).save(path, optimize=True)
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
    total += social(framed("wide-path-light", 900, 16), framed("text", 250, 25))
    print(f"{len(PHONES) + len(WIDE) + 2} pictures, {total / 1024:.0f} KB")


if __name__ == "__main__":
    main()
