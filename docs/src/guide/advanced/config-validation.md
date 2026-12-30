# Config Validation

This guide targets UltiTools-API 7.x (examples target 7.15). For 6.x, see the [archived v6.5.0 guide](/v6.5.0/guide/advanced/config-validation.html).

UltiTools provides declarative validation annotations for configuration fields.

The same rules apply to configuration entities in connected plugins. Where the module examples below show startup refusal, invalid configuration prevents `UltiToolsAPI.connect` from completing. Correct the file before reconnecting.

## Available Annotations

### @Range

Validates that a numeric value falls within a specified range (inclusive).

Before compiling the `MyConfig` example, [configure Lombok](../quick-start#lombok).

<<< @/../examples/src/main/java/com/ultikits/docs/validation/MyConfig.java

If the module is named `MyModule` and an operator sets `maxHomes: 999`, the framework refuses the module and leaves the file intact. The validation reason appears as follows; this text is not translated:

```text
Module 'MyModule' refused to load: configuration file 'config/config.yml' violates its validation constraints (1): field 'maxHomes' value 999 is out of range [1.0, 10.0]. The file was not modified - fix the value(s) and restart.
```

| Attribute | Type | Default | Description |
|-----------|------|---------|-------------|
| `min` | `double` | `-Double.MAX_VALUE` | Minimum allowed value (inclusive) |
| `max` | `double` | `Double.MAX_VALUE` | Maximum allowed value (inclusive) |

A value must satisfy `min <= value <= max`. NaN (`.nan` in YAML) is out of every range, and an infinity (`.inf`, `-.inf`) is out of range unless that bound is itself infinite, for example `max = Double.POSITIVE_INFINITY`. `@Range` checks numbers only. On a [`Duration`](/guide/essentials/config-file#durations) (as of v7.13.0) it is a declaration error. [Override `check`](#checking-settings-against-each-other) to limit one.

### @NotEmpty

Validates that a value is not empty. On text (a `String`, or a `char`), a value that is null or blank after trimming whitespace refuses the owning module at load.

```java
import com.ultikits.ultitools.annotations.config.NotEmpty;

@NotEmpty
@ConfigEntry(path = "serverName", comment = "Display name of the server")
private String serverName = "My Server";
```

An absent key is not an explicit empty value. An absent key uses the declared default on startup; reload also takes live changes into account. A blank string or an explicit null `String` value fails `@NotEmpty`.

`@NotEmpty` also applies to collections, maps and arrays, with a different outcome. When a load or reload finds the value empty (empty or `null` in the file, or a list whose every entry failed to bind), the module runs on the field's declared default in memory and logs one warning naming the file, the key, the value kind, the value as written and the default. Both values are redacted when the field name, a key segment, or a map key inside the value or the default looks like a secret. The module loads, and the file is not written.

```java
@NotEmpty
@Size(min = 1, max = 15)
@ConfigEntry(path = "lines", comment = "Sidebar lines (1-15)")
private List<String> lines = new ArrayList<>(Arrays.asList("Welcome", "Online: %online%"));
```

As of v7.1.0, the warning for `lines: []` starts with:

```
[ULTI-5004] What happened: File 'config/sidebar.yml', key 'lines': the list is empty (found []) but the setting is declared @NotEmpty; using the declared default [Welcome, Online: %online%] in memory (the file is not changed)
```

The declared default has to satisfy the field's constraints itself: it must not be empty, and it must lie inside the field's `@Size` if there is one. A class whose default does not is refused at load, whatever the file holds. A panel edit that would empty the value is refused like any other violation.

While the default runs, the panel still shows the file's value (`[]`). An operator command that writes this setting through `saveOperatorChange` writes the running value, the default plus the operator's change, in place of `[]`, because the operator asked for that key to change. As of v7.12.2, if the file holds entries but none of them could be read, the command [is refused](/guide/essentials/config-file#unread-entries), because the write would delete them.

### @Size

Validates that text, a collection, a map or an array has a size within the specified bounds. The size is a text's length, a list's or set's size, a map's number of entries and an array's length.

```java
import com.ultikits.ultitools.annotations.config.Size;

@Size(min = 1, max = 50)
@ConfigEntry(path = "motd", comment = "Message of the day (1-50 characters)")
private String motd = "Welcome!";

@Size(min = 1, max = 10)
@ConfigEntry(path = "allowedWorlds", comment = "List of allowed worlds (1-10)")
private List<String> allowedWorlds = Arrays.asList("world", "world_nether");
```

| Attribute | Type | Default | Description |
|-----------|------|---------|-------------|
| `min` | `int` | `0` | Minimum size (inclusive) |
| `max` | `int` | `Integer.MAX_VALUE` | Maximum size (inclusive) |

As of v7.13.0, `@Size`, `@Pattern` and `@NotEmpty` on a single [`ConfigText`](/guide/essentials/config-file#config-texts) are declaration errors. On a list of them, `@Size` and `@NotEmpty` count the items, not the characters.

### @Pattern

Validates that a text value matches a regular expression. Text is a `String`, or a `char` matched as a one-character string.

```java
import com.ultikits.ultitools.annotations.config.Pattern;

@Pattern(regex = "^#[0-9A-Fa-f]{6}$")
@ConfigEntry(path = "chatColor", comment = "Chat color in hex format (#RRGGBB)")
private String chatColor = "#FFFFFF";

@Pattern(regex = "^[a-zA-Z0-9_]{3,16}$")
@ConfigEntry(path = "prefix", comment = "Prefix (alphanumeric, 3-16 chars)")
private String prefix = "Server";
```

| Attribute | Type | Default | Description |
|-----------|------|---------|-------------|
| `regex` | `String` | (required) | The regular expression pattern to match |

## Supported Value Kinds

Each annotation checks the value kinds it can measure. The collection column also applies to other supported `Collection` types, such as queues:

| Annotation | Text (`String`, `char`) | Number | Collection, array | Map | Anything else |
|---|---|---|---|---|---|
| `@Range` | declaration error | refused on violation | declaration error | declaration error | declaration error |
| `@Pattern` | refused on violation | declaration error | declaration error | declaration error | declaration error |
| `@Size` | refused on violation | declaration error | refused on violation | refused on violation (entries) | declaration error |
| `@NotEmpty` | refused on violation | declaration error | declared default with a warning | declared default with a warning | declaration error |

"Anything else" includes booleans, enums, UUIDs, `Duration` and `ConfigText` (both as of v7.13.0), Bukkit values such as `Location`, and custom types that cannot hold a supported value. A number is a numeric primitive or a subtype of `Number`, such as `Integer` or `BigDecimal`; the field type also needs to be convertible.

### Unsupported Declarations

A declaration error refuses the module at load, before its configuration file is read or created. One console message names every such field, the annotation and the reason. The same applies to a constraint on a field of a config class that is not a `@ConfigEntry`. Each field is judged by its own declared type: `@Range` on a `List<Integer>` is an error, because it does not apply to the list itself. A declared type that can hold a value the annotation checks, such as `Object`, `Serializable`, `Comparable`, `CharSequence` or `Number`, is not a constraint error: the value bound at load is checked. Only `Object` binds without a converter; the others need a module converter (`@ConfigConverterFor`), or the module is refused with the missing converter diagnostic (`ULTI-5007` as of v7.1.0). A bound value of a kind the annotation cannot read, such as text in an `Object` setting under `@Range`, is a violation like any other: the module is refused at load, and a reload is refused with the running values kept. Only a type that can never hold a checkable value is refused as a declaration error.

The constraint annotations take effect only on fields that are themselves `@ConfigEntry` settings of a config class. An annotation on a field of a value type, a nested class or anything a converter produces is never checked and not reported:

```java
public static class OutputItem {
    @NotEmpty                    // not checked and not reported
    private String material;
}

@ConfigEntry(path = "recipes")
private Map<String, OutputItem> recipes = new HashMap<>();
```

A converter builds `OutputItem` from the file, and the framework validates only the setting `recipes` itself, never the fields of the values inside it. Validate such fields in your module's converter, where you can skip or refuse the one entry.

As of v7.10.0, [records that need no converter](/guide/advanced/config-converters#records) are the exception. Their components are checked at any depth, for example `@Range` on `position` in a `Map<String, Button>`. The message names the component, such as `key 'buttons.shop.position': value 54 is out of range [0.0, 53.0]`. On a component, `USE_DEFAULT` replaces the whole setting, and `@NotEmpty` refuses an empty list or map as well as empty text. A `null` in a `@Nullable` component is not checked.

## Combining Annotations

Constraints on an `Object` setting are checked together, not as alternatives selected by its runtime type. `@Range` with `@Pattern`, `@Size` or `@NotEmpty` refuses ordinary non-null built-in values whose kind cannot satisfy every annotation. Null still loads with `@Range + @Pattern` or `@Range + @Size`; `@NotEmpty` refuses null. An empty container held in an `Object` field under `@NotEmpty` is refused rather than replaced by its declared default: container-default substitution uses the declared container type, not the runtime value. Declare a list, set, map or array field when you need that substitution, and choose constraints appropriate to its value kind ([#635](https://github.com/UltiKits/UltiTools-Reborn/issues/635)).

You can use multiple validation annotations on the same field:

```java
@NotEmpty
@Size(min = 3, max = 32)
@Pattern(regex = "^[a-zA-Z0-9_ ]+$")
@ConfigEntry(path = "displayName", comment = "Display name (3-32 alphanumeric chars)")
private String displayName = "Default Name";
```

## Using the Default Instead of Refusing

As of v7.10.0, `@Range`, `@Size` and `@Pattern` accept `onViolation`. The default, `OnViolation.REFUSE`, is the behavior described above. With `OnViolation.USE_DEFAULT`, a value in the file that violates the constraint is replaced in memory by the field's declared default, and the module or plugin loads:

```java
@Range(min = 0, max = 1, onViolation = OnViolation.USE_DEFAULT)
@ConfigEntry(path = "volume")
private double volume = 0.5;
```

For `volume: 300`, the server logs one warning containing this text, and a reload also lists it in its report:

```text
File 'config/config.yml', key 'volume': value 300.0 is out of range [0.0, 1.0]; using the declared default 0.5 in memory (the file is not changed)
```

Choose per setting. For money or permissions, continuing with a different value can do more harm than refusing.

- The file is not changed. A later `save()` leaves the setting out and logs a warning that names it.
- While the default stands in for the value in the file, `saveOperatorChange`, `saveOperatorMapEntry`, `changeAndSave`, `putOperatorEntry` and `removeOperatorEntry` throw `ConfigWriteRefusedException` for that setting, because writing would lose what the operator wrote. Show the reason in your command. The operator corrects the file and reloads, or sets the whole setting to a valid value in the panel.
- The fallback covers what the file holds. If the map in the file is valid but entries your code added in memory exceed its `@Size`, the reload is refused.
- A panel edit that violates the constraint is still refused.
- The declared default must exist and satisfy every constraint on the field. Otherwise the class is refused at load, whatever the file holds.
- If the value also violates a constraint on the same field that refuses, it is refused.
- `@NotEmpty` has no `onViolation`. To fall back from empty text, use `@Size(min = 1, onViolation = OnViolation.USE_DEFAULT)`.

## Checking Settings Against Each Other

As of v7.10.0, override `check` in a configuration class to compare settings. It runs after a load, a reload and a panel edit, and for `changeAndSave`, `putOperatorEntry` and `removeOperatorEntry` before they write, once every annotated constraint holds:

```java
@Override
protected void check(ConfigProblems problems) {
    if (!channels.contains(defaultChannel)) {
        problems.refuse("default-channel '" + defaultChannel + "' is not one of channels");
    }
    if (!quietChannel.isEmpty() && !channels.contains(quietChannel)) {
        problems.warn("quiet-channel '" + quietChannel + "' is not one of channels; no channel is quiet");
    }
}
```

`check` can also limit a single setting that no annotation covers, such as a `Duration` as of v7.13.0:

```java
@ConfigEntry(path = "teleport.warmup")
private Duration warmup = Duration.ofSeconds(5);

@Override
protected void check(ConfigProblems problems) {
    if (warmup.compareTo(Duration.ofMinutes(5)) > 0) {
        problems.refuse("teleport.warmup must not be longer than 5m");
    }
}
```

`refuse` has the same outcome as a violated `@Range`. `warn` accepts the values, logs one warning and lists it in the reload report. The framework adds the file name to both. Do not put secret values in the text. If `check` refuses a change made with one of the three methods, the method throws `ConfigurationException`, and neither the file nor the running values change. Warnings are logged after the file was written.

Only read this configuration's own settings in `check`. A field changed there counts as a change by your code, which a later `save()` may write to the file. `save()`, `saveOperatorChange` and `saveOperatorMapEntry` do not run `check`.

When one panel edit or one `changeAndSave` changes several settings, they are judged together with the running values. If the file changed since it was last read, a class that overrides `check` refuses panel edits and those three methods until the configuration is reloaded. The methods then throw `ConfigWriteRefusedException`.

Modules and connected external plugins can use both features.

## Complete Example

<<< @/../examples/src/main/java/com/ultikits/docs/validation/PluginConfig.java

## Behavior

As of v7.14.1, warnings name the module or plugin before the relative path and show the key when it differs from the field, for example `field 'maxHomes' (key 'home.limit')`. Non-numeric text gives `Expected a number`. Password-like keys have their values omitted. Update log filters and tests that match these messages.

A single-file config entity supports either a public `(String)` constructor or a public no-argument constructor. The framework tries the former first, passing the path to `super(configFilePath)`. If it is absent, the no-argument constructor should call `super("config/config.yml")` or another fixed path. Validation uses the same order to construct a temporary default instance, so keep the constructors side-effect-free. Directory entries need the `(String)` constructor for each file; see [Configuration](/guide/essentials/config-file).

- **Startup refusal:** only the owning module is refused, and the file is unchanged. As of v7.13.0, [`/ul list`](./startup-phases#did-not-start) shows the module with the file, the setting and the reason. Fix the value and restart; `/ul reload` cannot load a module that was refused at startup.
- **Reload refusal:** the failing config entity keeps its pre-reload values and its file is unchanged. Correct the value and reload again. Earlier files that already reloaded are not rolled back; see [Configuration file reload](/guide/essentials/config-file#configuration-file-reload).
- **Values replaced on reload:** as of v7.10.0, a value that a reload skips or replaces by its default makes the reload partial. `/ul reload` and the `ReloadReport` then name the file, the key and the reason, for at most ten problems per file. This covers unreadable values, empty `@NotEmpty` containers, `USE_DEFAULT` and `check` warnings. Before v7.10.0 only the server log named them.
- **Edit refusal:** `validateProposedProperties` and `updateProperties` report the declared key (such as `allowed-commands`), not the Java field name. Correct the proposed value and retry without restarting. An ordinary refusal changes neither the file nor the running values.

Startup and reload details name the Java field. `@Range` reports the actual number, `@Size` the actual length or count, and `@Pattern` the actual value. Validation never silently repairs the file: the `@NotEmpty` container fallback described above happens during binding and changes only memory.

As of v7.12.2, `@Range` and `@Pattern` show `<redacted>` instead of the value of a secret-shaped setting. A setting is secret-shaped if its key or its Java field name contains `password`, `secret`, `token`, `credential`, `key`, `auth`, `private` or `cert`, in any letter case. If a refusal says `<redacted>`, look up the value in the file. This applies to modules and connected external plugins.
