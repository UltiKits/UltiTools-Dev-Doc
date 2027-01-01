# Storing Items

`ItemStackUtils` turns items into text that fits into a database column and reads them back. Modules and external plugins can both use it.

## Saving and loading {#save-and-load}

<<< @/../examples/src/main/java/com/ultikits/docs/items/SavedInventory.java#save

<<< @/../examples/src/main/java/com/ultikits/docs/items/SavedInventory.java#restore

Read first, then clear or replace the inventory. In the opposite order, a damaged text costs the player all their items.

To move items from the inventory into the database, clear the inventory only after the text has been stored. To move them back, put them into the inventory first and then delete the record. If the server crashes between the two steps, the items exist twice; in the opposite order they are lost. To take away an inventory only during a minigame, use [Player Holds](../../advanced/player-holds) <Badge type="info" text="7.14+" />, which handles crashes and quitting.

All of these methods are <Badge type="info" text="7.10+" />:

| Method | Effect |
|---|---|
| `serializeItemsOrThrow(array)` | Turns several items into text |
| `deserializeItemsOrThrow(text)` | Reads them back. Empty slots are `null` |
| `serializeItemOrThrow(item)`, `deserializeItemOrThrow(text)` | The same for one item |
| `toSlots(array, size)` | Makes a list of fixed length for a [container](../../advanced/ui/containers). If an item lies beyond that size, it throws `IllegalArgumentException` and does not drop the item |

Store the text in a `TEXT` column, or `MEDIUMTEXT` on MySQL if there are many items. See [Data Storage](../data-storage).

## Read failures {#damaged}

If the text is damaged or was written by a newer Minecraft version, the `…OrThrow` methods throw `ItemSerializationException`. When the slot is known, `getSlot()` returns it. In that case:

1. Do not change the player's inventory.
2. Do not overwrite the stored text. It may still be possible to recover it.
3. Tell the player that the items are not available now, and write the failure to the log.

A result of `null` only means that nothing was stored. It is not a failure.

### Older methods without exceptions {#older-methods}

`serializeItems`, `deserializeItems`, `serializeItem` and `deserializeItem` log a failure and return `null`. They also return `null` when there is no data, so you cannot tell "no items" from "unreadable". Do not use them in new code.

`isValidSerialized(text)` checks whether the text can be read. It returns `false` when there is no data or the data is unreadable.

## Limits {#limits}

- Read only text that your server stored itself. Text from an upload or from chat can create any item or exhaust the memory.
- Data saved by 6.x can be read. The old format has no checksum, so a changed text may go unnoticed.
- Stored items cannot be read by an older Minecraft version.
- The text is long and not meant to be edited in a [config file](../config-file).
