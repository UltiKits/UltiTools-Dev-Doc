# Player Data <Badge type="info" text="7.10+" />

Use this page when you want to store one row for each player, such as a title and points, and read it at any time, even in code that runs every tick. `PlayerDataService` reads the row from the database when the player joins, keeps it in memory and drops it when the player quits.

Modules and external plugins use it in the same way. For options that players switch themselves, [player toggles](./player-toggles) are less work. If a player has several rows, or the data does not belong in a database, see [Player Cache](./player-cache).

## Basic Usage {#basic-usage}

The entity class is the same as in [Data Storage](../essentials/data-storage). The ID of a row is the UUID of the player:

<<< @/../examples/src/main/java/com/ultikits/docs/playerdata/PlayerProfile.java

Inject `PlayerDataService` and call `of` in the constructor, so that rows are read from the first join on:

<<< @/../examples/src/main/java/com/ultikits/docs/playerdata/TitleService.java#basic

- `get` only reads memory. You can call it at any time.
- `change` stores the change in the database and then updates the copy in memory. If the player has no row yet, your function receives a new object. Return `false` to store nothing.
- `change` also works for offline players.

::: warning The ID must be the UUID of the player
That is `player.getUniqueId().toString()`. With other IDs in the table there is no error, but every player seems to have no data.
:::

## Rows That Are Not Loaded Yet {#not-loaded}

`get` has three results. "Not loaded" and "no data" are different, so check `isLoaded()` first:

| `isLoaded()` | `row()` | Meaning |
|---|---|---|
| `false` | empty | The player is offline, the row is being read, or reading it failed |
| `true` | empty | Storage was read, and this player has no data |
| `true` | present | The stored row. Do not edit it, use `change` |

A failed read is repeated automatically. Until it succeeds, the result stays "not loaded".

### Use in a Join Listener {#on-join}

Reading starts only when the player joins. In your `PlayerJoinEvent` listener, `get` is mostly still "not loaded":

![Timeline: reading starts when the player joins. When your join listener runs, get is mostly not loaded yet. Once the row is loaded, get and change work. The quit event drops the row from memory at MONITOR priority.](./player-row-life.svg)

If you need the row on the join, call `load`, wait for its result, and return to the thread of the player:

<<< @/../examples/src/main/java/com/ultikits/docs/playerdata/JoinTitle.java#join

A quit listener that needs the row must have a priority below `MONITOR`.

## Changing the Row {#player-data-change}

`change` starts from the latest row in the database, so an old copy in memory never overwrites somebody else's change. Put decisions such as "does the player have enough points" into the function you pass to `change`. Do not base them on `get`.

- Only read and edit this row in the function. It does not run on the server thread, and it can run several times. Send messages and hand out items after the result is `WRITTEN`.
- Changes of the same player run in the order of your calls. Waiting for another change of the same player inside the function blocks forever.
- Do not wait for the result on the server thread. If another program has locked the SQLite file, it can take about 30 seconds.
- If the result is `CONTENDED`, others kept changing the row, and nothing was stored.
- If a change fails, it may have been stored. Do not refund automatically. See [Unknown Result](#player-data-unload-timeout).
- In both cases, UltiTools logs a warning and does not repeat the change.
- It does not join a [transaction](./transactions) that you have opened. When that transaction is rolled back, the change stays.

::: warning On JSON, a change does not reach the file at once
With the `json` store, a change is first in memory and is written to the file within 10 seconds by default. A server crash before that loses it. SQLite and MySQL do not have this problem.
:::

## Items for Points {#purchase}

When a player buys something for points, they may have left by the time the points are taken. Then give the points back. Hand out the item with [`runOrElse`](./scheduled-tasks#run-or-else), which runs exactly one of its two functions:

<<< @/../examples/src/main/java/com/ultikits/docs/playerdata/PointShop.java#buy

![Flow chart: take the points first. If nothing was taken, tell the player. If the points were taken, hand out the item with runOrElse: a player who is here gets the item, and if the player has left or the module is unloaded, change gives the points back. If the change fails, nobody knows whether the points were taken, so only log it and do not refund.](./player-purchase.svg)

- Do not wait for the refund, for example with `join()`. It can run on the thread of the change before it. Then it waits until the unload runs out of time, and the refund is lost.
- Do not use methods with `Async` in their name, such as `thenRunAsync`, for the steps after the payment. When the module unloads, they may not run, and nothing tells you.
- The refund can also fail or not be stored, so the example logs the player and the points there too.
- To hand out the item on the next join instead of refunding it, use [owed items](../essentials/items#owed-items).

If the server crashes after the payment and before the hand-out, neither function runs.

## Unload and Server Stop {#player-data-unload}

A change is stored when you call `change`, so there is nothing to save when the server stops.

- When a module unloads, a plugin disconnects or the server stops, UltiTools waits up to 10 seconds for the changes that were already called. This includes the refund in the example above.
- Changes that have not started after 10 seconds are dropped and logged.
- `@PreDestroy` and `unregisterSelf()` run after that. Calling `load` or `change` there throws `RejectedExecutionException`.

### Unknown Result {#player-data-unload-timeout}

After two failures, nobody knows whether the change was stored:

- The connection to the database breaks during the write. You get a `DataAccessException`.
- A change is still being stored when the 10 seconds of an unload or server stop are over. You get a `TimeoutException`. Code that handles it may run only after `@PreDestroy`.

::: danger Do not refund automatically when a change fails
The payment may never have been stored, and a refund would give points away. Log the player and the amount, and let an administrator check the row.
:::

## Several Servers {#player-data-servers}

When several servers share one MySQL database, the copy in memory does not show recent changes by other servers, nor changes you make with a data operator. It is good enough to display. Put exact decisions into `change`. To see the latest row at once, call `load`, which reads it again and updates the copy.

See [Several Servers, One Database](../essentials/data/shared-database) for the other rules.

## Limitations {#limitations}

- Open the data before the unload, for example in the constructor. Once the unload has started, the first call of `of` for an entity is refused.
- Refund with `change`, not with `modify` of a data operator. `change` waits for the earlier changes of this player. `modify` does not, so its result can be overwritten.
- Do not wait for other changes or for the server thread in `onUpdate` and `onCreate` of the entity. On SQLite, all your other player data waits too, for up to 30 seconds.
- A [serial queue](./scheduled-tasks#ordered-background-work) takes no new tasks once the unload has started. Put work that follows a change into the same queue task.
