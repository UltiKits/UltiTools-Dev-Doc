# Placeholders

As of v7.14.0, `@Placeholder` turns a method into a PlaceholderAPI placeholder. Server owners can then show your values in a scoreboard, chat format or hologram, for example `%mymine_coins%`. You need no `PlaceholderExpansion` class, no registration call and no dependency on PlaceholderAPI.

To read placeholders of other plugins in your own texts, use [`PlaceholderApiText`](../essentials/messages#placeholderapi-text) instead.

## Basic Usage

Annotate a method of a [singleton bean](./ioc-container), such as a `@Service` class:

```java
package com.example.mine;

import com.ultikits.ultitools.annotations.Placeholder;
import com.ultikits.ultitools.annotations.Service;
import org.bukkit.OfflinePlayer;

@Service
public class CoinPlaceholders {
    private final CoinStore coins;

    public CoinPlaceholders(CoinStore coins) {
        this.coins = coins;
    }

    @Placeholder("coins")
    long coins(OfflinePlayer player) {
        return coins.balance(player.getUniqueId());
    }

    @Placeholder("top_{rank}")
    String top(int rank) {
        return coins.nameAtRank(rank);
    }

    @Placeholder(value = "title", anyThread = true)
    String title(OfflinePlayer player) {
        return coins.title(player.getUniqueId());
    }
}
```

`CoinStore` stands for a component of your own that keeps these values in memory. In a module named `MyMine`, the class offers three placeholders:

| Placeholder | Result |
| --- | --- |
| `%mymine_coins%` | The player's coins |
| `%mymine_top_3%` | The name at rank 3 |
| `%mymine_title%` | The player's title, also computed on other threads |

### Modules

Declare `api-version: 71400` in the module's `plugin.yml`. An older framework ignores the annotation, so the placeholders would be missing without an error. See [Version selection by API level](./module-versioning#version-selection-by-api-level).

### External Plugins

The same class works in a plugin that extends `JavaPlugin`, declares `depend: [UltiTools]` and connects to the framework. Put the class in the package of the plugin's main class or below it:

```java
package com.example.myplugin;

import com.ultikits.ultitools.api.UltiToolsAPI;
import org.bukkit.plugin.java.JavaPlugin;

public final class PlaceholderPlugin extends JavaPlugin {
    @Override
    public void onEnable() {
        // Finds the @Service classes in this package and below, and registers their placeholders.
        UltiToolsAPI.connect(this);
    }

    @Override
    public void onDisable() {
        UltiToolsAPI.disconnect(this);
    }
}
```

The prefix then comes from the plugin's name. State in your documentation that the plugin needs UltiTools 7.14.0 or later.

## Threads {#threads}

By default your method runs only on the server thread, so it may use the Bukkit API. Many chat, tab list and scoreboard plugins ask for placeholders on other threads. They get the text that was computed at the last request, not a new one:

- The first request for a placeholder and player on another thread returns empty text. The value is then computed in the next tick.
- Each later request returns the previous text and starts the next computation. A text that is shown every second is therefore one second behind. A chat prefix is behind by the time since the player's previous message.
- A request on the server thread computes the value at once and also updates the stored text.
- The framework keeps up to 10,000 of these texts for each module or plugin, and drops the least recently used first.

Set `anyThread = true` for a method that only reads memory in a thread-safe way, such as a `ConcurrentHashMap`. It is then computed directly on the thread that asks, and is always current. Use it for titles and chat prefixes. Do not call the Bukkit API in such a method. It can still be running while your module or plugin is unloaded.

::: warning No storage or network access
A scoreboard can ask for a placeholder many times a second. Do not read the database or the network in the method, with or without `anyThread`. Return a value that your code keeps in memory.
:::

## Prefix {#prefix}

The part before the first `_` is the prefix. The framework derives it from the name of the module or plugin: lower case, and only the characters `a-z` and `0-9` are kept. `MyMine` becomes `mymine`, and `My_Shop` becomes `myshop`.

Set another prefix with `@Placeholder(value = "coins", prefix = "mine")`. It can contain ASCII letters, digits, `-` and `.`, but no `_`, and its case is ignored. A name without any usable character, such as a Chinese one, needs `prefix`.

These prefixes belong to common expansions and to the framework, and are refused: `player`, `server`, `math`, `vault`, `localtime`, `rel` and `ultitools`.

If another expansion already uses the prefix, that expansion keeps working and yours is not registered. A warning in the log names the prefix and the other expansion.

## Names and Parameters {#parameters}

A name can contain letters, digits, `_`, `-`, `.`, `:` and parameters in braces. Two parameters need fixed text between them.

- The method takes one `String`, `int` or `long` for each `{parameter}`, in the same order.
- It can take the player as its first parameter. With `OfflinePlayer`, it also answers for players who are not online. With `Player`, the result is empty text for them.
- A request that does not fit is not answered, and the placeholder stays as written. This includes `%mymine_top_x%` for an `int`, and a number that is out of range.
- Case is ignored in the fixed part of a name. Parameter values keep their case. Do not give `??` in a value a meaning, because it is reserved.
- An earlier parameter takes as little text as possible. `between_{a}:{b}` reads `between_x:y:z` as `x` and `y:z`. For `{name}_{page}` with an `int` page, `a_b_3` is read as `a_b` and `3`.
- If several names match, one without parameters comes first, then the one with more fixed text. Two names of the same shape in one module or plugin are refused.

## Results {#results}

The method returns `String`, `int`, `long`, `double`, `boolean` or one of their wrapper types.

| Result | Text |
| --- | --- |
| `int`, `long` | The digits, without grouping |
| `double` | At most two decimals, rounded half up, without grouping or trailing zeros. Return a `String` for another format |
| `boolean` | The words set in PlaceholderAPI's `config.yml`, `yes` and `no` by default |
| `null`, `NaN`, an infinite number | Empty text |
| An exception | Empty text, and a warning with the stack trace at most once a minute for each method |

Any plugin and any text on the server can read every placeholder for every player. Do not offer private data as a placeholder. A text that players choose themselves, such as a title, is untrusted wherever it is shown.

## Registration {#registration}

Placeholders are registered at the end of loading or connecting, after commands and listeners. They stay registered after `/papi reload` and are removed when the module is unloaded or the plugin disconnects.

- The annotation is read only from singleton beans that are created at startup and from their superclasses. It has no effect in another class or on a prototype or lazily created bean. No message appears in that case. The method can have any visibility, but cannot be static.
- A mistake in a declaration stops the module from loading, or makes `connect` throw. The message names the method. This also applies on a server without PlaceholderAPI.
- The main class of a module or plugin cannot declare placeholders. Move the method to a component.
- Without PlaceholderAPI nothing is registered, and everything else works as usual.
- If a server owner installs, replaces or enables PlaceholderAPI again while the server runs, the placeholders return after a restart.

`/papi info mymine` lists the names, with the module or plugin as the author.

## Existing Expansions {#existing-expansions}

A `PlaceholderExpansion` class that you wrote and register yourself keeps working, and there is no need to replace it. It still has to override `persist()` to return `true`, or an operator's `/papi reload` removes it.

If you replace one, remove the old registration in the same release and keep the prefix with `prefix` if it differs from the default. If the old expansion was a JAR in PlaceholderAPI's `expansions` folder, tell server owners to delete that file, because only one expansion can use a prefix.
