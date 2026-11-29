# Quick Start — one machine in five minutes

> **Navigate:** [Docs Home](index.md) • [Install](install.md) • [Concepts](concepts.md) • [Configuration](config-reference.md)

This is the shortest path from an empty server to a machine every player can
see and touch. It assumes Mineplus is installed ([install](install.md)).

## 1. Export a model from Blockbench

Build or open a model in [Blockbench](https://www.blockbench.net/), then
**File → Export → Blockbench Model** (`.bbmodel`) into:

```text
plugins/Mineplus/models/my_machine.bbmodel
```

Keep it small: a machine is usually one cube per moving part. Texture names and
per-face resolution are covered in the [model authoring guide](model-authoring.md).

## 2. Define the multiblock

Create `plugins/Mineplus/multiblocks/my_machine.json`:

```json
{
  "id": "my_machine",
  "name": "My Machine",
  "levels": {
    "1": { "model": "models/my_machine.bbmodel" }
  }
}
```

`id` is the stable key; `levels` maps an upgrade level to its model. The full
schema — sizes, hitbox, interaction hooks, recipes, upgrades — is in the
[configuration reference](config-reference.md).

## 3. Reload

```text
/mineplus reload all
```

This re-reads models, multiblocks and recipes without a restart. Check the
console for the model count; a parse error names the file and line.

## 4. Place it

On a test server the fastest route is the admin spawn:

```text
/mineplus model debugspawn my_machine
```

It places the model on the face you are looking at and attaches the machine to
it. On a live server, a module (or `/give`-style delivery from your own code)
calls the API to place instances where players build them.

## 5. Touch it

Right-click the machine. Without a module it is a solid, collidable object with
its model and animations; modules add GUIs, recipes, signals and processes.

**Next:** a complete working module is in
[`examples/mineplus-fun`](../examples/mineplus-fun/README.md); the JSON-only
workflow is in [extension workflows](extension-workflows.md); every key is in the
[configuration reference](config-reference.md).
