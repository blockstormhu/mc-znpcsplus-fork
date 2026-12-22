<div align="center">

# 👤 ZNPCsPlus

**Packet-based NPCs for Spigot, Paper and Folia servers.**

![Minecraft 1.8 - 26.4](https://img.shields.io/badge/Minecraft-1.8%20%E2%80%93%2026.4-62b47a)
![Spigot | Paper | Folia](https://img.shields.io/badge/server-Spigot%20%7C%20Paper%20%7C%20Folia-0e7490)
![Java 8+](https://img.shields.io/badge/Java-8%2B-orange?logo=openjdk&logoColor=white)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue)](LICENSE)

> BlockStorm's fork of [Pyrbu/ZNPCsPlus](https://github.com/Pyrbu/ZNPCsPlus).

</div>

---

ZNPCsPlus lets server admins place fake entities (players, villagers, zombies and most other mob types) that players
can click to run commands, get messages or switch servers on a BungeeCord-style network. Everything is sent as
packets, so the NPCs are not real entities on the server.

One jar runs on every version from 1.8 to 26.4. Download it from the
[releases](https://github.com/BlockStormHU/mc-znpcsplus-fork/releases).

## ✨ At a glance

- 👥 Player NPCs with static, per-viewer, mirrored, URL or file skins, plus most other entity types
- 🖱️ Click actions: console command, player command, player chat, message, server switch
- 🪧 Holograms above NPCs, text or item lines, with optional refresh for placeholders
- 🔒 Per-NPC visibility permission, look-at-player, knockback and many entity properties
- 💾 YAML, SQLite or MySQL storage, with import from ZNPCs, Citizens and FancyNpcs
- 🧩 Optional PlaceholderAPI support and a Java API for other plugins

## 🔧 What this fork changes

- 🆕 **New versions:** support for Minecraft 26.3 and 26.4, and left clicks work again since 26.1
- 🔐 **Security:** a player can only click NPCs that they can see and reach, `/npc skin` can only upload pictures from the
  `skins` folder, NPC IDs can't lead out of the data folder, and rejoining doesn't reset the cooldown of an action
- 💾 **No lost NPCs:** nothing is saved over NPCs that couldn't be loaded, a save is stored completely or not at all, and
  one broken NPC doesn't stop the others. If the storage can't be opened at startup, the plugin turns itself off
- 📥 **Imports:** NPCs from ZNPCs, Citizens and FancyNpcs keep the right cooldowns, those from ZNPCs and FancyNpcs also
  their glow color, and one that can't be imported doesn't stop the rest
- 🧵 **Stability:** fixes for errors when NPCs change while players join or click, for NPCs that ride something, and for
  failed skin downloads
- 🔔 **Updates:** the update notice looks at the releases of this fork
- ⚙️ **Build:** unit tests, CI on every commit, a release workflow and Dependabot

The full difference from upstream:
[Pyrbu/ZNPCsPlus `2.X` compared with this fork](https://github.com/Pyrbu/ZNPCsPlus/compare/2.X...BlockStormHU:mc-znpcsplus-fork:2.X).

## 📖 Documentation

Full documentation is in the [wiki](https://github.com/BlockStormHU/mc-znpcsplus-fork/wiki):

- [Installation](https://github.com/BlockStormHU/mc-znpcsplus-fork/wiki/Installation): requirements, downloads, building from source
- [Commands and Permissions](https://github.com/BlockStormHU/mc-znpcsplus-fork/wiki/Commands-and-Permissions): every `/npc` command and permission
- [Configuration](https://github.com/BlockStormHU/mc-znpcsplus-fork/wiki/Configuration): `config.yaml`, storage and data import
- [Original README](https://github.com/BlockStormHU/mc-znpcsplus-fork/wiki/Original-README): upstream's README, unchanged

Upstream also has its own [wiki](https://github.com/Pyrbu/ZNPCsPlus/wiki) with the full list of NPC types and properties.

---

<div align="center">
<sub>Created by <b>Pyr</b> and <b>D3v1s0m</b> (<a href="https://github.com/Pyrbu/ZNPCsPlus">Pyrbu/ZNPCsPlus</a>) · Maintained in this fork by <b>BlockStorm</b> · Licensed under the <a href="LICENSE">GNU GPL v3.0</a></sub>
</div>
