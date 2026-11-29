#!/usr/bin/env bash
# Starts the Minestom test server (core/platform-minestom/server) with the given Xena libraries,
# runs console commands, stops it, and fails if the log has an error or a warning from our
# plugins, a command's expected output never appeared, or the server didn't start and stop
# cleanly. The Minestom side of scripts/boot-sponge.sh and scripts/boot-fabric.sh.
#
#   scripts/boot-minestom.sh --version 1.21.11 [--java <JDK home>] [--checks file]... \
#     [--run "console command"]... [--expect "log text"]... [--logged "log text"]... \
#     [--client "client.js arguments"]... [--seed folder]... library.jar...
#
# --version is the Minecraft of the Minestom build to run, 1.21.11 (the floor) or 26.2 (the
# newest; gradle/libs.versions.toml's minestom and minestom-newest): the test server and that
# build's class path come from `./gradlew :core:platform-minestom:server:installServers`, in its
# build/servers/<version>/lib/. Minestom needs Java 25: --java, or `java` on the PATH.
#
# Minestom has no plugin loader: the jars go on the program's class path beside Minestom, the
# Kotlin stdlib and the YAML parser (what each library's POM names), and the test server starts
# each one by its entry class (META-INF/xena/minestom-entry.txt), as a server's own program would.
#
# Steps work as in boot-sponge.sh: each --expect waits for text logged after the --run (or
# client:) before it, --logged for text logged at any point; a checks file holds "run: ",
# "expect: ", "logged: " and "client: " lines. --seed copies a folder's contents into the
# server's folder before it starts, such as config/<plugin>/config.yml (the same path as on Fabric
# and Sponge, so their seeds serve here too).
#
# "client: [args]" (or --client) joins real clients: Node.js runs scripts/budgets/bots/client.js
# (mineflayer, from .cache/budget-bots/) with the server's port, these arguments and --minestom,
# and the step fails unless it ends with CLIENT PASS. --seed scripts/boot-seeds/client makes the
# client, Joiner, an operator: the test server gives the names in a vanilla ops.json permission
# level 4. The server is offline-mode. Mineflayer joins up to 1.21.11 here, so a client step
# can't join 26.2: run client steps on 1.21.11.
set -euo pipefail

