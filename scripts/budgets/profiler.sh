# shellcheck shell=bash
# async-profiler, pinned by SHA-256, downloaded once into .cache/async-profiler/: sourced by
# check.sh and fabric-startup.sh, which set $cache and a broken() that fails the measurement.
# Sets $asprof (the command) and $ap_lib (the agent, for -agentpath).
# shellcheck disable=SC2154 # $cache is the caller's.
ap_version=4.6
case "$(uname -s)-$(uname -m)" in
  Linux-x86_64) ap_file=async-profiler-$ap_version-linux-x64.tar.gz
    ap_sha=1e79ed54d8952889a2e74f993d22ee925e3322460d4f37a2ed95bfb88585da36 ;;
  Linux-aarch64 | Linux-arm64) ap_file=async-profiler-$ap_version-linux-arm64.tar.gz
    ap_sha=e9e26d2aae0d2935a0a676342c2e4612076ef15f04788c82f965d408a6659fbb ;;
  Darwin-*) ap_file=async-profiler-$ap_version-macos.zip
    ap_sha=646540c3c852d7fa7e43bbc4f090a193b7bfaf62d0954b42e98eae09edf36113 ;;
  *) echo "no async-profiler for $(uname -s) $(uname -m)" >&2; exit 2 ;;
esac
ap_dir="$cache/async-profiler/${ap_file%.tar.gz}"
ap_dir=${ap_dir%.zip}
asprof="$ap_dir/bin/asprof"
if [[ ! -x $asprof ]]; then
  mkdir -p "$cache/async-profiler"
  archive="$cache/async-profiler/$ap_file"
  echo "Downloading $ap_file"
  curl -fsSL --retry 5 --retry-all-errors --retry-delay 3 -o "$archive" "https://github.com/async-profiler/async-profiler/releases/download/v$ap_version/$ap_file" ||
    broken "couldn't download $ap_file"
  echo "$ap_sha  $archive" | shasum -a 256 -c - >/dev/null || { rm -f "$archive"; broken "$ap_file doesn't match its pinned SHA-256"; }
  case $ap_file in
    *.zip) (cd "$cache/async-profiler" && unzip -qo "$ap_file") ;;
    *) tar -xzf "$archive" -C "$cache/async-profiler" ;;
  esac
  rm -f "$archive"
  [[ -x $asprof ]] || broken "$ap_file has no bin/asprof"
fi
ap_lib="$ap_dir/lib/libasyncProfiler.so"
[[ -f $ap_lib ]] || ap_lib="$ap_dir/lib/libasyncProfiler.dylib"
