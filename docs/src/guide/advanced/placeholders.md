# Placeholders

Server owners write placeholders such as `%mymine_coins%` in scoreboards, chat formats and holograms, and [PlaceholderAPI](https://wiki.placeholderapi.com/) replaces them with values. This page shows how to provide your own placeholders and how to [read those of others](#reading). You do not need a dependency on PlaceholderAPI, and everything else works on servers without it.

## Providing Placeholders <Badge type="info" text="7.14+" /> {#basic-usage}

Put `@Placeholder` on methods of a class with `@Service` or a similar annotation:

<<< @/../examples/src/main/java/com/ultikits/docs/mine/CoinPlaceholders.java#example

`CoinBoard` is a component of your own that keeps this data in memory. In a module named `MyMine`, this gives three placeholders:

| Placeholder | What it shows |
|---|---|
| `%mymine_coins%` | The coins of the player |
| `%mymine_top_3%` | The name in third place |
| `%mymine_title%` | The title of the player |

A module declares `api-version: 71400` or higher in `plugin.yml`. With a lower number, an older framework ignores the annotation, and the placeholders are missing without any notice.

An external plugin does the same. Its class belongs in the package of the plugin main class or below and is found when the plugin connects. The prefix comes from the plugin name.

## Where the Value Comes From {#threads}

::: warning Do not read a database or the network in the method
A scoreboard can ask many times a second. Keep the value in memory first, and only return it in the method.
:::

By default the method runs on the server thread and can use the Bukkit API. Many chat, tab list and scoreboard plugins ask on other threads. They get the text computed the time before:

- The first request for a placeholder and a player gives an empty text. It is computed at the next tick.
- Each later request returns the previous text and starts the next computation. A scoreboard that updates every second is one second behind. A chat prefix shows the value from the last time the player spoke.
- For each module or plugin, at most 10,000 such texts are kept. The ones not used for the longest time are dropped first.

With `anyThread = true`, the method runs directly on the thread that asks, and the value is always current. Use it for chat prefixes and titles. The method must then not call the Bukkit API and may read only thread-safe data, such as a `ConcurrentHashMap`. It may still run while the module unloads.

::: danger Do not provide private data
Any plugin and any text on the server can read every placeholder of every player.
:::

## Prefix {#prefix}

The part before the first `_` is the prefix. The framework takes the module or plugin name in lower case and keeps only letters and digits: `My_Shop` becomes `myshop`.

To use another one, write `@Placeholder(value = "coins", prefix = "mine")`. It may contain letters, digits, `-` and `.`. If the name has no such characters, for example a Chinese name, `prefix` is required.

- `player`, `server`, `math`, `vault`, `localtime`, `rel` and `ultitools` are not allowed.
- If another expansion already uses the prefix, your placeholders are not registered. A warning in the log says who uses it.

## Parameters in the Name {#parameters}

The `{rank}` in `top_{rank}` is passed to the method as a `String`, `int` or `long`.

- The first parameter of the method can be the player. With `OfflinePlayer`, players who are offline have a value too. With `Player`, they get an empty text.
- The parameters come in the same order as in the name. There has to be fixed text between two of them, as in `{name}_{page}`.
- A request that does not fit is shown as it is, for example `%mymine_top_x%`.
- Earlier parameters take as little text as possible. For `between_{a}:{b}`, `between_x:y:z` gives `x` and `y:z`. For `{name}_{page}` with an `int` page, `a_b_3` gives `a_b` and `3`.
- If several names fit, one without parameters comes first, then the one with more fixed text. If two names have the same structure, the module does not load.
- The fixed text ignores upper and lower case, and values keep theirs. Do not use `??` in values, which is reserved.

## Return Values {#results}

| Returned | Shown |
|---|---|
| `String` | As it is |
| `int`, `long` | The number without separators |
| `double` | At most two decimals. Return a `String` for another format |
| `boolean` | The words set in PlaceholderAPI, by default `yes` and `no` |
| `null`, `NaN`, infinity | An empty text |
| An exception | An empty text. The log has a warning, at most one per method and minute |

## A Placeholder Does Not Appear {#registration}

Run `/papi info mymine` to list the registered names. If yours is missing, check:

- The method is in a singleton [bean](./ioc-container) created at startup. In other classes, prototype beans or beans created later, it has no effect, and nothing tells you so. The method cannot be `static`.
- The server owner installed, replaced or enabled PlaceholderAPI again while the server was running. This needs a restart.

With a wrong declaration, or one in the module or plugin main class, the module does not load or the external plugin cannot connect. The reason names the method. This is so without PlaceholderAPI too.

Registration comes last during loading. The placeholders stay after `/papi reload` and are removed on unload.

## Reading Placeholders of Other Plugins <Badge type="info" text="7.10+" /> {#reading}

<<< @/../examples/src/main/java/com/ultikits/docs/mine/RankLine.java#read

Then send the result as an argument: `messages.sendPath(player, "rank", Arg.string("rank", rank(player)))`. A module declares `api-version: 71000`. An external plugin does not have to connect first.

::: danger The result can contain text typed by players
Players choose values such as nicknames and titles themselves. Pass the result with `Arg.string`, and do not parse it as MiniMessage or build it into a message. Do not give text typed by players to `resolve` either, or they can read any placeholder.
:::

- Call it only on the server thread. Otherwise it throws an `IllegalStateException`, also without PlaceholderAPI.
- Without PlaceholderAPI, or if no expansion knows the placeholder, the text comes back as it is. This also happens when an expansion throws, with at most one warning per minute in the log.
- The player can be offline or `null`. Many expansions then return an empty text. Do not conclude from an unchanged text that there is no value.
- While plugins start, many expansions are not loaded yet. Read a value when you show it.

To keep `&` colour codes in a value, convert it first:

```java
Component rank = LegacyComponentSerializer.legacyAmpersand()
        .deserialize(rank(player));
messages.sendPath(player, "rank", Arg.component("rank", rank));
```

If the expansion returns `§`, use `legacySection()`.

### Letting the Server Owner Choose {#owner-choice}

A `%…%` that the server owner writes in a [`ConfigText`](../essentials/message/config-text) is not replaced. Most of the time it is enough to offer a `{rank}` of your own and pass the value you read.

To allow any placeholder, parse the text yourself and let them write `<papi:vault_rank>`:

<<< @/../examples/src/main/java/com/ultikits/docs/mine/RankLine.java#tag

## Your Own Expansion Class {#existing-expansions}

A `PlaceholderExpansion` class that you wrote still works. It has to override `persist()` and return `true`, or it is gone after the server owner runs `/papi reload`.

When you replace it with the annotation, remove the old registration in the same version, and keep the old prefix with `prefix`. If the old expansion is a JAR in the `expansions` directory, ask server owners to delete it, because a prefix can have only one expansion.

To wait until an expansion is loaded, listen to the `ExpansionRegisterEvent` of PlaceholderAPI. Expansions that UltiTools downloads for the server owner do not fire `ExpansionsLoadedEvent`.

## Where Old Links Went {#moved}

If you followed an old link, find the former heading here.

| Page | Former heading |
|---|---|
| This page | [Modules](#basic-usage){#modules .moved-anchor}, [External Plugins](#basic-usage){#external-plugins .moved-anchor} |
