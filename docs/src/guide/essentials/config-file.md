# Configuration

Configuration is the set of values that the server owner can change, stored in YAML files. You write a Java class in which each field is one key of the file, and the initial value of the field is the default. The framework creates the file, reads and checks it, and supports `/ul reload`.

## Your First Configuration {#first-config}

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/SpawnConfig.java

When the server starts, the framework finds this class and creates the file:

```yaml
teleport:
  # Send players to spawn when they join
  on-join: true
  # From 0 (silent) to 1
  sound-volume: 0.5
# Set with /setspawn
location: null
```

To use it in another class, add it to the constructor:

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/SpawnService.java

::: warning Read the value each time you need it
Do not copy values into your own fields. After a reload, the configuration object holds the new value and your copy still holds the old one. To prepare data in advance, update it with [`@OnConfigChange`](./config/reloading#hooks).
:::

## Where the File Is {#location}

The path in `@ConfigEntity` starts from this folder:

| You write | Folder |
|---|---|
| A module | `plugins/UltiTools/pluginConfig/<module>/` |
| An external plugin | `plugins/<plugin name>/` |

`<module>` is the `name` in `plugin.yml`. The path has to end with `.yml`. A path without an extension means a [directory](#directory).

You normally do not write a YAML file yourself. If a module has to ship a prepared one, put it under `src/main/resources/config/`. It is copied at the first start, and missing keys are added with their defaults. An external plugin has to call `saveResource` itself before `connect(this)`.

## Declaring Settings {#entries}

Every argument of `@ConfigEntry` is optional:

| Argument | Purpose |
|---|---|
| `path` | The path of the key, where `.` means the next level. Without it, the field name is used |
| `comment` | The [comment](#comments) above the key |
| `previousComments` | Comments that earlier versions used |
| `bareNumber` | The unit of an [old number without a unit](./config/types#bare-numbers) |
| `previousPaths` | The [earlier names](#rename) of this setting, since v7.17.0 |

- The server owner can write `teleport.on-join` on two levels or on one line as `teleport.on-join: true`. Both can be read. When one setting is written in both forms, the file is refused.
- A key without a value (`on-join:`) is read as `null`. Primitive types use the default, and `Duration` and `ConfigText` have [their own rules](./config/types).
- For the types a field can have, see [Setting Types](./config/types). To limit a range or length, see [Config Validation](../advanced/config-validation).

### Constructor {#constructor}

As in the example, write a public constructor that takes the file path and passes it to `super`. The framework can create a few temporary objects, so do not register anything, start tasks, or write files in the constructor.

A public constructor without arguments also works. The path in `super(...)` then has to be the same as in the annotation.

### Getting the Configuration Object {#get-config}

Prefer constructor injection, as shown above. Where that is not possible, call `getConfig(SpawnConfig.class)` of the module.

`config.isPresentInFile("location")` tells whether the file had this key when it was last read. It looks at the file, not at the current value of the field.

Change and reload a configuration only on the server thread.

## Comments {#comments}

The text in `comment` is written to the file as it is. To follow the language of the server, write a key of the [language files](./message/annotation-text) instead:

```java
@ConfigEntry(path = "teleport.on-join",
        comment = "{config.teleport.on_join}",
        previousComments = {"Send players to spawn when they join"})
private boolean teleportOnJoin = true;
```

```yaml
# src/main/resources/messages/en.yml
config:
  teleport:
    on_join: "Teleport players to spawn when they enter the server"
```

- At startup and on `/ul reload`, the framework updates comments that it wrote itself. It does not touch comments that the server owner changed or added.
- When you change the wording of a comment, add the old wording to `previousComments`. Only then is the comment in old files updated.
- A `comment` with plain text is written once, when the key is added, and is not updated later.

## Renaming and Removing Settings {#rename-and-remove}

### Renaming {#rename}

Since v7.17.0, list the old name in `previousPaths`, and the value that the server owner has set is not lost. This argument is still experimental and may change.

```java
@ConfigEntry(path = "teleport.on-join",
        previousPaths = {"join-teleport", "tp-on-join"})
private boolean teleportOnJoin = true;
```

- Put the most recent name first. If the file has the new name, it is used. Otherwise, the first old name that is found is used.
- At the next start, the framework copies the value and the comment above it to the new name. The old key stays in the file, and UltiTools never deletes it. If the server owner goes back to the previous version of your module, the setting is still there. While the two keys have different values, every start logs a warning. The server owner can delete the old key by hand once there is no need to go back.
- Never use an old name for a different setting, even in a later version that no longer lists it in `previousPaths`. The old key is still in the file, so the new setting would read the old value.
- Use it only for a rename. Do not use it when the meaning, the unit, or the file changed.
- The new name can be below the old one, for example when `spawn` becomes `spawn.location`. The framework then reads the old value but does not move it at startup, and every start logs a warning until the server owner edits the file. The other way round, from `spawn.location` to `spawn`, the module does not load.
- It also works on a component of a record, with names of a single level. There, startup only reads the old name and does not change the file. When your code changes a record and saves it, the new name is written.
- When the file has only the old name, `isPresentInFile` with the new name also returns `true`.

::: warning An old key that was edited after going back to an old version
Before you upgrade again, copy the value of the old key to the new key. When both keys exist, the framework looks only at the new one.
:::

Versions before 7.17.0 do not have this argument. After a rename, the value of the old key is no longer used and the setting goes back to its default. Tell server owners in your release notes.

### Removing <Badge type="info" text="7.10+" /> {#removed-keys}

After you delete a field, its key stays in old files. Use `@RemovedKey` to tell the server owner where it went:

```java
@ConfigEntity("config/chat.yml")
@RemovedKey(path = "messages.prefix", now = "messages/<locale>.yml")
@RemovedKey(path = "legacy-mode")
public class ChatConfig extends AbstractConfigEntity {
```

At startup, the log lists the keys in the file that are not declared, and adds this explanation. The value is not moved, and the file does not change.

A key that is not declared can be a misspelled name, or your own code may read it. The framework lists at most 10 per file, only at startup, and never deletes them.

## Several Files in One Directory {#directory}

For one file per warp or per kit, use a directory as the path:

```java
@ConfigEntity("config/warps")
public class WarpConfig extends AbstractConfigEntity {
    @ConfigEntry(path = "enabled")
    private boolean enabled = true;

    public WarpConfig(String path) {
        super(path);
    }
}
```

```java
List<WarpConfig> warps = module.getConfigs(WarpConfig.class);
WarpConfig spawn =
        module.getConfig("config/warps/spawn.yml", WarpConfig.class);
```

- Only `.yml` files directly in this directory are read, not those in subdirectories. If the directory does not exist, the list is empty.
- The path must not contain a `.`, or it is treated as a file.
- After the server owner adds or deletes a file, `/ul reload` updates the list. Call `getConfigs` each time you need it, and do not keep the old list.
- A file that the module ships comes back at the next start after it is deleted. Give the server owner a switch in the file, such as `enabled` above.
- An external plugin has no public method for getting the objects of a directory.

::: warning Do not save a file that was deleted
After a file is deleted and the configuration is reloaded, the old object in your hands still exists. Saving it writes the file again.
:::

## Registering Configurations {#registration}

With `@UltiToolsModule` on the main class of a module, configuration classes are registered automatically, see [Auto Registration](../advanced/auto-register). For an external plugin, this happens when it connects.

If you turn it off (`config = false`), list them in the main class of the module:

```java
@Override
public List<AbstractConfigEntity> getAllConfigs() {
    return List.of(new SpawnConfig("config/spawn.yml"));
}
```

Do not use both ways together. While automatic registration is on, an additional configuration in `getAllConfigs()` prevents the module from loading.

## Files That Cannot Be Read {#unreadable-file}

If the YAML is wrong, the file is not UTF-8, or there is no permission to read it, startup continues with the defaults and logs one `SEVERE` message. The file is not overwritten. Nothing can be written to it either until it is corrected and reloaded. When the same error happens during a reload, the previous values stay in use.

As of v7.18.0, `save()` logs a warning with the code `ULTI-5012` when it cannot write a change for this reason. See [the rules of `save()`](./config/saving#save).

For what server owners often ask about quotes, indentation, and restoring defaults, see [Editing Configuration Files](../server/configuration). You can send that page to them directly.

## Pages {#pages}

| What you want | Page |
|---|---|
| Choose a field type: durations, text, sounds, lists, locations | [Setting Types](./config/types) |
| Keep a few fixed fields in one setting | [Records](./config/records) |
| Let admins change settings with commands | [Changing Settings from Commands](./config/saving) |
| Reload, and update your own data afterwards | [Reloading Configurations](./config/reloading) |
| Limit ranges and check settings against each other | [Config Validation](../advanced/config-validation) |
| Store a class that the framework does not know | [Config Converters](../advanced/config-converters) |
| Control commands and listeners with a switch | [Feature Switches and Optional Dependencies](../advanced/conditional-registration) |
| Edit the server owner's files, such as kits and menus | [Files Managed for the Server Owner](./config/operator-files) |

A small mark beside a heading shows the version in which a feature was added. A module has to write the matching `api-version` in its descriptor, and an external plugin needs that version of UltiTools or a later one on the server.

## Where Old Links Went {#moved}

The sections that used to be on this page are now on the pages above. An old link takes you to the new place. If it does not, look it up here.

| Page | Former heading |
|---|---|
| This page | [Create a YAML configuration file](#first-config){#create-a-yaml-configuration-file .moved-anchor}, [Operate configuration files](#first-config){#operate-configuration-files .moved-anchor}, [Create a configuration file object](#first-config){#create-a-configuration-file-object .moved-anchor}, [@ConfigEntity](#location){#configentity .moved-anchor}, [@ConfigEntry](#entries){#configentry .moved-anchor}, [@Getter and @Setter](#entries){#getter-and-setter .moved-anchor}, [Get configuration file object](#get-config){#get-configuration-file-object .moved-anchor}, [Register configuration file](#registration){#register-configuration-file .moved-anchor}, [Automatically register](#registration){#automatically-register .moved-anchor}, [Manually register](#registration){#manually-register .moved-anchor}, [Layouts the reader cannot read](#unreadable-file){#layouts-the-reader-cannot-read .moved-anchor} |
| Setting Types | [Numeric fields](./config/types#numbers){#numeric-fields .moved-anchor}, [Lengths of time (Duration)](./config/types#durations){#durations .moved-anchor}, [Numbers without a unit](./config/types#bare-numbers){#bare-numbers .moved-anchor}, [Texts with colors and placeholders (ConfigText)](./config/types#config-texts){#config-texts .moved-anchor}, [Enums and registry values](./config/types#registry-values){#enums-and-registry-values .moved-anchor}, [Collections and null](./config/types#collections){#collections-and-null .moved-anchor}, [Saved locations (Location)](./config/types#saved-locations){#saved-locations .moved-anchor} |
| Config Validation | [Config Validation](../advanced/config-validation){#config-validation .moved-anchor} |
| Changing Settings from Commands | [Saving configuration files](./config/saving){#saving-configuration-files .moved-anchor}, [Write contract](./config/saving#framework-writes){#write-contract .moved-anchor}, [save()](./config/saving#save){#save .moved-anchor}, [Operator commands](./config/saving#choosing){#operator-commands .moved-anchor}, [Write the file first, then change memory](./config/saving#change-and-save){#write-the-file-first-then-change-memory .moved-anchor}, [Presence conditions](./config/saving#entry-presence){#presence-conditions .moved-anchor}, [Entries that could not be read](./config/saving#unread-entries){#unread-entries .moved-anchor}, [Refused writes](./config/saving#failures){#refused-writes .moved-anchor} |
| Editing Configuration Files | [Deleted keys, emptied sections and blank settings](../server/configuration#empty-values){#deleted-keys-emptied-sections-and-blank-settings .moved-anchor}, [Atomic replacement](../server/configuration#backups){#atomic-replacement .moved-anchor} |
| Files Managed for the Server Owner | [Operator files a module manages](./config/operator-files){#operator-files-a-module-manages .moved-anchor}, [ItemStack persistence in YAML](./config/operator-files#items){#itemstack-yaml-round-trip .moved-anchor}, [Opt-in crash-safe YAML writes](./config/operator-files#crash-safe){#opt-in-crash-safe-yaml-writes .moved-anchor}, [Filesystem and metadata requirements](./config/operator-files#crash-safe){#filesystem-and-metadata-requirements .moved-anchor}, [Publication and interruption](./config/operator-files#crash-safe){#publication-and-interruption .moved-anchor}, [Retained temporary files](./config/operator-files#temporary-files){#retained-temporary-files .moved-anchor}, [Known limits](./config/operator-files#limits){#known-limits .moved-anchor} |
| Reloading Configurations | [Configuration file reload](./config/reloading){#configuration-file-reload .moved-anchor}, [Reload hooks on beans](./config/reloading#hooks){#bean-reload-hooks .moved-anchor}, [Replaced copies and failure messages](./config/reloading#failures){#replaced-copies-and-failure-messages .moved-anchor} |
