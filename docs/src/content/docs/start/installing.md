---
title: Installing
description: Install a plugin, configure it, and apply changes.
sidebar:
  order: 2
---

1. Download the plugin from its **Download** page, such as [xUtilities' download](/xutilities/download/). The jar comes from Modrinth, or from the plugin's GitHub release while Modrinth is still reviewing it.
2. Put the jar in your server's `plugins/` folder.
3. Start the server once. The plugin writes its default `config.yml` to its folder in `plugins/`, such as `plugins/xBans/`.
4. Edit the config, then apply it with the plugin's reload command, `/<plugin> reload` (such as `/xbans reload`).
5. Give your ranks the permissions they need: see [Permissions](/start/permissions/).

## Reload or restart?

**Every plugin applies its settings on reload**, including turning commands on or off, aliases and permissions. xLimbo even rebuilds its world when its name or floor changes. Only where some plugins keep their data waits for a restart: `storage` in xPlots, xTeleport, xVote, xMoney and xStats, and `network` in xVote, xMoney and xStats (and xStats' `server-name`).

## Reload every plugin at once

With several Xena plugins installed, `/xena reload` reloads them all, one after the other, each exactly as its own `/<plugin> reload` does, and tells you how each went: what it turned on, problems in its files, and any plugin whose reload failed. Use it after changing the family's shared settings or theme in `plugins/Xena/config.yml` (`config/xena/config.yml` on Fabric, NeoForge, Forge, Sponge and Minestom, `mods/xena/config.yml` on Hytale).

- It needs `xena.reload`, which operators have by default. No plugin lists it, since it belongs to them all: grant it like any node (`/lp group admin permission set xena.reload true`).
- It's the same on every platform. On a proxy (Velocity, BungeeCord) it's `/xenaproxy reload`, for the Xena plugins on the proxy, so a player's `/xena reload` still reaches the server behind it.
- The first Xena plugin to start on the server provides the command. If you remove that plugin while the server runs, `/xena` goes with it until the next restart; each plugin's own reload still works.

## A bad value never breaks the plugin

If a config value is invalid, the plugin logs a warning in the console and uses the default for that one value. It never disables itself or stops the server over config.

If the whole file can't be read, such as a YAML syntax error, the plugin says where in the console and leaves the file alone. On a reload it keeps running with the settings it had; at startup it runs on the defaults until you fix the file and reload.
