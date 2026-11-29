#!/usr/bin/env bash
set -euo pipefail

out="${1:?Usage: write-status.sh <out> <platform> <label> <build> <startup> <loading> <runtime> <tests> <mode> [details]}"
platform="${2:?Missing platform key}"
label="${3:?Missing platform label}"
build_raw="${4:-}"
startup_raw="${5:-}"
loading_raw="${6:-}"
runtime_raw="${7:-}"
tests_raw="${8:-}"
mode="${9:-platform}"
details="${10:-}"
mkdir -p "$(dirname "$out")"

normalize() {
  case "${1,,}" in
    success|pass|passed|true|yes) printf 'PASS\n' ;;
    failure|failed|fail|false|no) printf 'FAIL\n' ;;
    skipped|cancelled|canceled|n/a|na|none|"") printf 'N/A\n' ;;
    *) printf '%s\n' "$1" ;;
  esac
}

build="$(normalize "$build_raw")"
startup="$(normalize "$startup_raw")"
loading="$(normalize "$loading_raw")"
runtime="$(normalize "$runtime_raw")"
tests="$(normalize "$tests_raw")"

case "$mode" in
  platform)
    if [[ "$build" == FAIL || "$startup" == FAIL || "$loading" == FAIL || "$runtime" == FAIL || "$tests" == FAIL ]]; then
      result="Incompatible"
    elif [[ "$build" == PASS && "$startup" == PASS && "$loading" == PASS && "$runtime" == PASS ]]; then
      result="Compatible"
    else
      result="Not tested"
    fi
    ;;
  api)
    [[ "$build" == PASS ]] && result="API compatible" || result="Incompatible"
    ;;
  tests)
    [[ "$tests" == PASS ]] && result="Tests passed" || result="Tests failed"
    ;;
  build)
    [[ "$build" == PASS ]] && result="Built" || result="Failed"
    ;;
  *)
    result="Unknown"
    ;;
esac

jq -n \
  --arg platform "$platform" \
  --arg label "$label" \
  --arg build "$build" \
  --arg startup "$startup" \
  --arg loading "$loading" \
  --arg runtime "$runtime" \
  --arg tests "$tests" \
  --arg result "$result" \
  --arg details "$details" \
  '{platform: $platform, label: $label, build: $build, startup: $startup, loading: $loading, runtime: $runtime, tests: $tests, result: $result, details: $details}' \
  >"$out"

if [[ -n "${GITHUB_STEP_SUMMARY:-}" ]]; then
  {
    printf '### %s\n\n' "$label"
    printf -- '- Server/API build: %s\n' "$build"
    printf -- '- Startup: %s\n' "$startup"
    printf -- '- Plugin load: %s\n' "$loading"
    printf -- '- Runtime log: %s\n' "$runtime"
    printf -- '- Tests: %s\n' "$tests"
    printf -- '- Result: %s\n' "$result"
    [[ -n "$details" ]] && printf -- '- Details: %s\n' "$details"
    printf '\n'
  } >>"$GITHUB_STEP_SUMMARY"
fi

echo "Recorded $label: build=$build startup=$startup loading=$loading runtime=$runtime tests=$tests result=$result"
