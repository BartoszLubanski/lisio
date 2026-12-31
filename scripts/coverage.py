"""Test coverage as a table for a pull request and a badge for the README (#138).

    ./gradlew :composeApp:koverXmlReport
    python scripts/coverage.py composeApp/build/reports/kover/report.xml [--badge coverage.svg]

Counts lines. The domain is the code without screens and platforms: what `./gradlew :composeApp:koverVerify` guards.
"""
import argparse
import xml.etree.ElementTree as ET

APP = "pl/lisio/app"
DOMAIN = ("model", "logic", "data", "account", "sync")


def lines(node):
    """(covered, all) lines of a node of the report."""
    for counter in node.findall("counter"):
        if counter.get("type") == "LINE":
            covered = int(counter.get("covered"))
            return covered, covered + int(counter.get("missed"))
    return 0, 0


def percent(covered, total):
    return 100 * covered / total if total else 0.0


def table(packages):
    domain = [packages[name] for name in DOMAIN if name in packages]
    rows = [("**Domain**", sum(c for c, _ in domain), sum(t for _, t in domain))]
    rows += [(f"`{name}`", *packages[name]) for name in DOMAIN if name in packages]
    rows += [(f"`{name}`", *value) for name, value in sorted(packages.items()) if name not in DOMAIN and value[1]]
    head = ["| Package | Lines | Covered |", "|---|---:|---:|"]
    return "\n".join(head + [f"| {name} | {total} | {percent(covered, total):.1f}% |" for name, covered, total in rows])


def badge(value):
    """A badge like those of GitHub, drawn here so that no other service has to be asked."""
    color = "#2c7a3f" if value >= 90 else "#8a6100" if value >= 70 else "#b3261e"
    label, text, left, right = "domain coverage", f"{value:.0f}%", 108, 40
    return f'''<svg xmlns="http://www.w3.org/2000/svg" width="{left + right}" height="20" role="img" aria-label="{label}: {text}">
<title>{label}: {text}</title>
<clipPath id="r"><rect width="{left + right}" height="20" rx="3"/></clipPath>
<g clip-path="url(#r)"><rect width="{left}" height="20" fill="#444d56"/><rect x="{left}" width="{right}" height="20" fill="{color}"/></g>
<g fill="#fff" text-anchor="middle" font-family="Verdana,Geneva,DejaVu Sans,sans-serif" font-size="11">
<text x="{left / 2:g}" y="14">{label}</text><text x="{left + right / 2:g}" y="14">{text}</text></g>
</svg>
'''


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("report")
    parser.add_argument("--badge", help="write the badge of the domain coverage to this file")
    args = parser.parse_args()

    packages = {}
    for package in ET.parse(args.report).getroot().findall("package"):
        name = package.get("name")
        if name == APP or name.startswith(APP + "/"):
            packages[name[len(APP) + 1:] or "app"] = lines(package)
    print(table(packages))

    if args.badge:
        domain = [packages[name] for name in DOMAIN if name in packages]
        with open(args.badge, "w", encoding="utf-8", newline="\n") as file:
            file.write(badge(percent(sum(c for c, _ in domain), sum(t for _, t in domain))))


if __name__ == "__main__":
    main()
