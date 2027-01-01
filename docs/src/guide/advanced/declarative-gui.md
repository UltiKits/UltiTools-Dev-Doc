# Declarative GUI

A declarative GUI is also a chest screen. You write what should be shown right now. When the data changes, the content is built again, and you do not have to find the slots to update.

- For fixed content, or only page turning, use a [chest screen](./ui/chest). It needs less code.
- When a screen has several parts that change on their own, or parts that you want to reuse in other screens, use this page.

It works the same way in modules and in [external plugins](./external-plugin-api). The classes on this page are still experimental, and later 7.x versions may change them.

## A first screen {#first}

<<< @/../examples/src/main/java/com/ultikits/docs/declarative/MyFirstGui.java

```java
// Call this on the server thread.
GridSession session = new MyFirstGui(ui, scheduler, player).open();
```

- Both `UiService` and `Scheduler` can be injected. See [obtaining the service](./ui-service#obtaining-the-service).
- The number of rows is 1 to 6. The title and the rows cannot change later.
- Calling `open()` outside the server thread throws an `IllegalStateException`. Calling it while the screen is open returns the same session.
- To know when the screen closes, override `onGuiClose(result)`. Wait until it has run before you open the page again.

## Every widget needs a slot {#slots}

A `Container` does not arrange its children. Widgets without `.slot(...)` all land in slot 0, where the later ones cover the earlier ones. The log shows only one warning:

![Widgets A, B and C without a slot. In a Container they all land in slot 0 and only C is left. In a GridView they are placed one after another.](./declarative/slots.svg)

Slots start at 0 and count from left to right, then from top to bottom. The first slot of the second row is 9.

For a list, use a `GridView`. It gives each item a slot:

```java
GridView.<ItemSpec>builder()
        .startSlot(10)
        .columns(7)
        .items(pageItems, item -> ItemDisplay.builder(item).build())
        .build()
```

- Each item has exactly one slot. If an item contains several icons, they all end up in that slot.
- A `.slot(...)` on an item has no effect. It is overwritten, and a warning is logged.
- Items outside the chest are not shown, and only a warning is logged. Cut the list to the current page first.

## Widgets {#widgets}

| Widget | What it is for | Common settings |
|---|---|---|
| `Container` | Puts several widgets together | `child`, `children` |
| `TextButton` | A button of coloured glass | `text`, `color`, `slot`, `lore`, `onClick` |
| `ItemDisplay` | Shows an item that can also be clicked | `builder(ItemSpec)`, `slot`, `onClick` |
| `GridView` | Arranges a list | `startSlot`, `columns`, `items` |
| `ItemSlotArea` | Shows the real items of a container | `startSlot`, `count`, `mode` |
| `Navigator` | Switches between pages | See [switching pages](#navigation) |

- `color` is one of `WHITE`, `ORANGE`, `MAGENTA`, `LIGHT_BLUE`, `YELLOW`, `LIME`, `PINK`, `GRAY`, `LIGHT_GRAY`, `CYAN`, `PURPLE`, `BLUE`, `BROWN`, `GREEN`, `RED` and `BLACK`. A wrong name shows plain glass and no error.
- `onClick` can take a `click` with the same content as in a [chest screen](./ui/chest#menu). It can also throw a `Refusal`.
- Add `repeatable()` to buttons for rapid clicks. See [rapid clicks](./ui/chest#rapid-clicks).
- There is no method to set a background. Add an `ItemDisplay` to each empty slot and use the same `ItemSpec` for all of them.

### Real items {#real-items}

An `ItemSlotArea` is read-only by default. To let players put in and take out items, you must set `mode(BindingMode.EDITABLE)`:

```java
ItemSlotArea.builder(container)
        .startSlot(0)
        .count(27)
        .mode(BindingMode.EDITABLE)
        .build()
```

Do not put it into an item of a `GridView`. See [storing real items](./ui/containers) for how to create a container and who owns the items after the screen closes.

## Changing the content {#state}

The data of a widget lives in its `State`. Change it in `setState`, and the framework then calls `build` again:

<<< @/../examples/src/main/java/com/ultikits/docs/declarative/CounterWidget.java

<<< @/../examples/src/main/java/com/ultikits/docs/declarative/CounterState.java

Data that only one page uses can simply be a field of the page class. Change it with `setState` as well.

- The code in `setState` runs at once, and the screen updates shortly after. When you get data on another thread, switch to the server thread first:

  ```java
  scheduler.entity(player).run(() -> setState(() -> homes = loaded));
  ```

- One `setState` builds the whole page again. Do not query a database or do slow calculations in `build`.

### Giving list items a key {#keys}

When each item of a list has its own `State`, and the list can grow, shrink or change order, give each item a key that stays the same:

```java
ItemDisplay.builder(shopItem.display())
        .key(shopItem.id())
        .build()
```

Without keys, items are matched by position. After a change of order, the state ends up on another item, and there is no error.

## Switching pages {#navigation}

A `Navigator` switches between pages in the same chest:

```java
Map<String, RouteBuilder> routes = new HashMap<>();
routes.put("home", context -> new HomePageWidget());
routes.put("settings", context -> new SettingsPageWidget());
return new Navigator("home", routes);
```

To go to another page from inside a page:

```java
NavigatorState navigator = Navigator.of(context);
if (navigator != null) {
    navigator.push("settings");
}
```

- `pop()` goes back one page and does nothing on the last one. `pushReplacement(name)` replaces the current page.
- A page name that does not exist throws an `IllegalArgumentException`.
- `Navigator.of(context)` returns `null` when the widget is not inside a `Navigator`.

## Complete example: a shop {#shop}

The goods are shown in pages of up to 4 rows with 7 items each. Click an item to select it, then click to buy it. Buying only sends a message here. It does not charge the player or give an item.

::: details Show the code
<<< @/../examples/src/main/java/com/ultikits/docs/declarative/ExampleShopPage.java
:::

To ask the player before buying, use [`click.session().ask(...)`](./ui/chest#ask) <Badge type="info" text="7.10+" />.

## Troubleshooting {#troubleshooting}

| Symptom | Cause |
|---|---|
| Only one widget is shown | The others have no slot. See [every widget needs a slot](#slots) |
| The screen keeps its old content | `build` threw an exception, and the log has `Error executing GUI frame task`. Or the data was changed without `setState` |
| `RenderDepthExceededException` | Widgets are nested more than 64 levels deep. Usually a widget creates itself in its own `build` |
| A button is plain glass | The `color` name is wrong |

## Where old links lead {#moved}

When you follow an old link, the page moves you to the new place by itself. If it does not, use this table:

| Old section | Where it is now |
|---|---|
| What changes in 7.0 | [A first screen](#first){#what-changes-in-7-0 .moved-anchor} |
| 1. Introduction | [Declarative GUI](#declarative-gui){#_1-introduction .moved-anchor} |
| Key benefits | [Declarative GUI](#declarative-gui){#key-benefits .moved-anchor} |
| 2. Core concepts | [Changing the content](#state){#_2-core-concepts .moved-anchor} |
| 2.1 Widget | [Widgets](#widgets){#_2-1-widget .moved-anchor} |
| 2.2 State | [Changing the content](#state){#_2-2-state .moved-anchor} |
| 2.3 BuildContext | [Switching pages](#navigation){#_2-3-buildcontext .moved-anchor} |
| 3. Getting started | [A first screen](#first){#_3-getting-started .moved-anchor} |
| 3.1 Create a simple GUI | [A first screen](#first){#_3-1-create-a-simple-gui .moved-anchor} |
| 4. Widget reference | [Widgets](#widgets){#_4-widget-reference .moved-anchor} |
| 4.1 Container | [Widgets](#widgets){#_4-1-container .moved-anchor} |
| 4.2 TextButton | [Widgets](#widgets){#_4-2-textbutton .moved-anchor} |
| 4.3 ItemDisplay | [Widgets](#widgets){#_4-3-itemdisplay .moved-anchor} |
| 4.4 GridView | [Every widget needs a slot](#slots){#_4-4-gridview .moved-anchor} |
| 5. State management and interaction | [Changing the content](#state){#_5-state-management-interaction .moved-anchor} |
| Example: simple counter | [Changing the content](#state){#example-simple-counter .moved-anchor} |
| 6. Advanced topics | [Giving list items a key](#keys){#_6-advanced-topics .moved-anchor} |
| 6.1 Importance of SlotKey | [Giving list items a key](#keys){#_6-1-importance-of-slotkey .moved-anchor} |
| 6.2 Navigation and routing | [Switching pages](#navigation){#_6-2-navigation-routing .moved-anchor} |
| 6.3 Performance tips | [Changing the content](#state){#_6-3-performance-tips .moved-anchor} |
| 6.4 Maximum tree depth | [Troubleshooting](#troubleshooting){#_6-4-maximum-tree-depth .moved-anchor} |
| 7. Full example: shop page | [Complete example: a shop](#shop){#_7-full-example-shop-page .moved-anchor} |
