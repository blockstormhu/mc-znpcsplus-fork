<p align="center">
  <picture><img src="https://raw.githubusercontent.com/blockstormhu/.github/main/profile/assets/hero.svg" width="100%" alt="BlockStorm"></picture>
</p>

<h1 align="center">ZNPCsPlus</h1>

<p align="center">
  Packet-based NPCs for Spigot, Paper and Folia servers.
</p>

<p align="center">
  <a href="https://openjdk.org/"><img src="https://raw.githubusercontent.com/blockstormhu/.github/main/profile/assets/badges/java.svg" height="24" alt="Java"></a>
  <a href="https://papermc.io/software/paper"><img src="https://raw.githubusercontent.com/blockstormhu/.github/main/profile/assets/badges/paper.svg" height="24" alt="Paper"></a>
  <a href="https://papermc.io/software/folia"><img src="https://raw.githubusercontent.com/blockstormhu/.github/main/profile/assets/badges/folia.svg" height="24" alt="Folia"></a>
  <a href="https://github.com/retrooper/packetevents"><img src="https://raw.githubusercontent.com/blockstormhu/.github/main/profile/assets/badges/packetevents.svg" height="24" alt="PacketEvents"></a>
  <a href="https://www.mysql.com/"><img src="https://raw.githubusercontent.com/blockstormhu/.github/main/profile/assets/badges/mysql.svg" height="24" alt="MySQL"></a>
  <a href="https://gradle.org/"><img src="https://raw.githubusercontent.com/blockstormhu/.github/main/profile/assets/badges/gradle.svg" height="24" alt="Gradle"></a>
</p>

ZNPCsPlus lets server admins place fake entities (players, villagers, zombies and most other mob types) that players can
click to run commands, get messages or switch servers on a BungeeCord-style network. Everything is sent as packets, so
the NPCs are not real entities on the server. It runs on every version from 1.8 to 26.4; download it from the
[releases](https://github.com/blockstormhu/mc-znpcsplus-fork/releases).

> BlockStorm's fork of [Pyrbu/ZNPCsPlus](https://github.com/Pyrbu/ZNPCsPlus).

## Features

| Feature | What it does |
| --- | --- |
| NPCs | Player NPCs with static, per-viewer, mirrored, URL or file skins, plus most other entity types |
| Click actions | Console command, player command, player chat, message, server switch |
| Holograms | Text or item lines, with optional refresh for placeholders |
| Settings | Per-NPC visibility permission, look-at-player, knockback and many entity properties |
| Storage | YAML, SQLite or MySQL, with import from ZNPCs, Citizens and FancyNpcs |
| For developers | Optional PlaceholderAPI support and a Java API |

## What this fork changes

This fork modifies the original project (first on 2026-11-19, last on 2026-12-28).

- **New versions:** support for Minecraft 26.3 and 26.4, and left clicks work again since 26.1.
- **Security:** a player can only click NPCs they can see and reach, `/npc skin` only uploads pictures from the `skins`
  folder, NPC IDs can't lead out of the data folder, and rejoining doesn't reset an action's cooldown.
- **No lost NPCs:** nothing is saved over NPCs that couldn't be loaded, a save is stored completely or not at all, and
  one broken NPC doesn't stop the others. If the storage can't be opened at startup, the plugin turns itself off.
- **Imports:** NPCs from ZNPCs, Citizens and FancyNpcs keep the right cooldowns, those from ZNPCs and FancyNpcs also
  their glow color, and one that can't be imported doesn't stop the rest.
- **Stability:** fixes for errors when NPCs change while players join or click, for riding NPCs and failed skin downloads.
- **Updates:** the update notice looks at the releases of this fork.
- **Two jars:** the normal one uses the [packetevents](https://modrinth.com/plugin/packetevents) plugin of the server, like
  other plugins do; `-bundled` has everything inside, as before.
- **Build:** unit tests, CI on every commit, a release workflow and Dependabot.

[The full difference from upstream](https://github.com/Pyrbu/ZNPCsPlus/compare/2.X...blockstormhu:mc-znpcsplus-fork:2.X).

## Requirements

| What | Notes |
| --- | --- |
| Minecraft | 1.8 to 26.4 |
| Server | Spigot, Paper or Folia |
| Java | 8 or newer |
| packetevents | `ZNPCsPlus-<version>.jar` needs the plugin (2.15.1 or newer recommended, older than 2.14.0 is refused); `ZNPCsPlus-<version>-bundled.jar` does not |

## Documentation

| Page | What is in it |
| --- | --- |
| [Wiki](https://github.com/blockstormhu/mc-znpcsplus-fork/wiki) | Start page |
| [Installation](https://github.com/blockstormhu/mc-znpcsplus-fork/wiki/Installation) | Requirements, downloads and building |
| [Commands and Permissions](https://github.com/blockstormhu/mc-znpcsplus-fork/wiki/Commands-and-Permissions) | Every `/npc` command |
| [Configuration](https://github.com/blockstormhu/mc-znpcsplus-fork/wiki/Configuration) | `config.yaml`, storage and import |
| [Original README](https://github.com/blockstormhu/mc-znpcsplus-fork/wiki/Original-README) | Upstream's README, unchanged |
| [Releases](https://github.com/blockstormhu/mc-znpcsplus-fork/releases) | Built jars of this fork |
| [AGENTS.md](AGENTS.md) | Branch, build and rules for working on the fork |
| [Upstream wiki](https://github.com/Pyrbu/ZNPCsPlus/wiki) | NPC types and properties |

## License

GNU GPL v3.0, see [LICENSE](LICENSE).

<sub>Created by Pyr and D3v1s0m ([Pyrbu/ZNPCsPlus](https://github.com/Pyrbu/ZNPCsPlus)). Maintained in this fork by BlockStorm.</sub>
