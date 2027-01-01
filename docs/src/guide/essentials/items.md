# Items {#items-and-item-storage}

Describe an item with `ItemSpec`, then let `ItemRenderer` create the `ItemStack` in the player's language. Menu icons are `ItemSpec`s as well.

Modules and [external plugins](../advanced/external-plugin-api) use the same API.

## Describing an item

<<< @/../examples/src/main/java/com/ultikits/docs/items/ShopItems.java#describe

An `ItemSpec` never changes after it is built. You can keep it in a constant and share it between threads. To get a modified copy, call `toBuilder()`.

Methods of the builder:

| Method | Effect |
|---|---|
| `amount(int)` | Amount from 1 to 99, 1 by default |
| `name(...)` | Name |
| `addLore(...)` | Adds one lore line |
| `lore(List)` | Replaces all lore lines |
| `model(Key)` | Item model |
| `glint(Boolean)` | Turns the enchantment glint on or off without adding an enchantment |
| `tooltipHidden(true)` | Hides the whole tooltip, including name and lore |
| `hiddenInTooltip(Set)` | Hides only some lines of the tooltip, such as attributes |
| `data(type, value)`, `remove(type)` | Sets or removes another Paper data component |
| `marker(key, type, value)` | Writes persistent data, for example to recognize the item later |

Pass `null` to `name`, `model` or `glint` to restore the default. A value passed to `data` is not translated. Pass an object that will not change. Name, lore, model, glint and tooltip have their own methods and cannot be set with `data`.

## Names and lore

Names and lore lines are `Text`, written like [messages](./messages):

```java
.name(messages.key("shop.diamond.name"))
.addLore(messages.key("shop.diamond.price"), Arg.number("price", 100))
```

- Language files use MiniMessage, not `&` color codes. To accept `&` in text that the server owner writes in a config file, use [`ConfigText`](./messages#config-text).
- Lore is upright by default. Write `<i>` in the text to make it italic.
- If a text key does not exist, the key itself is shown and a warning is logged.
- A player head with a profile can be renamed too. Your name takes precedence over the name in the profile.

## Rendering

Inject `ItemRenderer` to create the item and hand it over:

<<< @/../examples/src/main/java/com/ultikits/docs/items/ShopItems.java#give

- The item contains only one language. Render it again for a player with another language.
- `render(spec, locale)` uses a given language.
- Every call returns a new `ItemStack`, which you may change.
- The amount is not lowered to the stack limit. An item that stacks to 16 with an amount of 99 stays at 99.
- Rendering needs a running Paper server. It works on any thread.

The example delivers with [`OwedItems`](./item/owed-items), so nothing is lost if the player is offline or the inventory is full. If you call `inventory.addItem(...)` directly, handle its return value. It holds the items that did not fit, and ignoring it loses them.

### Rendering failures {#rendering-failures}

If `ItemSpec.builder(Key)` names an item that does not exist, the `IllegalArgumentException` comes only from `render`. The same applies to component values beyond Paper's limits, such as too many lore lines. If the item comes from a server owner's config, render it once when you read the config.

## Showing item names {#item-names}

As of v7.17.0, `ItemNames` gives you Minecraft's own item names in the player's language. Modules and external plugins use it the same way. The API is still experimental.

```java
// On a component page, inside the build method. Action is the page's action type
Node.<Action>text(ItemNames.of(item, scope)).overflow(Node.Overflow.ELLIPSIS)

// Elsewhere, for example in the text of a dialog
Component name = ItemNames.of(item, player);
```

- If a player or plugin has named the item, that name keeps its text, colors and bold. Italics and other formatting are dropped. If the name contains a character the panel fonts cannot draw, such as Arabic, the whole page becomes a plain dialog.
- Enchanted books, music discs, goat horns, banner patterns and smithing templates only have their general name, such as "Enchanted Book". Names changed by a client resource pack are not followed.
- If the server owner set a fixed `language`, item names use it.
- The first time a language is needed, the server [downloads its names](../server/ui-and-items#item-names) in the background, and the method does not wait. Names are English until then, if the download fails, or if the server owner turned it off. An open page does not change. Open it again to see the translated names.
- Languages that the panel fonts mostly cannot draw, such as Arabic and Thai, always use English.
- Translated names can be longer than English ones. Leave room, or use an ellipsis as above.

## Pages {#pages}

| Page | Question it answers |
|---|---|
| [Owed Items](./item/owed-items) | What to do when the player is offline or the inventory is full |
| [Storing Items](./item/storage) | How to store items in the database, and what to do when they cannot be read |
| [Registering Recipes](./item/recipes) | How to add crafting recipes that disappear when the module unloads |
| [Storing Real Items](../advanced/ui/containers) | How players put items into a screen and take them out |

## Version marks {#version-marks}

A mark such as `7.10+` shows the version in which a feature appeared. Everything without a mark is available from 7.0. A module that uses a marked feature must declare that version in `api-version`, for example `71000` for 7.10.0.

## Where old links lead {#moved}

Old links take you to the new place automatically. If that does not happen, follow the link here:

| Former section | New place |
|---|---|
| Items owed to players | [Owed Items](./item/owed-items){#owed-items .moved-anchor} |
| Crashes and several servers | [Crashes and several servers](./item/owed-items#crashes){#owed-items-crashes .moved-anchor} |
| Where the records are | [Items owed to players](../server/ui-and-items#owed-items){#owed-items-storage .moved-anchor} |
| Storing items | [Storing Items](./item/storage){#storing-items .moved-anchor} |
| Damaged data and empty storage | [Read failures](./item/storage#damaged){#or-throw .moved-anchor} |
| Stored-item limitations | [Limits](./item/storage#limits){#stored-item-limitations .moved-anchor} |
| Registering recipes | [Registering Recipes](./item/recipes){#registering-recipes .moved-anchor} |
