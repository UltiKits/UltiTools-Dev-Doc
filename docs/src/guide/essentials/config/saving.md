# Changing Settings from Commands

Configuration files belong to the server owner. A program writes to them only when someone asks for it, for example when an admin runs `/setspawn`. A write changes that one setting, and keeps the server owner's comments, layout, and other settings as they are. Modules and external plugins do this in the same way.

## Choosing a Method {#choosing}

![Choosing a write method. If no admin asked for the change, do not write the configuration file, and put the program's own data in the database. To change one or more settings, use changeAndSave. For one entry of a map, use putOperatorEntry to add or change it and removeOperatorEntry to remove it.](./choose-write.svg)

Player data, counters, and the time of the last run are not the server owner's settings. Keep them in the [database](../data-storage).

::: warning Do not change a field and then call save()
`save()` does not throw when it could not write a setting. The command tells the admin that the change was saved, and after a restart it is gone. Use the three methods in the picture, which throw an exception instead.
:::

## Changing a Setting <Badge type="info" text="7.10+" /> {#change-and-save}

Pass the path of the setting and its new value to `changeAndSave`:

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/SpawnCommand.java#set

It writes the file first and changes the value in memory only after that. Whatever exception it throws, the file and the memory are the same as before the call, so you have nothing to undo.

To change several settings together, pass a `Map` with the paths as keys. Either all of them take effect, or nothing changes:

```java
config.changeAndSave(Map.of("enabled", true, "max-per-minute", 5));
```

## Changing One Entry of a Map <Badge type="info" text="7.10+" /> {#map-entries}

When a setting is a `Map`, write one entry at a time. Other entries that the server owner added by hand are not affected. This command adds an automatic reply:

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/AutoReplyCommand.java#add

Use `removeOperatorEntry` to remove an entry. If there is no such entry, it does nothing and throws nothing, so check first:

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/AutoReplyCommand.java#remove

::: danger Do not write a whole map with changeAndSave
It replaces the whole map in the file with the map in memory. Every entry that the server owner added by hand and has not reloaded yet is lost.
:::

### Whether the Entry Already Exists {#entry-presence}

The last argument of `putOperatorEntry` says when it may write. It looks at the file on disk, not at the memory:

| Argument | Where to use it | When it does not hold |
|---|---|---|
| `MUST_BE_ABSENT` | Commands that add an entry. They cannot overwrite one that the server owner has just added with the same name | Throws `ConfigEntryPresenceException` |
| `MUST_BE_PRESENT` | Commands that change an entry. They cannot bring back one that the server owner has just deleted | Throws `ConfigEntryPresenceException` |
| Left out | The entry may or may not exist | Writes the entry |

An entry whose value is `null` (`name: ~`) also exists. This exception does not log a warning, so your command has to tell the admin.

## When Nothing Was Saved {#failures}

| Exception | Cause | What to do |
|---|---|---|
| `ConfigWriteRefusedException` | The framework refuses to write, for a reason listed below | Show `getReason()` to the admin |
| `ConfigEntryPresenceException` | The condition of the previous section does not hold. It is a subclass of the one above | Catch it first and explain it separately |
| `IOException` | A disk error | Log it and tell the admin that nothing was saved |
| `ConfigurationException` | The new value does not pass [validation](../../advanced/config-validation) | Check the argument in the command first |
| `IllegalArgumentException` | The path is not declared, or the value has the wrong type | Correct the code |

`getReason()` names the setting and the cause, never a value, so you can show it directly. Always show it. Otherwise the admin thinks that the change was saved.

Common reasons for a refusal:

- The file could not be read the last time, or could not be written at startup. Correct the file or its write permission, then reload.
- The value of this setting in the file is wrong, so the default is in use, and the setting has [`USE_DEFAULT`](../../advanced/config-validation#use-default) or contains a [record](./records). Correct the file first. For other settings, the new value replaces the wrong one.
- The configuration class overrides [`check`](../../advanced/config-validation#check), and the file changed after it was read. Reload, then try again.
- The setting is written in a form that cannot be changed alone, for example with a YAML anchor, or on one line with another key. The server owner has to write one key per line.
- The setting contains [an entry that could not be read](#unread-entries).

For how the file has to be written, see [Editing Configuration Files](../../server/configuration#refused).

## Rules for the New Value {#new-values}

- Pass a new object, not the changed object that the configuration is using. To change a list, copy it first, change the copy, and pass the copy. Passing the original object after changing it throws an `IllegalArgumentException`.
- The value must fit the type of the field, its constraint annotations, and [`check`](../../advanced/config-validation#check).
- Call these methods only on the server thread. In an async command, switch back first, see [Async Commands](../command/async). On another thread they throw an `IllegalStateException`.
- Writing does not run [`@OnConfigChange`](./reloading#hooks). To update a menu or a cache, do it in the command.
- Adding and removing an entry replaces the map with a new object. Read the map from the configuration each time, and do not keep the old one.

## Entries That Could Not Be Read {#unread-entries}

An entry of a list or map can be wrong, such as a misspelled material name or a location in a world that is not loaded yet. Loading skips it with a warning, but it is still in the file. To keep it there, writes have these limits:

| Call | Result |
|---|---|
| `changeAndSave` or `saveOperatorChange` for the whole setting | Refused |
| `putOperatorEntry` or `removeOperatorEntry` for another entry | Written |
| Replacing or removing the entry whose value could not be read | Written |
| Part of that entry could not be read, such as one item of a list inside it | Refused |
| The key could not be read, with `putOperatorEntry` or `removeOperatorEntry` | Throws `IllegalArgumentException` |
| The key could not be read, with `saveOperatorMapEntry` | Deletes the entry from the file |

An empty list item, a line with only `-`, also counts as an entry that could not be read, unless the element type is `Object` or [`ConfigText`](./types#config-texts).

Correct the file, or load the world, and then reload. What counts is the last time the file was read, so you also have to reload when the world is loaded later.

## Other Write Methods {#other-methods}

The methods below need you to change the field first. When they fail, you also have to change the field back yourself, so prefer the three methods above.

| Method | What it writes | When it cannot write |
|---|---|---|
| `saveOperatorMapEntry(path, keys…)` | One entry of a map. With more keys, only an inner level of it | Throws an exception |
| `saveOperatorChange(paths…)` | The current value of the fields | Throws an exception |
| `save()` | Every setting that the program changed | Usually only logs a warning |

`saveOperatorMapEntry` also accepts an `EntryPresence` as its first argument. You need this method only when a map contains another map and you want to change one key of the inner one:

```java
// warps: { home: { price: 5 } }, writes only price
config.getWarps().get("home").put("price", 10);
config.saveOperatorMapEntry("warps", "home", "price");
```

`save()` and `saveOperatorChange` do not run `check`, so a value they write can make the next start fail.

### Rules of `save()` {#save}

- It writes only settings that the program changed, and only while the setting in the file is still what was read. It never overwrites a setting that the server owner changed or deleted.
- When it could not write a setting, it throws nothing and logs a warning with the code `ULTI-5021`. The new value stays in memory and is lost at the next restart.
- When the file could not be read the last time, or could not be written at startup, it writes nothing and throws nothing. As of v7.18.0, it logs a warning with the code `ULTI-5012` that names the file and the changed settings. The warning comes once for each new change, so saving on a timer does not fill the log.
- As of v7.18.0, a file with YAML anchors also gets a warning for each new change, with the code `ULTI-5021`.
- It does not add missing keys or change comments.

After `ULTI-5012`, the change stays in memory until the next restart. Once the file is corrected and reloaded:

- If the file could not be read at startup, the values in the file replace the changes.
- If only a later reload failed, or the file could not be written at startup, the changes are kept, and the next `save()` writes them. If the server owner changed the same setting in the file, the value in the file wins.
- A changed setting that is not in the file stays in memory, but `save()` does not write it.

To tell the admin at once that nothing was saved, use [`changeAndSave`](#change-and-save) or a method that starts with `saveOperator`. They throw an exception.

`module.saveConfig(path, type)` follows the same rules, with the path of the file. It throws an `IllegalStateException` when that file is not registered.

## Writes by the Framework Itself {#framework-writes}

When nobody asks for a change, the framework does only these two things:

- If a file does not exist, it creates it with the default values and comments.
- At startup, it adds keys that are missing from the file and updates [the comments it wrote itself](../config-file#comments).

It does not save a configuration when the server stops or when a module is unloaded or replaced. If the program changed fields and did not write them, those changes are lost, and the log names them with the code `ULTI-5025`. The framework also never corrects a wrong value.
