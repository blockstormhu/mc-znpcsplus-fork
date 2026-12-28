# AGENTS.md

BlockStorm's public fork of the ZNPCsPlus NPC plugin.

- **Upstream:** [Pyrbu/ZNPCsPlus](https://github.com/Pyrbu/ZNPCsPlus).
- **Default branch:** `2.X`.
- **Build:** `./gradlew build` (CI uses JDK 21, as in `.github/workflows/`).
- **Jars:** `smallJar` (`ZNPCsPlus-<version>.jar`, the default) uses the packetevents plugin of the server;
  `shadowJar` makes the `-bundled` one. Our Adventure and Gson are renamed in both, so texts and item data go to
  packetevents as JSON, and only through `packets/text/PacketText`. `checkJars`, part of `build`, fails when a library is in the wrong one. Only
  `PacketEventsSource` may load, start or stop packetevents: in the small jar it belongs to all plugins of the server.
- **Syncing from upstream:** a sync must keep this fork's `README.md` and this file; upstream's `README.md` must not
  replace ours.
- **README:** `README.md` is always kept up to date: a change that affects what it says (features, platforms,
  requirements, status, links) updates it in the same commit. It stays short and in the shared BlockStorm design.
  Tutorials, setup guides and references go to the GitHub wiki, not into the README.
- **License:** GPL-3.0. Keep the change list and its dates in the README when the code changes.
