---
description: "Take a player's inventory and experience for a minigame or arena, and give them back unchanged, even after a quit, a crash or an unload."
---

# Player Holds <Badge type="info" text="7.14+" />

When a minigame or an arena starts, it has to take the inventory and the experience of a player, and give them back unchanged at the end. `PlayerHolds` does this. The things also come back if the player quits, the server crashes or the module is unloaded, and you write no code for saving and restoring.

Modules and external plugins can both use it.

::: danger Give back before you send a player to another server
Plugins that clear whole inventories or synchronize them between servers do not know that something is being kept, and the player can lose it. If each world has its own inventory, teleport first and then take, and give back first and then teleport.
:::

## Basic Usage {#basic-usage}

Inject `PlayerHolds`. Call `take` at the start and `giveBack` at the end:

<<< @/../examples/src/main/java/com/ultikits/docs/holds/ArenaCommand.java

| Method | What it does |
|---|---|
| `take(player, parts...)` | Takes the named parts and empties them. If they cannot be kept, it throws a [`Refusal`](#refusals) and changes nothing |
| `giveBack(player)` | Gives everything back. Returns `true` if you hold nothing of this player any more |
| `isHeld(player)` | Whether you are keeping anything of this player |

| Part | What is taken |
|---|---|
| `INVENTORY` | The whole inventory, with armor and offhand |
| `EXPERIENCE` | Level, progress and total experience |

- Name all parts in one call. A second call raises no error and keeps the first originals, but the code after it runs again, so check `isHeld` first. If you hold only some of the parts, it throws `IllegalStateException`.
- `take` and `giveBack` close the open screen of the player. Items on the cursor go back into the inventory first.
- Call all methods on the server thread.
- Health, potion effects, game mode, ender chest and location are not kept. Handle them yourself.

### Modules {#modules}

Write `api-version: 71400` in `plugin.yml`. See [Version selection by API level](./module-versioning#version-selection-by-api-level).

### External Plugins {#external-plugins}

Components inject it as usual. In the main class, get it after `connect`:

<<< @/../examples/src/main/java/com/ultikits/docs/holds/ArenaPlugin.java#plugin

Write `depend: [UltiTools]` in `plugin.yml`. Your plugin is then disabled first, while the inventory still has the items of the game, and you can clear it safely. Without it, your `onDisable()` can run after the hand-back and clear what belongs to the player.

## Items Gained During the Game {#void}

The hand-back replaces the whole inventory. It does not merge the two. Items picked up in the game, vote rewards and items from `/give` are gone. Do not use holds where players keep what they gain, such as a login screen or a staff mode.

Hand out prizes as [owed items](../essentials/items#owed-items). They wait until the player has their own inventory again:

<<< @/../examples/src/main/java/com/ultikits/docs/holds/Prizes.java#prize

Items of the game can also be carried out. If that is not allowed, block dropping items and putting them into ender chests and other containers.

## Calls in Events {#events}

If you call these methods directly in an event, the server can finish the event with the wrong inventory, even if you cancel it. There are two cases:

| Event | What to do |
|---|---|
| `PlayerInteractEvent`, `PlayerInteractEntityEvent`, `PlayerInteractAtEntityEvent` | Call `setCancelled(true)` first, then the method |
| Every other event about items or screens, such as dropping, placing, eating, shooting, picking up, clicking, dragging and closing a screen | Call the method on the next tick. Cancel the event too if it should have no effect |

If you call `take` at once in an event about closing a screen, it can also throw `IllegalStateException`.

<<< @/../examples/src/main/java/com/ultikits/docs/holds/ArenaListener.java#events

`map` in the example is a class of your own that knows where the arena is.

## When Things Are Given Back {#give-back}

| Situation | When the player gets everything back |
|---|---|
| You call `giveBack` | At once |
| You call `giveBack` while the player is dead | On the respawn. The call returns `false` |
| The player quits | At the end of `PlayerQuitEvent`, before the server saves the player |
| Your module unloads or fails to start, or your plugin is disabled or disconnects | On the next tick |
| The server stops | After all modules and plugins have ended, before the server saves the players |
| The server crashes | On the next join, even if your module has been removed |

Your own clean-up code runs first. Quit listeners, `onUnregister()`, `@PreDestroy` and `onDisable()` can clear the inventory as usual, because it is still the one of the game.

::: danger Do not clear inventories in a quit listener at MONITOR priority
The player may already have their own things back by then, and you would delete those.
:::

### Deaths {#deaths}

A death does not end the hold. The player respawns in the game. To end the game on a death, give back in the death event:

<<< @/../examples/src/main/java/com/ultikits/docs/holds/ArenaListener.java#death

The example has taken both the inventory and the experience. If you took only one of them, clear only that part of the drops. The other belongs to the player.

### New Versions of a Module {#new-versions}

When a new version of your module replaces the running one, nothing is given back. The new version goes on keeping it. When it starts, end the games that it does not continue:

<<< @/../examples/src/main/java/com/ultikits/docs/holds/ArenaListener.java#replaced

### Crashes {#crashes}

After a crash, players get their things back when they join, before your `PlayerJoinEvent` listeners run (except those at `LOWEST` priority). UltiTools does not move the player, who may still stand in the arena, so send them away:

<<< @/../examples/src/main/java/com/ultikits/docs/holds/ArenaListener.java#join

## Refusals {#refusals}

If something cannot be kept safely, `take` changes nothing and throws a `Refusal` with a text for the player. In commands and menu buttons, UltiTools [shows it for you](./exception-handling#refusals). In listeners and scheduled tasks, catch it and send it yourself, like `onSign` above.

| Reason | What the player sees |
|---|---|
| Another module or plugin is keeping things of this player | Not possible now: `<owner>` is still keeping your things. Leave there first. |
| The player is dead | Not possible while you are dead. |
| Items on the cursor or in the open screen do not fit into the inventory | Your inventory has no room for what you are holding or have in an open screen. Make room first. |
| An item cannot be stored | The item in slot `<slot>` of your inventory cannot be kept safely. Put it into a chest first. |
| The server does not save players, for example with `players.disable-saving: true` in `spigot.yml` | Not possible now: this server is not saving your inventory. Tell an administrator. |
| An earlier hold cannot be read | Your things are being kept, but could not be given back. They are not lost. Tell an administrator. |

Only one module or plugin can hold a player at a time. Two games of the same module share one hold. When one gives back, the other holds nothing either.

## Limitations {#limitations}

- The more data an inventory has, the longer `take` needs. A full inventory of shulker boxes with written books can stop the server for more than a second.
- Items that a screen of another plugin returns later go into the inventory that the player has then.

### Items From Others {#deliveries}

While you hold an inventory, this happens to items that others want to give the player:

| Delivery | Result |
|---|---|
| `OwedItems` of anybody | They wait and are given after the hand-back |
| `UiService.deliver` and `canDeliver` of another module or plugin | Everything counts as undelivered, and `canDeliver` returns `false` |
| A container of another module or plugin that returns items | They go to its undelivered handler |
| Your own `deliver` and containers | They go into the inventory of the game and are gone with it |

### Your Own Containers {#containers}

If a [`SlotContainer`](./ui-service) of yours has things that belong to the player, end it before you call `take`. Otherwise what it returns is gone with the inventory of the game.

Some containers outlast the game, such as the chest of a team. Items that players put in during the game no longer belong to them afterwards. When the container ends, its undelivered handler gets these items with the all-zero UUID `00000000-0000-0000-0000-000000000000`. Discard them there:

<<< @/../examples/src/main/java/com/ultikits/docs/holds/TeamChests.java#chest

Without this check, `owed.handler` stores a record that belongs to nobody and logs a warning.

### Where It Is Stored {#storage}

What is kept is in the save file of the player, together with the inventory. There is no table and no setting. After a crash, the file therefore has the state from before or from after `take`, never half of it.

If a record is damaged or was written by a newer version, UltiTools cannot read it. It changes neither the record nor the inventory, and `take` is refused for this player. For what server owners can do, see [Holds That Cannot Be Read](../server/player-features#unreadable-hold).

## Where Old Links Went {#moved}

Two sections for server owners moved to another page. Old links take you to the new place by themselves. If one does not, look it up here.

| Now on | Old heading |
|---|---|
| Player Feature Settings | [Unreadable Holds](../server/player-features#unreadable-hold){#unreadable .moved-anchor}, [Downgrades](../server/player-features#downgrade){#downgrades .moved-anchor} |
