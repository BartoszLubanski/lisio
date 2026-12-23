"""Generate candidates for every picture described in art/pictures.tsv.

    python art/gen/batch.py [--n 2] [--only key,key] [--seed 1]

pictures.tsv columns: key, kind (see KINDS in generate.py), description, surroundings. Files that exist are
skipped, so the script can be stopped and started again, and new rows added while it runs are picked up.
Candidates go to art/gen/out/<key>/<key>_<seed>.png (first one variant of every picture, then the next).
"""
import argparse
import time

import generate as g

ROWS = g.OUT.parent.parent / "pictures.tsv"


def rows() -> list[list[str]]:
    lines = ROWS.read_text(encoding="utf-8").splitlines()
    return [line.split("\t") for line in lines if line.strip()]


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--n", type=int, default=2)
    ap.add_argument("--seed", type=int, default=1)
    ap.add_argument("--only", default="")
    a = ap.parse_args()
    only = set(filter(None, a.only.split(",")))
    while True:
        todo = [(r, s) for s in range(a.seed, a.seed + a.n) for r in rows()
                if (not only or r[0] in only) and not (g.OUT / r[0] / f"{r[0]}_{s}.png").exists()]
        if not todo:
            break
        (key, kind, desc, place), seed = todo[0]
        prompt = g.STYLE.format(desc=desc, kind=g.KINDS[kind], place=g.PLACE.format(bg=place)) + "."
        t = time.time()
        png = g.run(prompt, seed, 768)
        out = g.OUT / key
        out.mkdir(parents=True, exist_ok=True)
        (out / f"{key}_{seed}.png").write_bytes(png)
        print(f"{key}_{seed} {time.time() - t:.0f}s, {len(todo) - 1} left", flush=True)


if __name__ == "__main__":
    main()
