# Storing Real Items

This page shows how to let players put real items into a chest screen and take them out, for example in a backpack, a trade window or a sell box. For menus whose icons are only clicked, see [Chest Screens](./chest).

Real items live in a `SlotContainer`, and a grid binds its slots to that container. The container is separate from the screen: several players can view one container, and after the screen closes the container still has to decide who owns the items. A mistake there loses items, so read [Who owns the items at the end](#end) first.

Modules and [external plugins](../external-plugin-api) use the same API. [Obtaining the service](../ui-service#obtaining-the-service) shows how to get the `UiService` and `OwedItems` used in the examples.

## Sell box: return on close {#return}

The player puts items in and clicks a button to sell them. If they close the screen without clicking it, they get the items back:

<<< @/../examples/src/main/java/com/ultikits/docs/ui/SellBox.java#sell

- `bindRange(row, column, count, container, firstIndex, mode)` binds a run of slots. Rows, columns and indexes start at 0.
- `BindingMode.EDITABLE` lets the viewer put items in and take them out. `BindingMode.VIEW` only shows them.
- `drain()` takes every item and ends the container. The items are yours from then on, and the framework no longer returns them. The list contains empty slots; remove them before you work out a price.
- `returnDuringQuit(true)` <Badge type="info" text="7.10+" /> gives a quitting player the items before the server saves their data. Without it, those items go to the `undelivered` handler. What does not fit, and everything of a player who quits while dead, goes there too.
- `pay` returns `false` only if the seller was certainly not paid, and only then are the items given back. If it throws an exception, the money may already have been paid, so the example only logs it and an administrator decides. Giving the items back after every exception could leave the player with both the money and the items.

## Trade: two viewers {#trade}

Each player has a container. Bind their own as `EDITABLE` and the other one as `VIEW`. When both have confirmed, the items are swapped:

<<< @/../examples/src/main/java/com/ultikits/docs/ui/Trade.java#trade

- Create the containers with `endWhenUnviewed(false)`, and call `end()` on both when either session ends. `returnDuringQuit(true)` alone is not enough. It does not end a container that someone else still views or that has `endWhenUnviewed(false)`, so the player who quit would not get the items back.
- In the example, both players get their own items back when either of them closes the screen, quits or dies.
- Confirming locks a player's own items. When either offer changes, both have to confirm again. Otherwise the player who confirmed first may not get what they saw.

## Backpack: save on close {#commit}

The items of a backpack belong in the database. Use `COMMIT` and supply a store:

<<< @/../examples/src/main/java/com/ultikits/docs/ui/Backpacks.java#open

These are the two methods of the store. When reading fails, let the stage fail. Do not treat it as an empty backpack, because the next save would overwrite the stored items:

<<< @/../examples/src/main/java/com/ultikits/docs/ui/BackpackStore.java#load

<<< @/../examples/src/main/java/com/ultikits/docs/ui/BackpackStore.java#save

`baseline(...)` holds the items that are already there on opening. They belong to no player. The list must be as long as the container; `ItemStackUtils.toSlots` fills it up. [Storing Items](../../essentials/item/storage) explains how items become text.

The example does not save while the backpack is open. After a server crash, items put in since it was opened can be lost, and items taken out can exist twice. [Errors, quitting and crashes](#failures) explains why. To limit the damage, set a flag in `onChange` and call `commit()` at intervals.

### Answers of the store {#store-answers}

| Answer | When to use it | Result |
|---|---|---|
| `StoreAnswer.written()` | The items are stored | Done |
| `StoreAnswer.refused(current)` | Nothing was written and nothing will be | The container takes over `current`, and players get back what they put in |
| `StoreAnswer.unknown(cause)` | You cannot tell whether it was written | The container becomes `FAILED`, nothing is returned, and your store is responsible for the items |

- `current` must be as long as the container. Any other length counts as `unknown`, and nothing is returned.
- After `refused`, items that a player has already taken out are not reclaimed. If `current` still contains them, they exist twice.
- A stage that fails or answers after the commit timeout also counts as `unknown`. The timeout is 30 seconds. Change it with `commitTimeout`, up to 10 minutes.
- After `unknown`, keep a record from which the items can be restored. The example writes them to the log.
- If nobody put anything in or took anything out, the store is not called.

The store is called on the server thread, also during an unload. Move the database write to another thread, and do not wait for the server thread to complete the stage.

## Who owns the items at the end {#end}

By default a container ends as soon as no screen shows it. Its `disposition` then decides about the items:

![Who owns the items after a container ends. COMMIT: written means stored, refused returns what players put in, unknown or a timeout returns nothing and leaves the items with your store. RETURN_TO_CONTRIBUTORS: items put in by a player go back to that player, and items put in by nobody go to the handler with the nil UUID.](./container-end.svg)

- Players get back the net amount: what they put in minus what they took out. Moving items inside the container earns nothing extra. Items a player has already taken out are not reclaimed.
- If one player takes out an original item and another puts in a similar one, the second item replaces the original and is not returned.
- `drain()` skips all of this. The items belong to the code that called it.

::: danger Items that no player put in
When a `RETURN_TO_CONTRIBUTORS` container ends, what is left of `baseline(...)` goes to the `undelivered` handler with the nil UUID (all zeros). Delivering to that UUID reaches nobody.
:::

Handle this case in your own handler:

```java
.undelivered((playerId, items) -> {
    if (playerId.equals(new UUID(0, 0))) {
        keepForOwner(items); // Belongs to no player. You decide where it goes.
    } else {
        mailTo(playerId, items);
    }
})
```

`owed.handler("reason")` stores such items, but nobody receives them and the log shows a warning. If the initial items should be returned to a player, pass them with `initial(playerUuid, items)`. They then count as put in by that player.

### Errors, quitting and crashes {#failures}

| Case | What happens to the items |
|---|---|
| A player quits and nobody else is viewing | The container ends and is saved or returned. Items owed to that player go to `undelivered`; with `returnDuringQuit(true)` they first go back into the inventory |
| A player quits while someone else is viewing, or with `endWhenUnviewed(false)` | The container does not end and keeps the items until the last viewer closes it or you call `end()` |
| The server crashes | The contents are only in memory, and the server saves inventories separately. Without a commit, items put in can be lost, and items taken out can exist twice |
| Your code throws an exception after `drain()` | The framework returns nothing. Give the items back or log them for an administrator |
| The `undelivered` handler throws an exception | The items are not handed over again, and the log does not list them. Store them first in the handler |
| The store throws an exception | It counts as `unknown` |

### Opening another screen {#open-another-screen}

`ui.show` replaces the player's current screen. If they are the only viewer of the container, the container ends, and its items are committed or returned.

- To ask one question, use [`session.ask(...)`](./chest#ask) <Badge type="info" text="7.10+" />. The container stays open.
- To switch to another grid, bind the same container in the new grid. It does not end.
- In all other cases, create the container with `endWhenUnviewed(false)` and call `end()` or `drain()` yourself. If you forget, the items stay in memory.

A container that was never shown does not end by itself. The backpack example checks `isViewed()` in the result for this reason: the player may leave while the items are being read.

## Opening a container by key {#by-key}

<Badge type="info" text="7.10+" /> `ui.container(key, loader)` keeps one container per key. Two players who open the same backpack see the same items and cannot save two different copies.

- If the container is open, it is returned and `loader` is not called. It may be saving (`COMMITTING`) or already `FAILED`; check `state()`.
- If the previous container was closed and its last save is still running, the call waits for it and then calls `loader`.
- If the last save timed out and the store has still not answered, the call fails with `CommitPendingException`. The key opens again once the store answers, so give your write its own time limit to make sure it always completes.
- After an `unknown` answer, `loader` is still called. It has to find out what was really stored.
- `loader` runs on the server thread. The framework sets no time limit on loading.

`ui.findContainer(key)` only looks for a container that is already open.

A key is private to your module or plugin and to one server. If several servers share a database, your store has to detect an outdated write itself and answer `refused`. See [Sharing a database between servers](../../essentials/data/shared-database).

If you call `ui.container(spec)` without a key, do not open two containers for the same data. Wait until the old one has been committed, then load again.

## Delivering items {#deliver}

`ui.deliver(player, items)` puts items into the inventory and drops the rest at the player's feet. No other player can pick up these drops. Hoppers and mobs that collect items can, and the drops despawn as usual.

If you take payment before you give the items, first check that they fit <Badge type="info" text="7.10+" />:

```java
if (!ui.canDeliver(player, goods)) {
    return; // Ask the player to make room. Nothing was charged.
}
if (!charge(player, price)) {
    return; // Certainly not charged.
}
ui.deliver(player, goods).thenAccept(delivery -> {
    if (!delivery.undelivered().isEmpty()) {
        owed.give(player.getUniqueId(), delivery.undelivered(), "shop");
    }
});
```

If `charge` throws an exception, you cannot tell whether the player was charged. Do not give the items then, and log it for an administrator.

`canDeliver` reserves no space, so you still have to handle `undelivered()`. Items count as undelivered in these cases:

| Case | What to do |
|---|---|
| The player has left | Store the items and give them later |
| From about one second after a death until the respawn, and during the end credits | Give them after the respawn |
| Another plugin refuses the dropped item | Store the items and give them later |
| The player's inventory is [held](../player-holds) | Give them after the player has the inventory back |
| The player left and joined again, and you still use the old `Player` | After asynchronous work, get the player again with `Bukkit.getPlayer(uuid)` |

`isOnline()` of the old `Player` object still returns `true`, so it does not help. To deliver from a respawn listener, submit the work with `scheduler.entity(player).run(...)`.

You can leave all of these cases to [`OwedItems`](../../essentials/item/owed-items), which waits for the right moment.

## Restricting what goes in and out {#policy}

`policy(...)` decides about every transfer:

```java
ContainerSpec.storage(27).policy(request -> switch (request.kind()) {
    case PUT_IN -> request.item().getType() == Material.BEDROCK
            ? TransferDecision.refuse(Text.plain("Bedrock is not allowed here"))
            : TransferDecision.allow();
    case TAKE_OUT -> TransferDecision.allow();
    default -> TransferDecision.refuse(); // Kinds that may be added later
})
```

`TransferDecision.allowAtMost(amount)` allows part of it. The policy runs on the server thread and must not wait. If it throws an exception, the transfer is refused.

- A policy may call `session.close()` and the container's `end()`. They take effect after the current gesture.
- It must not call `setReadOnly`, `load`, `commit`, `drain` or `player.closeInventory()`.
- Do not change the player's inventory or cursor in a policy or in `onChange`. Such changes are overwritten.

`onChange` runs after each transfer. An exception it throws is only logged.

## More gestures {#gestures}

Three gestures are off by default. Turn them on with `allowGestures(...)`:

| Gesture | Action |
|---|---|
| `COLLECT_TO_CURSOR` | Double-click to collect similar items on the cursor |
| `OFFHAND_SWAP` | Swap the item in the slot with the offhand |
| `CROSS_DRAG` | Drag across the container and the player's inventory at once |

Each of them happens completely or not at all. If the policy refuses one step or allows only part of it, nothing changes.

::: warning Inventory writes are separate steps
The cursor, the inventory and the offhand are written one after another. If the server throws an exception in between, items can be lost or duplicated. Paper does not do this in normal operation.
:::

## Editing copies {#template}

In a kit editor, players should put in copies and not their own items. Use `ContainerSpec.template(size)`. It has no disposition and no store. Read `contents()` to save the kit.

## Unload and server stop {#unload}

When a module unloads, an external plugin disconnects or the server stops, the framework first ends your containers and waits for the store. Your own cleanup code runs after that. The wait is about 10 seconds in total. A write without an answer by then counts as `unknown`.

Keep the connections and thread pools of the store open until then. A module may close them in `onUnregister()`, an external plugin after `UltiToolsAPI.disconnect(this)`. Do not rely on the server thread during this time, because it is waiting for your store.

## Troubleshooting {#troubleshooting}

| Symptom | Cause |
|---|---|
| The contents are gone after a confirmation dialog opens | `ui.show` replaced the screen and the container ended. See [Opening another screen](#open-another-screen) |
| Items are duplicated | Another plugin re-allowed a cancelled click and moved the display copy in the screen. That plugin should skip screens for which [`ui.owns(...)`](./chest#own-screens) is true |
| Nothing was returned after a failed save | The store answered `unknown`, or the list in `refused` has the wrong length |
| `IllegalStateException` | The container was used off the server thread, or it has already ended |
| Nothing can be put into or taken out of any container | A server fork returns a new object from every `getOpenInventory()` call, so the framework sees a different screen. Use Paper |
| Similar items arrive in several stacks | The handler receives stacks within the item's stack limit. Add them up if you need a total. The amounts in `changes()` are not split |
