---
description: "Find nearby players, entities or chunks in one line of code, filter them by permission, and limit how many you get."
---

# Selecting Players, Entities and Chunks <Badge type="info" text="7.6+" />

Find nearby players, entities or chunks in one line of code:

<<< @/../examples/src/main/java/com/ultikits/docs/market/Crier.java#near

This sends a message to players within 10 blocks who have the permission, at most 5 of them, nearest first.

Modules and external plugins can both use it. An external plugin does not have to connect to the framework first. This API is experimental and may change in later 7.x versions.

## What You Can Select {#queries}

| Query | Result | Order |
|---|---|---|
| `Players.online()` | Players who are online | Name |
| `Players.withPermission(node)` | Online players with a permission | Name |
| `Players.visibleTo(viewer)` <Badge type="info" text="7.10+" /> | Online players that `viewer` can see, including themselves. Vanished players are left out. Empty if `viewer` is offline. The console sees everyone | Name |
| `Players.near(location, radius)` | Online players nearby | Nearest first |
| `Entities.near(location, radius)` | Loaded entities nearby, including players | Nearest first |
| `Entities.type(type)` | Loaded entities of one type | UUID |
| `Entities.inWorld(world)` | Loaded entities in one world | UUID |
| `Chunks.inRadius(location, radius)` | Loaded chunks in a square around the location. The radius is in chunks | Nearest first |

Distances are measured as a sphere and include height. A radius of 0 finds only players and entities at exactly this position, or the chunk it is in. A query does not load chunks.

`withPermission` covers players on the whole server. For nearby players only, use `near` with `filter` as above.

::: warning Write filter before limit
The other way round, the first 5 players are taken and those without the permission are then dropped. The result may be smaller.
:::

The condition in `filter` may be called several times and in any order. Do not change data in it.

## Threads {#threads}

Run queries only on the server thread. Otherwise they throw an `IllegalStateException`.

The result holds the real players and entities, which you cannot use on a background thread. Take out the data you need first, and pass that on:

<<< @/../examples/src/main/java/com/ultikits/docs/market/Crier.java#background

## Keeping a Result {#results}

| Code | What you get |
|---|---|
| `Players.near(…)` stored in a variable | A new query each time you use it |
| `…snapshot()`, `…toList()` | The result at this moment, which no longer changes |
| `…first()` | The first one, or none. Read it with `toOptional()` or `orElse(…)` |
| `Players.of(uuid)`, `Entities.of(uuid)` | This one, looked up again each time you use it. Gone once the player leaves |

In a stored result, players may have left and entities may be gone.

## Where Old Links Went {#moved}

If you followed an old link, find the former heading here.

| Page | Former heading |
|---|---|
| This page | [Entry Points](#queries){#entry-points .moved-anchor}, [Thread Ownership and Snapshots](#threads){#thread-ownership-and-snapshots .moved-anchor}, [Examples](#queries){#examples .moved-anchor} |
