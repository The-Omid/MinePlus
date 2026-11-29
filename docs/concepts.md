# Concepts

> **Navigate:** [Docs Home](index.md) • [Install](install.md) • [Quick Start](quickstart.md) • [Developer API](developer-api.md)

Five ideas explain everything else in Mineplus.

## 1. Model → definition → instance

Three separate things with three separate lifetimes:

| Thing | Lives in | Identified by | Changed by |
|---|---|---|---|
| **Model** | `models/*.bbmodel` | model key (file name) | re-exporting from Blockbench |
| **Definition** (multiblock type) | `multiblocks/*.json` | `id` | editing JSON + `/mineplus reload` |
| **Instance** | the world, persisted in `infrastructure.db` | instance UUID | players placing, breaking, upgrading |

A model is geometry and animation. A definition says which model each level
uses and what the machine does. An instance is one placed copy with its own
state (level, contents, process). You can change a model or a definition and
every instance follows on reload; an instance keeps its identity across restarts.

## 2. Two render axes, no client mod

Each model chooses how it reaches the client:

- **Server resource pack** — the model and texture ship in Mineplus' own
  server-sent pack; the client renders a real block/item model at full quality.
- **Virtual render** — the server builds `BlockDisplay`/`ItemDisplay` entities
  that vanilla clients render as-is.

Pack delivery is automatic and prompted; players who decline get the virtual
render, so nothing is invisible to them. The choice, and the collision mode that
goes with it, is per model and configured in `settings.mp.yml`
([configuration reference](config-reference.md#settingsmpyml-engine--runtime-services)).

## 3. Data first, code only for behaviour

A machine defined purely in JSON is a real object: placed, collidable,
upgradeable, persistent and animated. Java modules add behaviour — GUIs,
recipes, signals, ballistics, mob AI — through three API tiers
(`JsonInfrastructureApi`, `BasicInfrastructureApi`, `InfrastructureApi`). The
tiers stack; see the [developer API](developer-api.md) and the
[extension workflows](extension-workflows.md).

## 4. The world is the source of truth, persistence is write-behind

Placing, breaking and upgrading write through the live world immediately.
Instance state is staged in memory and flushed by a background task about once a
second, and synchronously on shutdown. A hard crash rolls back at most the last
second of gameplay state — the world blocks themselves are untouched.

Chunk-loaded instances tick, render and advance; instances in unloaded chunks
are skipped entirely, like vanilla tile entities.

## 5. Everything is budgeted

Mob behaviour, particle effects, collision solving and rendering all run under
per-tick budgets and hard caps. A crowded server degrades by skipping, never by
stalling the tick. The budgets are keys in `settings.mp.yml`; the mob engine's
are described in [custom mobs](custom-mobs.md).
