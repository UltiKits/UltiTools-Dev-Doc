# Configuration

This guide describes configuration in UltiTools-API 7.x. For 6.x, see the [archived v6.5.0 configuration guide](/v6.5.0/guide/essentials/config-file.html).

## Create a YAML configuration file

Declare the keys, defaults and comments in a Java configuration class. UltiTools reads module configuration under `plugins/UltiTools/pluginConfig/<module>/`, where `<module>` is the `name` in the module's root `plugin.yml`. For example, `@ConfigEntity("config/config.yml")` with a constructor that accepts that path uses `plugins/UltiTools/pluginConfig/<module>/config/config.yml`. On first initialization, the framework generates a missing file from the declared defaults and comments; for an existing file it adds only missing settings when it can do so safely. You do not need a matching YAML resource in the JAR. If the JAR does ship one under `config/` (for example `src/main/resources/config/config.yml`), the framework copies it into the module's configuration directory before configuration entities are initialized, whenever that file does not exist yet. The entity then starts from the shipped file and adds only the settings missing from it, instead of generating the file from the Java defaults and comments.

As of v7.2.0, [external plugins](/guide/advanced/external-plugin-api#typed-configuration) can use the same entity annotations. Their paths are relative to `plugins/<plugin name>/`, and UltiTools does not copy bundled YAML for them. The module paths and resource-copy behavior described above do not apply to external plugins.

## Operate configuration files

### Create a configuration file object

According to the key-value pair structure of your configuration file, create a class that inherits
the `AbstractConfigEntity` class.

<<< @/../examples/src/main/java/com/ultikits/docs/config/SomeConfig.java

This complete 7.15 example declares one YAML file. `@ConfigEntry` names the key and its comment, and the field initializer supplies the default. The class declares its own accessors and does not need Lombok.

```java
package com.example.mymodule.config;

import com.ultikits.ultitools.abstracts.AbstractConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntry;

@ConfigEntity("config/config.yml")
public class ExampleConfig extends AbstractConfigEntity {
    @ConfigEntry(path = "features.chat", comment = "Enable chat features")
    private boolean chatEnabled = true;

    public ExampleConfig(String configFilePath) {
        super(configFilePath);
    }

    public boolean isChatEnabled() {
        return chatEnabled;
    }

    public void setChatEnabled(boolean chatEnabled) {
        this.chatEnabled = chatEnabled;
    }
}
```

::: warning Constructor requirements
Keep constructors cheap and side-effect-free: validation and save preparation may construct temporary instances.
:::

#### @ConfigEntity

`value` specifies a path relative to the module's configuration directory. For a single file, scan registration tries `public MyConfig(String configFilePath)` first. If that constructor is absent, it tries a public no-argument constructor; keep its `super("config/config.yml")` path consistent with the annotation.

As of v7.8.0, if discovery fails to construct a configuration class, the error message tells you whether both constructors are missing, the selected constructor is inaccessible, or it threw an exception. In the last case the message includes the exception type. If the class declares a `(String)` constructor, make it public and fix any exception it throws. Adding a no-argument constructor alone will not change which one runs.

As of v7.15.0, a missing path counts as an empty directory if the entity and `@ConfigEntity` specify the same path, its last component has no dot and it is absent from both disk and staged resources at startup. An INFO message names the owner and path. Existing files still load. To generate one file, use a name like `settings.yml` or supply the extensionless file before registration. Operators can restore the directory and its `.yml` files and run `/ul reload`. Keep directories with dots in their names in place to avoid creating files on restart.

Only immediate `.yml` files are loaded, without recursion, each using the same class's `(String)` constructor. To have the directory on a fresh server, ship its files in the JAR under `config/`, for example `src/main/resources/config/warps/spawn.yml`: bundled files under `config/` are copied out before registration, so the directory exists when the entity registers:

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
WarpConfig spawn = module.getConfig("config/warps/spawn.yml", WarpConfig.class);
```

Here `module` is your `UltiToolsPlugin` instance. `getConfig` returns `null` when no entity is registered at that path.

As of v7.14.1, `/ul reload` removes deleted files from a registered directory’s list and loads new `.yml` files. The partial reload report names removals and failed additions. The console lists successful additions. If a new file fails to load, the console names the module or plugin and gives the reason. Fix the file and run `/ul reload` again. No restart is needed. An unreadable file at startup still gets an entry with defaults and `isPresentInFile` returns `false`.

If you delete a file bundled with a module, the framework recreates it at the next startup. To keep it disabled, use the module’s own setting or contact the author. External plugins are unaffected.

In a module, refresh your list with `getConfigs` in `onReload` or `@OnConfigChange`, even when only the directory contents changed. Old lists stay unchanged. Compare the new list with a copy of the old one to find additions. For a removed path, `getConfig(path, type)` returns `null` and `saveConfig(path, type)` throws `IllegalStateException`. A removed object stops receiving reloads and change notifications but keeps its values and saving it can recreate the file. Restoring the path creates a new object. Injected references and timing bindings keep the old object until restart. External plugins have no public API to list entries or get new objects by path.

In 7.7.3, registering the directory again rebuilt the instances and re-read edited files. As of v7.7.4, the framework keeps each registered instance of the same class and its current values without re-reading those files. If your module used `register` to pick up edits, call `spawn.reload()` or run `/ul reload` instead. Both read file edits into the original `spawn` instance. [#1768](https://github.com/UltiKits/UltiTools-Reborn/pull/1768)

If you register while `spawn.yml` is missing, the lookup returns `null` and the next registration after recreation loads a new instance. If you delete and recreate the file between calls, it looks like an edit. Call `spawn.reload()` to read the replacement.

#### @ConfigEntry

`@ConfigEntry` binds a field to YAML. `path` and `comment` default to the empty string, and `previousComments` defaults to an empty array. With no `path`, the field name is used.

Quote text such as `"12:00"`, `"0123"`, `"1.10"`, `"yes"` and `"&aWelcome everyone"` in YAML. As of v7.14.1, if YAML changes unquoted `String` or `ConfigText` values, the framework warns and keeps the parsed values. This alone does not make a reload partial. Reload reports only new or changed readings. Use full 36-character UUIDs. An invalid UUID uses the default or skips the affected list item or map entry.

If an old scalar blocks a new section, startup reports its `@RemovedKey` and the blocked defaults separately and adds other defaults where safe. Remove the obsolete key and restart.

`path = "features.chat"` matches nested YAML or a flat `features.chat: false` entry. You can also mix forms, such as `a.b:` with a child `c: 1` for `a.b.c`. `@ConditionalOnConfig` and `isPresentInFile` use the same lookup. Initialization and writes do not create a second form of an existing setting. If two forms define one setting, even with equal values, load or reload is refused. Inside a bound map, a key such as `g.m` is one whole key, not a path.

After an existing file passes parsing and initialization validation, the framework lists up to ten undeclared key subtrees and reports how many more there are, if any. Inherited declarations count; a declared map, collection, array or converter-owned value owns its subtree. Normal reloads and saves do not repeat the warning. A module might read an undeclared key manually, so don't delete one just because of the warning. These lines are not translated and contain no values:

```text
Module 'MyModule', file 'config/config.yml', key 'obsolete': no @ConfigEntry declaration for this key/subtree; left unchanged
Module 'MyModule', file 'config/config.yml': 2 more keys have no @ConfigEntry declaration (not listed); left unchanged
```

As of v7.10.0, put `@RemovedKey` on the configuration class to tell operators where a removed setting went. `now` is optional:

```java
@ConfigEntity("config/config.yml")
@RemovedKey(path = "messages.prefix", now = "messages/<locale>.yml")
@RemovedKey(path = "legacy-mode")
public class ChatConfig extends AbstractConfigEntity {
```

If the file still holds the key, the same warning explains it:

```text
Module 'MyModule', file 'config/config.yml', key 'messages.prefix': no @ConfigEntry declaration for this key/subtree; removed, now: messages/<locale>.yml; left unchanged
Module 'MyModule', file 'config/config.yml', key 'legacy-mode': no @ConfigEntry declaration for this key/subtree; removed, no replacement; left unchanged
```

The annotation only adds text. It does not move the old value or change the file. A path also covers the undeclared keys below it. Removed keys are listed before other undeclared keys. Modules and connected external plugins can both use it.

::: info Configuration comment tokens as of v7.0.0
A comment such as `{config.lock.timeout}` is resolved through the module's `messages/` catalogue using the server fallback language.
:::

A literal `comment` is written when its key is inserted. A comment that is exactly one token after trimming is rendered as plain text under the [annotation text rules](/guide/essentials/messages#module-annotation-text), with fallback to the module's source language. If the key cannot be resolved, the token stays and the framework warns at most once per field per configuration load. As of v7.1.0, the first line reads, for example: `[ULTI-5023] What happened: Module 'MyModule', file 'config/config.yml', key 'lock.timeout': missing comment catalogue key 'config.lock.timeout'`. Line breaks and control characters are sanitized before writing YAML comments.

Startup and `/ul reload` refresh only token comments that the framework recognizes as its own. As of v7.3.0, any contiguous lines in the key's comment block can match a shipped rendering, the current rendering, the bare token or a rendering listed in `previousComments`. All exact matches are refreshed, even when a blank line separates them from the key. Other lines stay as written. A hand-written comment that happens to match is treated as framework-owned. Saves, operator writes and panel edits do not refresh comments.

As of v7.0.0, translations are no longer read from `lang/`. Move old comment keys to `messages/<locale>.yml`. If the shipped wording already on disk differs from the new wording, list the old text in `previousComments`:

```java
@ConfigEntry(path = "lock.timeout", comment = "{config.lock.timeout}",
        previousComments = {"Lock timeout in seconds"})
private int lockTimeout = 30;
```

Define the key in the module’s `src/main/resources/messages/en.yml`:

```yaml
config.lock.timeout: "Maximum time to wait for the lock"
```

Changing an override or the fallback language can leave behind an old comment that no longer matches a known rendering. The framework preserves it as operator text. To restore the generated comment, delete just the old comment attached to the setting, not the key, and do not leave a bare `#`. If no attached comment remains, the next successful startup or reload that can write the file inserts the current text. For custom field types, see [Config Converters](/guide/advanced/config-converters).

#### Numeric fields

Primitives and boxed numeric fields use the same conversion rules. Panel JSON integers within the long range use `Long`; integers beyond the long range are kept exactly as `BigInteger`. Fractional panel numbers use `Double`. Integral narrowing must be exact and within range; numeric text such as `'30'` can bind to an integer. A decimal binds to `float`/`Float` only when the parsed float's shortest printable decimal has the same numeric value: `0.03` and `1.50` pass, `0.100000001` does not. Invalid fields keep their declared defaults with a located warning. Use `double` when more decimal precision is required; float acceptance is not exact binary representation.

An `int`, `long`, `Integer` or `Long` field and, as of v7.13.0, a [`Duration`](#durations) of whole seconds can also drive a task interval or command cooldown: see [Config-Bound Timing](/guide/advanced/scheduled-tasks#config-bound-timing) and [Config-bound cooldowns](/guide/essentials/cmd-executor#binding-the-cooldown-to-a-config-key). The configuration must be registered exactly once; directory entities cannot be bound. Avoid combining a bound field with [`@Range`](/guide/advanced/config-validation), because binding has its own range check.

#### Lengths of time (`Duration`) {#durations}

As of v7.13.0, a setting can be declared as `java.time.Duration`, so that the operator writes the unit in the file. A list element, a map value and a component of a [record](/guide/advanced/config-converters#records) can be a `Duration` too. This works in modules and in connected external plugins. A module that uses it must declare `api-version: 71300`; an external plugin needs UltiTools 7.13.0 or later on the server.

```java
@ConfigEntry(path = "teleport.warmup", comment = "Time to stand still before a teleport, such as 5s or 1m30s")
private Duration warmup = Duration.ofSeconds(5);
```

```yaml
teleport:
  warmup: 5s
```

The units are `w`, `d`, `h`, `m` (minutes), `s` and `ms`, in lower case. Use each unit at most once, largest first, without spaces, such as `1h30m`. `0` needs no unit. When your code changes the setting, the framework writes the length in days and smaller units, so one week becomes `7d`.

If the text is not a length, or the key has no value (`warmup:`), the setting runs on its declared default, and one warning shows how to write it. An unusable list element or map value is skipped. The file is not changed. To make a setting optional, declare its default as `null`; a key without a value then gives `null`.

A length must not be negative and must be whole milliseconds. Shorten a computed length with `length.truncatedTo(ChronoUnit.MILLIS)` before you assign it. Otherwise `save()` and a reload of that file fail with `ULTI-5009`, and the file is not changed.

[`@Range`](/guide/advanced/config-validation#range) does not apply to a `Duration`. To limit the length, [override `check`](/guide/advanced/config-validation#checking-settings-against-each-other).

#### Numbers without a unit {#bare-numbers}

If a setting was an `int` of seconds and becomes a `Duration`, existing files hold a number such as `30`. The framework does not know its unit, so by default the setting runs on its declared default with one warning. Name the unit that the number had with `bareNumber`:

```java
@ConfigEntry(path = "teleport.cooldown", bareNumber = BareNumber.SECONDS)
private Duration cooldown = Duration.ofSeconds(30);
```

`cooldown: 30` still means 30 seconds, and operators can now also write `1m`. The number stays in the file until the setting is changed. The units are `MILLISECONDS`, `TICKS` (50 ms each), `SECONDS`, `MINUTES`, `HOURS` and `DAYS`.

These old values are read differently than before:

- A fraction such as `30.5` is a length of its own if `bareNumber` is declared. An `int` setting ran on its declared default. A setting that is [bound](/guide/advanced/scheduled-tasks#config-bound-timing) to a task or cooldown takes whole seconds, so the module or plugin is then refused at load, and the message names the key and the value.
- A key without a value runs on the declared default with a warning, as for an `int`. An `Integer` or `Long` setting was `null` there; declare the default as `null` to keep that.

`bareNumber` is allowed only on a setting declared as `Duration` itself, not on a list, a map or a record component. It cannot be combined with [your own converter](/guide/advanced/config-converters#registration-and-lookup) for `Duration`. Both are refused at load.

In a list, a map or a record, no declaration makes old numbers usable, so tell operators to add the unit in the file. Until they do, a list element or map value such as `30` is skipped. One such number in a record makes the whole record unusable: a setting then runs on its declared default, and a record in a list or map is skipped.

#### Texts with colors and placeholders (`ConfigText`) {#config-texts}

As of v7.13.0, a setting that holds a text from the operator can be declared as `com.ultikits.ultitools.text.ConfigText`. A list element, a map value and a component of a [record](/guide/advanced/config-converters#records) can be a `ConfigText` too. This works in modules and in connected external plugins. A module that uses it must declare `api-version: 71300`; an external plugin needs UltiTools 7.13.0 or later on the server.

```java
@ConfigEntry(path = "join-message", comment = "You can use {player}")
private ConfigText joinMessage = ConfigText.of("&aWelcome {player}!");

@ConfigEntry(path = "rules", comment = "One line of chat for each item")
private List<ConfigText> rules = List.of(ConfigText.of("&7Be kind"), ConfigText.of("<gold>No griefing"));
```

```yaml
join-message: '{player} joined'
rules:
- '&7Be kind'
- '<gold>No griefing'
```

The file holds ordinary text. See [Texts written by operators](/guide/essentials/messages#config-text) for sending it, and for the colors, tags and placeholders that operators can use.

- Tell operators to put every text in single quotes. Many characters that are common in such texts, such as `{`, `&`, `[` and `:`, have a meaning of their own in YAML. For a single quote inside the text, write two (`'It''s {player}'`), or use double quotes inside a tag (`'<price:"#,##0.00"> coins'`).
- A key without a value (`join-message:`) is an empty text, never `null`. See [Texts left empty](/guide/essentials/messages#config-text-empty).
- For a text of several lines, declare a `List<ConfigText>` with one line in each item. The [panel](/guide/advanced/panel-integration#module-configuration) does not show a text that contains a line break.
- [`@Size`, `@Pattern` and `@NotEmpty`](/guide/advanced/config-validation#size) cannot be declared on a single `ConfigText`.

You can change a `String` setting to `ConfigText` without changing existing files. These points differ from a `String`:

- Color codes, tags and `{name}` in existing files take effect when the text is sent. Remove your own code that replaced them, and pass the values with `with`.
- A key without a value is an empty text, while a `String` setting is `null`. A setting whose declared default is `null` also starts as an empty text, and a new file holds `''`.
- An empty item (a line that holds only `-`) in a list is an empty text. In a `List<String>` it is skipped, and [operator commands that would delete it are refused](#unread-entries).
- The panel does not show a `ConfigText` that contains a line break, while it does show such a `String`. This includes a text written with `|`, even if it has one line.

#### Enums and registry values

As of v7.10.0, an enum name in the file matches ignoring case and surrounding spaces, so `both` binds to `BOTH`. An exact name takes precedence. If the text matches no constant, the field keeps its declared default and the warning lists up to 20 accepted values.

As of v7.10.0, you can declare a field as `Sound` or another Bukkit registry type instead of storing text and resolving it yourself:

```java
@ConfigEntry(path = "sound.open")
private Sound open = Sound.BLOCK_CHEST_OPEN;
```

```yaml
sound:
  open: minecraft:block.chest.open
```

The value is stored as a namespaced key. When reading, the framework ignores case and surrounding spaces, and the `minecraft:` prefix is optional. It also accepts a constant name that matches the current key with underscores for dots, such as `BLOCK_CHEST_OPEN`. Renamed constants are not recognized: `SLOW` is now `minecraft:slowness`. If existing files may hold such names, register [your own converter](/guide/advanced/config-converters) or ask operators to edit them. The framework does not rewrite the operator's spelling until your code changes that setting. An unknown name keeps the declared default and logs a warning that names the key.

The supported types are `Sound`, `PotionEffectType`, `Enchantment`, `Attribute`, `Biome`, `DamageType`, `Structure`, `StructureType`, `GameEvent`, `Fluid`, `Art`, `MusicInstrument`, `JukeboxSong`, `PatternType`, `TrimMaterial`, `TrimPattern`, `Villager.Profession`, `Villager.Type`, `Cat.Type`, and the `Variant` types of `Chicken`, `Cow`, `Frog`, `Pig` and `Wolf`. Bukkit types that are enums, such as `Material` and `Particle`, are stored by constant name. A sound that exists only in a resource pack is not in the server registry, so store its key as a `String`. The panel's settings editor does not list settings of these registry types.

#### Collections and null

Full inherited generic types drive lists, sets, queues, maps, arrays and enums. Invalid collection/map elements are skipped with a warning; a wrongly shaped whole field uses its initially declared default. Warnings identify the file, key, position and type and redact secret-shaped values. As of v6.3.2, skipped-value warnings render the raw value and reason on one log line; secret-shaped values remain redacted and configuration binding does not repair those values on disk. An unknown declared type refuses module load before any config file is read or created; register a converter rather than accepting raw maps into a custom class. As of v7.10.0, a [record](/guide/advanced/config-converters#records) needs no converter.

Explicit null whole fields and null map values still round-trip; primitive null is invalid. Typed collections (including `List<Object>`) and reference arrays (including `Object[]`) omit null elements on write with one located warning per field. A null element of a typed collection read from the file is likewise skipped with a located warning; plain data in a declared `Object` slot remains plain. As of v7.13.0, null is an empty text where the declared type is [`ConfigText`](#config-texts), also in a typed collection. UUIDs and enums use plain text, and registered Bukkit `ConfigurationSerializable` values use alias-tagged maps. A Bukkit value read into an `Object` slot stays a plain map. Unknown runtime Java objects refuse a save without touching the file.

#### Saved locations (`Location`) {#saved-locations}

As of v7.0.0, Paper 26.3 saves a `Location` with `world_key` in `namespace:path` form, not a world name. A 6.x value containing only `world` (a world name) is still readable; no bulk rewrite is needed. If both fields exist, `world_key` wins. When changing worlds by hand, copy `world_key` from a location already saved in the target world instead of guessing it from the name. If you keep `world`, update it to the same world's name. Changing only `world` has no effect.

An invalid key or a missing or unloaded world does not fall back to `world`. Paper logs `unknown world` and its serialization layer returns `null`; UltiTools treats this as a conversion failure (for example, reason `Alias <alias> did not produce org.bukkit.Location`), not a successfully read null value. Binding falls back to the declared default for an invalid whole field and skips invalid elements of typed collections or maps. Reload still applies the three-way comparison and validation described below; the bad value on disk is not repaired. A standalone Bukkit `World` field still uses a world name, not `world_key`.

#### @Getter and @Setter

To generate accessors with `@Getter` and `@Setter`, [configure Lombok](../quick-start#lombok). For a primitive `boolean`, the getter starts with `is`.

### Get configuration file object

Your main class which extends `UltiToolsPlugin` has a `getConfig` method to get the configuration file object.

You need to get the instance of the plugin main class, and then call the `getConfig` method.

```java
SomeConfig someConfig = module.getConfig(SomeConfig.class);
```

Now you can use the `getter` and `setter` methods to operate the configuration file.

```java
boolean something = someConfig.isSomething();
```

::: tip Set and Save
Nothing is saved when the server stops. Call `save()` when your code makes a change that should reach the file.
:::

Nothing writes configuration at server stop, module unload or module replacement. A module change that was never saved is named in one warning (`ULTI-5025` as of v7.1.0), listing the file and the keys but never values, and is dropped; `ConfigManager#saveAll()` writes nothing and is deprecated. An edit an operator makes to the file while the server runs is never touched by a stop. A file that could not be read or parsed at its last load is named once instead. As of v7.9.0, a valid file whose missing keys or comments could not be written at startup gets its own message, which asks the operator to check write permission on the file and its folder. Earlier versions reported it as a file that could not be parsed. Panel edits acknowledge only touched fields, so unrelated unsaved fields stay unsaved.

As of v7.3.0, the framework reads configuration and bundled module defaults before validating configuration bindings, but writes only after validation passes. If binding validation refuses a module load, existing configuration files are unchanged and missing ones are not created. This also applies in the in-process test kit; directly constructing a module outside framework loading still initializes its files immediately.

A module's `save()` calls on its own configuration during loading (for example, in `@PostConstruct`) also wait for binding validation. They are discarded if validation refuses the load. After loading, `save()` still writes immediately. Defaults are published before `registerSelf()` runs, so returning `false` or throwing there does not undo files already written.

As of v7.7.2, bundled module files not bound to a configuration entity are available on disk when service constructors run. Entity-bound defaults still wait for validation. If startup fails before validation completes, the framework removes unchanged unbound copies created by that attempt. After validation, committed files remain on disk if `registerSelf()` returns `false` or throws. An external plugin that needs a bundled template should continue to call `saveResource` before `UltiToolsAPI.connect(this)`.

Initialization, reload and ConfigManager registry operations are server-thread confined while a server runs. As of v7.1.0, off-thread calls report `ULTI-5014`. Off-thread void operations warn and do nothing; registry getters, JSON readers/writers warn and throw `IllegalStateException`. Panel update/upload/reconnect callbacks queue their complete operation on the server thread and reply after it runs. Entity monitors serialize persistence, but your own asynchronous field mutation is not protected by those monitors. Schedule module mutations/reloads on the server thread.

`UltiToolsPlugin#getConfig(Class<T>)` returns the entity, not a mutable Bukkit YAML object. `isPresentInFile("entry.path")` checks the key in the last load, not the current field value; explicit null and undeclared keys count. It does not establish presence if the file could not be read or parsed. As of v7.10.0, it still reports the keys that were read when the server could not write missing keys or comments to the file at startup; earlier versions returned `false` for every key until a successful reload. Change the declared field and use the entity’s `save()` or the module’s `saveConfig(String path, Class<T> type)` to persist it; both declare `throws IOException`.

::: tip Who writes configuration
Configuration is the operator's to read and edit. Write to it only for a change the operator asked for, preferably with `saveOperatorChange` or `saveOperatorMapEntry` (see [Saving configuration files](#saving-configuration-files)).
For data your own plugin needs to persist, use [Data Storage](/guide/essentials/data-storage) instead.
:::

## Register configuration file

### Automatically register

Use `@UltiToolsModule` on the module class and put the `@ConfigEntity` class in a scanned package. The `config` flag defaults to `true`, including when `@EnableAutoRegister` is used directly. As of v7.2.0, automatic discovery looks for entities and converters only in the module's own JAR or compiled class directory. See [Auto Registration](/guide/advanced/auto-register).

### Manually register

With automatic config registration off, the framework takes the entities from `getAllConfigs()`. The config class still needs `@ConfigEntity`.

```java
@Override
public List<AbstractConfigEntity> getAllConfigs() {
    return List.of(new SomeConfig("some/path/to/config.yml"));
}
```

Do not mix the two modes. When auto-registration is on, the framework still calls `getAllConfigs()` to check the override, not to register entities a second time. Redundant entries are not registered twice. An entry the override asks for but the scan did not find causes the module to be refused.

## Config Validation

UltiTools provides validation annotations to protect against invalid configuration values. See the [Config Validation](/guide/advanced/config-validation) guide for full details.

<<< @/../examples/src/main/java/com/ultikits/docs/config/MyConfig.java

Available validation annotations: `@Range`, `@NotEmpty`, `@Size`, `@Pattern` (from `com.ultikits.ultitools.annotations.config`).

A validation refusal from `validateProposedProperties` or `updateProperties` identifies the declared configuration key (for example `allowed-commands`, not Java field `allowedCommands`) and says that the edit was not applied. The file and running values are unchanged; correct the proposed values and retry the edit, without restarting. Load-time and reload-time validation retain their own diagnostics.

## Saving configuration files

### Write contract

The framework never overwrites configuration an operator wrote, unless the operator asked for that change. What code may write depends on who owns the file:

| File | Code may write |
|---|---|
| A configuration file the module ships (`config.yml`, `spawn.yml`) | the file, the first time, when it does not exist; a declared key the file lacks and the framework's own comments, inserted only; exactly the setting an operator asked to change through a command, the panel or a GUI |
| A file the operator creates (a kit, a menu) | the file, on the operator's create action; on an edit, only the edited part |

Nothing else is written: no save at stop, unload or replacement, no repair of an invalid value, no layout normalization and no cleanup of map keys that 6.2 split at their dots.

Every write goes through one write gate. A write declares the keys it owns; after rendering, every byte outside them must equal the file as read, and the file must still hold the bytes it was read from. Otherwise nothing is written: one WARNING names the file, the keys and the reason, never a value, and the values in memory are used.

A refused explicit write throws `ConfigWriteRefusedException` and leaves the file unchanged. An I/O failure during publication throws `IOException`. If an in-place write fails, the framework tries to restore the previous file. If restoration also fails, it reports the failure, retains the backup and blocks further writes until a successful reload. See [Atomic replacement](#atomic-replacement).

::: tip 7.0 message catalogues
As of v7.0.0, texts in the new `messages/<locale>.yml` catalogues are not customised by copying a file. Operators put only the changed keys into an override file; see [Operator overrides](/guide/essentials/messages#operator-overrides).
:::

### `save()`

`saveConfig(path, type)` saves only a configuration entity registered for that path in the current module. As of v7.0.0, if the path has never been registered, `saveConfig` throws `IllegalStateException` naming the module and path, even if the file exists on disk. It does not create, register or write any file. If the registered entity is not an instance of the requested type, `saveConfig` throws `ClassCastException` naming the module, path, requested type and registered entity type. As of v7.1.0, the missing registration reports `ULTI-5018` and the type mismatch reports `ULTI-5019`. Register the entity before saving, or call `save()` directly on the registered entity you already hold. Do not catch `IllegalStateException` to test for a registration: `saveConfig` throws the same type when it is called off the server thread.

`save()` writes only the settings the module changed since the last load or save, and only where the file still holds the value it was read with. A setting declared as a `Map` is written entry by entry; a list, or a Bukkit value such as a `Location` or `Vector`, is written whole or not at all. A save never inserts a key the file lacks, never rewrites a comment and never removes a map entry the module did not remove.

A value the operator edited on disk, a key the operator deleted and a value the framework could not use (`interval: 3O0`) are therefore never written over. The module's change stays in memory and one WARNING names the key. The comparison uses the text last read: after an operator edits a setting on disk without `/ul reload`, even one that keeps its value such as `64` to `64.0`, the module's next change of that setting is not written until a reload reads the file again. A save with nothing to write leaves the bytes and the modification time unchanged.

### Operator commands

Use `saveOperatorChange` for a declared setting the operator asked to change, and `saveOperatorMapEntry` for one map entry. This example assumes `spawn.location` is declared as one `Location` field, not as separate child fields:

```java
// /setspawn: write the declared Location setting as one value
config.setSpawn(player.getLocation());
config.saveOperatorChange("spawn.location");

// /autoreply add <name>: write exactly one map entry; entries the operator added by hand stay
config.getRules().put(name, rule);
try {
    config.saveOperatorMapEntry("autoreply.rules", name);
} catch (ConfigWriteRefusedException refused) {
    config.getRules().remove(name); // keep memory equal to the file
    sender.sendMessage("Not saved: " + refused.getReason());
}
```

Naming a map setting in `saveOperatorChange` writes the whole map and drops entries the operator added by hand; use `saveOperatorMapEntry` for a command that changes one entry. As of v7.12.2, an entry that the last load could not read is not dropped this way: [the write is refused](#unread-entries). A refusal throws `com.ultikits.ultitools.config.ConfigWriteRefusedException`, an `IOException` whose `getReason()` names the reason without a value: reply that nothing was saved and why, and roll back the in-memory change so the running state matches the file. A path that is not a declared entry throws `IllegalArgumentException`. Both methods run on the server thread.

As of v7.7.4, for both modules and connected plugins, an empty map setting stays `rules: {}` until you add an entry. When the write owns that empty map, `saveOperatorMapEntry` and `save()` put the first entry on its own indented line. You can then add more entries one at a time.

As of v7.8.0, modules and connected plugins can also save a nested key directly into `rules: {}`. If the in-memory entry `a` contains `k1` and `k2`, calling `saveOperatorMapEntry("rules", "a", "k1")` creates `a` and writes only `k1`. Each missing parent must be created by that same write. The call still refuses a write if a parent map is explicitly `null` or if the line is shared with another entry. It replaces a `null` at the named key itself.

The following restriction applies to single-entry writes with `saveOperatorMapEntry` (throws `ConfigWriteRefusedException`) and `save()` (logs a warning without throwing). If the operator wants to replace the entire map, `saveOperatorChange("rules")` can write it directly, overwriting any hand edits since the last read.
If an older file already contains `rules: {first: hello}`, adding a second entry would also rewrite the line holding `first`. The framework refuses that edit. Back up the file, put each entry on a separate line under `rules:` with its original value, run `/ul reload` and retry.

### Write the file first, then change memory

As of v7.10.0, modules and connected plugins can pass the new value instead of setting it first. The configuration takes it only after the file was written. After any exception it holds the same objects as before, so there is nothing to roll back:

```java
// /setspawn
try {
    config.changeAndSave("spawn.location", player.getLocation());
} catch (IOException failure) {
    sender.sendMessage("Spawn was not changed.");
}

// /autoreply add <name>, setkeyword <name>, remove <name>
config.putOperatorEntry("autoreply.rules", name, rule, EntryPresence.MUST_BE_ABSENT);
config.putOperatorEntry("autoreply.rules", name, changedRule, EntryPresence.MUST_BE_PRESENT);
config.removeOperatorEntry("autoreply.rules", name);
```

`changeAndSave` also takes a `Map` of several settings: either all of them are written and changed, or none is. `putOperatorEntry` works without a condition too. These methods write the file exactly as `saveOperatorChange` and `saveOperatorMapEntry` do, so everything above about refusals and hand-added entries applies, and they also run on the server thread.

- The value must fit the declared type (`IllegalArgumentException` otherwise). It must also satisfy the validation annotations and the class's own [`check`](/guide/advanced/config-validation#checking-settings-against-each-other) (`ConfigurationException` otherwise). Nothing is written in either case.
- If the class overrides `check` and the file changed since it was last read, the call throws `ConfigWriteRefusedException`. Reload first.
- Pass a new object. To change a list or a map, change a copy, including any element you change, and pass the copy. If you change the object the configuration already holds and pass that, the call throws `IllegalArgumentException`, because the earlier content could not be restored.
- `putOperatorEntry` and `removeOperatorEntry` replace the map with a changed copy, so a thread that is iterating over it is not disturbed. Read the map from the configuration each time instead of keeping a reference to it.
- Fields are not synchronized. Another thread can briefly see the new value while it is being checked, even if it is then refused.
- Change listeners are not called.

To write one entry of a map inside a map, use `saveOperatorMapEntry` with several keys.

### Presence conditions

A map-entry write can also depend on whether the entry is already in the file. Pass an `EntryPresence` as the first argument of `saveOperatorMapEntry`. Use `MUST_BE_ABSENT` for a command that creates an entry, so it never replaces one the operator added by hand since the last reload. Use `MUST_BE_PRESENT` for a command that changes an existing entry, so it never writes back one the operator deleted. The module does not need to read the file itself:

```java
// /autoreply add <name>: create the rule only if the file does not hold one of that name
config.getRules().put(name, rule);
try {
    config.saveOperatorMapEntry(EntryPresence.MUST_BE_ABSENT, "autoreply.rules", name);
} catch (ConfigEntryPresenceException exists) {
    config.getRules().remove(name);
    sender.sendMessage("A rule named " + name + " is already in the file; run /ul reload to see it.");
} catch (ConfigWriteRefusedException refused) {
    config.getRules().remove(name);
    sender.sendMessage("Not saved: " + refused.getReason());
}
```

The condition is checked on the same read of the file that the write gate verifies the write against. An edit saved after that read makes the gate refuse the write, because the file changed. An entry is present when its whole key path exists where the framework reads the setting: its nested keys, or the flat dotted form, followed by the map keys, each one whole key. An entry holding `null` (`name: ~`) is present. An entry under a missing, `null`, empty (`{}`) or non-map key is absent, and so is every entry of a missing or comment-only file.

When the condition does not hold, nothing is written and the call throws `com.ultikits.ultitools.config.ConfigEntryPresenceException`. It is a `ConfigWriteRefusedException`: `getRequired()` names the condition that failed, and `getReason()` names the entry's key path. The framework logs nothing above FINE for it, because your command reports it. A `null` condition throws `IllegalArgumentException`. When called without `EntryPresence`, `saveOperatorMapEntry` does not require the entry to be present or absent.

### Entries that could not be read {#unread-entries}

A load skips an entry of a list, set, map or array that it cannot read, and logs a warning. Examples are a misspelled material and a location in a world that is not loaded yet. The file still holds the entry, but the value in memory does not.

As of v7.12.2, an operator command no longer deletes such an entry. Earlier versions write the setting as the module holds it, so the entry disappears from the file without a message; only settings that hold [records](/guide/advanced/config-converters#records) are protected. The rules are the same for modules and connected external plugins:

- `saveOperatorChange` and `changeAndSave` throw `ConfigWriteRefusedException` for the setting, and the file is not changed.
- `saveOperatorMapEntry`, `putOperatorEntry` and `removeOperatorEntry` still write the other entries of a map. They can also replace or remove an entry whose key was read but whose value was not. They refuse an entry if something inside it could not be read, for example one location in its list.
- If the key itself could not be read, such as a misspelled material used as a key, correct it in the file. For such a key, `putOperatorEntry` and `removeOperatorEntry` throw `IllegalArgumentException`, and `saveOperatorMapEntry` removes the entry from the file.
- The last load decides. If the world loads later, the write is still refused until a reload, because the value in memory still lacks the entry.
- An empty list item (a line that holds only `-`) counts as an entry that could not be read, unless the element type is `Object` or, as of v7.13.0, [`ConfigText`](#config-texts). Delete the line or give it a value, then reload.
- If your code puts a new value for the unread entry into the map in memory, writing the whole map is refused. Write that entry with `saveOperatorMapEntry` instead, or do not put the value into the map first and pass the new object to `putOperatorEntry`. After that, the whole map can be written again.

A setting whose value could not be read as a whole is written as before. `save()` and panel edits have not changed: `save()` leaves such an entry alone, and the panel shows and writes what the file holds.

`getReason()` names the setting and the entry, never a value. A list entry is named by its position, counted from 0:

```text
'warps.1' in the file could not be read when it was last loaded, and writing setting 'warps' would delete it; correct the file (or load the world it names), then run /ul reload and try again
```

Show this reason in your command. If you ignore the exception, the sender does not learn that nothing was saved.

### Refused writes

The writer leaves the file unchanged if it cannot read or parse it, finds YAML anchors, aliases or merge keys, detects a concurrent edit or cannot isolate the requested change. The diagnostic names the keys and reason and includes the line number when available. If another editor saved the file, run `/ul reload` and reconcile the changes.

A runtime failure of the YAML library while a write is applied, rendered or checked is a refusal too. Writing a map into an entry that holds `null` with an inline comment (`foo: ~  # placeholder`) is one such layout. The reason names the keys, the step that failed and the failure's class, for example `the file cannot be written at autoreply.rules.foo: rendering the document failed (EmitterException)`.

As of v7.15.0, the writer copies unrelated lines and parses the result to verify every value. Aligned spaces, mixed line endings, leading zeros (`007`), `[minecraft:stone, minecraft:dirt]`, multiline text, `!!binary` values and block sets elsewhere can keep their spelling. Parsing rules are unchanged. Quote numeric-looking text and avoid binary map keys.

- The writer can refuse edits that move or lose comments. For a mapping ending in a commented-out entry, edit by hand or write the new key separately. Move inline comments above the key before switching to multiline text. Save child notes separately before replacing a section or resizing a list, as these changes can still discard them.
- If editing a section fails, match its indentation width to the rest of the file. A byte-order mark (BOM) immediately before `---` can prevent edits to the first key. With a BOM and unusual spelling elsewhere, deleting the first key can also fail. Save as UTF-8 without a BOM.
- Startup can insert declared keys in empty files and files containing only blank lines, spaces or comments, including indented comments. `save()` never fills missing keys. For a BOM alone, add a setting by hand first.

On Windows, if a lock prevents moving the file, the writer checks the destination before retrying with delays of 10, 20, 40 and 80 ms (five attempts, up to 150 ms of backoff). If the lock also prevents reading, the save stops immediately. Close the program holding the file and retry.

Since v6.3.2, the framework can insert a missing sibling key directly after a key with no value (`c:` with nothing after the colon), preserving that line byte for byte, even when the inserted setting has a declared comment ([#628](https://github.com/UltiKits/UltiTools-Reborn/issues/628)). If a key being written shares a line with a key outside the write, the writer refuses with `a key this write owns shares line N with a key it does not own`, where `N` is the line number. A key with no value reads as `null`, not an empty string; as of v7.13.0, a [`ConfigText`](#config-texts) reads it as an empty text. To leave a text setting blank, write `key: ''`.

In a separate `@ConfigEntity` startup test on UltiTools 7.7.0 and Paper 26.3 build 258, the file began with only `c:\n`. Startup appended the missing sibling and its declared comment, leaving the original line unchanged.

### Layouts the reader cannot read

If a file is unreadable, is not valid UTF-8, or cannot be parsed, startup uses the declared defaults if they pass validation and does not overwrite the file. Reload refuses the update and keeps the running values. The startup SEVERE message is `Cannot load <file>: <cause>; file will not be overwritten`. On reload the failure reason is `Cannot reload <file>: <cause>; the file and the running values are unchanged`. The cause is safe information such as the parse line and column or the exception class, not a source snippet. Correct the file and reload it successfully before trying to write it again.

### Deleted keys, emptied sections and blank settings

Deleting a key is how an operator resets a setting: the next start inserts the declared key the file lacks, with its default and comment. To leave a text setting blank, an operator writes an empty string (`key: ''`); for a text setting an empty string is read as blank and is never rewritten by a start, a reload or a save of another setting. A number, true/false or other non-text setting has no blank value: `''` there is reported in one WARNING, the declared default runs in memory, and the file keeps `''`. If your module documents how to reset or clear a setting, say exactly that.

A key whose section the operator emptied is put back too ([#620](https://github.com/UltiKits/UltiTools-Reborn/issues/620)). When the deleted key was the last one of its section, the section key is left alone with nothing after the colon (`messages:`), which reads as no value at all; deleting every child is most likely accidental, so the insert expands that line instead of being refused at every start. That one line is the only line outside the inserted keys the write may touch: it keeps the key as written, the comment text and its line ending, and only its whitespace may be normalized (a space before the colon, the spaces before the comment, trailing spaces), so `messages :   # reset  ` comes back as `messages: # reset`. The section's value becomes exactly the inserted keys. A child the operator commented out under the line stays where it is, below the restored keys, when its comment lines follow the section line directly as one run at the file's indentation; a blank line before them, two runs split by a blank line, or a comment deeper than the file's indentation is refused instead, at every start, with the file unchanged. The same holds for `saveOperatorChange`, `saveOperatorMapEntry` and a panel edit, so a command that adds the first rule to an emptied `rules:` is written, not refused.

At startup, the framework preserves an explicit `messages: {}`, `messages: ~` or `messages: null` and refuses to insert missing settings below it. Look for `is written as an explicit empty value` in the warning. Delete the value so the line ends after the colon (`messages:`), or add the keys by hand ([#610](https://github.com/UltiKits/UltiTools-Reborn/issues/610)).

As of v7.7.4, keep `rules: {}` for an empty map. The workaround below that leaves the line ending in `rules:` applies only to 7.7.3 and earlier.
For a map setting, `saveOperatorMapEntry` throws `ConfigWriteRefusedException` for `rules: ~` or `rules: null`. In 7.7.3 and earlier, `rules: {}` accepts only the first entry and refuses subsequent additions ([#1667](https://github.com/UltiKits/UltiTools-Reborn/issues/1667)). To allow repeated additions, delete the empty value so the line ends after the colon (`rules:`). With no child keys, the module reads `null` even if the field has an initializer. If the field is null, assign it a mutable map before adding and saving the first entry.

A missing setting is inserted below the section the file already holds it in, never into a second form of that section ([#614](https://github.com/UltiKits/UltiTools-Reborn/issues/614)). With `a.b:` holding `c: 3` and a declared `a.b.d`, the start writes `d:` under `a.b:`, not a nested `a:` / `b:` copy that Bukkit's `YamlConfiguration` would read as replacing the flat section. When another setting of the section is written with the rest of its path as one dotted key (`a:` / `  b.c: 3`), the missing setting takes the same form beside it (`  b.d: 2`); siblings written in different splits leave it undecided, and the insert is refused. When the file holds that section in several forms, the setting goes below the one form holding another declared setting of the section; when none or more than one does, the insert is refused, naming the file and the setting, and the declared default runs in memory.

### Operator files a module manages

`com.ultikits.ultitools.config.OperatorFiles` writes a YAML file a module manages for the operator, such as a kit file, on an explicit operator edit. It writes only the named keys, through the same gate, and only while the file still holds the bytes it was read with:

```java
OperatorFiles.Snapshot snapshot = OperatorFiles.read(kitFile);
Map<List<String>, Object> edit = new LinkedHashMap<>();
edit.put(Arrays.asList(kitName, "items"), serializedItems); // plain data only
OperatorFiles.WriteResult result = OperatorFiles.write(snapshot, edit);
```

The result is `WRITTEN`, `UNCHANGED`, `FILE_CHANGED` (the file changed since `read`) or `REFUSED` (a layout or anchors, with the gate's WARNING). Each key in the list is one whole key, so a name containing `.` stays one key. `OperatorFiles` never creates, deletes or renames a file and is not for `@ConfigEntity` files.

As of v7.7.2, `OperatorFiles.write` and `CrashSafeYamlFiles.write` accept immutable key paths created with `List.of(...)`. In v7.7.1 and earlier, both methods throw `NullPointerException` for such a path ([#1424](https://github.com/UltiKits/UltiTools-Reborn/issues/1424)); use `Arrays.asList(...)` as shown above if you still support those versions.

As of v7.10.0, `OperatorFiles.writeAndReport` writes in the same way and also returns the snapshot for the next write, so you do not have to read the file again:

```java
OperatorFiles.WriteReport report = OperatorFiles.writeAndReport(snapshot, edit);
snapshot = report.getSnapshot().orElse(snapshot);
```

`getSnapshot()` holds the text that was just written, not a new read of the file. If the operator edits the file afterwards, your next write returns `FILE_CHANGED` instead of treating that edit as your own. It is empty after `FILE_CHANGED` and `REFUSED`. After `REFUSED`, `getRefusal()` says what kind of obstacle there was:

| Refusal | Meaning | What to do |
|---|---|---|
| `UNSUPPORTED_FILE_SYSTEM` | Only from `CrashSafeYamlFiles`: the file system is not supported | You can use `OperatorFiles.write` if its weaker guarantees are enough |
| `UNSUPPORTED_TARGET` | Only from `CrashSafeYamlFiles`: the file is read-only, a symbolic link or not a regular file | Tell the operator. Do not write it another way, because this can be intended |
| `UNEDITABLE_CONTENT` | The file cannot be read or parsed, or the edit would change something else in it | The operator has to edit the file |

Later versions may add values, so treat one you do not know as "do not write".

#### ItemStack persistence in YAML {#itemstack-yaml-round-trip}

On UltiTools 7.7.0 and Paper 26.3 build 258, a test wrote the Base64 strings from `ItemStackUtils` to an operator-managed YAML file with `OperatorFiles.write` and read them back after restarting the server. The diamond sword and the stack of three gold ingots each matched their input by `ItemStack.equals()`; the sword kept its name, lore and persistent data. The array kept its four positions, with both the original `null` and the empty AIR slot read back as `null`. Inserting one LF in the Base64 string did not change the decoded array.

Passing the sword itself to `OperatorFiles.write` instead of a string threw `IllegalArgumentException` and left the file byte for byte unchanged. Serialize the item before passing it to `OperatorFiles.write`. This test did not cover a typed `ItemStack` field declared with `@ConfigEntry`.

### Opt-in crash-safe YAML writes

`com.ultikits.ultitools.config.CrashSafeYamlFiles` provides strict single-file publication for a module's explicit operator create or edit action. It is opt-in: existing modules, `OperatorFiles.write`, `@ConfigEntity` saves and panel writes do not switch to it. It is not for automatic saves, credentials, framework state, arbitrary bytes, file repair, deletion or renaming, and it is not a multi-file transaction.

| Method | Use and result |
|---|---|
| `write(OperatorFiles.Snapshot, Map<List<String>, Object>)` | Edit only the named complete key paths; returns `WRITTEN`, `UNCHANGED`, `FILE_CHANGED` or `REFUSED`. A missing target is `FILE_CHANGED`, not recreated. |
| `create(File, Map<String, Object>)` | Publish a complete plain-data root map only when no entry exists; returns `WRITTEN`, `FILE_CHANGED` or `REFUSED`, never `UNCHANGED`. An existing file, directory or dangling symlink is `FILE_CHANGED`, even with identical content. The parent directory must already exist. |

Both methods declare `throws IOException` and copy and validate their arguments before I/O. Null arguments or keys, invalid write paths and non-plain values throw `IllegalArgumentException`; serialize Bukkit objects first. Keys containing dots are whole keys, null values are allowed, and an empty root map is valid for creation. Neither method changes your live objects.

```java
OperatorFiles.Snapshot snapshot = OperatorFiles.read(kitFile);
OperatorFiles.WriteResult edited = CrashSafeYamlFiles.write(snapshot,
        Collections.singletonMap(Arrays.asList(kitName, "items"), serializedItems));
OperatorFiles.WriteResult created = CrashSafeYamlFiles.create(newKitFile,
        Collections.singletonMap("items", serializedItems));
```

As of v7.10.0, `CrashSafeYamlFiles.writeAndReport` and `createAndReport` also return the new snapshot and the kind of refusal, as described for [`OperatorFiles.writeAndReport`](#operator-files-a-module-manages).

Update live state only after `WRITTEN` (or `UNCHANGED` for an edit). `FILE_CHANGED` means the snapshot no longer authorizes the edit, or a creation target exists; `REFUSED` means the gate cannot safely perform the operation. An edit reuses the plain-data, fingerprint and parse/render/reparse checks: every unowned byte, including comments, unknown keys, BOM and line endings, must remain identical. Malformed, anchored or unpreservable YAML is refused, never repaired. Empty edits and semantic no-ops return `UNCHANGED` without staging or metadata changes.

#### Filesystem and metadata requirements

The `File` and snapshot entry points use the JVM's default filesystem. Actual publication requires ordinary files on a local default POSIX filesystem with native atomic rename/link semantics and working POSIX attributes. Normal Windows filesystems are unsupported. An existing final symlink or nonregular edit target is refused, not followed; the real parent is resolved before appending the final basename. Supply trusted module paths: this API is not a path sandbox.

Existing files retain the nine POSIX permission bits, owner and group, applied and verified on the staged inode before commit; failure aborts publication. A target without a write bit, or not writable by the process, is refused. Staging is created exclusively at mode `0600` before content is written, narrowed to `0000` before a required owner/group transition, then given its verified final mode. New files keep the process-created owner/group and mode `0600`. Non-POSIX filesystems or a Java-exposed ACL view on the parent, target or stage are refused.

The helper does not copy ACLs. Absence of a Java ACL view does not prove the absence of Linux ACLs, default ACLs, security labels or xattrs. Do not adopt it where those, special mode bits, alternate streams, inode identity, hard-link relationships, creation times or arbitrary flags must be preserved. Replacement creates a new inode, so existing hard-link aliases keep the old content; not every incompatible metadata layout can be detected.

#### Publication and interruption

A same-directory `<name>.ultitools-stage-<32 lower-case hex>.tmp` receives the complete UTF-8 content and promised metadata, then `FileChannel.force(true)` and a successful close, before publication. Existing-file edits commit with `ATOMIC_MOVE`; creation uses exclusive native POSIX hard-link publication of the completed stage, not an atomic move treated as create-if-absent. Unsupported atomic replacement or link publication throws `IOException` without copy, ordinary-move, in-place truncation or journal fallback.

With a functioning OS and filesystem, a process crash leaves old/absent or complete-new final content. Directory forcing after publication is best effort and warns on failure; `WRITTEN` means complete publication, not universal power-loss durability. OS crashes, sudden power loss, remote storage, device/controller failure and filesystem recovery are outside this guarantee. Same-JVM gate writes serialize and recheck bytes, kind and promised metadata before commit, but there is no cross-process lock: an external edit, rename or chmod can race the final check. Do not share these files with uncoordinated writers.

#### Retained temporary files

There is no startup scan, journal, replay, automatic promotion or rollback. Cleanup removes only this invocation's exact regular-file temp while its non-null file key still proves its identity. Failed or uncertain cleanup leaves a warning naming the temp; later calls do not reuse or delete it. A pre-commit cleanup failure does not hide the original error, and a post-commit one still returns `WRITTEN`; creation can leave a second hard link to the complete new content. Strict reads do not run the legacy temp/backup maintenance.

After interruption, stop the server and competing writers, then inspect the target and named leftovers. Never assume a temp is newer or authoritative, or promote it automatically. Remove only a temp recognized as no longer needed; otherwise keep it and use an independently trusted backup or the module's explicit recreate action. Retained temps may contain new data under the final POSIX mode: protect them like the YAML file itself.

### Atomic replacement

Ordinary configuration writes and `OperatorFiles.write` can fall back to an in-place write with a backup; the opt-in helper above never uses that fallback.

Comments on individual list items can be kept only if the list keeps its length. Bukkit does not preserve list-item comments. As of v7.7.1, if an edit to a same-length block list would move a standalone comment attached to a list item, the write is refused and the file stays unchanged.

Writes first force a same-directory temporary, then replace atomically. Only unsupported atomic move, EBUSY/cross-device or permitted temporary-creation refusal allows backed in-place fallback. As of v6.3.0 the backup is named `<file>.ultitools-backup-<16 hex>` and is forced before the target is opened; a backup this server run wrote for the same file, still holding what it wrote, is refreshed from the current target through a forced temporary and atomic replacement. An operator's own `<file>.bak` is never read, written or deleted. A backup refusal leaves target and previous backup untouched. As of v6.3.0, if the in-place write then fails after the target was opened (a write that stops part-way, or a failed force), the framework first writes the target's previous bytes back from the backup and removes the backup. Only then does the `IOException` reach the caller, so the file holds what it held before the write. A panel batch puts back every file it opened the same way and fails.

If putting the file back fails too, one SEVERE names the file and the backup, never content, and the backup is kept. The configuration then treats the file as changed since it was read until a reload: an operator change or a panel edit is refused with "the file changed since it was read", and `save()` writes nothing. The operator compares the file with the backup, copies the backup over it if needed, and reloads. A backup that served a successful in-place write is removed by the next successful strict load of the file, and only while its bytes still match what was written.

An unreadable, malformed or non-UTF-8 file is protected on every entity write route until a successful load clears that protection. A startup write that fails with an I/O error protects the file in the same way; as of v7.9.0, refused panel edits and operator saves then name the failed write as the reason.

Registration batches buffer initialization writes until every selected entity binds and validates; refused batches change no files. Accepted files then persist independently, through the write gate and only while each file still holds the bytes read at registration. Multi-file panel updates instead validate and stage all touched files, then commit and acknowledge together, with in-process rollback on ordinary refusal. Persistent storage failure can prevent restoration; crashes between moves are not a crash-safe multi-file transaction.

A panel update validates and stages the touched files before committing them together. On ordinary refusal it restores any files it wrote, does not commit the live changes, and reports failure. A storage failure can also prevent restoration; this is not a crash-safe multi-file transaction.

Panel map leaf edits use actual whole file keys and the full declared field converter. A unique changed leaf persists; ambiguous or missing changed paths refuse the whole payload by name. Unchanged displayed leaves are not edits. Untargeted pending memory values and independently edited disk siblings are preserved.

A panel edit writes only the keys it names, through the write gate: it replaces an operator-edited value at exactly those keys, which is the operator's consent, and every other byte of the file stays. A file the gate refuses gets an error reply naming the reason. An edit of one field of a Bukkit value such as a `Location` writes that value as the file holds it with the one field changed, so the other fields keep the operator's text (`y: 64` stays), and only while the file still holds the value it was read with; otherwise the reply asks for a reload first.

## Configuration file reload

```java
UltiToolsPlugin.getConfigManager().reloadConfigs(module);
```

This call reloads the files only. It does not apply configuration bindings, reread module message overrides, refresh comments or call `onReload()`. As of v7.10.0, it does run the [`@OnConfigChange` methods](#bean-reload-hooks) of the reloaded files. `/ul reload` runs all of these steps for a module, and so do the module's own `reloadSelf()` and `reloadWithReport()`. A module can therefore offer the same reload from its own command. As of v7.10.0, `reloadAndReply` also answers the sender with the messages of `/ul reload <name>`, in the sender's language:

```java
@CmdMapping(format = "reload", permission = "mymodule.reload")
public void reload(@CmdSender CommandSender sender) {
    plugin.reloadAndReply(sender); // plugin is the injected UltiToolsPlugin
}
```

A failed reload is logged and answered, not thrown. For a partial reload the console gets no reply, because the log line already names the parts that did not reload. In earlier versions, or for a reply of your own, use `reloadWithReport()`:

```java
@CmdMapping(format = "reload", permission = "mymodule.reload")
public void reload(@CmdSender CommandSender sender) {
    try {
        ReloadReport report = plugin.reloadWithReport(); // plugin is the injected UltiToolsPlugin
        sender.sendMessage(report.isPartial()
            ? "Partly reloaded: " + String.join("; ", report.getPartialReasons())
            : "Reloaded");
    } catch (RuntimeException e) {
        sender.sendMessage("Reload failed: " + e.getMessage());
    }
}
```

`reloadWithReport()` returns the parts that did not reload; `reloadSelf()` runs the same steps and returns nothing. Both log a failure and then rethrow it. Call them on the server thread, so do not add `@RunAsync` to this command. On another thread nothing is reloaded: the refusal is logged and the report is partial.

An external plugin has no `onReload()` hook. It calls [`UltiToolsAPI.reload(this)`](/guide/advanced/external-plugin-api#typed-configuration), which also returns a `ReloadReport`, or, as of v7.10.0, `UltiToolsAPI.reloadAndReply(this, sender)`. Also as of v7.10.0, its beans can use [`@OnReload` methods](#bean-reload-hooks) in place of the hook.

Reload performs a three-way comparison of the last effective baseline, live fields and incoming file. Memory-only edits survive and stay dirty; disk-only edits are adopted; conflicts take disk with a located, redacted warning. Maps merge recursively by whole keys and lists/scalars are atomic. A whole field the operator deleted from the file binds its declared default, with one warning naming the key, unless the module changed it since the last load or save; the file is not written either way. A failed reload of one configuration entity is all-or-nothing: if it fails, for example because validation rejects a value, memory is exactly as it was before the call and the exception is rethrown. A rejected value therefore cannot stay in a field and be kept by the next reload as an unsaved edit over the corrected file; fix the file and reload again. The same applies to a file that cannot be read or parsed: the reload throws `ConfigurationException` naming the file, and a module that calls `reload()` itself and catches only `IOException` should also catch `ConfigurationException` to report it. Memory-only map order is preserved when that disk map is unchanged; reload does not write it. This is not a concurrent map-insertion ordering policy.

A module reload is not a transaction across files. The first failing file stops the remaining steps for that module. Earlier files keep their reloaded values; the failing file keeps its running values. The module override reload, final token-comment refresh and `onReload()` hook are not reached. A full reload still processes other modules.

As of v7.0.0, a full `/ul reload` first rereads framework config, the fallback language and framework message overrides, then reloads modules. As of v7.2.0, it then [reloads connected external plugins](/guide/advanced/external-plugin-api#typed-configuration). As of v7.10.1, if the framework's `config.yml` [cannot be read](/guide/essentials/data-storage#unreadable-config), the running framework settings stay in effect and the reply gives the reason. `/ul reload <name>` does not reread those global settings. After a module's config files reload, the framework applies config bindings, rereads that module's message overrides, refreshes framework-owned token comments in the current fallback language, and calls `onReload()`. As of v7.10.0, [bean hooks](#bean-reload-hooks) run just before it. Replacing a JAR requires a restart; reload does not re-register commands. See [Reloading messages](/guide/essentials/messages#reloading).

### Reload hooks on beans {#bean-reload-hooks}

As of v7.10.0, a singleton bean can react to a reload itself. This works in a module and in a connected external plugin, and the main class does not have to forward the call.

```java
@Service
public class SideBarService {
    @Autowired
    private SideBarConfig config;

    @OnConfigChange(SideBarConfig.class)
    void rebuild() {
        // Runs after the file was read again.
    }

    @OnReload
    void restart(ReloadReport report) {
        // Runs on every reload of the whole module or plugin.
    }
}
```

| | `@OnConfigChange` | `@OnReload` |
|---|---|---|
| `/ul reload`, `/ul reload <name>`, `UltiToolsAPI.reload(this)` | Runs once per method, first | Runs second |
| Panel edit of the configuration file (modules only) | Runs | Does not run |
| Your code calls `reload()` on the configuration | Runs | Does not run |
| First load at startup, `save()` | Does not run | Does not run |
| Parameters | None | None, or one `ReloadReport` |

As of v7.14.1, a missing class or incompatible library in one change listener produces a warning and later listeners still run. Only modules support panel edits. If the module fails to reload because a dependency cannot be linked after a save, the panel reports both the saved file and the failed reload. Server owners should check the dependency named in the warning.

- During a reload of the whole module or plugin, both run after all its configurations, configuration bindings and messages are reloaded. A module's main-class `onReload()` runs last.
- Beans run in the order in which they were created, so an injected bean runs before the bean that uses it.
- `@OnConfigChange` runs each time the file is read again, even if no value differs. Do not reload the watched configuration inside it.
- If a method throws, the console shows a warning with the stack trace and the other methods still run. The reload is reported as partial and names the method. A panel edit is answered as saved but not fully applied.
- If one configuration fails to reload, the `@OnConfigChange` methods for the files that were already reloaded still run. `@OnReload` does not.
- Methods must be non-static and return `void`; any visibility works. Any other declaration refuses the module or plugin at startup. Prototype beans and the main class are not called.

A listener added with `addChangeListener(...)` stays until you remove it. Add it once, for example in a `@PostConstruct` method. If you add it in a method that runs on every reload, one more listener is added each time. The annotations need no registration.

### Replaced copies and failure messages

No configuration of an older module copy is saved when a newer copy replaces it. The newer copy reads the files as they are; once it is active, one warning names the old copy's dropped file and keys. Unload releases its registry owners and writes nothing.

On a module reload failure, the shipped console messages are `Module '<module>' failed to reload: <error>` in English and `模块 '<module>' 重载失败：<error>` in Chinese. The underlying reason can still be in English.

## Known limits

As of v7.3.0, if you create or edit a file after the framework's startup write check, or a later I/O error prevents the write, startup still uses the prepared configuration and does not revisit which components were registered. This applies to modules and to external plugins using `UltiToolsAPI.connect(this)`. The framework does not overwrite a newer operator file. Check the warning, resolve the write problem or confirm the settings on disk, and restart to use those settings.

Neither ordinary config writes nor the opt-in crash-safe helper provides a crash-safe multi-file transaction. Do not edit the same files through uncoordinated writers at the same time.
