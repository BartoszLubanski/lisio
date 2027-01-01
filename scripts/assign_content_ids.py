#!/usr/bin/env python3
"""Assign stable IDs to course content items (ADR-0004).

Adds an "id" to every unit, word, sentence, grammar question and story question that has none.
Existing IDs are never changed, so the script is safe to run again after adding new content.

    python scripts/assign_content_ids.py [path/to/<course>-<level>.json ...]

Without arguments every content file (files/<course>-<level>.json) is processed.
The prefix is the code of the course: the "language" field, and for courses not explained in Polish also "from",
e.g. es.w.madre for Spanish and pl-en.w.matka for Polish explained in English (ADR-0015).

Formats (shown for English):
    unit             en.u04.<unit-title-slug>
    word             en.w.<word-slug>           (shared by the same word in several units)
    sentence         en.s.u04.01
    grammar question en.g.u04.01
    story question   en.q.u04.01
    extra sentence   en.x.u04.01        ("more", used only in reviews)
New sentences and questions get the next free number in their unit, so numbers are not positions.
"""
import glob
import json
import os
import re
import sys
import unicodedata

LEVELS = ["A1", "A2", "B1", "B2", "C1", "C2"]
CONTENT_DIR = "composeApp/src/commonMain/composeResources/files"


def slug(text: str) -> str:
    text = text.replace("ł", "l").replace("Ł", "L")
    text = unicodedata.normalize("NFKD", text).encode("ascii", "ignore").decode()
    return re.sub(r"[^a-z0-9]+", "-", text.lower()).strip("-")


def with_id(obj: dict, new_id: str) -> dict:
    """Returns the object with "id" as the first key (keeps an existing ID)."""
    if obj.get("id"):
        return obj
    return {"id": new_id, **obj}


def next_number(items: list, prefix: str) -> int:
    used = [int(i["id"][len(prefix):]) for i in items if i.get("id", "").startswith(prefix)]
    return max(used, default=0) + 1


def number_items(items: list, prefix: str) -> list:
    n = next_number(items, prefix)
    out = []
    for item in items:
        if not item.get("id"):
            item = with_id(item, f"{prefix}{n:02d}")
            n += 1
        out.append(item)
    return out


def course_id(course: dict) -> str:
    """The same rule as courseId() in Course.kt."""
    language, explained = course.get("language", "en"), course.get("from", "pl")
    return language if explained == "pl" else f"{language}-{explained}"


def assign(course: dict) -> dict:
    prefix = course_id(course)
    units = []
    # the unit number in IDs is permanent and says nothing about the position: a new unit gets the next free one.
    # Levels share the prefix, so every level has its own hundred: A1 from 1, A2 from 101.
    base = max(LEVELS.index(course.get("level", "A1")), 0) * 100
    number = re.compile(rf"^{prefix}\.u(\d+)\.")
    used = [int(m[1]) for m in (number.match(unit.get("id", "")) for unit in course["units"]) if m]
    free = max(used, default=base) + 1
    for unit in course["units"]:
        m = number.match(unit.get("id", ""))
        u = f"u{int(m[1]) if m else free:02d}"
        free += 0 if m else 1
        unit = with_id(unit, f"{prefix}.{u}.{slug(unit['title'])}")
        unit["words"] = [with_id(w, f"{prefix}.w.{slug(w['text'])}") for w in unit["words"]]
        unit["sent"] = number_items(unit["sent"], f"{prefix}.s.{u}.")
        unit["gram"]["quiz"] = number_items(unit["gram"]["quiz"], f"{prefix}.g.{u}.")
        unit["story"]["q"] = number_items(unit["story"]["q"], f"{prefix}.q.{u}.")
        if unit.get("more"):
            unit["more"] = number_items(unit["more"], f"{prefix}.x.{u}.")
        units.append(unit)
    course["units"] = units
    return course


def main() -> None:
    courses = (p for p in glob.glob(os.path.join(CONTENT_DIR, "*-*.json")) if not os.path.basename(p).startswith("plan-"))
    paths = sys.argv[1:] or sorted(courses)
    for path in paths:
        with open(path, encoding="utf-8") as f:
            course = json.load(f)
        course = assign(course)
        with open(path, "w", encoding="utf-8", newline="") as f:
            f.write(json.dumps(course, ensure_ascii=False, separators=(",", ":")))
        print(f"IDs assigned in {path}")


if __name__ == "__main__":
    main()
