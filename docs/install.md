# Install

> **Navigate:** [Docs Home](index.md) • [Quick Start](quickstart.md) • [Concepts](concepts.md) • [Configuration](config-reference.md)

## Requirements

| | |
|---|---|
| **Server** | Paper or Spigot **1.21+** (`api-version: '1.21'`) |
| **Java** | **21** (the plugin is compiled for release 21) |
| **Client** | Vanilla — no client mod, no Fabric, no Forge |

Folia is detected at runtime and the scheduler seam adapts; it is not the
supported deployment target.

## Install

1. Download `mineplus-<version>.jar` (the GitHub release publishes the jar with
   its SHA-256 next to it).
2. Put it in `plugins/` and **restart the server**. A `/reload` does not load a
   new plugin jar.
3. Mineplus creates `plugins/Mineplus/` on first start:

| Path | What it holds |
|---|---|
| `settings.mp.yml` | The only global config: rendering engine, pack delivery, animation, persistence |
| `models/` | `.bbmodel` files exported from Blockbench (plus per-model `.meta.json` overrides) |
| `multiblocks/` | Multiblock JSON definitions (`*.json`), loaded recursively |
| `recipes/` | Machine recipe JSON |
| `mobs/` | Custom mob definitions (`*.json`) |
| `infrastructure.db` | Machine state (SQLite behind a pooled connection) |

4. Verify: run `/mineplus status`. The output names the loaded types, instances
   and processes; an empty server reports zeros, which is correct.

## Resource pack

Mineplus delivers its own resource pack over the server's pack channel: the
first player to join after a content change is prompted automatically. A player
who declines is not left blind — their machines fall back to the built-in
virtual render (BlockDisplay entities), so gameplay stays identical. Pack
delivery is configured under `PACK` in `settings.mp.yml`, documented in the
[configuration reference](config-reference.md#settingsmpyml-engine--runtime-services).

## Update

Replace the jar and restart. Content under `plugins/Mineplus/` is kept; for JSON,
models and recipes, `/mineplus reload all` is enough after an update that only
changes assets. Read the [migration guide](migration-guide.md) when the
[migration notes](../CHANGELOG.md) for your version ask for it.

## Uninstall

Remove the jar, restart, then delete `plugins/Mineplus/`. Nothing is written
outside that directory and the server's own world data.
