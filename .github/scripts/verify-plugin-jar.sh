#!/usr/bin/env bash
set -euo pipefail

jar="${1:?Usage: verify-plugin-jar.sh <plugin.jar>}"

[[ -f "$jar" ]] || { echo "Missing plugin jar: $jar" >&2; exit 1; }
unzip -tq "$jar" >/dev/null || { echo "Invalid zip/jar: $jar" >&2; exit 1; }

descriptor="$(unzip -p "$jar" plugin.yml)"
grep -Fq "main: org.Fluxoah.treeCutter.TreeCutter" <<<"$descriptor" || {
  echo "plugin.yml is missing the main class" >&2
  exit 1
}
grep -Fq "name: Tree_Cutter" <<<"$descriptor" || {
  echo "plugin.yml is missing the plugin name" >&2
  exit 1
}
grep -Eq "^version: '[^$]+'" <<<"$descriptor" || {
  echo "plugin.yml version was not rendered by Gradle" >&2
  exit 1
}
grep -Fq "api-version: '1.21'" <<<"$descriptor" || {
  echo "plugin.yml is missing the rendered api-version" >&2
  exit 1
}
grep -Fq "folia-supported: true" <<<"$descriptor" || {
  echo "plugin.yml is missing folia-supported: true" >&2
  exit 1
}

echo "Verified plugin jar: $jar"
unzip -l "$jar" | grep -E 'plugin\.yml|TreeCutter\.class' | head -5
