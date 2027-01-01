# Setting Types

The type of a field decides what the server owner writes in the file. With a precise type, the framework can name the wrong key, and you do not have to parse text yourself. Modules and external plugins can both use all of these types.

## Choosing a Type {#choosing}

| What to store | Field type | In the file |
|---|---|---|
| A switch | `boolean` | `true` |
| An amount or a chance | `int`, `long`, `double` | `3`, `0.5` |
| A length of time | [`Duration`](#durations) <Badge type="info" text="7.13+" /> | `1h30m` |
| Text that players see | [`ConfigText`](#config-texts) <Badge type="info" text="7.13+" /> | `'&aWelcome {player}'` |
| Other text, such as a command or a URL | `String` | `"spawn"` |
| One of a few choices | [Your enum](#enums) | `both` |
| A material or particle | [`Material`, `Particle`](#enums) | `DIAMOND` |
| A sound, potion effect, or enchantment | [`Sound` and other registry types](#registry-values) <Badge type="info" text="7.10+" /> | `minecraft:block.chest.open` |
| Several values of one kind | [`List`, `Set`, `Map`](#collections) | See below |
| A group of values with fixed fields | [A record](./records) <Badge type="info" text="7.10+" /> | See the records page |
| A location | [`Location`](#saved-locations) | Written by a command |
| An item | [`String`](#items) | Written by a command |
| Your own class | [A converter](../../advanced/config-converters) | You decide |

With a type that the framework does not know, the module does not load, or the connection of the external plugin fails. The configuration files are not touched.

## Wrong Values {#wrong-values}

- When a whole setting cannot be read, the field keeps its default and one warning is logged. The file does not change.
- When one entry of a list or map cannot be read, that entry is skipped with a warning. The others are used as usual.
- The warning names the file, the key, the expected type, and the text that was found. The text is left out when the name of the key looks like a password or token.

::: info Text needs quotes
Without quotes, YAML reads `12:00` as `720`, `0123` as `83`, and `1.10` as `1.1`. A setting declared as `String` or `ConfigText` logs a warning when this happens. Remind server owners to use quotes in the comment of the setting.
:::

## Durations <Badge type="info" text="7.13+" /> {#durations}

Use `java.time.Duration`, and the server owner writes the unit:

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/TypesConfig.java#duration

```yaml
warmup: 5s
```

- The units are `w` (weeks), `d` (days), `h` (hours), `m` (minutes), `s` (seconds), and `ms` (milliseconds), in lower case only.
- Write them from large to small, each at most once, without spaces, for example `1h30m`. `0` needs no unit.
- A duration cannot be negative. One that your program writes must be whole milliseconds, so call `truncatedTo(ChronoUnit.MILLIS)` on a calculated value first.
- To let the server owner leave it empty, use `null` as the default.
- A module has to declare `api-version: 71300`. An external plugin needs UltiTools 7.13.0 or later on the server.

`@Range` cannot limit a duration. [Override `check`](../../advanced/config-validation#check) instead. A duration used as a [task interval](../../advanced/scheduled-tasks) or a [command cooldown](../command/guards#cooldown-from-config) must be whole seconds.

### Old Numbers Without a Unit {#bare-numbers}

After you change an `int` that counted seconds to a `Duration`, old files still contain `30`. The framework does not know the unit and uses the default instead. State the old unit with `bareNumber`, and old files keep working:

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/TypesConfig.java#bare-number

You can use `MILLISECONDS`, `TICKS`, `SECONDS`, `MINUTES`, `HOURS`, and `DAYS`. The `30` in the file stays as it is, and the server owner can also write `1m`.

::: warning Old numbers in lists, maps, and records are skipped
`bareNumber` applies only to the field itself. In a list or map, the entry with `30` is skipped, and in a record, the whole record cannot be read. Tell server owners in your release notes to add the unit.
:::

`bareNumber` cannot be combined with your own converter for `Duration`.

## Text with Colors and Placeholders <Badge type="info" text="7.13+" /> {#config-texts}

Use `ConfigText` for text that the server owner writes and players read:

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/TypesConfig.java#text

```yaml
join-message: '{player} joined the server'
rules:
- '&7Be kind'
- '<gold>No griefing'
```

For how to pass `{player}` and send the text, and which colors and tags the server owner can use, see [Texts written by operators](../messages#config-text).

- Tell server owners to put every text in single quotes. A single quote inside the text is written twice: `'It''s {player}'`.
- A key without a value (`join-message:`) is an empty text, not `null`.
- For text with several lines, use `List<ConfigText>` with one item per line. The [panel](../../advanced/panel-integration#module-configuration) does not show text that contains line breaks.
- A single `ConfigText` cannot have `@Size`, `@Pattern`, or `@NotEmpty`.
- A module has to declare `api-version: 71300`.

### Changing from `String` {#string-to-config-text}

Old files need no change, but three things are different:

- Color codes, tags, and `{name}` in the file now work. Delete your own replacement code and pass the values with `with`.
- A key without a value was `null`, and is now an empty text.
- An empty list item, a line with only `-`, was skipped, and is now an empty text.

## Enums {#enums}

Your own enums and Bukkit enums such as `Material` and `Particle` are saved by constant name. Reading ignores upper and lower case and spaces at both ends, so `both` and `BOTH` are the same. For a wrong name, the warning lists up to 20 names that would work.

## Sounds, Potion Effects, and Other Registry Types <Badge type="info" text="7.10+" /> {#registry-values}

Declare the Bukkit type directly. You do not have to look the value up yourself:

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/TypesConfig.java#registry

The server owner can write `minecraft:block.chest.open`, leave out `minecraft:`, or write a constant name such as `BLOCK_CHEST_OPEN`, in upper or lower case. Old constants that have been renamed cannot be read. For example, `SLOW` has to be written as `slowness`.

Supported types:

- `Sound`, `PotionEffectType`, `Enchantment`, `Attribute`, `Biome`, `DamageType`, `GameEvent`, `Fluid`.
- `Structure`, `StructureType`, `Art`, `MusicInstrument`, `JukeboxSong`, `PatternType`, `TrimMaterial`, `TrimPattern`.
- `Villager.Profession`, `Villager.Type`, `Cat.Type`, and the `Variant` of `Chicken`, `Cow`, `Frog`, `Pig`, and `Wolf`.

Sounds that a resource pack adds are not in the server's registry, so keep their key in a `String`. The panel cannot edit settings of registry types.

## Numbers {#numbers}

- An integer setting accepts neither `3.5` nor a number out of range. It can read `'30'` in quotes.
- `float` accepts only decimals with few digits, such as `0.03`. It refuses `0.123456789`, so use `double` when you need more digits.
- Do not calculate money with `double`, see [Money](../data/entities#money).
- A key without a value gives the default for `int`, and `null` for `Integer`.

## Lists and Maps {#collections}

- Write the element type, such as `List<String>` or `Map<Material, Double>`. The framework checks every element.
- A map key can be a `String`, a number, an enum, or a `UUID`. A `UUID` needs all 36 characters.
- A key inside a map is one whole key. A `.` in it does not mean a level.
- A `null` item of a list is skipped. A `null` value in a map is kept, so your code has to handle it.
- When the file has only the name of the setting and nothing below it (`prices:`), the field is `null`, not an empty map. Let the getter return `prices == null ? Map.of() : prices`, and read it through the getter in `check` too.

## Saved Locations {#saved-locations}

A `Location` records its world as `world_key`, for example `minecraft:the_nether`, and not as the name of the world folder:

- To move it to another world by hand, change `world_key`. Changing only `world` does nothing. Copy the right value from another saved location in that world.
- Locations saved by 6.x have only `world` and can still be read.
- While the world is not loaded, the location cannot be read. The setting uses its default, and an entry of a list or map is skipped. Reload after you load the world.

A field of type `World` stores the name of the world.

## Items {#items}

Declare the field as a `String` and store the text that `ItemStackUtils` creates:

```java
config.changeAndSave("reward", ItemStackUtils.serializeItemOrThrow(item));
ItemStack reward =
        ItemStackUtils.deserializeItemOrThrow(config.getReward());
```

Names, lore, and custom data are kept. When the conversion fails, these two methods <Badge type="info" text="7.10+" /> throw an `ItemSerializationException`. For files that the server owner creates, such as kits, see [Files Managed for the Server Owner](./operator-files#items).
