#!/usr/bin/env bash
# Measures Xena Fabric mods against the startup budgets (gradle/perf-budgets.txt's
# fabric-startup-first-ms and fabric-startup-ms) on a real Fabric server, and fails when one is
# over: each mod's time on the startup threads, median of the timed boots.
#
#   scripts/budgets/fabric-startup.sh [--version <the newest line>] [--boots 3] [--java <JDK home>]
#     [--out <folder>] [--report-only <budget>,...] mod.jar...
#
# What it counts: a Fabric mod has no shim to time it (Bukkit's Startup times line), and its
# start is spread over its main entrypoint (onInitialize, on the main thread, before there's a
# server) and the work it queues for the server thread as the server starts. So every boot runs
# with async-profiler's CPU samples (200 us of CPU a sample, as scripts/budgets/check.sh's idle
# profile) from the JVM's start to 2 s after the server is up ("Done ("), and a mod's startup is
# the CPU time sampled on the main thread and the server thread in stacks through its packages
# (fabric_startup.py). Class loading and the stdlib's first classes count, as on Paper; a mod's
# async tasks don't, nor does waiting (startup threads seldom wait in a mod's code).
#
# The first boot creates the world, writes the configs and downloads the libraries, and isn't
# timed; the next --boots are. Fabric's launcher, Minecraft, Fabric API and Fabric Language Kotlin
# are cached in .cache/fabric/ (as scripts/boot-fabric.sh caches them), async-profiler in
# .cache/async-profiler/ (scripts/budgets/profiler.sh). The report is <out>/report.md (and the job
# summary on GitHub Actions), the numbers <out>/results.json; <out> is build/budgets-fabric/
# unless given. --report-only names budgets reported when over, as a warning, without failing.
#
# Exit codes: 0 every budget met; 1 over a budget; 2 a usage error; 3 the measurement itself
# failed (a download, the server not starting), which says nothing about the mods.
#
# On Linux, async-profiler needs perf events: run `sudo sysctl kernel.perf_event_paranoid=1`
# first (CI too).
set -euo pipefail

version=""
boots=3
java_home=""
out=""
report_only=""
jars=()
while (($#)); do
  case "$1" in
    --version) version=$2; shift 2 ;;
    --boots) boots=$2; shift 2 ;;
    --java) java_home=$2; shift 2 ;;
    --out) out=$2; shift 2 ;;
    --report-only) report_only=$2; shift 2 ;;
    -h | --help) sed -n '2,29p' "$0"; exit 0 ;;
    -*) echo "unknown option $1" >&2; exit 2 ;;
    *) [[ -f $1 ]] || { echo "no mod jar at $1" >&2; exit 2; }
       jars+=("$(cd "$(dirname "$1")" && pwd)/$(basename "$1")"); shift ;;
  esac
