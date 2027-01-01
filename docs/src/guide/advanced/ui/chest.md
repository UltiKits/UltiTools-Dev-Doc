# Chest Screens

A `Grid` is a menu that looks like a chest: 1 to 6 rows of 9 slots, filled with icons that players can click. It works the same way in modules and in [external plugins](../external-plugin-api). See [obtaining the service](../ui-service#obtaining-the-service) for `UiService`.

- To let players put in or take out real items, see [storing real items](./containers).
- When a screen is made of many small parts that change, the [declarative GUI](../declarative-gui) is easier to write.

## Opening a menu {#menu}

<<< @/../examples/src/main/java/com/ultikits/docs/ui/KitMenu.java#menu

- Rows and columns in `set(row, column, icon, action)` start at 0. Pass `null` as the action for an icon that is only there to look at.
- An icon is an `ItemSpec`. Its name and lore are shown in the player's language. See [items](../../essentials/items).
- Players cannot take icons. Everything shown in the chest is a display copy.
- `click` has `viewer()` (the player who clicked), `slot()`, `kind()` (how they clicked) and `session()` (this screen).
- The screen has no timeout by default. Close it with `click.session().close()`.

Actions run on the server thread, so do not wait for a database in them. When an action throws a [`Refusal`](../exception-handling#refusals), the player sees its message in chat and the screen stays open. Any other exception is logged, and the screen also stays open.

::: warning Exceptions in callbacks are not shown
Only icon actions work this way. An exception in a `result()` callback is neither shown nor logged, and one in a container callback is only logged. Catch them yourself, send the `getText()` of a `Refusal` to the player, and log the others.
:::

## Asking before acting {#ask}

<Badge type="info" text="7.10+" /> `session.ask(...)` opens a dialog over the menu and brings the menu back afterwards:

<<< @/../examples/src/main/java/com/ultikits/docs/ui/KitMenu.java#ask

You can ask with any screen except another `Grid`. Do not use `ui.show` here. It ends the menu, and a bound container may end with it.

The menu comes back after the question has completed, so the callback can update the menu first and the player never sees the old picture. The answer is only what the player chose at that moment. Check the balance and the items again before you charge.

| What happens during the question | Result of the question | The menu |
|---|---|---|
| The player answers | `Completed` | Comes back |
| The player cancels, the question times out, or code closes it | `PLAYER`, `TIMED_OUT`, `CLOSED_BY_CODE` | Comes back |
| The menu asks another question | `REPLACED` | Comes back after the second question |
| This player cannot be shown the dialog | `UNSUPPORTED` | Stays on screen |
| The player dies, changes world or opens another inventory | `INTERRUPTED` | Ends with the same reason |
| The menu itself ends | Same as the menu | Ends |

- The menu's return can be refused, for example when another plugin cancels the open event. The menu then ends with `INTERRUPTED`, even if the question was answered.
- To open another plugin's menu in the callback, call `close()` on your menu first. Otherwise your menu covers it when it comes back.
- Give the question a short timeout. When another plugin's dialog covers it, the server is not told, and the question stays open until it times out, after 10 minutes by default.
- Real items stay in their bound container, and other viewers can keep using it. An item on the player's cursor returns to their inventory, and what does not fit drops at their feet.

## Updating the screen {#update}

`session.update(next)` replaces the content with a new `Grid`.

- The number of rows cannot change, or an `IllegalArgumentException` is thrown. The title can. The chest then reopens once, which does not end the session. While the player holds an item on the cursor, the new title waits.
- Pass the current value as a text argument, such as `counter.get()`, not `counter` itself. When the arguments look unchanged, the framework does not draw the icon again.
- Do not write to this screen's inventory directly. The change is gone at the next update, and a warning is logged.
- Slots bound to a container update by themselves.

A player may click while still seeing the old picture. The server then runs the action that is in that slot now. Confirm with `ask` before an action that cannot be undone.

## Paged lists {#paged}

<Badge type="info" text="7.10+" /> `PagedGrid` spreads a list over several pages:

<<< @/../examples/src/main/java/com/ultikits/docs/ui/WarpList.java#paged

- `area(row, column, rows, columns)` is where the entries go. `area` and `item` are required. The buttons and the page number are optional.
- Page numbers start at 1. A number out of range becomes the first or last page, and an empty list has one page.
- A slot that a page does not use shows what `frame` has there.
- The area, the buttons and the page number must not overlap or cover a slot that `frame` binds to a container. Otherwise `build()` throws an `IllegalArgumentException`.
- `item` and `indicator` run every time a page is drawn, so prepare slow data beforehand.

When the list changes, build it again in a task of the player and stay on the same page:

<<< @/../examples/src/main/java/com/ultikits/docs/ui/WarpList.java#refresh

Read the page number and update in the same task. If they run separately, a page turn in between is lost. Icon actions already run in such a task and can call `update` directly.

## Rapid clicks {#rapid-clicks}

By default, a second left click on the same slot within 250 milliseconds does nothing. Updating the screen does not restart this time. A double-click event never runs an action.

- For amount buttons and number pads, use `GridItem.of(icon, action).repeatable()` and add it with `set(GridSlot.of(row, column), icon)`. One double click then runs the action twice.
- The 250 ms check starts over on each new screen. To keep the second click of a pair from hitting the next screen, share one `ClickThrottle` <Badge type="info" text="7.10+" /> between the screens:

```java
private final ClickThrottle clicks = ClickThrottle.of(Duration.ofMillis(300));

private void buy(GridClick click) {
    if (!clicks.tryAcquire(click)) {
        return;
    }
    // Charge the player and hand out the item here.
}
```

Call it at the start of every action, including the one that opens the next screen. Keep it in a normal field, not a static one.

To measure the time between two clicks yourself, use `click.arrivedAtNanos()` <Badge type="info" text="7.10+" /> instead of reading the clock in the action.

## Items on the cursor {#cursor}

In any chest screen, players can pick up items from their own inventory. When the screen closes, the item on the cursor returns to the inventory, and what does not fit drops at their feet.

Before a screen opens, items on the cursor and in the 2×2 crafting grid are handled the same way. While a screen has a storage container bound, players cannot drop items outside the window, and the drop key does not work on the container's slots.

## Recognising your own screens {#own-screens}

<Badge type="info" text="7.10+" /> `ui.owns(inventory)` tells you whether an inventory is a chest screen that you opened. A login plugin can use it to block every other inventory:

```java
@EventHandler
public void onOpen(InventoryOpenEvent event) {
    if (isFrozen(event.getPlayer()) && !ui.owns(event.getInventory())) {
        event.setCancelled(true);
    }
}
```

It returns `false` for screens of other modules and plugins. Do not compare the class name of the inventory holder, because it changes. Dialogs have no inventory and do not fire this event.

## Troubleshooting {#troubleshooting}

| Symptom | Cause |
|---|---|
| A click does nothing | A second click within 250 ms, or a double click. See [rapid clicks](#rapid-clicks) |
| A click runs the action of another entry | The click arrived after an update. See [updating the screen](#update) |
| The log says slots of a screen were changed | Another plugin sorts open inventories. Make it skip the screens of the module or plugin named in the warning |
| The screen flickers | The framework refused the click, and the client had already drawn its own guess. This is normal |
| The menu ends with `INTERRUPTED` as soon as it opens | Another plugin cancelled the open event, or the player is dead. Check [`closeCause()`](../ui-service#close-reasons) |
