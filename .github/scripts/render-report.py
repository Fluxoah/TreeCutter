#!/usr/bin/env python3
import json
import os
import pathlib
import sys

artifacts = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else "artifacts")
statuses = {}

for path in artifacts.glob("status-*/status.json"):
    try:
        data = json.loads(path.read_text())
    except (OSError, json.JSONDecodeError) as error:
        print(f"Could not read {path}: {error}", file=sys.stderr)
        continue
    if isinstance(data, dict) and "platform" in data:
        statuses[data["platform"]] = data

preferred = [
    "resolve",
    "plugin-build",
    "functional-tests",
    "bukkit-api",
    "paper",
    "purpur",
    "spigot",
    "folia",
]
base_keys = preferred if any(key in statuses for key in preferred) else []
rows = [(key, key.replace("-", " ").title()) for key in base_keys]
rows += [
    (key, statuses[key].get("label", key.replace("-", " ").title()))
    for key in sorted(statuses)
    if key not in preferred
]

success_results = {"Built", "Tests passed", "API compatible", "Compatible"}
lines = [
    "## Cross-platform compatibility report",
    "",
    "Results below are generated from job artifacts, not hardcoded.",
    "",
    "| Check | Build | Startup | Load | Runtime | Tests | Result | Details |",
    "|---|---|---|---|---|---|---|---|",
]

problems = []
for key, label in rows:
    data = statuses.get(key)
    if data is None:
        row = (label, "N/A", "N/A", "N/A", "N/A", "N/A", "No result", "Missing result artifact")
        problems.append(label)
    else:
        row = (
            data.get("label", label),
            data.get("build", "N/A"),
            data.get("startup", "N/A"),
            data.get("loading", "N/A"),
            data.get("runtime", "N/A"),
            data.get("tests", "N/A"),
            data.get("result", "Unknown"),
            data.get("details", "") or "-",
        )
        if row[6] not in success_results:
            problems.append(row[0])
    lines.append("| " + " | ".join(str(value).replace("|", "\\|") for value in row) + " |")

lines.append("")
if problems:
    lines.append("**Overall: FAIL** — failed or missing: " + ", ".join(problems) + ".")
else:
    lines.append("**Overall: PASS** — all configured checks reported success.")

lines.append("")
lines.append("Server logs are preserved in the server log artifacts.")
lines.append("")

report = "\n".join(lines)
summary = os.environ.get("GITHUB_STEP_SUMMARY")
if summary:
    with open(summary, "a", encoding="utf-8") as handle:
        handle.write(report)
else:
    print(report)
