# Tab Completion

UltiTools completes fixed words, online players, items, worlds and enums by itself. This page shows how to offer suggestions of your own.

## Choosing a Method {#choosing}

| Where the suggestions come from | What to use |
|---|---|
| Your data, such as a player's own homes | [A completion method](#method) |
| Online players, worlds or item names, for a `String` argument | [A built-in `@` key](#built-in) |
| A type of your own that many commands use | [`suggestions` of its parser](./arguments#custom-type-parsers) |
| One method for several command classes | [`@CmdSuggest`](#shared) |
| All arguments of a class without `suggest` | [Overriding `suggest`](#override) |

::: danger Use data in memory only
Your code may run on the main thread on every key press. Do not query a database, read files or use the network in it.
:::

## Completion Methods {#method}

Put the name of the method in `suggest`:

```java
@CmdMapping(format = "go <name>")
public void go(@CmdSender Player player,
               @CmdParam(value = "name", suggest = "names")
               String name) { /* … */ }

public List<String> names(Player player) {
    return homes.names(player);
}
```

Return every candidate. The framework keeps those that begin with what the player has typed, and adds quotes to values with spaces.

The method can have only the parameters below. `String` is the part being typed, and `String[]` is everything after the command:

| For every sender | For players only |
|---|---|
| `()`, `(String)` | `(Player)` |
| `(CommandSender)` | `(Player, String)` |
| `(CommandSender, String)` | `(Player, Command, String[])` |
| `(CommandSender, Command, String[])` | |

Return a `List<String>`. With other parameters, the module does not load. The [panel](../../advanced/panel-integration#command-completion) also asks for suggestions <Badge type="info" text="7.11+" />; the sender is not a `Player` then.

## Built-in Suggestions {#built-in}

| `suggest` | Suggestions |
|---|---|
| `@players` | Names of online players |
| `@worlds` | Names of loaded worlds |
| `@materials`, `@blocks`, `@items` | All materials, only blocks, or only items, in upper case such as `STONE` |
| `@boolean` | `true`, `false` |
| `@toggle` | `on`, `off`, `enable`, `disable` |

Use the three material keys and `@toggle` with a `String` argument. `Material` and `boolean` arguments complete themselves and cannot read these forms.

To add a key of your own, call `TabCompletionManager.getInstance().register("@warps", completer)` in a `@PostConstruct` method of a bean. In `registerSelf()` it would be too late. If a key is misspelled or not registered, the module does not load and the log shows `ULTI-4007`.

## Sharing Completion Methods {#shared}

The framework looks for the method in the command class first, and then in the classes named by `@CmdSuggest`:

```java
@CmdSuggest({WarpSuggestions.class})
@CmdExecutor(alias = {"warpadmin"})
public class WarpAdminCommand extends BaseCommandExecutor { /* … */ }
```

`WarpSuggestions` must be a bean, for example with `@Component`. `@CmdSuggest` belongs on the class; on a method it has no effect. This works in modules only. In an external plugin, put the method in the command class or use a [parser](./arguments#custom-type-parsers).

If the method is found in neither place, a module shows the text of `suggest` as a hint. It can also be a key in the [language files](../messages#module-annotation-text). An external plugin shows nothing. If you misspell a method name, that text is what you see.

## One Method for All Arguments {#override}

Arguments without `suggest` call the `suggest` method of the command class:

```java
@Override
protected List<String> suggest(
        CommandSender sender, String label, String[] args) {
    return args.length == 2 ? warps.names() : null;
}
```

- `args` includes the part being typed, which is the last element.
- Return `null` to use the completion that comes with the type.
- Return an empty list to offer nothing.

## Values with Spaces <Badge type="info" text="7.10+" /> {#values-that-contain-spaces}

Return the plain text, such as `my home`. After the player accepts it, the input box shows `"my home"` and the method receives `my home`. Do not add the quotes yourself.

- A quoted argument that is already complete is one element of `args`, without quotes.
- Inside an open quote, your method is first called with the text without the quote, such as `my ho`. If nothing matches, it is called again with the text split at spaces.
- Quotes are not added for `raw = true`, for `<text...>`, or for types other than `String`, enums, `World` and custom types.

## When No Suggestions Appear {#troubleshooting}

- Without the permission, neither the subcommand nor its arguments are completed. After a permission change, the player has to join again.
- If two formats share the same argument in the same place and both set `suggest`, their suggestions are shown together.
- If the input contains control characters, nothing is suggested.
- If a completion method throws an exception, nothing is suggested and the error is in the console.
