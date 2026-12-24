#!/usr/bin/env python3
"""Repository sanity checks for Prayer Times (runs in CI and locally).

No third-party dependencies. Exit code 0 means all checks passed.
"""

import json
import os
import re
import sys
import xml.etree.ElementTree as ET

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ERRORS = []
CHECKS = 0


def check(condition, message):
    global CHECKS
    CHECKS += 1
    if not condition:
        ERRORS.append(message)
    return condition


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


def java_array_strings(source, name):
    m = re.search(
        r"public\s+static\s+final\s+String\[\]\s+" + re.escape(name) + r"\s*=\s*\{(.*?)\};",
        source,
        re.S,
    )
    if not m:
        return []
    return re.findall(r'"(?:\\.|[^"\\])*"', m.group(1))


def java_array_literal(source, name, kind="double"):
    m = re.search(
        r"static\s+final\s+" + kind + r"\[\]\s+" + re.escape(name) + r"\s*=\s*\{(.*?)\};",
        source,
        re.S,
    )
    if not m:
        return []
    body = re.sub(r"//.*", "", m.group(1))
    return [x.strip() for x in body.split(",") if x.strip()]


def check_xml():
    xml_files = ["AndroidManifest.xml"]
    for base, _dirs, names in os.walk(os.path.join(ROOT, "res")):
        for n in names:
            if n.endswith(".xml"):
                xml_files.append(os.path.relpath(os.path.join(base, n), ROOT))
    for rel in sorted(xml_files):
        try:
            ET.parse(os.path.join(ROOT, rel))
            check(True, "")
        except ET.ParseError as exc:
            check(False, "invalid XML in %s: %s" % (rel, exc))

    manifest = ET.parse(os.path.join(ROOT, "AndroidManifest.xml")).getroot()
    ns = "{http://schemas.android.com/apk/res/android}"
    check(manifest.get("package") == "com.flash.prayer", "unexpected package name")
    version_code = manifest.get("%sversionCode" % ns, "")
    version_name = manifest.get("%sversionName" % ns, "")
    check(version_code.isdigit(), "versionCode must be numeric")
    check(bool(version_name), "versionName is missing")


def check_communes():
    data = json.loads(read("data/communes.json"))
    check(isinstance(data, list) and len(data) == 1541, "communes.json must contain 1541 communes")
    check(len(set(c["w"] for c in data)) == 58, "communes.json must cover 58 wilayas")
    check(set(c["w"] for c in data) == set(range(1, 59)), "wilaya ids must be 1..58")
    for c in data:
        ok = (
            isinstance(c.get("name"), str)
            and c["name"].strip()
            and 18 <= c.get("lat", 0) <= 38
            and -9 <= c.get("lon", 0) <= 13
        )
        if not ok:
            check(False, "invalid commune entry: %r" % (c,))
            break
    else:
        check(True, "")

    communes_java = read("src/com/flash/prayer/Communes.java")
    m = re.search(r"COUNT\s*=\s*(\d+)", communes_java)
    check(m is not None and int(m.group(1)) == len(data), "Communes.COUNT does not match data")
    names = java_array_strings(communes_java, "NAME")
    check(len(names) == len(data), "Communes.NAME length (%d) != %d" % (len(names), len(data)))
    for field in ("WILAYA", "LAT", "LON"):
        arr = java_array_literal(communes_java, field, "double" if field in ("LAT", "LON") else "int")
        check(len(arr) == len(data), "Communes.%s length (%d) != %d" % (field, len(arr), len(data)))

    wilayas_java = read("src/com/flash/prayer/Wilayas.java")
    wnames = java_array_strings(wilayas_java, "NAMES")
    check(len(wnames) == 58, "Wilayas.NAMES must contain 58 names, got %d" % len(wnames))
    for field in ("LAT", "LON"):
        arr = java_array_literal(wilayas_java, field)
        check(len(arr) == 58, "Wilayas.%s length (%d) != 58" % (field, len(arr)))


def check_calendar():
    delta = json.loads(read("official/algiers_delta.json"))
    check(len(delta) == 355, "algiers_delta.json must contain 355 days, got %d" % len(delta))
    for day, values in delta.items():
        if len(values) != 6 or any(v not in (-1, 0, 1) for v in values):
            check(False, "invalid delta entry for %s" % day)
            break
    else:
        check(True, "")
    calc = read("src/com/flash/prayer/PrayerCalc.java")
    page_n = java_array_literal(calc, "PAGE_N", "int")
    check(sum(int(x) for x in page_n) == 355, "PAGE_N must sum to 355")
    dy = java_array_literal(calc, "PAGE_Y", "int")
    dm = java_array_literal(calc, "PAGE_M", "int")
    dd = java_array_literal(calc, "PAGE_D", "int")
    check(
        len(dy) == len(dm) == len(dd) == len(page_n) == 12,
        "PAGE_* arrays must have 12 pages",
    )
    official = read("src/com/flash/prayer/OfficialDelta.java")
    m = re.search(r"private static final String D =(.*?);", official, re.S)
    encoded = "".join(re.findall(r'"([0-9]+)"', m.group(1))) if m else ""
    check(len(encoded) == 355 * 6, "OfficialDelta.D must encode 355*6 values, got %d" % len(encoded))
    check(set(encoded) <= set("012"), "OfficialDelta.D contains unexpected characters")
    if len(encoded) == 355 * 6:
        start = list(delta.keys())[0]
        from datetime import date, timedelta

        first = date.fromisoformat(start)
        for idx, day in enumerate(sorted(delta.keys())):
            expected = "".join(str(v + 1) for v in delta[day])
            if encoded[idx * 6 : idx * 6 + 6] != expected:
                check(False, "OfficialDelta.D mismatch at %s" % day)
                break
        else:
            check(True, "")
        check(first == date(2026, 6, 16), "algiers_delta.json must start on 2026-06-16")


def check_docs_and_gitignore():
    for rel in (
        "README.md",
        "LICENSE",
        "NOTICE",
        "CONTRIBUTING.md",
        "CHANGELOG.md",
        "docs/CALCULATION.md",
        "docs/screenshots/home.jpg",
        "docs/screenshots/qibla.jpg",
        "docs/screenshots/calendar.jpg",
        "docs/screenshots/settings.jpg",
        "docs/icon.png",
        "build.sh",
    ):
        check(os.path.isfile(os.path.join(ROOT, rel)), "missing file: " + rel)

    readme = read("README.md")
    for target in re.findall(r'src="([^"]+)"', readme):
        if not target.startswith(("http://", "https://")):
            check(os.path.isfile(os.path.join(ROOT, target)), "README image not found: " + target)
    for target in re.findall(r"\]\(([^)]+)\)", readme):
        if target.startswith(("http://", "https://", "#", "mailto:")):
            continue
        path = target.split("#")[0]
        if path:
            check(os.path.isfile(os.path.join(ROOT, path)), "README link not found: " + target)

    gitignore = read(".gitignore").splitlines()
    for pattern in ("*.jks", "*.keystore", "*.apk", "build/"):
        check(pattern in gitignore, ".gitignore must ignore " + pattern)


def main():
    check_xml()
    check_communes()
    check_calendar()
    check_docs_and_gitignore()
    if ERRORS:
        print("Repository checks FAILED (%d checks, %d errors):" % (CHECKS, len(ERRORS)))
        for err in ERRORS:
            print("  - " + err)
        return 1
    print("Repository checks passed (%d checks)." % CHECKS)
    return 0


if __name__ == "__main__":
    sys.exit(main())
