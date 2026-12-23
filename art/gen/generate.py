"""Generate word illustration candidates with a local ComfyUI server (Z-Image).

Usage:
    python art/gen/generate.py dog "a friendly brown puppy sitting" --kind animal --bg "a sunny park" --n 4 --seed 1

ComfyUI must be running (default http://127.0.0.1:8188) with these files from
huggingface.co/Comfy-Org/z_image (Apache 2.0) in its models folder: diffusion_models/z_image_bf16.safetensors,
text_encoders/qwen_3_4b.safetensors and vae/ae.safetensors. Candidates are written to art/gen/out/<id>/<id>_<seed>.png.
Only the standard library is used, so any Python 3 works.
"""
import argparse
import json
import pathlib
import time
import urllib.parse
import urllib.request
import uuid

SERVER = "http://127.0.0.1:8188"
STEPS = 30
CFG = 3.5
OUT = pathlib.Path(__file__).parent / "out"

# Shared by every picture; see art/STYLE.md. Tune it here, never per picture.
# Describe only what should be there; unwanted things go to NEGATIVE.
STYLE = (
    "Calm minimal flat vector illustration. {desc}. {kind}. {place}. "
    "Soft slightly muted natural colours, gentle low contrast shading, lineless solid shapes, few details"
)
# The surroundings stay pale and simple, so the subject reads at 60 px.
PLACE = (
    "Behind the subject: {bg}, drawn with only a few large simple shapes in pale desaturated pastel tones, "
    "much lighter and less contrasting than the subject. Full bleed: the surroundings continue past all four edges of the image"
)
# A place is the picture itself, so it has no pale backdrop; with PLACE it becomes a small island on an empty ground.
VIEW = "The view fills the whole square image from edge to edge, seen from close, with {bg}"
PLAIN = "Isolated on a pure white empty background"
NEGATIVE = (
    "faceless, missing eyes, outlines, black contour lines, text, letters, chinese characters, logo, poster, frame, ground shadow, "
    "dull, muddy, busy background, clutter, neon colours, extra arms, extra hands, extra fingers, "
    "deformed hands, cropped, exaggerated anatomy, tiny head, thick arms, open mouth, chibi, childish, anime, "
    "photorealistic, 3d render, nudity, bare chest, shirtless, watermark, caption, bare shoulders, tank top, crop top, bare belly, "
    "picture inside a picture, inset panel, vignette, border, empty margin around the scene"
)
# Added per kind of picture.
KINDS = {
    "object": "Single complete subject, large and centred, about two thirds of the picture",
    "animal": "Natural adult animal proportions, small simple dark eyes, calm friendly expression, whole body, centred with an even margin",
    "person": "Realistic adult body proportions, everyone fully dressed in clothes with sleeves in colours clearly different from the skin, simple face with small dark eyes, a nose and a gentle closed-mouth smile, waist up, centred with an even margin",
    "action": "Realistic adult body proportions, fully dressed in everyday clothes with sleeves, simple face with small features, the person is large and centred, about three quarters of the picture height",
    # only for scenes that need people: with this text the model draws somebody into every empty room
    "scene": "Realistic adult body proportions, everyone fully dressed, small simple faces, the people are large and centred, about three quarters of the picture height, a simple uncluttered place",
    "place": "Empty and quiet, the main feature large in the foreground, simple and uncluttered",
}
NO_PEOPLE = "people, person, man, woman, child, human figure, face, body, "


def build(desc: str, kind: str, bg: str | None) -> str:
    """The full prompt of one picture."""
    place = (VIEW if kind == "place" else PLACE).format(bg=bg) if bg else PLAIN
    return STYLE.format(desc=desc, kind=KINDS[kind], place=place) + "."


def workflow(prompt: str, seed: int, size: int, negative: str = NEGATIVE) -> dict:
    """ComfyUI API graph for Z-Image, with the settings of ComfyUI's own template."""
    return {
        "1": {"class_type": "UNETLoader", "inputs": {"unet_name": "z_image_bf16.safetensors", "weight_dtype": "default"}},
        "2": {"class_type": "CLIPLoader", "inputs": {"clip_name": "qwen_3_4b.safetensors", "type": "lumina2", "device": "default"}},
        "3": {"class_type": "VAELoader", "inputs": {"vae_name": "ae.safetensors"}},
        "4": {"class_type": "ModelSamplingAuraFlow", "inputs": {"model": ["1", 0], "shift": 3.0}},
        "5": {"class_type": "CLIPTextEncode", "inputs": {"text": prompt, "clip": ["2", 0]}},
        "6": {"class_type": "CLIPTextEncode", "inputs": {"text": negative, "clip": ["2", 0]}},
        "7": {"class_type": "EmptySD3LatentImage", "inputs": {"width": size, "height": size, "batch_size": 1}},
        "8": {"class_type": "KSampler", "inputs": {
            "model": ["4", 0], "positive": ["5", 0], "negative": ["6", 0], "latent_image": ["7", 0],
            "seed": seed, "steps": STEPS, "cfg": CFG, "sampler_name": "res_multistep", "scheduler": "simple", "denoise": 1.0}},
        "9": {"class_type": "VAEDecode", "inputs": {"samples": ["8", 0], "vae": ["3", 0]}},
        "10": {"class_type": "SaveImage", "inputs": {"images": ["9", 0], "filename_prefix": "lisio"}},
    }


def call(path: str, data: dict | None = None) -> dict:
    req = urllib.request.Request(SERVER + path, data=json.dumps(data).encode() if data else None,
                                 headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(req) as r:
        return json.loads(r.read())


def run(prompt: str, seed: int, size: int, kind: str = "") -> bytes:
    negative = NO_PEOPLE + NEGATIVE if kind == "place" else NEGATIVE
    pid = call("/prompt", {"prompt": workflow(prompt, seed, size, negative), "client_id": str(uuid.uuid4())})["prompt_id"]
    while True:
        hist = call(f"/history/{pid}")
        if pid in hist:
            break
        time.sleep(0.5)
    status = hist[pid].get("status", {})
    if status.get("status_str") == "error":
        raise RuntimeError(json.dumps(status, indent=1))
    img = next(o["images"][0] for o in hist[pid]["outputs"].values() if "images" in o)
    q = urllib.parse.urlencode({"filename": img["filename"], "subfolder": img["subfolder"], "type": img["type"]})
    with urllib.request.urlopen(f"{SERVER}/view?{q}") as r:
        return r.read()


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("id", help="catalog id, e.g. dog")
    ap.add_argument("desc", help="English description of the subject")
    ap.add_argument("--kind", choices=KINDS, default="object")
    ap.add_argument("--bg", help='matching surroundings, e.g. "a sunny park"; without it the subject is cut-out ready on white')
    ap.add_argument("--n", type=int, default=4, help="number of candidates")
    ap.add_argument("--seed", type=int, default=1, help="first seed; candidates use seed..seed+n-1")
    ap.add_argument("--size", type=int, default=768)
    a = ap.parse_args()
    out = OUT / a.id
    out.mkdir(parents=True, exist_ok=True)
    prompt = build(a.desc, a.kind, a.bg)
    for s in range(a.seed, a.seed + a.n):
        t = time.time()
        (out / f"{a.id}_{s}.png").write_bytes(run(prompt, s, a.size, a.kind))
        print(f"{a.id}_{s}.png  {time.time() - t:.1f}s")


if __name__ == "__main__":
    main()
