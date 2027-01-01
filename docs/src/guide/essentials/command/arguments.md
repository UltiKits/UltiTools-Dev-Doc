# Command Arguments

UltiTools reads what the player types according to the Java type of each method parameter. If a value cannot be read, the sender is told what is wrong and your method does not run.

## Choosing a Type {#types}

| What to read | Java type | What the player types |
|---|---|---|
| One word, or a quoted phrase | `String` | `base`, `"my home"` |
| All remaining text | `String` with `<text...>` | `hello there all` |
| A whole or decimal number | `int`, `long`, `double` and others | `5`, `2.5` |
| Yes or no | `boolean` | `true`, `false` |
| An online player | `Player` | A name, or a selector such as `@p` |
| A player who may be offline | [`OfflinePlayer`](#offline-players) | A name |
| A kind of item or block | `Material` | `diamond`, `minecraft:diamond` |
| An enchantment or game mode | `Enchantment`, `GameMode` | `sharpness`, `creative` |
| A world | [`World`](#worlds) | The name or key of a world |
| Coordinates | `Location` | `100 64 -20`, `~ ~5 ~` |
| A length of time <Badge type="info" text="7.10+" /> | [`Duration`](#durations) | `1d12h30m` |
| One of several fixed options <Badge type="info" text="7.10+" /> | [Your enum](#enums) | `hard` |
| Something of your own, such as a warp | [A custom type](#custom-type-parsers) | Up to you |

A value with spaces needs double quotes, as in `/home set "my home"`. If a quote is not closed, the command does not run.

## Remaining Text {#rest}

`<text...>` at the end of the format receives everything that follows, without quotes:

<<< @/../examples/src/main/java/com/ultikits/docs/town/StaffCommand.java#rest

- With an array parameter, the text is split at spaces, for example `<players...>` with `Player[]`. A plain `<name>` cannot be an array.
- If nothing is typed, you receive an empty string or an empty array.
- It cannot be followed by another argument. Use `<reason> silent` instead, and let the sender quote a reason that has spaces.

## Arguments That Can Be Left Out <Badge type="info" text="7.10+" /> {#optional-last-parameter}

Square brackets mean that the argument can be left out. You then receive `null`:

<<< @/../examples/src/main/java/com/ultikits/docs/town/StaffCommand.java#optional

- A format can have only one, at the end.
- The type cannot be a primitive such as `int`. Use `Integer`.
- Do not add another format without the argument, such as both `heal` and `heal [player]`, or a fixed word in the same place, such as `heal all`. The input would be ambiguous, so the command is refused.

## Offline Players {#offline-players}

How an `OfflinePlayer` argument finds the player depends on whether the method is [asynchronous](./async):

| Method | Who can be found |
|---|---|
| Ordinary method | Online players, and players in the server's name cache |
| `@RunAsync`, `@AsyncCommand` | Other names as well, by asking Mojang or the proxy |

If nobody is found, the sender sees "Player not found" and the method does not run. The full name is required; case does not matter. The name cache holds up to 1,000 names by default, so even a player who has joined before may be missing. Use an asynchronous method for commands such as bans and payments.

::: danger Before a payment or ban, check that the player has joined before
When an asynchronous lookup meets an unknown name or a network error, the server may return a made-up UUID, and your method runs as usual. Check `hasPlayedBefore()` first, or look the UUID up in your own data.
:::

- Each sender can look up one name at a time, and the whole server four. Above that, the sender is asked to try again later.
- If the server does not authenticate players, the UUID is calculated from the name as typed. Different case gives a different UUID.

### Finding Players Outside Commands <Badge type="info" text="7.10+" /> {#finding-players}

`Bukkit.getOfflinePlayer(name)` can make the main thread wait for the network. In services and listeners, use `PlayerLookup`, which can be injected:

```java
public void open(CommandSender sender, String name) {
    players.find(name).thenAcceptAsync(found -> {
        if (found.isEmpty()) {
            sender.sendMessage("No player has this name.");
            return;
        }
        showProfile(sender, found.get());
    }, scheduler.global()).exceptionally(failure -> {
        logger.warning("Player lookup failed: " + failure);
        return null;
    });
}
```

- Pass your own `scheduler.global()`. The code that follows then runs on the main thread, and no longer runs once your module has been unloaded.
- An unknown name and an unreachable network both give an empty result. If the lookup itself fails, only `exceptionally` or `whenComplete` runs.
- Names that are not cached wait in line and are looked up one at a time. Add a [cooldown](./guards#cooldown) to the command that causes the lookup.
- The player may never have joined. Check `hasPlayedBefore()` here too.

## Worlds {#worlds}

By default a `World` argument reads a key such as `minecraft:the_nether`. With `byName = true`, players can type the name of the world <Badge type="info" text="7.10+" />:

<<< @/../examples/src/main/java/com/ultikits/docs/town/StaffCommand.java#world

Case does not matter, and a name with spaces needs quotes. Only loaded worlds are found. For a world that may not be loaded, use `String`.

## Lengths of Time <Badge type="info" text="7.10+" /> {#durations}

<<< @/../examples/src/main/java/com/ultikits/docs/town/StaffCommand.java#duration

The units are `w` (weeks), `d` (days), `h` (hours), `m` (minutes) and `s` (seconds), largest first, each at most once. `30`, `1.5h` and `1m1h` are refused, and the sender is told the correct form.

- `0s` is accepted. Check for it yourself if zero is not allowed.
- There is no word for "permanent". Add another format, such as `tempban <player> permanent`.
- The length has a limit, so the addition in the example cannot overflow.

## Enums <Badge type="info" text="7.10+" /> {#enums}

<<< @/../examples/src/main/java/com/ultikits/docs/town/StaffCommand.java#enum

Players can type `hard` or `HARD`. Completion lists all names in lower case. After a mistake, the reply lists the accepted values, up to 20.

The constant names are what players type, so renaming one changes the command. To leave out some values or use other names, write a parser as described below.

## Custom Types {#custom-type-parsers}

To read a type of your own, write a `TypeParser` with `@Component` <Badge type="info" text="7.10+" />:

<<< @/../examples/src/main/java/com/ultikits/docs/town/WarpParser.java

The command can then use the type directly:

<<< @/../examples/src/main/java/com/ultikits/docs/town/WarpCommand.java#go

- `localized` shows each player the message in their own language.
- `suggestions` is the default completion for the type. The sender can be the console or the panel, so check the type before using player data.
- If `parse` returns `null`, the sender is told that the value is not valid, and the command does not run.
- The parser affects only your own commands. Two modules can have different parsers for the same type. If you have several, the one with the highest `getPriority()` is used.
- With `<warps...>` and `Warp[]`, each value is read separately. If one cannot be read, the whole command does not run.
- In an external plugin, the parser must be in the package of the main class or below it.

::: danger Use data in memory only
`parse` and `suggestions` run on the main thread, possibly on every key press. Do not query a database, read files or use the network in them.
:::

To share one parser among all modules and plugins, call `TypeParserRegistry.getInstance().register(…)` before the commands are registered, and unregister it when you stop. For the same type, your own `@Component` parser comes first.

## Keeping Quotes and Backslashes {#raw}

A `String` argument loses its outer quotes, and `\` is interpreted. To receive the word exactly as typed, add `raw = true`:

```java
@CmdParam(value = "pattern", raw = true) String pattern
```

- Quotes can then no longer hold spaces together; one word is read at a time.
- It works only for `String` and for types with a parser. On other types or `<text...>` it has no effect, and the console shows a warning.
- The client may mark `"`, `@` or `\` in red, but the command can still be sent.
- From the console or the panel, a non-breaking space (`U+00A0`) becomes an ordinary space, so one word turns into two.
