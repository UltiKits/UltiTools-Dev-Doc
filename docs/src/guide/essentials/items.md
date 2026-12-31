# Items and Item Storage

As of v7.0.0, a module or connected external plugin describes an item with `ItemSpec` and turns it into an `ItemStack` with the framework's `ItemRenderer`, in the viewer's language. Both are in the package `com.ultikits.ultitools.item` and build on Paper's data components. `ItemStackUtils` still stores item arrays as strings; it writes Base64-encoded Paper item bytes and keeps reading the legacy Bukkit object streams.

## Describing an item

`ItemSpec` describes an item without creating a stack and without fixing a language. Start a builder from a `Material` or an item key, set what you need and call `build()`:

```java
ItemSpec spec = ItemSpec.builder(Material.DIAMOND)
        .amount(3)
        .name(messages.key("shop.diamond.name"))
        .addLore(messages.key("shop.diamond.price"), Arg.string("price", "100"))
        .glint(true)
        .build();
```

`messages` is your module’s or connected plugin’s injected `Messages` service; see [Messages and Languages](/guide/essentials/messages).

The builder offers these attributes:

| Builder method | Effect |
|---|---|
| `amount(int)` | Stack size, 1 to 99; the default is 1 |
| `name(MessageKey, Arg...)`, `name(Text)` | The item name; `null` clears it |
| `addLore(MessageKey, Arg...)`, `addLore(Text)` | Appends one lore line |
| `lore(List<? extends Text>)` | Replaces all lore lines |
| `model(Key)` | The `ITEM_MODEL` component; `null` clears it |
| `glint(Boolean)` | Forces the enchantment glint on or off without adding an enchantment; `null` keeps the item's default |
| `tooltipHidden(boolean)` | Hides the whole tooltip, name and lore included |
| `hiddenInTooltip(Set<? extends DataComponentType>)` | Hides the tooltip lines of these components, for example `DataComponentTypes.ATTRIBUTE_MODIFIERS` |
| `data(type, value)`, `data(type)` | Sets any other data component, valued or flag |
| `remove(type)` | Removes a component the item type has by default |
| `marker(NamespacedKey, PersistentDataType, value)` | Writes a value into the item's persistent data container; a second marker with the same key replaces the first in its original position |

`data` and `remove` reject the five components that have their own methods (`item_name`, `lore`, `item_model`, `enchantment_glint_override` and `tooltip_display`) with `IllegalArgumentException`. Values passed to `data` are applied unchanged and are not translated; pass immutable values, as Paper's own component values are.

A built `ItemSpec` is immutable and safe to share between threads, and two descriptions with the same attributes are equal. `toBuilder()` returns a builder with every attribute copied. The builder itself is not thread-safe.

`ItemSpec.builder(Key)` with the amount, text, model, glint, `tooltipHidden` and marker attributes needs no running server. `ItemSpec.builder(Material)` and any `DataComponentType` argument need Paper's registries.

## Names and lore

Names and lore are `Text` values: a key from the module's language files with its arguments, or fixed text such as `Text.literal(component)`. Write the language-file values in MiniMessage, as for any other message; `&` colour codes are not interpreted there. As of v7.13.0, a name or lore line can also be a [`ConfigText`](/guide/essentials/messages#config-text) that an operator writes in a configuration file, where `&` codes work.

The renderer normally writes the name to `ITEM_NAME` without adding a style. As of v7.3.0, a `PLAYER_HEAD` with a `PROFILE` instead uses `CUSTOM_NAME` with italic disabled so the title takes precedence over the profile owner's name. If you give this item to a player, it behaves like a custom-named item. An explicit `CUSTOM_NAME` data patch still takes precedence.

A lore line that does not set italic is shown upright, unlike vanilla's italic lore. Explicit lore styling is kept as written, including `<i>` on a whole line or on part of it, and colours are never changed. Give colours in the text; the framework does not pick one.

## Rendering

Inject the renderer like any other bean:

```java
@Service
public class ShopItems {
    @Autowired
    private ItemRenderer itemRenderer;
    @Autowired
    private UiService ui;

    public void give(Player player, ItemSpec spec) {
        ui.deliver(player, List.of(itemRenderer.render(spec, player))).thenAccept(delivery -> {
            if (!delivery.undelivered().isEmpty()) {
                keepForLater(player.getUniqueId(), delivery.undelivered()); // your own storage
            }
        });
    }
}
```

When the inventory is full, `deliver` drops the rest at the player's feet. As of v7.10.1, no other player can pick those items up. `undelivered()` holds the items that were neither given nor dropped, for example because the player left first or is on the [death screen](../advanced/ui-service#dead-or-rejoined-players). If you call Paper's `Inventory#addItem` instead, handle the map it returns: it holds the items that did not fit, and they are lost if you ignore it.

