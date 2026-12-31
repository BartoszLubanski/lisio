#!/usr/bin/env python3
"""Accepts the screens as CI drew them: they become the reference pictures (#139).

    python scripts/accept_screens.py            # from the last finished CI run of the current branch
    python scripts/accept_screens.py 123456789  # from the run with this number (it is in the address of the run)

Needs the GitHub CLI (`gh`), signed in. Look at the changed files and commit them. Why the pictures come from CI and not from this
computer: docs/09-conventions-and-testing.md, "Reference pictures of the screens".
"""

import json
import os
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
REFERENCES = ROOT / "composeApp/src/desktopTest/references"
GH = shutil.which("gh") or os.path.expandvars(r"%ProgramFiles%\GitHub CLI\gh.exe")


def run(*command: str) -> str:
    done = subprocess.run(command, cwd=ROOT, capture_output=True, text=True, encoding="utf-8")
    if done.returncode:
        sys.exit(f"{Path(command[0]).stem} {command[1]} failed: {done.stderr.strip()}")
    return done.stdout


def last_run() -> str:
    branch = run("git", "branch", "--show-current").strip()
    runs = json.loads(
        run(GH, "run", "list", "--workflow", "ci.yml", "--branch", branch, "--status", "completed", "--limit", "1", "--json", "databaseId,headSha")
    )
    if not runs:
        sys.exit(f"No finished CI run for the branch {branch}. Push it first.")
    if runs[0]["headSha"] != run("git", "rev-parse", "HEAD").strip():
        print("Note: the last finished run belongs to an older commit than the one you have here.")
    return str(runs[0]["databaseId"])


def main() -> None:
    number = sys.argv[1] if len(sys.argv) > 1 else last_run()
    with tempfile.TemporaryDirectory() as folder:
        run(GH, "run", "download", number, "--name", "reference-screens", "--dir", folder)
        drawn = {f.name: f.read_bytes() for f in Path(folder, "drawn").glob("*.png")}
        listed = Path(folder, "changes.md")
        names = {line[2:].split(":")[0] + ".png" for line in listed.read_text(encoding="utf-8").splitlines()} if listed.exists() else set()
    if not names:
        print(f"Run {number}: no screen differs from its reference.")
        return
    REFERENCES.mkdir(parents=True, exist_ok=True)
    for name in sorted(names):
        if name in drawn:
            (REFERENCES / name).write_bytes(drawn[name])
            print(f"accepted {name}")
        else:
            (REFERENCES / name).unlink(missing_ok=True)
            print(f"removed  {name}")


if __name__ == "__main__":
    main()
