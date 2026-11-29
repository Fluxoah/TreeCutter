#!/usr/bin/env bash
set -euo pipefail

platform="${1:?Usage: download-server.sh <paper|purpur|spigot|folia> <version> <out-dir> <pin> [pin-extra]}"
version="${2:?Missing Minecraft version}"
out_dir="${3:?Missing output directory}"
pin="${4:-}"
pin_extra="${5:-}"
user_agent="TreeCutter-Compatibility-CI/1.0 (https://github.com/Fluxoah/TreeCutter)"

mkdir -p "$out_dir"
cd "$out_dir"

emit() {
  printf '%s\n' "$1" >>"${GITHUB_OUTPUT:-/dev/null}"
}

fail() {
  echo "Server download failed: $*" >&2
  exit 1
}

sha256_of() {
  sha256sum "$1" | cut -d' ' -f1
}

verify_sha256() {
  local file="$1" expected="$2" actual
  actual="$(sha256_of "$file")"
  [[ "$actual" == "$expected" ]] || fail "SHA-256 mismatch for $file (expected $expected, got $actual)"
}

fetch_json() {
  curl -fsSL --retry 3 --connect-timeout 15 -H "User-Agent: $user_agent" "$1"
}

download_paper_family() {
  local source_project="$1" builds_file="builds.json" selected build id url expected name
  fetch_json "https://fill.papermc.io/v3/projects/$source_project/versions/$version/builds" >"$builds_file"

  if [[ -n "$pin" ]]; then
    selected="$(jq -c --arg pin "$pin" 'map(select((.id | tostring) == $pin)) | .[0] // empty' "$builds_file")"
  else
    selected="$(jq -c 'map(select(.channel == "STABLE")) | .[0] // .[0] // empty' "$builds_file")"
  fi
  [[ -n "$selected" ]] || fail "No $source_project build found for $version (pin: ${pin:-latest})"

  id="$(jq -r '.id' <<<"$selected")"
  url="$(jq -r '.downloads["server:default"].url // empty' <<<"$selected")"
  expected="$(jq -r '.downloads["server:default"].checksums.sha256 // empty' <<<"$selected")"
  name="$(jq -r '.downloads["server:default"].name // "server.jar"' <<<"$selected")"
  [[ -n "$url" && -n "$expected" ]] || fail "Build $id has no server:default download metadata"
  if [[ -n "$pin_extra" && "$expected" != "$pin_extra" ]]; then
    fail "Pinned SHA-256 mismatch for $source_project $version build $id (expected $pin_extra, API reports $expected)"
  fi

  curl -fsSL --retry 3 --connect-timeout 15 -H "User-Agent: $user_agent" "$url" -o server.jar
  verify_sha256 server.jar "$expected"
  echo "Downloaded $name (build $id, SHA-256 $expected)"
  echo "$id" >build.txt
  emit "build=$id"
  emit "source=$url"
}

download_purpur() {
  local build="$pin" meta md5 url
  if [[ -z "$build" ]]; then
    build="$(fetch_json "https://api.purpurmc.org/v2/purpur/$version" | jq -r '.builds.latest')"
  fi
  [[ -n "$build" && "$build" != "null" ]] || fail "No Purpur build found for $version"

  meta="$(fetch_json "https://api.purpurmc.org/v2/purpur/$version/$build")"
  [[ "$(jq -r '.result' <<<"$meta")" == "SUCCESS" ]] || fail "Purpur build $build is not successful"
  md5="$(jq -r '.md5 // empty' <<<"$meta")"
  [[ -n "$md5" ]] || fail "Purpur build $build has no checksum"
  if [[ -n "$pin_extra" && "$md5" != "$pin_extra" ]]; then
    fail "Pinned MD5 mismatch for Purpur $version build $build (expected $pin_extra, API reports $md5)"
  fi

  url="https://api.purpurmc.org/v2/purpur/$version/$build/download"
  curl -fsSL --retry 3 --connect-timeout 15 -H "User-Agent: $user_agent" "$url" -o server.jar
  local actual
  actual="$(md5sum server.jar | cut -d' ' -f1)"
  [[ "$actual" == "$md5" ]] || fail "MD5 mismatch for Purpur build $build (expected $md5, got $actual)"

  echo "Downloaded purpur-$version-$build.jar (MD5 $md5)"
  echo "$build" >build.txt
  emit "build=$build"
  emit "source=$url"
}

download_spigot() {
  local buildtools_build="$pin" expected_sha="$pin_extra" candidate
  [[ -n "$buildtools_build" && -n "$expected_sha" ]] || fail "Spigot needs a pinned BuildTools build and SHA-256 in .github/ci/server-builds.json"

  local buildtools_url="https://hub.spigotmc.org/jenkins/job/BuildTools/$buildtools_build/artifact/target/BuildTools.jar"
  curl -fsSL --retry 3 --connect-timeout 15 -H "User-Agent: $user_agent" "$buildtools_url" -o BuildTools.jar
  verify_sha256 BuildTools.jar "$expected_sha"

  echo "Building Spigot $version with official BuildTools #$buildtools_build"
  local attempt
  for attempt in 1 2 3; do
    rm -rf Bukkit CraftBukkit Spigot BuildData
    if java -jar BuildTools.jar --nogui --rev "$version" --output-dir "$out_dir"; then
      break
    fi
    [[ "$attempt" -lt 3 ]] || fail "BuildTools failed after 3 attempts"
    echo "BuildTools attempt $attempt failed; retrying" >&2
  done

  candidate="$out_dir/spigot-$version.jar"
  if [[ ! -f "$candidate" ]]; then
    candidate="$(find "$out_dir" -maxdepth 1 -type f -name 'spigot-*.jar' \
      ! -name '*-api.jar' ! -name '*-sources.jar' ! -name '*-javadoc.jar' | sort | head -n 1)"
  fi
  [[ -n "$candidate" && -f "$candidate" ]] || fail "BuildTools did not produce spigot-$version.jar"
  cp "$candidate" server.jar

  echo "Built Spigot $version from source"
  echo "BuildTools #$buildtools_build (rev $version)" >build.txt
  emit "build=BuildTools #$buildtools_build (rev $version)"
  emit "source=$buildtools_url"
}

case "$platform" in
  paper) download_paper_family paper ;;
  folia) download_paper_family folia ;;
  purpur) download_purpur ;;
  spigot) download_spigot ;;
  *) fail "Unsupported platform: $platform" ;;
esac