version=""
java_home=""
steps=()
seeds=()
jars=()
while (($#)); do
  case "$1" in
    --version) version=$2; shift 2 ;;
    --java) java_home=$2; shift 2 ;;
    --run) steps+=("run: $2"); shift 2 ;;
    --expect) steps+=("expect: $2"); shift 2 ;;
    --logged) steps+=("logged: $2"); shift 2 ;;
    --client) steps+=("client: $2"); shift 2 ;;
    --seed) seeds+=("$(cd "$2" && pwd)"); shift 2 ;;
    --checks)
      while IFS= read -r line || [[ -n $line ]]; do
        [[ -z ${line//[[:space:]]/} || $line == \#* ]] || steps+=("$line")
      done <"$2"
      shift 2 ;;
    -*) echo "unknown option $1" >&2; exit 2 ;;
    *) jars+=("$(cd "$(dirname "$1")" && pwd)/$(basename "$1")"); shift ;;
  esac
done
[[ -n $version ]] || { echo "--version is needed: the Minecraft of the Minestom build, such as 1.21.11" >&2; exit 2; }
((${#jars[@]})) || { echo "no library jars given" >&2; exit 2; }

root=$(cd "$(dirname "$0")/.." && pwd)
java=${java_home:+$java_home/bin/}java
base="$root/build/boot/minestom-$version"
lib="$root/core/platform-minestom/server/build/servers/$version/lib"
[[ -f $lib/server.jar ]] || { echo "$lib has no test server: run ./gradlew :core:platform-minestom:server:installServers" >&2; exit 2; }

# Our plugins' ids, to spot their warnings: each logs through a logger named after its id, which is
# its entry class's package after co.xenastudios (co.xenastudios.xsample.minestom.XSampleMinestom).
ids=()
for jar in "${jars[@]}"; do
  entry=$(unzip -p "$jar" META-INF/xena/minestom-entry.txt 2>/dev/null || true)
  [[ -n $entry ]] || { echo "$(basename "$jar") isn't a Xena Minestom library: it has no META-INF/xena/minestom-entry.txt" >&2; exit 2; }
  id=$(sed -E 's/^co\.xenastudios\.([a-z0-9]+)\..*/\1/' <<<"$entry")
  ids+=("$id")
done
ours=$(IFS='|'; echo "${ids[*]}")

fail() {
  echo "FAIL: $*" >&2
  echo "---- last lines of $log ----" >&2
  tail -60 "$log" >&2 || true
  kill "$pid" 2>/dev/null || true
  exit 1
}

# The bots' packages, installed once, as boot-sponge.sh installs them.
bots="$root/.cache/budget-bots"
bots_ready() {
  local here="$root/scripts/budgets/bots"
  command -v node >/dev/null || fail "a client: step needs Node.js"
  mkdir -p "$bots"
  cp "$here/package.json" "$here/package-lock.json" "$bots/"
  if ! cmp -s "$here/package-lock.json" "$bots/node_modules/.package-lock.json.installed" 2>/dev/null; then
    (cd "$bots" && npm ci --no-audit --no-fund --loglevel=error) || fail "npm ci for the client failed"
    cp "$here/package-lock.json" "$bots/node_modules/.package-lock.json.installed"
  fi
  cp "$here/client.js" "$bots/"
}

# Joins the client with the arguments $1, and fails unless it passes.
client() {
  local out="$base/client.log" args="$1 --minestom"
  [[ $version == 1.* ]] || fail "mineflayer can't join Minecraft $version: run client steps on 1.21.11"
  bots_ready
  # Word splitting is the point: $args is the step's arguments.
  # shellcheck disable=SC2086
  if ! node "$bots/client.js" "$port" $args >"$out" 2>&1; then
    cat "$out" >&2
    fail "the client didn't pass"
  fi
  cat "$out"
}

# Waits up to $2 seconds for the fixed string $1 to appear in the log after line $3 (see
# boot-fabric.sh for why the grep reads to the end).
wait_for() {
  for ((i = 0; i < $2 * 2; i++)); do
    tail -n "+$((${3:-0} + 1))" "$log" 2>/dev/null | grep -F -- "$1" >/dev/null && return 0
    kill -0 "$pid" 2>/dev/null || fail "server exited while waiting for \"$1\""
    sleep 0.5
  done
  fail "\"$1\" didn't appear within $2s"
}

log="$base/console.log"
rm -rf "$base"
mkdir -p "$base/plugins"
cp "${jars[@]}" "$base/plugins/"
for seed in "${seeds[@]+"${seeds[@]}"}"; do cp -R "$seed/." "$base/"; done
# A port under Linux's ephemeral range, as in boot-test.sh.
port=$((20000 + RANDOM % 12000))

mkfifo "$base/stdin"
# Debug reports stay in the server's folder: a boot test never uploads one.
(cd "$base" && exec "$java" -Xms256M -Xmx1G -Dxena.debug.paste=false \
  -cp "$lib/*:$base/plugins/*" co.xenastudios.core.minestom.server.TestServer "$port" <stdin >"$log" 2>&1) &
pid=$!
exec 3>"$base/stdin"

wait_for "Done: Minestom" 120
echo "Started Minestom $version with ${ids[*]}"
since=0
for step in "${steps[@]+"${steps[@]}"}"; do
  case "$step" in
    "run: "*)
      since=$(wc -l <"$log")
      echo "${step#run: }" >&3 ;;
    "expect: "*) wait_for "${step#expect: }" 60 "$since" ;;
    "logged: "*) wait_for "${step#logged: }" 60 0 ;;
    "client:"*)
      since=$(wc -l <"$log")
      client "${step#client:}" ;;
    *) fail "a step must start with \"run: \", \"expect: \", \"logged: \" or \"client:\": $step" ;;
  esac
done

echo "stop" >&3
for ((i = 0; i < 120; i++)); do
  kill -0 "$pid" 2>/dev/null || break
  sleep 0.5
done
kill -0 "$pid" 2>/dev/null && fail "server didn't stop within 60s"
wait "$pid" || fail "server exited with status $?"
exec 3>&-
grep -qF "Stopped" "$log" || fail "the server never said it stopped"

# ---- judge the log ----
# "12:00:00 [Ms-Tick-0] [WARN] xsample - ...", the test server's layout (its simplelogger.properties).
clean=$(sed $'s/\x1b\\[[0-9;]*m//g' "$log")
errors=$(grep -E '^[0-9:]+ \[[^]]*\] \[ERROR\]|^Exception in thread' <<<"$clean" || true)
[[ -z $errors ]] || fail "the log has errors:"$'\n'"$errors"
warnings=$(grep -E "^[0-9:]+ \[[^]]*\] \[WARN\] ($ours) - " <<<"$clean" || true)
[[ -z $warnings ]] || fail "our plugins logged warnings:"$'\n'"$warnings"
grep -E "^[0-9:]+ \[[^]]*\] \[INFO\] ($ours) - " <<<"$clean" || true
echo "PASS: Minestom $version"
