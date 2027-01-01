# Owed Items

<Badge type="info" text="7.10+" /> The player who should receive items may be offline, dead or out of space. `OwedItems` stores the items first and hands them over when the player can take them. Nothing is dropped on the ground.

Modules and external plugins can both inject it. [UI and Items for Server Owners](../../server/ui-and-items#owed-items) explains how to list and settle the records.

## Giving items {#give}

<<< @/../examples/src/main/java/com/ultikits/docs/items/Prizes.java#award

Items go into the inventory, never into the armor or offhand slots. What does not fit stays stored until the player joins again or respawns, or until you call `owed.deliver(player)`. While the inventory is [held](../../advanced/player-holds), the items wait until the player has it back.

The third argument is a reason for administrators. It must not be blank and may have up to 255 characters.

## Results {#outcome}

![States of owed items. give stores them first, and the record waits. It is being delivered once the player is online and alive. If everything fits it is delivered; what does not fit waits again. After a crash or an error on the way the result is unclear, and an administrator decides.](./owed-states.svg)

| Result | Meaning |
|---|---|
| `DELIVERED` | The player has all items |
| `WAITING` | Some or all items are stored and will be delivered later |
| `UNCLEAR` | The delivery did not finish cleanly. The player may have some or all of the items |

In all three cases the framework is responsible for the items. Do not give them again, because the player would get them twice.

If the stage fails, look at the cause:

- [`CommitOutcomeUnknownException`](../../advanced/transactions#commit-outcome-unknown): the database did not confirm the write, so the items may be stored. Do not give them again either.
- Any other cause: the items were not stored. The log lists them.

If an item cannot be turned into text, `give` itself throws an `IllegalArgumentException`, and nothing is stored either.

The cause can be wrapped in a `CompletionException`. The example unwraps it with `getCause()`. Callbacks run on a framework thread, so do not wait in them. Use [`scheduler.global()`](../../advanced/scheduling/scheduler) for work on the server.

`deliver(player)` only delivers what your own module or plugin owes.

## Items returned by a container {#handler}

`owed.handler("reason")` works as the `undelivered` handler of a [container](../../advanced/ui/containers):

```java
ContainerSpec.storage(27)
        .disposition(Disposition.RETURN_TO_CONTRIBUTORS)
        .undelivered(owed.handler("trade window"))
        .build();
```

Items that no player put into the container are stored as well, but nobody receives them and the log shows a warning. Handle such items yourself. See [Who owns the items at the end](../../advanced/ui/containers#end).

## Crashes and several servers {#crashes}

If the server crashes during a delivery, nobody knows whether the player has the items. The framework keeps the record as unclear and never delivers it again by itself. An operator decides on the page that `/ul owed` opens <Badge type="info" text="7.18+" />, or with the `/ul owed` commands. `Deliver again` can give the player the items twice, and `Write off` cannot be undone, so the operator should ask the player first. See [Items owed to players](../../server/ui-and-items#owed-items).

In two cases items are lost or arrive in the wrong place, and the framework cannot notice it:

- Another plugin replaces the whole inventory after the player joins, for example to synchronize it between servers or to hide it until login. Items delivered before that are replaced too.
- Several servers share a database but not their inventories. The items go to whichever server the player joins next.

::: tip After a rename or removal
If your module is renamed or removed, its items are still delivered when the player joins. This requires at least one loaded module or plugin that injects `OwedItems`.
:::
