#!/usr/bin/env bash
# Checks scripts/affected.sh: that the files it scopes exist, and what it runs for each kind of
# change. The Plugins workflow runs it before affected.sh; it needs bash 4 or newer, as
# affected.sh does.
#
#   scripts/affected-test.sh [--table]
#
# --table prints what each case runs, as a Markdown table, instead of only checking it.
set -euo pipefail

cd "$(dirname "$0")/.."
table=false
[[ ${1:-} == --table ]] && table=true
failures=0
fail() { echo "FAIL: $*" >&2; failures=$((failures + 1)); }

# affected.sh's list of files that mean less than everything.
mapfile -t only < <(sed -nE 's/^ *\[([^]]+)\]=.*/\1/p' scripts/affected.sh)
((${#only[@]} > 10)) || fail "couldn't read scopedFiles from scripts/affected.sh"
for file in "${only[@]}"; do
  [[ -e $file ]] || fail "affected.sh lists $file, which doesn't exist"
done

# What each kind of change runs. Each case is the changed files, then what affected.sh
# must print, as "key=value" lines; "everything" is what --all prints.
everything=$(scripts/affected.sh --all)
rewriteTasks=$(git ls-files 'core/*/build.gradle.kts' | while read -r f; do
  dir=${f%/build.gradle.kts}
  # Not in a separate build of its own (core/platform-fabric).
  d=$dir; separate=false
  while [[ $d == core/* ]]; do [[ -f $d/settings.gradle.kts ]] && separate=true; d=${d%/*}; done
  [[ $separate == true ]] || echo ":${dir//\//:}:build"
done | sort | tr '\n' ' ' | sed 's/ $//')
# The plugins (<plugin>/common, no build at the top) use the core's modules, so a
# change to those builds them too, after the root's own check; their fabric/ is platform-fabric's,
# their neoforge/ platform-neoforge's.
pluginTasks=$(for f in */common/build.gradle.kts; do
  unit=${f%%/*}
  [[ -f $unit/build.gradle.kts ]] && continue
  for b in "$unit"/*/build.gradle.kts; do
    module=${b%/build.gradle.kts}
    [[ ${module##*/} == fabric || ${module##*/} == neoforge ]] || echo ":${module//\//:}:build"
  done | sort
done | tr '\n' ' ' | sed 's/ $//')
[[ -z $pluginTasks ]] || rewriteTasks=":build $pluginTasks $rewriteTasks"

rows=()
check() {
  local name=$1 files=$2 want=$3 got
  got=$(scripts/affected.sh <<< "$files")
  if [[ $want == everything ]]; then
    [[ $got == "$everything" ]] || fail "$name: wanted everything, got:"$'\n'"$got"
  else
    while IFS= read -r line; do
      [[ -n $line ]] || continue
      grep -qxF -- "$line" <<< "$got" || fail "$name: wanted '$line', got:"$'\n'"$got"
    done <<< "$want"
  fi
  local tasks boot
  tasks=$(sed -n 's/^tasks=//p' <<< "$got")
  boot=$(sed -n 's/^boot=//p' <<< "$got")
  [[ $tasks == "$rewriteTasks" ]] && tasks="the core's modules and the plugins"
  [[ $tasks == build ]] && tasks="everything"
  # shellcheck disable=SC2016 # Markdown's backticks
  rows+=("| $name | \`$(tr '\n' ' ' <<< "$files" | sed 's/ $//; s/ /`, `/g')\` | ${tasks:-nothing} | ${boot:-none} |")
}
nothing=$'tasks=\nboot='
rewrite="tasks=$rewriteTasks"

check "Core only" core/core-common/src/commonMain/kotlin/co/xenastudios/core/common/text/Component.kt \
  "$rewrite"$'\nboot=bukkit fabric neoforge proxy sponge minestom hytale'
check "The core's Bukkit platform" core/platform-bukkit/src/main/kotlin/co/xenastudios/core/bukkit/BukkitText.kt \
  "$rewrite"$'\nboot=bukkit'
check "The core's Fabric platform (its own build)" core/platform-fabric/src/main/kotlin/co/xenastudios/core/fabric/FabricCommands.kt \
  "$rewrite"$'\nboot=fabric'
check "The core's NeoForge platform (its own build)" core/platform-neoforge/src/main/kotlin/co/xenastudios/core/neoforge/NeoForgeCommands.kt \
  "$rewrite"$'\nboot=neoforge'
check "The core's Velocity platform" core/platform-velocity/src/main/kotlin/co/xenastudios/core/velocity/VelocityCommands.kt \
  "$rewrite"$'\nboot=proxy'
check "The core's BungeeCord platform" core/platform-bungee/src/main/kotlin/co/xenastudios/core/bungee/BungeeChannel.kt \
  "$rewrite"$'\nboot=proxy'
check "xSample's Velocity plugin" core/core-testing/sample/velocity/src/main/kotlin/co/xenastudios/xsample/velocity/XSampleVelocity.kt \
  "$rewrite"$'\nboot=proxy'
check "The loader's shims" core/core-loader/src/velocity/java/co/xenastudios/core/loader/velocity/VelocityBootstrap.java \
  "$rewrite"$'\nboot=bukkit proxy'
check "NeoSkript (its own build and workflow)" neoskript/neoskript-runtime/src/main/java/co/xenastudios/neoskript/runtime/Variables.java "$nothing"
check "NeoSkript's workflow" .github/workflows/neoskript.yml "$nothing"
check "Proxy boot script" scripts/boot-proxy.sh $'tasks=\nboot=proxy'
check "The real client" scripts/budgets/bots/client.js $'tasks=\nboot=bukkit fabric neoforge proxy sponge minestom'
check "The real client's operator seed" scripts/boot-seeds/client/ops.json $'tasks=\nboot=bukkit fabric neoforge sponge minestom'
check "Fabric boot script" scripts/boot-fabric.sh $'tasks=\nboot=fabric'
check "NeoForge boot script" scripts/boot-neoforge.sh $'tasks=\nboot=neoforge'
check "Sponge boot script" scripts/boot-sponge.sh $'tasks=\nboot=sponge'
check "The core's Sponge platform" core/platform-sponge/src/main/kotlin/co/xenastudios/core/sponge/SpongeCommands.kt \
  "$rewrite"$'\nboot=sponge'
check "xSample's Sponge plugin" core/core-testing/sample/sponge/boot-checks.txt "$rewrite"$'\nboot=sponge'
check "The core's Sponge convention" build-logic/src/main/kotlin/xena.sponge-plugin.gradle.kts "$rewrite"$'\nboot=sponge'
check "Minestom boot script" scripts/boot-minestom.sh $'tasks=\nboot=minestom'
check "The core's Minestom platform" core/platform-minestom/src/main/kotlin/co/xenastudios/core/minestom/MinestomCommands.kt \
  "$rewrite"$'\nboot=minestom'
check "Minestom's test server" core/platform-minestom/server/src/main/kotlin/co/xenastudios/core/minestom/server/TestServer.kt \
  "$rewrite"$'\nboot=minestom'
check "xSample's Minestom library" core/core-testing/sample/minestom/boot-checks.txt "$rewrite"$'\nboot=minestom'
check "The core's Minestom convention" build-logic/src/main/kotlin/xena.minestom-library.gradle.kts "$rewrite"$'\nboot=minestom'
check "Hytale boot script" scripts/boot-hytale.sh $'tasks=\nboot=hytale'
check "Hytale boots' asset pack" scripts/hytale-assets/Server/Environments/Default.json $'tasks=\nboot=hytale'
check "The core's Hytale platform" core/platform-hytale/src/main/kotlin/co/xenastudios/core/hytale/HytaleCommands.kt \
  "$rewrite"$'\nboot=hytale'
check "xSample's Hytale plugin" core/core-testing/sample/hytale/boot-checks.txt "$rewrite"$'\nboot=hytale'
check "The core's Hytale convention" build-logic/src/main/kotlin/xena.hytale-plugin.gradle.kts "$rewrite"$'\nboot=hytale'
check "NeoForge mods' convention" build-logic/src/main/kotlin/xena.neoforge-mod.gradle.kts "$rewrite"$'\nboot=neoforge'
check "A plugin's Fabric real-client checks" xutilities/fabric/client-checks.txt $'boot=fabric'
check "A plugin's common code" xutilities/common/src/commonMain/kotlin/co/xenastudios/xutilities/Commands.kt \
  $'tasks=:build :xutilities:api:build :xutilities:bukkit:build :xutilities:common:build :xutilities:hytale:build :xutilities:minestom:build :xutilities:sponge:build\nboot=bukkit fabric neoforge sponge minestom hytale'
check "A plugin's Bukkit adapter" xutilities/bukkit/src/main/kotlin/co/xenastudios/xutilities/bukkit/BukkitXServer.kt \
  $'tasks=:build :xutilities:api:build :xutilities:bukkit:build :xutilities:common:build :xutilities:hytale:build :xutilities:minestom:build :xutilities:sponge:build\nboot=bukkit'
check "A plugin's Sponge adapter" xutilities/sponge/src/main/kotlin/co/xenastudios/xutilities/sponge/SpongeXServer.kt \
  $'tasks=:build :xutilities:api:build :xutilities:bukkit:build :xutilities:common:build :xutilities:hytale:build :xutilities:minestom:build :xutilities:sponge:build\nboot=sponge'
check "A plugin's Minestom library" xutilities/minestom/src/main/kotlin/co/xenastudios/xutilities/minestom/MinestomXServer.kt \
  $'tasks=:build :xutilities:api:build :xutilities:bukkit:build :xutilities:common:build :xutilities:hytale:build :xutilities:minestom:build :xutilities:sponge:build\nboot=minestom'
check "A plugin's Hytale adapter" xutilities/hytale/src/main/kotlin/co/xenastudios/xutilities/hytale/HytaleXServer.kt \
  $'tasks=:build :xutilities:api:build :xutilities:bukkit:build :xutilities:common:build :xutilities:hytale:build :xutilities:minestom:build :xutilities:sponge:build\nboot=hytale'
check "A plugin's Fabric mod (platform-fabric's build)" xutilities/fabric/src/main/kotlin/co/xenastudios/xutilities/fabric/XUtilitiesMod.kt \
  $'boot=fabric'
check "A plugin's NeoForge mod (platform-neoforge's build)" xutilities/neoforge/src/main/kotlin/co/xenastudios/xutilities/neoforge/XUtilitiesMod.kt \
  $'boot=neoforge'
check "zChat's common code" zchat/common/src/commonMain/kotlin/co/xenastudios/zchat/ChatModule.kt \
  $'tasks=:build :zchat:api:build :zchat:bukkit:build :zchat:bungee:build :zchat:common:build :zchat:hytale:build :zchat:minestom:build :zchat:sponge:build :zchat:velocity:build\nboot=bukkit fabric neoforge proxy sponge minestom hytale'
check "zChat's Bukkit adapter" zchat/bukkit/src/main/kotlin/co/xenastudios/zchat/bukkit/ZChatBukkit.kt \
  $'tasks=:build :zchat:api:build :zchat:bukkit:build :zchat:bungee:build :zchat:common:build :zchat:hytale:build :zchat:minestom:build :zchat:sponge:build :zchat:velocity:build\nboot=bukkit'
check "zChat's Fabric mod (platform-fabric's build)" zchat/fabric/src/main/kotlin/co/xenastudios/zchat/fabric/ZChatMod.kt \
  $'boot=fabric'
check "zChat's Minestom library" zchat/minestom/src/main/kotlin/co/xenastudios/zchat/minestom/ZChatMinestom.kt \
  $'tasks=:build :zchat:api:build :zchat:bukkit:build :zchat:bungee:build :zchat:common:build :zchat:hytale:build :zchat:minestom:build :zchat:sponge:build :zchat:velocity:build\nboot=minestom'
check "zChat's Velocity relay" zchat/velocity/src/main/kotlin/co/xenastudios/zchat/velocity/ZChatVelocity.kt \
  $'tasks=:build :zchat:api:build :zchat:bukkit:build :zchat:bungee:build :zchat:common:build :zchat:hytale:build :zchat:minestom:build :zchat:sponge:build :zchat:velocity:build\nboot=proxy'
check "zChat's real-client checks" zchat/bukkit/client-checks.txt \
  $'tasks=:build :zchat:api:build :zchat:bukkit:build :zchat:bungee:build :zchat:common:build :zchat:hytale:build :zchat:minestom:build :zchat:sponge:build :zchat:velocity:build\nboot=bukkit'
check "xMoney's common code" xmoney/common/src/commonMain/kotlin/co/xenastudios/xmoney/ledger/Ledger.kt \
  $'tasks=:build :xmoney:api:build :xmoney:bukkit:build :xmoney:common:build :xmoney:hook-consumer:build :xmoney:hytale:build :xmoney:minestom:build :xmoney:sponge:build :xmoney:vault-consumer:build\nboot=bukkit fabric neoforge sponge minestom hytale'
check "xMoney's Bukkit adapter" xmoney/bukkit/src/main/kotlin/co/xenastudios/xmoney/bukkit/vault/LegacyEconomy.kt \
  $'tasks=:build :xmoney:api:build :xmoney:bukkit:build :xmoney:common:build :xmoney:hook-consumer:build :xmoney:hytale:build :xmoney:minestom:build :xmoney:sponge:build :xmoney:vault-consumer:build\nboot=bukkit'
check "xMoney's Fabric mod (platform-fabric's build)" xmoney/fabric/src/main/kotlin/co/xenastudios/xmoney/fabric/CommonEconomyProvider.kt \
  $'boot=fabric'
check "xMoney's Minestom library" xmoney/minestom/src/main/kotlin/co/xenastudios/xmoney/minestom/XMoneyMinestom.kt \
  $'tasks=:build :xmoney:api:build :xmoney:bukkit:build :xmoney:common:build :xmoney:hook-consumer:build :xmoney:hytale:build :xmoney:minestom:build :xmoney:sponge:build :xmoney:vault-consumer:build\nboot=minestom'
check "xMoney's Vault test plugin" xmoney/vault-consumer/src/main/java/co/xenastudios/xmoney/vaultconsumer/VaultConsumer.java \
  $'tasks=:build :xmoney:api:build :xmoney:bukkit:build :xmoney:common:build :xmoney:hook-consumer:build :xmoney:hytale:build :xmoney:minestom:build :xmoney:sponge:build :xmoney:vault-consumer:build\nboot=bukkit fabric neoforge sponge minestom hytale'
check "xTeleport's common code" xteleport/common/src/commonMain/kotlin/co/xenastudios/xteleport/rtp/Search.kt \
  $'tasks=:build :xteleport:api:build :xteleport:bukkit:build :xteleport:common:build :xteleport:hytale:build :xteleport:minestom:build :xteleport:sponge:build\nboot=bukkit fabric neoforge sponge minestom hytale'
check "xTeleport's API" xteleport/api/src/commonMain/kotlin/co/xenastudios/xteleport/api/XTeleportApi.kt \
  $'tasks=:build :xteleport:api:build :xteleport:bukkit:build :xteleport:common:build :xteleport:hytale:build :xteleport:minestom:build :xteleport:sponge:build\nboot=bukkit fabric neoforge sponge minestom hytale'
check "xTeleport's Bukkit adapter" xteleport/bukkit/src/main/kotlin/co/xenastudios/xteleport/bukkit/BukkitTeleportServer.kt \
  $'tasks=:build :xteleport:api:build :xteleport:bukkit:build :xteleport:common:build :xteleport:hytale:build :xteleport:minestom:build :xteleport:sponge:build\nboot=bukkit'
check "xTeleport's real-client checks" xteleport/bukkit/client-checks.txt \
  $'tasks=:build :xteleport:api:build :xteleport:bukkit:build :xteleport:common:build :xteleport:hytale:build :xteleport:minestom:build :xteleport:sponge:build\nboot=bukkit'
check "xTeleport's Fabric mod (platform-fabric's build)" xteleport/fabric/src/main/kotlin/co/xenastudios/xteleport/fabric/FabricTeleportServer.kt \
  $'boot=fabric'
check "xTeleport's Minestom library" xteleport/minestom/src/main/kotlin/co/xenastudios/xteleport/minestom/MinestomTeleportServer.kt \
  $'tasks=:build :xteleport:api:build :xteleport:bukkit:build :xteleport:common:build :xteleport:hytale:build :xteleport:minestom:build :xteleport:sponge:build\nboot=minestom'
check "xBans' common code" xbans/common/src/commonMain/kotlin/co/xenastudios/xbans/Punisher.kt \
  $'tasks=:build :xbans:api:build :xbans:bukkit:build :xbans:bungee:build :xbans:common:build :xbans:hytale:build :xbans:minestom:build :xbans:sponge:build :xbans:velocity:build\nboot=bukkit fabric neoforge proxy sponge minestom hytale'
check "xBans' API" xbans/api/src/commonMain/kotlin/co/xenastudios/xbans/api/XBansApi.kt \
  $'tasks=:build :xbans:api:build :xbans:bukkit:build :xbans:bungee:build :xbans:common:build :xbans:hytale:build :xbans:minestom:build :xbans:sponge:build :xbans:velocity:build\nboot=bukkit fabric neoforge proxy sponge minestom hytale'
check "xBans' Bukkit adapter" xbans/bukkit/src/main/kotlin/co/xenastudios/xbans/bukkit/Guards.kt \
  $'tasks=:build :xbans:api:build :xbans:bukkit:build :xbans:bungee:build :xbans:common:build :xbans:hytale:build :xbans:minestom:build :xbans:sponge:build :xbans:velocity:build\nboot=bukkit'
check "xBans' real-client checks" xbans/bukkit/client-checks.txt \
  $'tasks=:build :xbans:api:build :xbans:bukkit:build :xbans:bungee:build :xbans:common:build :xbans:hytale:build :xbans:minestom:build :xbans:sponge:build :xbans:velocity:build\nboot=bukkit'
check "xBans' Fabric mod (platform-fabric's build)" xbans/fabric/src/main/kotlin/co/xenastudios/xbans/fabric/XBansMod.kt \
  $'tasks=:build :xbans:api:build :xbans:bukkit:build :xbans:bungee:build :xbans:common:build :xbans:hytale:build :xbans:minestom:build :xbans:sponge:build :xbans:velocity:build\nboot=fabric'
check "xBans' Velocity door" xbans/velocity/src/main/kotlin/co/xenastudios/xbans/velocity/XBansVelocity.kt \
  $'tasks=:build :xbans:api:build :xbans:bukkit:build :xbans:bungee:build :xbans:common:build :xbans:hytale:build :xbans:minestom:build :xbans:sponge:build :xbans:velocity:build\nboot=proxy'
check "xBans' Minestom library" xbans/minestom/src/main/kotlin/co/xenastudios/xbans/minestom/XBansMinestom.kt \
  $'tasks=:build :xbans:api:build :xbans:bukkit:build :xbans:bungee:build :xbans:common:build :xbans:hytale:build :xbans:minestom:build :xbans:sponge:build :xbans:velocity:build\nboot=minestom'
check "xBans' network test" xbans/bungee/network-checks.txt \
  $'tasks=:build :xbans:api:build :xbans:bukkit:build :xbans:bungee:build :xbans:common:build :xbans:hytale:build :xbans:minestom:build :xbans:sponge:build :xbans:velocity:build\nboot=proxy'
check "xBackup's engine" xbackup/common/src/jvmMain/kotlin/co/xenastudios/xbackup/JvmEngine.kt \
  $'tasks=:build :xbackup:api:build :xbackup:bukkit:build :xbackup:common:build :xbackup:sponge:build\nboot=bukkit fabric neoforge sponge'
check "xBackup's API" xbackup/api/src/commonMain/kotlin/co/xenastudios/xbackup/api/XBackupApi.kt \
  $'tasks=:build :xbackup:api:build :xbackup:bukkit:build :xbackup:common:build :xbackup:sponge:build\nboot=bukkit fabric neoforge sponge'
check "xBackup's Bukkit pause" xbackup/bukkit/src/main/kotlin/co/xenastudios/xbackup/bukkit/BukkitPause.kt \
  $'tasks=:build :xbackup:api:build :xbackup:bukkit:build :xbackup:common:build :xbackup:sponge:build\nboot=bukkit'
check "xBackup's family checks" xbackup/bukkit/family-checks.txt \
  $'tasks=:build :xbackup:api:build :xbackup:bukkit:build :xbackup:common:build :xbackup:sponge:build\nboot=bukkit'
check "xBackup's Fabric mod (platform-fabric's build)" xbackup/fabric/src/main/kotlin/co/xenastudios/xbackup/fabric/FabricPause.kt \
  $'boot=fabric'
check "xVanish's common code" xvanish/common/src/commonMain/kotlin/co/xenastudios/xvanish/XVanishPlugin.kt \
  $'tasks=:build :xvanish:api:build :xvanish:bukkit:build :xvanish:common:build :xvanish:hytale:build :xvanish:minestom:build :xvanish:sponge:build\nboot=bukkit fabric neoforge proxy sponge minestom hytale'
check "xVanish's API" xvanish/api/src/commonMain/kotlin/co/xenastudios/xvanish/api/XVanishApi.kt \
  $'tasks=:build :xvanish:api:build :xvanish:bukkit:build :xvanish:common:build :xvanish:hytale:build :xvanish:minestom:build :xvanish:sponge:build\nboot=bukkit fabric neoforge proxy sponge minestom hytale'
check "xVanish's Bukkit adapter" xvanish/bukkit/src/main/kotlin/co/xenastudios/xvanish/bukkit/Listeners.kt \
  $'tasks=:build :xvanish:api:build :xvanish:bukkit:build :xvanish:common:build :xvanish:hytale:build :xvanish:minestom:build :xvanish:sponge:build\nboot=bukkit proxy'
check "xVanish's real-client checks" xvanish/bukkit/client-checks.txt \
  $'tasks=:build :xvanish:api:build :xvanish:bukkit:build :xvanish:common:build :xvanish:hytale:build :xvanish:minestom:build :xvanish:sponge:build\nboot=bukkit proxy'
# Its network test is behind the proxies, though it has no proxy side.
check "xVanish's Sponge plugin" xvanish/sponge/src/main/kotlin/co/xenastudios/xvanish/sponge/SpongeVanishServer.kt \
  $'tasks=:build :xvanish:api:build :xvanish:bukkit:build :xvanish:common:build :xvanish:hytale:build :xvanish:minestom:build :xvanish:sponge:build\nboot=sponge'
check "xVanish's Minestom library" xvanish/minestom/src/main/kotlin/co/xenastudios/xvanish/minestom/MinestomVanishServer.kt \
  $'tasks=:build :xvanish:api:build :xvanish:bukkit:build :xvanish:common:build :xvanish:hytale:build :xvanish:minestom:build :xvanish:sponge:build\nboot=minestom'
check "xVanish's network test" xvanish/bukkit/network-checks.txt \
  $'tasks=:build :xvanish:api:build :xvanish:bukkit:build :xvanish:common:build :xvanish:hytale:build :xvanish:minestom:build :xvanish:sponge:build\nboot=bukkit proxy'
check "xVanish's Fabric mod (platform-fabric's build)" xvanish/fabric/src/main/kotlin/co/xenastudios/xvanish/fabric/FabricVanishServer.kt \
  $'tasks=:build :xvanish:api:build :xvanish:bukkit:build :xvanish:common:build :xvanish:hytale:build :xvanish:minestom:build :xvanish:sponge:build\nboot=fabric'
check "xMarket's common code" xmarket/common/src/commonMain/kotlin/co/xenastudios/xmarket/Trades.kt \
  $'tasks=:build :xmarket:api:build :xmarket:bukkit:build :xmarket:common:build :xmarket:sponge:build\nboot=bukkit fabric neoforge sponge'
check "xMarket's API" xmarket/api/src/commonMain/kotlin/co/xenastudios/xmarket/api/XMarketApi.kt \
  $'tasks=:build :xmarket:api:build :xmarket:bukkit:build :xmarket:common:build :xmarket:sponge:build\nboot=bukkit fabric neoforge sponge'
check "xMarket's price list sources" xmarket/prices/base.txt \
  $'tasks=:build :xmarket:api:build :xmarket:bukkit:build :xmarket:common:build :xmarket:sponge:build\nboot=bukkit fabric neoforge sponge'
check "xMarket's Bukkit adapter" xmarket/bukkit/src/main/kotlin/co/xenastudios/xmarket/bukkit/BukkitMarketServer.kt \
  $'tasks=:build :xmarket:api:build :xmarket:bukkit:build :xmarket:common:build :xmarket:sponge:build\nboot=bukkit'
check "xMarket's real-client checks" xmarket/bukkit/xmoney-client-checks.txt \
  $'tasks=:build :xmarket:api:build :xmarket:bukkit:build :xmarket:common:build :xmarket:sponge:build\nboot=bukkit'
check "xMarket's Sponge adapter" xmarket/sponge/src/main/kotlin/co/xenastudios/xmarket/sponge/SpongeMarketServer.kt \
  $'tasks=:build :xmarket:api:build :xmarket:bukkit:build :xmarket:common:build :xmarket:sponge:build\nboot=sponge'
check "xMarket's Fabric mod (platform-fabric's build)" xmarket/fabric/src/main/kotlin/co/xenastudios/xmarket/fabric/FabricMarketServer.kt \
  $'tasks=:build :xmarket:api:build :xmarket:bukkit:build :xmarket:common:build :xmarket:sponge:build\nboot=fabric'
check "xVote's common code" xvote/common/src/commonMain/kotlin/co/xenastudios/xvote/Votes.kt \
  $'tasks=:build :xvote:api:build :xvote:bukkit:build :xvote:bungee:build :xvote:common:build :xvote:minestom:build :xvote:sponge:build :xvote:velocity:build\nboot=bukkit fabric neoforge proxy sponge minestom'
check "xVote's API" xvote/api/src/commonMain/kotlin/co/xenastudios/xvote/api/XVoteApi.kt \
  $'tasks=:build :xvote:api:build :xvote:bukkit:build :xvote:bungee:build :xvote:common:build :xvote:minestom:build :xvote:sponge:build :xvote:velocity:build\nboot=bukkit fabric neoforge proxy sponge minestom'
check "xVote's receiver" xvote/common/src/jvmMain/kotlin/co/xenastudios/xvote/receiver/Receiver.kt \
  $'tasks=:build :xvote:api:build :xvote:bukkit:build :xvote:bungee:build :xvote:common:build :xvote:minestom:build :xvote:sponge:build :xvote:velocity:build\nboot=bukkit fabric neoforge proxy sponge minestom'
check "xVote's Bukkit adapter" xvote/bukkit/src/main/kotlin/co/xenastudios/xvote/bukkit/BukkitVoteServer.kt \
  $'tasks=:build :xvote:api:build :xvote:bukkit:build :xvote:bungee:build :xvote:common:build :xvote:minestom:build :xvote:sponge:build :xvote:velocity:build\nboot=bukkit'
check "xVote's family checks" xvote/bukkit/xmoney-checks.txt \
  $'tasks=:build :xvote:api:build :xvote:bukkit:build :xvote:bungee:build :xvote:common:build :xvote:minestom:build :xvote:sponge:build :xvote:velocity:build\nboot=bukkit'
check "xVote's Fabric mod (platform-fabric's build)" xvote/fabric/src/main/kotlin/co/xenastudios/xvote/fabric/XVoteMod.kt \
  $'tasks=:build :xvote:api:build :xvote:bukkit:build :xvote:bungee:build :xvote:common:build :xvote:minestom:build :xvote:sponge:build :xvote:velocity:build\nboot=fabric'
check "xVote's Minestom library" xvote/minestom/src/main/kotlin/co/xenastudios/xvote/minestom/MinestomVoteServer.kt \
  $'tasks=:build :xvote:api:build :xvote:bukkit:build :xvote:bungee:build :xvote:common:build :xvote:minestom:build :xvote:sponge:build :xvote:velocity:build\nboot=minestom'
check "xVote's Velocity side" xvote/velocity/src/main/kotlin/co/xenastudios/xvote/velocity/XVoteVelocity.kt \
  $'tasks=:build :xvote:api:build :xvote:bukkit:build :xvote:bungee:build :xvote:common:build :xvote:minestom:build :xvote:sponge:build :xvote:velocity:build\nboot=proxy'
check "xVote's network test" xvote/velocity/network.sh \
  $'tasks=:build :xvote:api:build :xvote:bukkit:build :xvote:bungee:build :xvote:common:build :xvote:minestom:build :xvote:sponge:build :xvote:velocity:build\nboot=proxy'
check "xRewind's common code" xrewind/common/src/commonMain/kotlin/co/xenastudios/xrewind/log/Writer.kt \
  $'tasks=:build :xrewind:api:build :xrewind:bukkit:build :xrewind:common:build\nboot=bukkit fabric neoforge'
check "xRewind's API" xrewind/api/src/commonMain/kotlin/co/xenastudios/xrewind/api/XRewindApi.kt \
  $'tasks=:build :xrewind:api:build :xrewind:bukkit:build :xrewind:common:build\nboot=bukkit fabric neoforge'
check "xRewind's Bukkit adapter" xrewind/bukkit/src/main/kotlin/co/xenastudios/xrewind/bukkit/BukkitRewindServer.kt \
  $'tasks=:build :xrewind:api:build :xrewind:bukkit:build :xrewind:common:build\nboot=bukkit'
check "xRewind's real-client checks" xrewind/bukkit/client-checks.txt \
  $'tasks=:build :xrewind:api:build :xrewind:bukkit:build :xrewind:common:build\nboot=bukkit'
check "xRewind's Fabric mod (platform-fabric's build)" xrewind/fabric/src/main/kotlin/co/xenastudios/xrewind/fabric/FabricRewindServer.kt \
  $'tasks=:build :xrewind:api:build :xrewind:bukkit:build :xrewind:common:build\nboot=fabric'
check "xPlots' common code" xplots/common/src/commonMain/kotlin/co/xenastudios/xplots/XPlotsPlugin.kt \
  $'tasks=:build :xplots:api:build :xplots:bukkit:build :xplots:common:build\nboot=bukkit fabric neoforge'
check "xPlots' API" xplots/api/src/commonMain/kotlin/co/xenastudios/xplots/api/XPlotsApi.kt \
  $'tasks=:build :xplots:api:build :xplots:bukkit:build :xplots:common:build\nboot=bukkit fabric neoforge'
check "xPlots' Bukkit adapter" xplots/bukkit/src/main/kotlin/co/xenastudios/xplots/bukkit/BukkitPlotServer.kt \
  $'tasks=:build :xplots:api:build :xplots:bukkit:build :xplots:common:build\nboot=bukkit'
check "xPlots' WorldGuard checks" xplots/bukkit/worldguard-checks.txt \
  $'tasks=:build :xplots:api:build :xplots:bukkit:build :xplots:common:build\nboot=bukkit'
check "xPlots' Fabric mod (platform-fabric's build)" xplots/fabric/src/main/kotlin/co/xenastudios/xplots/fabric/FabricPlotServer.kt \
  $'tasks=:build :xplots:api:build :xplots:bukkit:build :xplots:common:build\nboot=fabric'
check "xLimits' common code" xlimits/common/src/commonMain/kotlin/co/xenastudios/xlimits/XLimitsPlugin.kt \
  $'tasks=:build :xlimits:api:build :xlimits:bukkit:build :xlimits:common:build\nboot=bukkit fabric neoforge'
check "xLimits' API" xlimits/api/src/commonMain/kotlin/co/xenastudios/xlimits/api/XLimitsApi.kt \
  $'tasks=:build :xlimits:api:build :xlimits:bukkit:build :xlimits:common:build\nboot=bukkit fabric neoforge'
check "xLimits' Bukkit adapter" xlimits/bukkit/src/main/kotlin/co/xenastudios/xlimits/bukkit/BukkitLimitsServer.kt \
  $'tasks=:build :xlimits:api:build :xlimits:bukkit:build :xlimits:common:build\nboot=bukkit'
check "xLimits' boot seed" xlimits/bukkit/boot-seed/plugins/xLimits/config.yml \
  $'tasks=:build :xlimits:api:build :xlimits:bukkit:build :xlimits:common:build\nboot=bukkit'
check "xLimits' Fabric mod (platform-fabric's build)" xlimits/fabric/src/main/kotlin/co/xenastudios/xlimits/fabric/FabricLimitsServer.kt \
  $'tasks=:build :xlimits:api:build :xlimits:bukkit:build :xlimits:common:build\nboot=fabric'
check "xLimbo's common code" xlimbo/common/src/commonMain/kotlin/co/xenastudios/xlimbo/XLimboPlugin.kt \
  $'tasks=:build :xlimbo:api:build :xlimbo:bukkit:build :xlimbo:common:build :xlimbo:velocity:build\nboot=bukkit proxy'
check "xLimbo's API" xlimbo/api/src/commonMain/kotlin/co/xenastudios/xlimbo/api/XLimboApi.kt \
  $'tasks=:build :xlimbo:api:build :xlimbo:bukkit:build :xlimbo:common:build :xlimbo:velocity:build\nboot=bukkit proxy'
check "xLimbo's Paper adapter" xlimbo/bukkit/src/main/kotlin/co/xenastudios/xlimbo/bukkit/BukkitLimboServer.kt \
  $'tasks=:build :xlimbo:api:build :xlimbo:bukkit:build :xlimbo:common:build :xlimbo:velocity:build\nboot=bukkit'
check "xLimbo's Velocity companion" xlimbo/velocity/src/main/kotlin/co/xenastudios/xlimbo/velocity/XLimboVelocity.kt \
  $'tasks=:build :xlimbo:api:build :xlimbo:bukkit:build :xlimbo:common:build :xlimbo:velocity:build\nboot=proxy'
check "xLimbo's network test" xlimbo/velocity/network.sh \
  $'tasks=:build :xlimbo:api:build :xlimbo:bukkit:build :xlimbo:common:build :xlimbo:velocity:build\nboot=proxy'
check "xLimbo's budgets seed" xlimbo/bukkit/budgets-seed/plugins/xLimbo/config.yml \
  $'tasks=:build :xlimbo:api:build :xlimbo:bukkit:build :xlimbo:common:build :xlimbo:velocity:build\nboot=bukkit'
check "xStats' common code" xstats/common/src/commonMain/kotlin/co/xenastudios/xstats/XStatsPlugin.kt \
  $'tasks=:build :xstats:api:build :xstats:bukkit:build :xstats:common:build :xstats:hytale:build :xstats:minestom:build :xstats:sponge:build :xstats:velocity:build\nboot=bukkit fabric neoforge proxy sponge minestom hytale'
check "xStats' API" xstats/api/src/commonMain/kotlin/co/xenastudios/xstats/api/XStatsApi.kt \
  $'tasks=:build :xstats:api:build :xstats:bukkit:build :xstats:common:build :xstats:hytale:build :xstats:minestom:build :xstats:sponge:build :xstats:velocity:build\nboot=bukkit fabric neoforge proxy sponge minestom hytale'
check "xStats' website, copied into every jar" xstats/web/index.html \
  $'tasks=:build :xstats:api:build :xstats:bukkit:build :xstats:common:build :xstats:hytale:build :xstats:minestom:build :xstats:sponge:build :xstats:velocity:build\nboot=bukkit fabric neoforge proxy sponge minestom hytale'
check "xStats' Bukkit adapter" xstats/bukkit/src/main/kotlin/co/xenastudios/xstats/bukkit/BukkitStatsServer.kt \
  $'tasks=:build :xstats:api:build :xstats:bukkit:build :xstats:common:build :xstats:hytale:build :xstats:minestom:build :xstats:sponge:build :xstats:velocity:build\nboot=bukkit'
check "xStats' family checks" xstats/bukkit/xmoney-checks.txt \
  $'tasks=:build :xstats:api:build :xstats:bukkit:build :xstats:common:build :xstats:hytale:build :xstats:minestom:build :xstats:sponge:build :xstats:velocity:build\nboot=bukkit'
check "xStats' Fabric mod (platform-fabric's build)" xstats/fabric/src/main/kotlin/co/xenastudios/xstats/fabric/XStatsMod.kt \
  $'tasks=:build :xstats:api:build :xstats:bukkit:build :xstats:common:build :xstats:hytale:build :xstats:minestom:build :xstats:sponge:build :xstats:velocity:build\nboot=fabric'
check "xStats' Sponge plugin" xstats/sponge/src/main/kotlin/co/xenastudios/xstats/sponge/SpongeBoards.kt \
  $'tasks=:build :xstats:api:build :xstats:bukkit:build :xstats:common:build :xstats:hytale:build :xstats:minestom:build :xstats:sponge:build :xstats:velocity:build\nboot=sponge'
check "xStats' Minestom library" xstats/minestom/src/main/kotlin/co/xenastudios/xstats/minestom/MinestomBoards.kt \
  $'tasks=:build :xstats:api:build :xstats:bukkit:build :xstats:common:build :xstats:hytale:build :xstats:minestom:build :xstats:sponge:build :xstats:velocity:build\nboot=minestom'
check "xStats' Velocity side" xstats/velocity/src/main/kotlin/co/xenastudios/xstats/velocity/XStatsVelocity.kt \
  $'tasks=:build :xstats:api:build :xstats:bukkit:build :xstats:common:build :xstats:hytale:build :xstats:minestom:build :xstats:sponge:build :xstats:velocity:build\nboot=proxy'
check "xStats' network test" xstats/velocity/network.sh \
  $'tasks=:build :xstats:api:build :xstats:bukkit:build :xstats:common:build :xstats:hytale:build :xstats:minestom:build :xstats:sponge:build :xstats:velocity:build\nboot=proxy'
check "A core file outside its modules" core/build.gradle.kts everything
check "The core's convention" build-logic/src/main/kotlin/xena.r8.gradle.kts "$rewrite"$'\nboot=bukkit fabric neoforge proxy sponge minestom hytale'
check "The core's build-logic class" build-logic/src/main/kotlin/co/xenastudios/gradle/KotlinConventions.kt "$rewrite"$'\nboot=bukkit fabric neoforge proxy sponge minestom hytale'
# The floor check reads the shrunk jars and changes none, so nothing boots again.
check "The core's API floor check" build-logic/src/main/kotlin/co/xenastudios/gradle/ApiFloor.kt "$rewrite"$'\nboot='
check "build-logic's own build" build-logic/build.gradle.kts everything
check "The core's jar budgets" gradle/jar-budgets.txt "$rewrite"$'\nboot=bukkit fabric neoforge proxy sponge minestom hytale'
check "The core's shrinking rules" build-logic/src/main/resources/xena/r8/common.pro "$rewrite"$'\nboot=bukkit fabric neoforge proxy sponge minestom hytale'
check "Version catalog" gradle/libs.versions.toml everything
check "Runtime budgets script" scripts/budgets/check.sh $'tasks=\nboot=bukkit'
check "Paper and Folia boot script" scripts/boot-test.sh everything
check "Docs only" $'docs/src/content/docs/index.mdx\nREADME.md' "$nothing"
check "A decision" $'decisions/2026-11-24-decisions-one-file-each.md\nDECISIONS.md\nscripts/decisions.ts' "$nothing"
check "Plugins workflow" .github/workflows/plugins.yml everything
check "Boot workflow" .github/workflows/boot.yml $'tasks=\nboot=bukkit fabric neoforge proxy sponge minestom hytale'
check "Another workflow" .github/workflows/docs.yml "$nothing"
check "A new top-level file" Makefile everything

if [[ $table == true ]]; then
  echo "| Change | Files | Builds and tests | Boots on |"
  echo "|---|---|---|---|"
  declare -A shown=()
  for row in "${rows[@]}"; do
    [[ -n ${shown[$row]:-} ]] || echo "$row"
    shown[$row]=1
  done
fi

if ((failures)); then
  echo "$failures failed" >&2
  exit 1
fi
echo "scripts/affected.sh: ${#only[@]} scoped files, ${#rows[@]} cases pass" >&2
