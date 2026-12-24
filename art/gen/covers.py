"""Wide pictures of the app: topic covers, section scenes, path decorations, screen pictures and avatars, described in art/covers.tsv.

    python art/gen/covers.py generate [--n 2] [--seed 1] [--only key,key]   # needs a running ComfyUI, see generate.py
    <ComfyUI python> art/gen/covers.py export                                # needs Pillow and numpy

covers.tsv columns: key, kind (cover, scene, decor, screen, avatar), accepted seed (0 = not reviewed yet), description.
Candidates go to art/gen/out/covers/<key>_<seed>.png; accepted ones are exported to composeResources/files/art/<key>.webp.
"""
import argparse
import subprocess
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))  # the Python bundled with ComfyUI does not add it
import generate as g  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
TSV = ROOT / "art" / "covers.tsv"
OUT = g.OUT / "covers"
APP = ROOT / "composeApp" / "src" / "commonMain" / "composeResources" / "files" / "art"

STYLE = (
    "Calm minimal flat vector illustration. {desc}. Soft slightly muted natural colours: warm sand, cream, terracotta, sage green, "
    "dusty teal, denim blue. Gentle low contrast shading, lineless rounded solid shapes, few details, mature and elegant. "
    "Full bleed: the scene continues past all four edges."
)
PEOPLE = (
    " Realistic adult body proportions, everyone fully dressed in clothes with long sleeves in colours clearly different from the skin, "
    "natural skin tones, small simple faces with small dark eyes and gentle closed-mouth smiles."
)
# "everyone" makes the model add more people, so a picture that starts with "One" gets its own text
ONE = (
    " Only one person in the picture. Realistic adult body proportions, fully dressed in clothes with long sleeves in colours clearly "
    "different from the skin, natural skin tone, a small simple face with small dark eyes and a gentle closed-mouth smile."
)
CROWD = "second person, other people, crowd, twins, couple, reflection of a person, portrait on the wall, "
SIGNS = ", flags, signs, shop signs, numbers, digits, empty picture frames"
SIZE = {"cover": (1152, 640), "screen": (1152, 640), "scene": (1152, 640), "decor": (640, 640), "avatar": (640, 640)}
EXPORT = {"cover": (800, 444), "screen": (800, 444), "scene": (1152, 640), "avatar": (256, 256)}

# background seen through a cut-out: a point in every gap, see finish.py
HOLES = {"decor-bench": ["--hole=320,223", "--hole=320,305"], "decor-suitcase": ["--hole=320,95"]}

# background seen through a cut-out: a point in every gap, see finish.py
HOLES = {"decor-bench": ["--hole=320,223", "--hole=320,305"], "decor-suitcase": ["--hole=320,95"]}


def rows() -> list[list[str]]:
    return [line.split("\t") for line in TSV.read_text(encoding="utf-8").splitlines() if line.strip()]


def generate(n: int, first: int, only: set[str]) -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    plain = g.workflow
    while True:
        todo = [(r, s) for s in range(first, first + n) for r in rows()
                if (r[0] in only if only else r[2] == "0") and not (OUT / f"{r[0]}_{s}.png").exists()]
        if not todo:
            return
        (key, kind, _, desc), seed = todo[0]
        people = "nobody" not in desc and kind != "decor"
        one = people and desc.startswith("One ")
        prompt = g.build(desc, "object", None) if kind == "decor" else STYLE.format(desc=desc + ("." + (ONE if one else PEOPLE) if people else ""))
        graph = plain(prompt, seed, SIZE[kind][0], (CROWD if one else "" if people else g.NO_PEOPLE) + g.NEGATIVE + SIGNS)
        graph["7"]["inputs"].update(width=SIZE[kind][0], height=SIZE[kind][1])
        g.workflow = lambda *_: graph
        t = time.time()
        (OUT / f"{key}_{seed}.png").write_bytes(g.run(prompt, seed, SIZE[kind][0]))
        print(f"{key}_{seed} {time.time() - t:.0f}s, {len(todo) - 1} left", flush=True)


def portrait(image):
    """Square around the head and shoulders, so faces have the same size and place in the round avatars."""
    from PIL import ImageChops
    w, h = image.size
    backdrop = image.resize((1, 1), box=(0, 0, w, h // 20)).resize(image.size)
    person = ImageChops.difference(image, backdrop).convert("L").point(lambda v: 255 if v > 34 else 0)
    _, top, _, bottom = person.crop((0, 0, w, h)).getbbox()
    head = person.crop((0, top, w, top + (bottom - top) // 3)).getbbox()
    side = min(int((bottom - top) * 1.04), h)
    x = min(max((head[0] + head[2]) // 2 - side // 2, 0), w - side)
    y = min(max(top - side // 12, 0), h - side)
    return image.crop((x, y, x + side, y + side))


def export() -> None:
    from PIL import Image
    APP.mkdir(parents=True, exist_ok=True)
    for key, kind, seed, _ in rows():
        src = OUT / f"{key}_{seed}.png"
        if seed == "0" or not src.exists():  # candidates are not in git; pictures exported earlier stay as they are
            continue
        if kind == "decor":
            subprocess.run([sys.executable, str(Path(__file__).with_name("finish.py")), str(src), str(APP / f"{key}.webp"), "360", *HOLES.get(key, [])], check=True)
        else:
            image = Image.open(src).convert("RGB")
            if kind == "avatar":
                image = portrait(image)
            image.resize(EXPORT[kind], Image.LANCZOS).save(APP / f"{key}.webp", quality=84, method=6)
    files = list(APP.glob("*.webp"))
    print(f"{len(files)} pictures, {sum(f.stat().st_size for f in files) / 1e6:.2f} MB")


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("action", choices=["generate", "export"])
    ap.add_argument("--n", type=int, default=2)
    ap.add_argument("--seed", type=int, default=1)
    ap.add_argument("--only", default="")
    a = ap.parse_args()
    if a.action == "export":
        export()
    else:
        generate(a.n, a.seed, set(filter(None, a.only.split(","))))
