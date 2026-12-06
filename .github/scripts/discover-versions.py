#!/usr/bin/env python3
"""Discover every stable Minecraft version in the advertised 1.21.x - 26.x range."""

import json
import os
import urllib.request

USER_AGENT = "TreeCutter-Version-Discovery/1.0 (https://github.com/Fluxoah/TreeCutter)"
MIN_VERSION = (1, 21, 0)
MAX_VERSION = (26, 999, 999)
PLATFORMS = ("paper", "purpur", "spigot", "folia")


def fetch(url):
    request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(request, timeout=30) as response:
        return json.load(response)


def parse_version(value):
    parts = value.split(".")
    if not parts or not all(part.isdigit() for part in parts):
        return None
    numbers = tuple(int(part) for part in parts)
    return numbers + (0,) * (3 - len(numbers)) if len(numbers) < 3 else numbers


def in_range(value):
    parsed = parse_version(value)
    return parsed is not None and MIN_VERSION <= parsed <= MAX_VERSION


def stable_build(data):
    return next((build for build in data if build.get("channel") == "STABLE"), None)


def fill_versions(project):
    data = fetch(f"https://fill.papermc.io/v3/projects/{project}/versions")
    result = {}
    for entry in data.get("versions", []):
        version = entry.get("version", {})
        version_id = version.get("id", "")
        if not in_range(version_id):
            continue
        result[version_id] = {
            "java": version.get("java", {}).get("version", {}).get("minimum", 21),
            "builds": [str(build) for build in entry.get("builds", [])],
        }
    return result


def fill_build(project, version, build):
    data = fetch(f"https://fill.papermc.io/v3/projects/{project}/versions/{version}/builds")
    # Prefer the newest stable build so the matrix does not pin an experimental one.
    selected = stable_build(data)
    if selected is None:
        selected = next((item for item in data if str(item.get("id")) == str(build)), None)
    if selected is None:
        return None
    download = selected.get("downloads", {}).get("server:default", {})
    checksum = download.get("checksums", {}).get("sha256")
    if not checksum:
        return None
    return {"pin": str(selected.get("id")), "extra": checksum}


def purpur_build(version):
    data = fetch(f"https://api.purpurmc.org/v2/purpur/{version}")
    build = data.get("builds", {}).get("latest")
    if not build:
        return None
    detail = fetch(f"https://api.purpurmc.org/v2/purpur/{version}/{build}")
    if detail.get("result") != "SUCCESS" or not detail.get("md5"):
        return None
    return {"pin": str(build), "extra": detail["md5"]}


def pinned_spigot_builds():
    with open(".github/ci/server-builds.json", encoding="utf-8") as handle:
        pins = json.load(handle).get("versions", {})
    result = {}
    for version, config in pins.items():
        if not in_range(version):
            continue
        spigot = config.get("spigot")
        if spigot and spigot.get("buildToolsBuild") and spigot.get("buildToolsSha256"):
            result[version] = {
                "pin": str(spigot["buildToolsBuild"]),
                "extra": spigot["buildToolsSha256"],
            }
    return result


def main():
    paper = fill_versions("paper")
    folia = fill_versions("folia")
    purpur_versions = {
        version
        for version in fetch("https://api.purpurmc.org/v2/purpur").get("versions", [])
        if in_range(version)
    }
    spigot = pinned_spigot_builds()
    versions = sorted(set(paper) | set(folia) | purpur_versions | set(spigot), key=parse_version)

    include = []
    for version in versions:
        # 1.21+ servers require Java 21, so that is the safe floor when a
        # version is only published by Purpur or Spigot.
        java = paper.get(version, {}).get("java") or folia.get(version, {}).get("java") or 21
        available = {
            "paper": fill_build("paper", version, paper[version]["builds"][-1]) if version in paper else None,
            "folia": fill_build("folia", version, folia[version]["builds"][-1]) if version in folia else None,
            "purpur": purpur_build(version) if version in purpur_versions else None,
            "spigot": spigot.get(version),
        }
        for platform in PLATFORMS:
            build = available[platform]
            if not build:
                continue
            include.append(
                {
                    "version": version,
                    "platform": platform,
                    "java": int(java),
                    "pin": build["pin"],
                    "pin_extra": build["extra"],
                    "label": f"{version} {platform.upper() if platform == 'spigot' else platform.title()}",
                }
            )

    if not include:
        raise SystemExit("No supported version/platform combinations discovered")

    matrix = json.dumps({"include": include}, separators=(",", ":"))
    output = os.environ.get("GITHUB_OUTPUT")
    if output:
        with open(output, "a", encoding="utf-8") as handle:
            handle.write(f"matrix={matrix}\n")
            handle.write(f"count={len(include)}\n")
    print(f"Discovered {len(include)} version/platform combinations across {len(versions)} versions")
    if not output:
        print(matrix)


if __name__ == "__main__":
    main()
