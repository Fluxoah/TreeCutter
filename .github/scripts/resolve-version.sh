#!/usr/bin/env bash
set -euo pipefail

version="${1:?Usage: resolve-version.sh <minecraft-version>}"
config="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)/ci/server-builds.json"

if [[ ! -f "$config" ]]; then
  echo "Missing version map: $config" >&2
  exit 2
fi

if ! jq -e --arg version "$version" '.versions[$version] != null' "$config" >/dev/null; then
  echo "Unsupported Minecraft version: $version" >&2
  echo "Configured versions: $(jq -r '.versions | keys[]' "$config" | paste -sd, -)" >&2
  exit 2
fi

entry="$(jq -c --arg version "$version" '.versions[$version]' "$config")"
java_version="$(jq -r '.java' <<<"$entry")"

{
  echo "java=$java_version"
  echo "paper_build=$(jq -r '.paper' <<<"$entry")"
  echo "paper_sha=$(jq -r '.paper_sha256' <<<"$entry")"
  echo "folia_build=$(jq -r '.folia' <<<"$entry")"
  echo "folia_sha=$(jq -r '.folia_sha256' <<<"$entry")"
  echo "purpur_build=$(jq -r '.purpur' <<<"$entry")"
  echo "purpur_md5=$(jq -r '.purpur_md5' <<<"$entry")"
  echo "spigot_build=$(jq -r '.spigot.buildToolsBuild' <<<"$entry")"
  echo "spigot_buildtools_sha=$(jq -r '.spigot.buildToolsSha256' <<<"$entry")"
} >>"${GITHUB_OUTPUT:-/dev/null}"

echo "Resolved Minecraft $version (Java $java_version): $entry"
