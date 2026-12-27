"""Checks relative links, pictures and heading anchors in the repository's Markdown files.

Usage: python scripts/check_links.py
Exits with status 1 when a linked file or anchor does not exist.
External links (http/https/mailto) are not checked.
"""
import os
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SKIP_DIRS = {".git", ".gradle", ".idea", ".kotlin", "build", "node_modules"}

CODE_BLOCK = re.compile(r"```.*?```", re.S)
HEADING = re.compile(r"^#{1,6}\s+(.*)$", re.M)
LINK = re.compile(r"\]\(([^)\s]+)\)")
PICTURE = re.compile(r'<img[^>]*\bsrc="([^"]+)"')
MD_LINK_TEXT = re.compile(r"\[([^\]]*)\]\([^)]*\)")


def slug(heading: str) -> str:
    """GitHub-style anchor: link text kept, lowercase, punctuation removed, spaces to hyphens."""
    text = MD_LINK_TEXT.sub(r"\1", heading).strip().lower()
    text = re.sub(r"[^\w\- ]", "", text)
    return text.replace(" ", "-")


def markdown_files():
    for dirpath, dirnames, filenames in os.walk(ROOT):
        dirnames[:] = [d for d in dirnames if d not in SKIP_DIRS]
        for name in filenames:
            if name.endswith(".md"):
                yield Path(dirpath) / name


def main() -> int:
    files = list(markdown_files())
    texts = {f: CODE_BLOCK.sub("", f.read_text(encoding="utf-8")) for f in files}
    anchors = {f.resolve(): {slug(h) for h in HEADING.findall(t)} for f, t in texts.items()}

    problems = 0
    for f, text in texts.items():
        for target in LINK.findall(text) + PICTURE.findall(text):
            if re.match(r"^(https?:|mailto:)", target):
                continue
            path, _, anchor = target.partition("#")
            resolved = (f.parent / path).resolve() if path else f.resolve()
            rel = f.relative_to(ROOT)
            if not resolved.exists():
                print(f"{rel}: missing file -> {target}")
                problems += 1
            elif anchor and resolved.suffix == ".md" and anchor not in anchors.get(resolved, set()):
                print(f"{rel}: missing anchor -> {target}")
                problems += 1

    print(f"Checked {len(files)} Markdown files, {problems} problem(s).")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
