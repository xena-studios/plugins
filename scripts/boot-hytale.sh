#!/usr/bin/env bash
# Boots a real Hytale server with the given plugin jars, runs console commands, stops it, and
# fails if the log has a SEVERE line or a warning from our plugins, a command's expected output
# never appeared, or the server didn't start and stop cleanly. The Hytale side of
# scripts/boot-sponge.sh (decisions/2026-11-28-platform-hytale.md).
#
#   scripts/boot-hytale.sh [--version 0.7.7] [--java <JDK home>] [--checks file]... \
#     [--run "console command"]... [--expect "log text"]... [--logged "log text"]... \
#     [--seed folder]... plugin.jar...
#
# --version is the server's, as Hypixel publishes it on maven.hytale.com: a release (0.7.7), a
# pre-release (0.8.0-pre.7), or `pre-release` for the newest one there (the nightly cell, which
# sees an API change coming); gradle/libs.versions.toml's hytale-server when left out. The jar
# comes from Hypixel's repository, checked against the SHA-1 published beside it, and is kept in
# .cache/hytale/ on this machine only: it's proprietary, so it's never committed, uploaded as an
# artifact or put in the Boot workflow's caches. It runs on Java 25: --java, or `java` on the PATH.
#
# **No account, and none of Hytale's assets.** The game's assets (Assets.zip) come only through
# Hytale's downloader, which needs an account; the server starts without them on the smallest
# asset pack it accepts, scripts/hytale-assets/, which we wrote: a manifest, the few default
# assets its modules ask for by name (an environment, a weather, models, damage causes, stats,
# sounds, a particle), each with the fields its validation needs and nothing else, a silent
# sound and a transparent pixel. The world is empty (the Void generator), so nothing needs the
# assets a generator would. The server runs offline (`--auth-mode offline`, no tokens) with
# telemetry and remote config off, and binds 127.0.0.1 only. No client can join it: there's no
# headless Hytale client, and a real one needs an account.
#
# Steps work as in boot-sponge.sh: each --expect waits for text logged after the --run before it,
# --logged for text logged at any point; a checks file holds "run: ", "expect: " and "logged: "
# lines. --seed copies a folder's contents into the server's folder before it starts, such as
# mods/XenaStudios_xUtilities/config.yml.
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
((${#jars[@]})) || { echo "no plugin jars given" >&2; exit 2; }

root=$(cd "$(dirname "$0")/.." && pwd)
if [[ -z $version ]]; then
  version=$(sed -nE 's/^hytale-server = "([^"]+)"/\1/p' "$root/gradle/libs.versions.toml")
  [[ -n $version ]] || { echo "gradle/libs.versions.toml has no hytale-server line" >&2; exit 2; }
fi
if [[ $version == pre-release ]]; then
  version=$(curl -fsSL --retry 5 --retry-all-errors --retry-delay 3 https://maven.hytale.com/pre-release/com/hypixel/hytale/Server/maven-metadata.xml | sed -nE 's#.*<latest>([^<]+)</latest>.*#\1#p')
  [[ -n $version ]] || { echo "maven.hytale.com names no newest pre-release" >&2; exit 1; }
fi
cache="$root/.cache/hytale"
java=${java_home:+$java_home/bin/}java
base="$root/build/boot/hytale-$version"
mkdir -p "$cache"

# ---- the server ----
channel=release
[[ $version != *-pre* ]] || channel=pre-release
server="$cache/Server-$version.jar"
url="https://maven.hytale.com/$channel/com/hypixel/hytale/Server/$version/Server-$version.jar"
if [[ ! -f $server ]]; then
  echo "Downloading Hytale's server $version"
  curl -fsSL --retry 5 --retry-all-errors --retry-delay 3 -o "$server.part" "$url"
  mv "$server.part" "$server"
fi
sha1=$(curl -fsSL --retry 5 --retry-all-errors --retry-delay 3 "$url.sha1")
echo "$sha1  $server" | shasum -a 1 -c - >/dev/null || { rm -f "$server"; echo "${server##*/} doesn't match its checksum" >&2; exit 1; }

# Our plugins' names, to spot their warnings: Hytale's console shows each plugin's lines as
# "[<Name>|P]", its manifest.json Name.
names=()
for jar in "${jars[@]}"; do
  manifest=$(unzip -p "$jar" manifest.json 2>/dev/null || true)
  [[ -n $manifest ]] || { echo "$(basename "$jar") isn't a Hytale plugin: it has no manifest.json" >&2; exit 2; }
  name=$(grep -oE '"Name"[[:space:]]*:[[:space:]]*"[^"]+"' <<<"$manifest" | head -1 | sed -E 's/.*"([^"]+)"$/\1/')
  [[ -n $name ]] || { echo "$(basename "$jar")'s manifest.json names no plugin" >&2; exit 2; }
  names+=("$name")
done
ours=$(IFS='|'; echo "${names[*]}")

fail() {
  echo "FAIL: $*" >&2
  echo "---- last lines of $log ----" >&2
  tail -60 "$log" >&2 || true
  kill "$pid" 2>/dev/null || true
  exit 1
}

# Waits up to $2 seconds for the fixed string $1 to appear in the log after line $3 (see
# boot-fabric.sh for why the grep reads to the end).
# Lines are compared without their colours: a reply's highlighted word is coloured mid-line.
wait_for() {
  for ((i = 0; i < $2 * 2; i++)); do
    tail -n "+$((${3:-0} + 1))" "$log" 2>/dev/null | sed $'s/\x1b\\[[0-9;]*m//g' | grep -F -- "$1" >/dev/null && return 0
    kill -0 "$pid" 2>/dev/null || fail "server exited while waiting for \"$1\""
    sleep 0.5
  done
  fail "\"$1\" didn't appear within $2s"
}

log="$base/console.log"
rm -rf "$base"
mkdir -p "$base/mods" "$base/universe/worlds/default"
cp -R "$root/scripts/hytale-assets" "$base/assets"
cp "${jars[@]}" "$base/mods/"
# Telemetry and Hypixel's remote config off: a test server reports nothing.
cat >"$base/config.json" <<'JSON'
{
  "Modules": {
    "Telemetry": { "Enabled": false },
    "LiveConfig": { "Enabled": false }
  }
}
JSON
# An empty world: the Void generator needs only an environment, which the asset pack has.
cat >"$base/universe/worlds/default/config.json" <<'JSON'
{
  "WorldGen": { "Type": "Void" },
  "IsSpawningNPC": false
}
JSON
# bStats off: bstats-hytale reads bstats.txt in the server's folder. The plugins start it under
# their real service ids (xSample under a made-up one, -Dxsample.bstats), and a boot sends nothing.
printf 'enabled=false\nserver-uuid=00000000-0000-0000-0000-000000000000\nlog-errors=false\nlog-sent-data=false\nlog-response-status-text=false\n' >"$base/bstats.txt"
for seed in "${seeds[@]+"${seeds[@]}"}"; do cp -R "$seed/." "$base/"; done
# A port under Linux's ephemeral range, as in boot-test.sh (UDP: Hytale's QUIC).
port=$((20000 + RANDOM % 12000))

mkfifo "$base/stdin"
# Debug reports stay in the server's folder: a boot test never uploads one.
(cd "$base" && exec "$java" -Xms512M -Xmx1G -Dxena.debug.paste=false -Dxsample.bstats=1 -jar "$server" \
  --auth-mode offline --disable-sentry --assets assets --bind "127.0.0.1:$port" <stdin >"$log" 2>&1) &
pid=$!
exec 3>"$base/stdin"

wait_for "Hytale Server Booted!" 180
echo "Started Hytale $version with ${names[*]}"
since=0
for step in "${steps[@]+"${steps[@]}"}"; do
  case "$step" in
    "run: "*)
      since=$(wc -l <"$log")
      echo "${step#run: }" >&3 ;;
    "expect: "*) wait_for "${step#expect: }" 60 "$since" ;;
    "logged: "*) wait_for "${step#logged: }" 60 0 ;;
    *) fail "a step must start with \"run: \", \"expect: \" or \"logged: \": $step" ;;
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
grep -qF "Shutdown completed!" "$log" || fail "the server never said it had shut down"

# ---- judge the log ----
# "[2026/11/28 12:00:00   WARN] [xSample|P] ...", Hytale's layout; colours taken out first.
clean=$(sed $'s/\x1b\\[[0-9;]*m//g' "$log")
level='^\[[0-9/]+ [0-9:]+ +'
errors=$(grep -E "${level}SEVERE\]" <<<"$clean" || true)
[[ -z $errors ]] || fail "the log has errors:"$'\n'"$errors"
warnings=$(grep -E "${level}WARN\] +\[($ours)\|P\]" <<<"$clean" || true)
[[ -z $warnings ]] || fail "our plugins logged warnings:"$'\n'"$warnings"
grep -E "${level}INFO\] +\[($ours)\|P\]" <<<"$clean" || true
echo "PASS: Hytale $version"
