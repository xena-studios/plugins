#!/usr/bin/env bash
# Finds Minecraft versions Paper has released as stable since the newest one in
# xena.gameVersions, and moves the repo onto them: appends them to
# xena.gameVersions, and points the boot tests and the release's version ranges at the
# newest (xena.ciNewestMinecraft, which .github/workflows/boot.yml and xena.release read).
# Everything is in gradle.properties: the workflow's token can't push changes to workflow
# files. Prints the new versions, or nothing if there are none. Needs curl and jq.
set -euo pipefail
cd "$(dirname "$0")/.."

props=gradle.properties
fill=https://fill.papermc.io/v3/projects/paper

listed=$(sed -n 's/^xena\.gameVersions=//p' "$props")
newest=${listed##*,}

# Releases only (no -pre, -rc), newer than what's listed, oldest first.
candidates=$({ echo "$newest"; curl -fsS --retry 5 --retry-all-errors --retry-delay 3 "$fill" | jq -r '.versions[][]' | grep -E '^[0-9]+(\.[0-9]+)+$'; } |
  sort -uV | sed "1,/^${newest//./\\.}\$/d")

# A version counts once Paper has a stable build of it.
added=()
for v in $candidates; do
  channel=$(curl -fsS --retry 5 --retry-all-errors --retry-delay 3 "$fill/versions/$v/builds/latest" | jq -r '.channel')
  [[ $channel == STABLE ]] && added+=("$v")
done
((${#added[@]})) || exit 0
top=${added[${#added[@]}-1]}

sed -i.bak "s/^xena\.gameVersions=.*/&,$(IFS=,; echo "${added[*]}")/" "$props"
sed -i.bak "s/^xena\.ciNewestMinecraft=.*/xena.ciNewestMinecraft=$top/" "$props"
rm -f "$props.bak"

printf '%s\n' "${added[@]}"
