#!/usr/bin/env bash
set -euo pipefail

log_file="${1:?Usage: verify-plugin-load.sh <server-log>}"

fail() {
  echo "Plugin load verification failed: $*" >&2
  exit 1
}

[[ -f "$log_file" ]] || fail "missing server log: $log_file"
grep -Fq "Enabled TreeCutter v" "$log_file" || fail "TreeCutter did not enable"
awk '/Plugins/ { listed = 1 } listed && /Tree_Cutter/ { found = 1 } END { exit found ? 0 : 1 }' "$log_file" \
  || fail "Tree_Cutter missing from /plugins output"

echo "Verified TreeCutter load and registration"