done
((${#jars[@]})) || { sed -n '2,29p' "$0" >&2; exit 2; }
((boots >= 1)) || { echo "--boots is at least 1" >&2; exit 2; }

here=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$here/../.." && pwd)
# The newest line platform-fabric builds, the last of its Stonecutter versions.
version=${version:-$(sed -n 's/^ *versions(\(.*\))/\1/p' "$root/core/platform-fabric/settings.gradle.kts" | tr -d '",' | awk '{print $NF}')}
out=${out:-$root/build/budgets-fabric}
mkdir -p "$out"
out=$(cd "$out" && pwd)
cache="$root/.cache"
java=${java_home:+$java_home/bin/}java
command -v "$java" >/dev/null || { echo "no java: pass --java" >&2; exit 2; }

broken() {
  echo "MEASUREMENT FAILED: $*" >&2
  if [[ -n ${log:-} && -f ${log:-} ]]; then
    echo "---- last lines of $log ----" >&2
    tail -40 "$log" >&2 || true
  fi
  exit 3
}

# shellcheck source=profiler.sh
source "$here/profiler.sh"

# ---- what platform-fabric builds against for this version, as scripts/boot-fabric.sh reads it ----
properties="$root/core/platform-fabric/stonecutter.properties.toml"
grep -qF "[\"$version\"]" "$properties" || { echo "platform-fabric doesn't build for $version" >&2; exit 2; }
property() {
  awk -v section="[\"$version\"]" -v key="$1" '
    /^\[/ { block = $0; next }
    $1 == key && (block == "" || block == section) { value = $3; gsub(/"/, "", value) }
    END { print value }' "$properties"
}
fabric_api=$(property deps.fabric_api)
flk=$(property deps.flk)
fabric_loader=$(property deps.fabric_loader)

fetch_checked() {
  local url=$1 file=$2 sha1
  if [[ ! -f $file ]]; then
    echo "Downloading ${file##*/}"
    curl -fsSL --retry 5 --retry-all-errors --retry-delay 3 -o "$file.part" "$url" || broken "couldn't download $url"
    mv "$file.part" "$file"
  fi
  sha1=$(curl -fsSL --retry 5 --retry-all-errors --retry-delay 3 "$url.sha1") || broken "couldn't download $url.sha1"
  echo "$sha1  $file" | shasum -a 1 -c - >/dev/null || { rm -f "$file"; broken "${file##*/} doesn't match its checksum"; }
}

mkdir -p "$cache/fabric"
maven=https://maven.fabricmc.net/net/fabricmc
mods=("$cache/fabric/fabric-api-$fabric_api.jar" "$cache/fabric/fabric-language-kotlin-$flk.jar")
fetch_checked "$maven/fabric-api/fabric-api/${fabric_api//+/%2B}/fabric-api-${fabric_api//+/%2B}.jar" "${mods[0]}"
fetch_checked "$maven/fabric-language-kotlin/${flk//+/%2B}/fabric-language-kotlin-${flk//+/%2B}.jar" "${mods[1]}"
server_dir="$cache/fabric/fabric-$version"
mkdir -p "$server_dir"
launcher="$server_dir/fabric-server-$fabric_loader-1.1.2.jar"
[[ -f $launcher ]] || curl -fsSL --retry 5 --retry-all-errors --retry-delay 3 -o "$launcher" "https://meta.fabricmc.net/v2/versions/loader/$version/$fabric_loader/1.1.2/server/jar" ||
  broken "couldn't download Fabric's server launcher"

for jar in "${jars[@]}"; do
  unzip -p "$jar" fabric.mod.json >/dev/null 2>&1 || { echo "$(basename "$jar") isn't a Fabric mod: it has no fabric.mod.json" >&2; exit 2; }
done

pid=""
trap '[[ -n $pid ]] && kill -9 "$pid" 2>/dev/null; true' EXIT

# ---- the server: one folder for every boot, so only the first creates the world ----
dir="$out/server"
rm -rf "$dir"
mkdir -p "$dir/mods"
for shared in libraries versions .fabric; do
  mkdir -p "$server_dir/$shared"
  ln -s "$server_dir/$shared" "$dir/$shared"
done
echo "serverJar=$server_dir/server.jar" >"$dir/fabric-server-launcher.properties"
cp "${mods[@]}" "${jars[@]}" "$dir/mods/"
echo "eula=true" >"$dir/eula.txt"
port=$((20000 + RANDOM % 12000))
# check.sh's world: flat, small view, nobody pausing it.
cat >"$dir/server.properties" <<EOF
online-mode=false
server-port=$port
level-type=minecraft\:flat
level-seed=budgets
generate-structures=false
spawn-protection=0
view-distance=6
simulation-distance=6
difficulty=peaceful
pause-when-empty-seconds=-1
EOF

# Boots the server, logging to $1, with async-profiler from the JVM's start when $2 is a file
# to write its samples to; stops it 2 s after it's up.
boot() {
  log=$1
  local samples=${2:-} agent=()
  [[ -z $samples ]] || agent=("-agentpath:$ap_lib=start,event=cpu,interval=200us,threads,collapsed,file=$samples")
  rm -f "$dir/stdin"
  mkfifo "$dir/stdin"
  (cd "$dir" && exec "$java" -Xms1G -Xmx1G -XX:+UnlockDiagnosticVMOptions -XX:+DebugNonSafepoints -Dxena.debug.paste=false \
    ${agent[@]+"${agent[@]}"} -jar "$launcher" nogui <stdin >"$log" 2>&1) &
  pid=$!
  exec 3>"$dir/stdin"
  local i
  for ((i = 0; i < 3000; i++)); do
    grep -qF "Done (" "$log" && break
    kill -0 "$pid" 2>/dev/null || broken "the server exited before it was up"
    sleep 0.1
  done
  grep -qF "Done (" "$log" || broken "the server wasn't up within 300 s"
  sleep 2
  if [[ -n $samples ]]; then
    # Attaching can fail once while the JVM is busy (seen on macOS); the agent keeps sampling meanwhile.
    for ((i = 0; i < 3; i++)); do
      "$asprof" stop -f "$samples" "$pid" >"$samples.log" 2>&1 && break
      sleep 1
    done
    [[ -s $samples ]] || broken "async-profiler failed: $(tail -3 "$samples.log")"
  fi
  echo stop >&3
  for ((i = 0; i < 240; i++)); do
    kill -0 "$pid" 2>/dev/null || break
    sleep 0.25
  done
  if kill -0 "$pid" 2>/dev/null; then
    kill -9 "$pid"
    broken "the server didn't stop within 60 s"
  fi
  wait "$pid" 2>/dev/null || true
  pid=""
  exec 3>&-
}

uptime >"$out/uptime.txt"
echo "== Fabric $version: first boot (world, configs, libraries)"
boot "$out/boot1.log"
for ((b = 2; b < boots + 2; b++)); do
  echo "== timed boot $((b - 1)) of $boots"
  boot "$out/boot$b.log" "$out/startup$b.collapsed"
done
uptime >>"$out/uptime.txt"

python3 "$here/fabric_startup.py" --out "$out" --budgets "$root/gradle/perf-budgets.txt" --boots "$boots" \
  --version "$version" --report-only "$report_only" "${jars[@]}"
