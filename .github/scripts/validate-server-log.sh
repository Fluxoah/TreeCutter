#!/usr/bin/env bash
set -euo pipefail

log_file="${1:?Usage: validate-server-log.sh <server-log>}"

if [[ ! -f "$log_file" ]]; then
  echo "Missing server log: $log_file" >&2
  exit 1
fi

fail() {
  echo "Server log validation failed: $*" >&2
  exit 1
}

grep -Fq "Done (" "$log_file" || fail "server did not report a completed startup"
grep -Fq "Enabled TreeCutter v" "$log_file" || fail "TreeCutter did not enable"

patterns=(
  "Could not load plugin"
  "Error occurred while enabling Tree_Cutter"
  "Error occurred while disabling Tree_Cutter"
  "Exception in plugin Tree_Cutter"
  "Could not pass event"
  "NoClassDefFoundError"
  "NoSuchMethodError"
  "IncompatibleClassChangeError"
  "AbstractMethodError"
)

for pattern in "${patterns[@]}"; do
  if grep -Fiq "$pattern" "$log_file"; then
    echo "Matching line:" >&2
    grep -Fim1 "$pattern" "$log_file" >&2 || true
    fail "found error pattern: $pattern"
  fi
done

warnings="$(grep -Fic "WARN" "$log_file" || true)"
errors="$(grep -Eic 'ERROR[]}: ]' "$log_file" || true)"
echo "Log scan passed (warnings: $warnings, errors: $errors)"
