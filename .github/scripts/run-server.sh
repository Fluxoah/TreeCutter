#!/usr/bin/env bash
set -euo pipefail

server_dir="${1:?Usage: run-server.sh <server-dir> <log-file>}"
log_file="${2:?Missing log file}"

mkdir -p "$server_dir/plugins"
cd "$server_dir"

printf 'eula=true\n' >eula.txt
printf 'online-mode=false\nspawn-protection=0\nserver-port=%s\nmotd=TreeCutter CI\n' "${SERVER_PORT:-25565}" >server.properties
: >"$log_file"

rm -f console
mkfifo console
java -Xmx1G -jar server.jar nogui <console >"$log_file" 2>&1 &
server_pid=$!
exec 3>console

cleanup() {
  exec 3>&- 2>/dev/null || true
  if kill -0 "$server_pid" 2>/dev/null; then
    kill -TERM "$server_pid" 2>/dev/null || true
    for _ in {1..10}; do
      kill -0 "$server_pid" 2>/dev/null || break
      sleep 1
    done
    kill -KILL "$server_pid" 2>/dev/null || true
  fi
  wait "$server_pid" 2>/dev/null || true
  rm -f console
}
trap cleanup EXIT

wait_for_log() {
  local pattern="$1" timeout_seconds="$2" label="$3" after_line="${4:-0}"
  local deadline=$((SECONDS + timeout_seconds))
  while true; do
    if tail -n "+$((after_line + 1))" "$log_file" 2>/dev/null | grep -Fq "$pattern"; then
      return 0
    fi
    if ! kill -0 "$server_pid" 2>/dev/null; then
      echo "Server exited before $label was observed" >&2
      tail -n 40 "$log_file" >&2 || true
      return 1
    fi
    if ((SECONDS >= deadline)); then
      echo "Timed out after ${timeout_seconds}s waiting for $label" >&2
      return 1
    fi
    sleep 1
  done
}

wait_for_log "Done (" 300 "server startup"
echo "Server started; querying plugin list"
plugin_query_line="$(wc -l <"$log_file")"
printf 'plugins\n' >&3
wait_for_log "Plugins" 30 "/plugins output" "$plugin_query_line"
echo "Plugin list captured; stopping server"
printf 'stop\n' >&3

shutdown_deadline=$((SECONDS + 60))
while kill -0 "$server_pid" 2>/dev/null && ((SECONDS < shutdown_deadline)); do
  sleep 1
done
if kill -0 "$server_pid" 2>/dev/null; then
  echo "Timed out after 60s waiting for clean server shutdown" >&2
  exit 1
fi
wait "$server_pid" || true

trap - EXIT
exec 3>&-
rm -f console
echo "Server stopped"
