#!/usr/bin/env bash
#
# Builds and starts Armature: the backend (http://localhost:8080) and the React host (http://localhost:4200).
#
#   ./start.sh
#
# Ctrl+C stops both. Logs are in .cache/logs/. Works with the bash 3.2 that macOS ships.

set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
backend="$root/backend"
packages="$root/web/packages"
react="$root/web/hosts/react"
logs="$root/.cache/logs"

# Both ports are fixed: the backend accepts sign in only from the addresses it has registered.
backend_port=8080
react_port=4200

say()  { printf '\n==> %s\n' "$*"; }
fail() { printf '\nError: %s\n' "$*" >&2; exit 1; }

# --- Checks -----------------------------------------------------------------------------------------------------

java_major() { "$1/bin/java" -version 2>&1 | sed -n 's/.*version "\([0-9]*\).*/\1/p' | head -1; }

# The backend targets Java 25. Use JAVA_HOME if it fits, then what macOS knows of, then the JDKs an IDE downloaded.
find_java() {
  local home major
  for home in "${JAVA_HOME:-}" \
              "$(/usr/libexec/java_home -v 25 2>/dev/null || true)" \
              "$HOME"/.jdks/*/Contents/Home "$HOME"/.jdks/*/*/Contents/Home "$HOME"/.jdks/*; do
    [[ -n "$home" && -x "$home/bin/java" ]] || continue
    major="$(java_major "$home")"
    if [[ -n "$major" && "$major" -ge 25 ]]; then
      echo "$home"
      return
    fi
  done
}

JAVA_HOME="$(find_java)"
[[ -n "$JAVA_HOME" ]] || fail "no JDK 25 or later found. Install one, or set JAVA_HOME to it."
export JAVA_HOME

for tool in node npm curl lsof; do
  command -v "$tool" >/dev/null || fail "$tool is not installed, or not on the PATH."
done

for port in "$backend_port" "$react_port"; do
  if lsof -nP -iTCP:"$port" -sTCP:LISTEN >/dev/null 2>&1; then
    fail "port $port is already in use. See by what: lsof -nP -iTCP:$port -sTCP:LISTEN"
  fi
done

# --- Build ------------------------------------------------------------------------------------------------------

# Installs a folder's dependencies when they are missing or older than its lock file.
install_if_needed() {
  if [[ "$1/package-lock.json" -nt "$1/node_modules/.package-lock.json" ]]; then
    (cd "$1" && npm ci --no-fund --no-audit)
  fi
}

# The host installs a packed copy of each shared package, not a link, so a rebuilt package has to be installed again.
is_current() {
  diff -rq -x '*.test.*' -x '*.test-support.*' "$packages/$1/dist" "$react/node_modules/@armature/$1/dist" >/dev/null 2>&1
}

for package in core elements; do
  say "Building @armature/$package"
  install_if_needed "$packages/$package"
  (cd "$packages/$package" && npm run --silent build)
done

say "Preparing the React host"
vite_args=(--port "$react_port" --strictPort)
if is_current core && is_current elements; then
  install_if_needed "$react"
else
  (cd "$react" && npm ci --no-fund --no-audit)
  vite_args+=(--force) # Vite keeps a copy of the packages too.
fi

say "Building the backend (without its tests)"
(cd "$backend" && ./mvnw -q -Dmaven.test.skip=true package)
jar="$(ls -t "$backend"/target/armature-ms-*.jar | head -1)"

# --- Start ------------------------------------------------------------------------------------------------------

# With no Ollama to download a model from, the backend would stop at startup. Everything but the assistant works
# without it.
if [[ "${AGENT_CHAT_MODEL:-ollama}" == ollama && -z "${SPRING_AI_OLLAMA_INIT_PULL_MODEL_STRATEGY:-}" ]] \
  && ! curl -s -o /dev/null -m 3 "${SPRING_AI_OLLAMA_BASE_URL:-http://localhost:11434}/api/tags"; then
  say "Ollama is not running: starting without the assistant"
  export SPRING_AI_OLLAMA_INIT_PULL_MODEL_STRATEGY=never
fi

mkdir -p "$logs"
backend_pid=""
react_pid=""

stop() {
  trap - EXIT INT TERM HUP
  say "Stopping"
  local pid
  for pid in $backend_pid $react_pid; do
    kill -TERM -- "-$pid" 2>/dev/null || true # The whole process group, so npm's children stop too.
  done
  wait 2>/dev/null || true
}
trap stop EXIT
trap 'exit 130' INT
trap 'exit 143' TERM HUP

# Waits until an address answers; shows the end of the log if its process stops first.
wait_for() {
  local name="$1" pid="$2" url="$3" log="$4"
  until curl -s -o /dev/null -m 2 "$url"; do
    if ! kill -0 "$pid" 2>/dev/null; then
      tail -30 "$log" >&2
      fail "the $name stopped while starting. Full log: $log"
    fi
    sleep 1
  done
}

set -m # Each background job gets a process group of its own.

say "Starting the backend"
(cd "$backend" && exec "$JAVA_HOME/bin/java" -jar "$jar") >"$logs/backend.log" 2>&1 </dev/null &
backend_pid=$!
wait_for backend "$backend_pid" "http://localhost:$backend_port/actuator/health" "$logs/backend.log"

say "Starting the React host"
(cd "$react" && ARMATURE_BACKEND_URL="http://localhost:$backend_port" exec npm run dev -- "${vite_args[@]}") \
  >"$logs/react.log" 2>&1 </dev/null &
react_pid=$!
wait_for "React host" "$react_pid" "http://localhost:$react_port" "$logs/react.log"

cat <<TEXT

Armature is running.

  React host   http://localhost:$react_port
  Backend      http://localhost:$backend_port   (API: /swagger-ui.html)
  Sign in      alice@example.com, password ${ARMATURE_DEMO_PASSWORD:-armature-demo}
  Logs         $logs

Press Ctrl+C to stop both.
TEXT

while kill -0 "$backend_pid" 2>/dev/null && kill -0 "$react_pid" 2>/dev/null; do
  sleep 2
done
kill -0 "$backend_pid" 2>/dev/null || fail "the backend stopped. See $logs/backend.log"
fail "the React host stopped. See $logs/react.log"
