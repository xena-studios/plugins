#!/usr/bin/env bash
# xLimbo's network test, behind Velocity (scripts/boot-proxy.sh --two-backends): the proxy with
# xLimbo's companion, lobby (a plain Paper server, the network's main one) and game (the limbo:
# Paper with xLimbo, main-server lobby). A real client joins lobby; lobby stops, and the companion
# sends the client to game instead of off the network; lobby starts again, the companion sees it
# answer and tells game, and game's queue sends the client back to lobby
# (scripts/budgets/bots/client.js, xlimbo-network); network-checks.txt has the steps. After
# ./gradlew :xlimbo:bukkit:assemble :xlimbo:velocity:assemble.
#
#   xlimbo/velocity/network.sh --java <JDK home> --backend paper|<server.jar> \
#     [--backend-version 1.21.11] --backend-java <JDK home> [more scripts/boot-proxy.sh arguments]
set -euo pipefail

here=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$here/../.." && pwd)
(($#)) || { sed -n '2,11p' "$0" >&2; exit 2; }
jar=$root/xlimbo/velocity/build/r8/xLimbo-Velocity.jar
limbo=$root/xlimbo/bukkit/build/r8/xLimbo.jar
for need in "$jar" "$limbo"; do [[ -f $need ]] || { echo "no $need: assemble it first" >&2; exit 2; }; done

seeds=$(mktemp -d)
trap 'rm -rf "$seeds"' EXIT
mkdir -p "$seeds/game/plugins/xLimbo" "$seeds/proxy/plugins/xlimbo"
# The limbo sends players with no server of their own to lobby; the queue sends everyone at once.
printf 'config-version: 3\nmain-server: lobby\nqueue:\n  per-second: 0\n' >"$seeds/game/plugins/xLimbo/config.yml"
# The proxy's limbo is game, asked about every second.
printf 'config-version: 1\nlimbo-server: game\ncheck-every: 1\n' >"$seeds/proxy/plugins/xlimbo/config.yml"

"$root/scripts/boot-proxy.sh" --proxy velocity --two-backends --game-seed "$seeds/game" --proxy-seed "$seeds/proxy" \
  --game-plugin "$limbo" --jvm -Dxena.debug.paste=false --checks "$here/network-checks.txt" "$@" "$jar"
