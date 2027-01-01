# Config Validation

Annotate the field of a setting to limit what the server owner can enter. When a value is wrong, the framework names the file and the key and refuses to use the file. Modules and external plugins do this in the same way.

## Basic Usage {#basic-usage}

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/AutoReplyConfig.java#constraints

When `max-per-minute` is 99, the module does not load, and the log says, on one line:

```text
Module 'MyModule' refused to load: configuration file
'config/auto-reply.yml' violates its validation constraints (1):
field 'maxPerMinute' (key 'max-per-minute') value 99 is out of range
[1.0, 10.0]. The file was not modified - fix the value(s) and restart.
```

When `prefix` is too long, its default is used with a warning, and the module loads as usual. That is because it is declared with [`USE_DEFAULT`](#use-default).

## What Happens to a Wrong Value {#outcomes}

| When the value is wrong | Result by default | How to recover |
|---|---|---|
| At startup | The module does not load, or `connect` of the external plugin fails | Correct the file and restart the server |
| During a reload | The whole file keeps its previous values | Correct the file and reload again |
| In an edit in the panel | Nothing is saved, and the panel shows the reason | Enter another value |
| In `changeAndSave` and the other [write methods](../essentials/config/saving) | Throws a `ConfigurationException` and saves nothing | Enter another value |

None of these cases changes the server owner's file. When a module did not load, `/ul list` shows the reason, and `/ul reload` cannot bring it back.

## Annotations {#annotations}

All annotations are in the package `com.ultikits.ultitools.annotations.config`.

| Annotation | What it checks | Where it works |
|---|---|---|
| `@Range(min = 1, max = 10)` | The range of a number, including both ends | Numbers |
| `@Size(min = 1, max = 16)` | The length of a text, or the number of elements | `String`, lists, maps, arrays |
| `@Pattern(regex = "^#[0-9A-Fa-f]{6}$")` | The whole text matches a regular expression | `String` |
| `@NotEmpty` | Not empty. Only spaces also counts as empty | `String`, lists, maps, arrays |

- A field can have several annotations, and the value has to satisfy all of them.
- To allow only a few values, use an [enum](../essentials/config/types#enums) instead of `@Pattern`.
- On a wrong type, such as `@Range` on a `String`, the module does not load, and the log names the field and the reason.
- `Duration` cannot have `@Range`. Limit it in [`check`](#check). `ConfigText` cannot have `@Size`, `@Pattern`, or `@NotEmpty`. A `List<ConfigText>` can have `@Size` and `@NotEmpty`, which count lines.
- The default has to satisfy the annotations too. Otherwise the module does not load, whatever the server owner enters.

::: warning Annotations in normal classes are not checked
Annotations work only on fields with `@ConfigEntry` and on [components of records](../essentials/config/records#validation). On the fields of any other class, they are neither checked nor reported. Change that class to a record, or check the value in a [converter](./config-converters).
:::

### Empty Lists {#not-empty}

For an empty text, `@NotEmpty` refuses the file. An empty list, map, or array is different: its default is used with a warning, and the module loads as usual. A list in which no element can be read also counts as empty.

When the server owner deletes the whole key, that is not an empty value. The default is used.

## Using the Default Instead <Badge type="info" text="7.10+" /> {#use-default}

A wrong volume for a sound is no reason to stop a whole module. With `onViolation = OnViolation.USE_DEFAULT`, a wrong value is replaced with the default and a warning is logged. During a reload, the reply lists it too.

It works for `@Range`, `@Size`, and `@Pattern`. To use the default for an empty text, write `@Size(min = 1, onViolation = OnViolation.USE_DEFAULT)`.

::: danger Do not use the default for prices and permissions
When the server owner enters a wrong price, running with another price can be worse than not starting. Keep the default behavior, which refuses, for such settings.
:::

- The file does not change, so what the server owner wrote is still there.
- Until the server owner corrects it, commands cannot change this setting and get a [`ConfigWriteRefusedException`](../essentials/config/saving#failures). The panel can set it to a correct value.
- A new value from the panel or a command is still refused, not replaced with the default.
- If another annotation on the same field refuses the value, it is refused.

## Checking Settings Against Each Other <Badge type="info" text="7.10+" /> {#check}

Override `check` to compare several settings, or to check a setting for which there is no annotation:

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/AutoReplyConfig.java#check

| Method | Effect |
|---|---|
| `problems.refuse("…")` | Refuses the values, like an annotation |
| `problems.warn("…")` | Accepts the values, logs a warning, and lists it in the reply to a reload |

The framework adds the name of the file. The server owner reads this text, so say how to correct the value, and do not put passwords in it.

This is also the place to limit a duration:

```java
if (warmup.compareTo(Duration.ofMinutes(5)) > 0) {
    problems.refuse("warmup must not be longer than 5m");
}
```

- `check` runs only after all annotations are satisfied. It runs at startup, on a reload, on an edit in the panel, and in `changeAndSave`, `putOperatorEntry`, and `removeOperatorEntry`.
- A setting that the server owner emptied can be `null`, so handle that first, as in the example. When `check` throws an exception, the whole reload fails.
- Only read the settings of this configuration, and do not change fields in it.
- When the file changed and was not reloaded, commands and the panel cannot write to it. Reload first.

::: warning save() and saveOperatorChange do not run check
Neither does `saveOperatorMapEntry`. A value they write can make the next start fail, so use the [methods that write the file first](../essentials/config/saving#choosing).
:::

## Values Hidden in the Log {#redacted}

When the name of a setting looks like a password, the log shows `<redacted>` instead of its value. This applies when the name contains one of these words, in upper or lower case: `password`, `passwd`, `pwd`, `secret`, `token`, `credential`, `key`, `auth`, `private`, `cert`. It also applies when the last level of the name is exactly `pass` or `pin`.

A password under any other name is shown, so choose one of the words above for the name of a password setting.

## Where Old Links Went {#moved}

The headings of this page have changed. An old link takes you to the new place. If it does not, look it up here.

| Page | Former heading |
|---|---|
| This page | [Available Annotations](#annotations){#available-annotations .moved-anchor}, [@Range](#annotations){#range .moved-anchor}, [@NotEmpty](#not-empty){#notempty .moved-anchor}, [@Size](#annotations){#size .moved-anchor}, [@Pattern](#annotations){#pattern .moved-anchor}, [Supported Value Kinds](#annotations){#supported-value-kinds .moved-anchor}, [Unsupported Declarations](#annotations){#unsupported-declarations .moved-anchor}, [Combining Annotations](#annotations){#combining-annotations .moved-anchor}, [Using the Default Instead of Refusing](#use-default){#using-the-default-instead-of-refusing .moved-anchor}, [Checking Settings Against Each Other](#check){#checking-settings-against-each-other .moved-anchor}, [Complete Example](#basic-usage){#complete-example .moved-anchor}, [Behavior](#outcomes){#behavior .moved-anchor} |