Modules and connected plugins can inject the same framework singleton, `ItemRenderer`. It has two methods:

- `render(spec, viewer)` takes an Adventure `Audience` and chooses the language as `Messages` does: a player gets the forced `language` from `config.yml` if one is set, otherwise their client locale; the console and other non-player audiences get the fallback language. See [Language selection](/guide/essentials/messages#language-selection).
- `render(spec, locale)` uses the given `Locale`.

Each text is then looked up in the usual [lookup order](/guide/essentials/messages#lookup-order). The rendered stack holds the text in that one language, because Paper does not translate item text per client. Render the description again for a viewer with another language.

Each call creates a new, independent `ItemStack`. The renderer sets the typed attributes first, then the `data` and `remove` changes in the order they were added, then the markers. `TOOLTIP_DISPLAY` is written only when the whole tooltip is hidden or at least one component is hidden in it. To change a stack after rendering, call Paper's `setData`, `unsetData` or `editMeta` on it.

The amount is passed to Paper as given and is not reduced to the item type's maximum stack size, so an amount of 99 of an item that stacks to 16 stays 99.

The renderer is thread-safe and needs a running Paper server.

## Rendering failures

| Situation | Result |
|---|---|
| `ItemSpec.builder` with air, or with a `Material` that is not an item | `IllegalArgumentException` when the builder is created |
| `amount` outside 1 to 99 | `IllegalArgumentException` from `amount` |
| A key that is not in the running server's item registry, such as an unknown or block-only key | `IllegalArgumentException` from `render` |
| Component values that Paper rejects, such as more lore lines than Paper allows | Paper's `IllegalArgumentException` from `render`; the framework keeps no copy of Paper's limits |
| A text key missing from every language file | The key itself is shown and a warning is logged, as for any message |

## Items owed to players {#owed-items}

As of v7.10.0, inject `OwedItems` to give items to a player who may be offline or have a full inventory. Modules and connected external plugins can both use it. Module authors must declare `api-version` of at least `71000`, not `710`.

```java
package com.example.mymodule.prize;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.services.OwedItems;
import com.ultikits.ultitools.ui.ContainerSpec;
import com.ultikits.ultitools.ui.Disposition;
import java.util.List;
import java.util.UUID;
import org.bukkit.inventory.ItemStack;

@Service
public class PrizeService {
    private final OwedItems owed;

    public PrizeService(OwedItems owed) {
        this.owed = owed;
    }

    public void award(UUID winner, List<ItemStack> prizes) {
        owed.give(winner, prizes, "tournament prize");
    }

    public ContainerSpec tradeWindow() {
        return ContainerSpec.storage(27)
                .disposition(Disposition.RETURN_TO_CONTRIBUTORS)
                .undelivered(owed.handler("trade window"))
                .build();
    }
}
```

`give` stores the items in the configured data store first. An online player receives them at once, any other player on their next join. The items go into the storage slots of the inventory and are never dropped. What does not fit stays stored with its exact amount until the next join, respawn or call of `deliver(player)`. A dead player receives nothing until they respawn. As of v7.14.0, a player whose inventory is [held for a game](../advanced/player-holds) receives nothing until they have their own inventory again.

Both methods return a `CompletionStage<OwedItems.Outcome>`:

| Outcome | Meaning |
|---|---|
| `DELIVERED` | The player has all of the items |
| `WAITING` | Some or all of them are stored and will be delivered later |
| `UNCLEAR` | A delivery started and did not finish cleanly, or is still running. The player may have some or all of the items |

`deliver` reports on everything this module or plugin still owes the player. As long as one delivery has an unknown result, it returns `UNCLEAR`.

Do not give the items again after any of these outcomes. If the stage returned by `give` fails, the cause of the exception tells you whether the items were stored:

- [`CommitOutcomeUnknownException`](../advanced/transactions#commit-outcome-unknown): they may have been stored, because the database did not confirm it. Do not give them again in any other way: a stored record is delivered later.
- Any other cause: they could not be stored.

The stage wraps the cause in a `CompletionException`, so check `getCause()`. The server log says which of the two it was, with the id of the record. It lists the items and contains them in serialized form. The stage completes on a framework thread. Do not block there, and use [`scheduler.global()`](../advanced/scheduled-tasks#scheduler-api) for work on the server.

### Crashes and several servers {#owed-items-crashes}

As of v7.15.2, a normal server stop returns a queued delivery to `WAITING` if it has not started. If the inventory accepted only part of the delivery, the usual rule also applies during shutdown. Only the remainder waits. If insertion fails midway and the result is unknown (`UNCLEAR`), an administrator must check the delivery before deciding whether to resend it.

A record is marked as being delivered before the first item is handed over. Once all items are in the inventory, the framework tries to save the player’s data before marking the record as delivered. If the save fails, it logs a warning and still marks the record as delivered. If the server crashes in between, nobody can tell whether the player has the items, so the framework never delivers that record again by itself. The server logs a warning when it finds such records, and an administrator decides:

| Command | What it does |
|---|---|
| `/ul owed list` | Lists these deliveries with the player, items, owner, reason, start time and server |
| `/ul owed redeliver <id>` | Owes the items again |
| `/ul owed void <id>` | Writes the items off |

The last two commands first show the record and a command with a confirmation code. Before you confirm, check whether the player has the items, and that the named server is not still delivering them. The commands require operator status. When they run from the panel or RCON, the server console shows the result.

Servers that share one MySQL database also share these records. Only one of them can deliver a record. The next server that the player joins hands over the items, which is not necessarily the server that owes them. Do not share the database between servers whose inventories are separate.

Items can be lost if another plugin replaces the inventory after the player joined. Plugins that synchronise inventories between servers, or hide the inventory until the player has logged in, do this. `OwedItems` cannot detect it.

### Where the records are {#owed-items-storage}

All records are in one framework table, `ultitools_owed_items`. It is created when the first module or plugin injects `OwedItems`, or when an administrator first runs `/ul owed`. Finished records are deleted after 30 days, when a server starts.

If you go back to 7.9.0, items that were not delivered yet stay in this table and are not lost. They are delivered only after you install 7.10.0 or later again.

A record belongs to the module or plugin that created it, by name. `deliver` hands over only the caller's own records. A join or respawn hands over the records of every owner, so players still receive their items after the owner was renamed or removed. At least one loaded module or plugin must inject `OwedItems` for that.

## Storing items

See [ItemStack persistence in YAML](./config-file#itemstack-yaml-round-trip) for a measured restart test using `OperatorFiles`.

`com.ultikits.ultitools.utils.ItemStackUtils` keeps its five static methods. They return `null` when the input is absent or the conversion fails, and log each failure at `SEVERE`.

| Method | Returns |
|---|---|
| `serializeItems(ItemStack[])` | A Base64 string, or `null` for a `null` array or a failure |
| `deserializeItems(String)` | The item array, or `null` for a `null` or empty string or a failure |
| `serializeItem(ItemStack)` | The item stored as a one-element array, or `null` for a `null` item or a failure |
| `deserializeItem(String)` | The first slot of the array; `null` for a failure, an empty array or an empty first slot |
| `isValidSerialized(String)` | Whether `deserializeItems` can read the string |

As of v7.0.0, writing uses Paper's item byte format (`ItemStack.serializeItemsAsBytes`) encoded with Base64. Reading accepts line-wrapped Base64. Arrays may contain `null` slots; on reading, an empty item comes back as a `null` slot, so the array keeps its length and its empty positions.

As of v7.10.0, `ItemStackUtils.toSlots(items, size)` turns such an array into the list that a [storage container](/guide/advanced/ui-service) needs: exactly `size` slots, with `ItemStack.empty()` for every empty or missing one. It throws `IllegalArgumentException` instead of losing an item that lies beyond `size`. Check the array for `null` first, because that means the stored items could not be read. For the other direction, use `container.contents().toArray(ItemStack[]::new)`.

Reading also accepts the legacy Bukkit object streams written by old `ItemStackUtils`: when the decoded bytes start with `0xAC 0xED`, they are read as an object stream. This writer never produces that format. Item formats that a module defined itself are not read.

### Damaged data and empty storage {#or-throw}

As of v7.10.0, each of the four conversion methods has a variant that throws a checked `ItemSerializationException` instead of logging and returning `null`: `serializeItemsOrThrow`, `deserializeItemsOrThrow`, `serializeItemOrThrow` and `deserializeItemOrThrow`. Both module authors and external plugin developers can call them. The older methods behave as before.

Use them when you replace an inventory with stored items. Read first, and change the inventory only after the read succeeded. This example is for an external plugin, a `JavaPlugin`:

```java
try {
    ItemStack[] items = ItemStackUtils.deserializeItemsOrThrow(stored);
    if (items == null) {
        player.sendMessage(Component.text("Nothing is stored."));
        return;
    }
    player.getInventory().setContents(items);
} catch (ItemSerializationException e) {
    // The inventory is unchanged. Keep the stored text: it is the only copy of the items.
    getLogger().log(Level.SEVERE, "Could not restore the kit of " + player.getName(), e);
}
```

In a module, `getLogger()` on the main class returns the framework's `PluginLogger`. Log the failure with that instead:

```java
getLogger().error(e, "Could not restore the kit of " + player.getName());
```

- A returned `null` does not mean a failure. The array methods return it only for a `null` array or a `null` or empty string. `deserializeItemOrThrow` also returns it when the first slot is empty or the array has no slots.
- The exception message names the slot, and `getSlot()` returns its index, counted from 0. The index is empty when the failure is not tied to one slot, for example when the text is not valid Base64.
- `deserializeItemsOrThrow` reads the same formats as `deserializeItems`, but also reports damage that the older method can accept: characters that are neither Base64 nor whitespace, data left over after the last slot, and an item whose bytes no longer match their checksum or hold no item. Strings in the legacy object stream format have no checksum, so a change that still decodes is not noticed there.
- Data written by a newer Minecraft version is reported as unreadable too.

Module authors who call these methods must declare `api-version` of at least [`71000`](../advanced/module-versioning). External plugins need UltiTools 7.10.0 or later on the server.

## Stored-item limitations

- `deserializeItem` returns `null` both for an empty item that was read correctly and for a failure. When the difference matters, use [`deserializeItemOrThrow`](#or-throw) as of v7.10.0. On earlier versions, check the log or use the array from `deserializeItems`.
- `ItemStackUtils` is for trusted data your own server saved earlier. Do not pass player uploads, chat input or Java object streams from outside to it. Its readers are not a security boundary: corrupt or hostile input can exhaust memory, and the legacy-format reader has no class allowlist.

## Registering recipes

As of v7.15.0, when you remove a recipe through `RecipeService`, a crafter with a cached match checks its ingredients again. It produces the current result or stops if nothing matches. If the new recipe has no fixed output, as with book copying, crafting stops until the cache expires to preserve the ingredients. Operators can run `/minecraft:reload` to clear the cache immediately.

If the crafter tried those ingredients before you added the recipe, run `/minecraft:reload` to clear the cached miss. This command also removes recipes that other plugins added with `Bukkit.addRecipe`. Restart the server if those plugins cannot restore them. Players with an open crafting table should rearrange the ingredients.

As of v7.10.0, a module or connected external plugin can inject `RecipeService` from `com.ultikits.ultitools.services` and register recipes that belong to it:

```java
@Service
public class ShopRecipes {
    private static final NamespacedKey COMPASS = new NamespacedKey("shop", "cheap_compass");

    public ShopRecipes(RecipeService recipes) {
        recipes.register(new ShapelessRecipe(COMPASS, ItemStack.of(Material.COMPASS))
                .addIngredient(Material.IRON_INGOT)
                .addIngredient(Material.REDSTONE));
    }
}
```

UltiTools removes these recipes when the module is unloaded or replaced, or when the external plugin disconnects. `/minecraft:reload` drops every recipe added at runtime; UltiTools adds the registered ones again after the reload. Recipes added with `Bukkit.addRecipe` get neither treatment. If you move them to `RecipeService`, also remove your own `ServerResourcesReloadedEvent` listener for them, because adding a key twice fails.

As of v7.13.1, players keep recently earned advancements when a registered recipe is added or removed, and when the server stops. In earlier versions, a recipe change with players online and a normal server stop discarded the advancements earned since the last player save. Modules and connected external plugins do not need a code change.

- While the server runs, UltiTools stores all online players before each recipe it adds or removes. Register recipes while your module or plugin loads where possible: with nobody online, nothing is stored.
- The first such save after a server start logs Paper's warning `A manual (plugin-induced) save has been detected while server is configured to auto-save. This may affect performance.` Server owners can ignore it.
- When the server stops with players online, UltiTools does not remove the recipes. They end with the process, so `Bukkit.hasRecipe` still returns `true` in `@PreDestroy`.
- Advancements are still lost if the server does not store them, that is with `advancements.disable-saving: true` in `spigot.yml` or for a player with `setPersistent(false)`. If the disk is full, an online player's advancement file can be cut short.
- If you call `Bukkit.addRecipe` or `Bukkit.removeRecipe` yourself, call `Bukkit.savePlayers()` first, and do not remove recipes while the server stops.

| Method | Behavior |
|---|---|
| `register(Recipe)` | Adds any recipe type with a key. Throws `IllegalStateException` if the key is already in use or the owner was unloaded, and `IllegalArgumentException` if the recipe has no key |
| `unregister(NamespacedKey)` | Removes a recipe this owner registered and returns `true`; returns `false` for any other key and leaves that recipe alone |

Call both methods on the server thread; other threads get an `IllegalStateException`. To replace a recipe, for example after a configuration reload, unregister its key first. The recipe object is used again after each data reload, so do not change it after registering it.

If a data pack brings a recipe with the same key during a reload, the data pack's recipe stays and UltiTools logs a warning with the key and the owner. The registered recipe returns with the first reload that finds the key free.

When the server starts, or when a newer copy of the module loads, such a data pack already holds the key. `register` then throws `IllegalStateException`; if you do not catch it, the module fails to load or the external plugin's connection fails. Catch it if you can work without the recipe.

A set of recipes that never changes can also ship as a data pack.
