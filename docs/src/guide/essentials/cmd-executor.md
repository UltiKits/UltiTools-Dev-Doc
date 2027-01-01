# Commands

Write a class, annotate its methods, and you have a command. UltiTools reads the arguments, offers tab completion, checks permissions and explains mistakes to the sender. Modules and external plugins write commands in the same way.

## First Command {#first-command}

This class provides `/home set <name>` and `/home go <name>`, with `/h` as an alias:

<<< @/../examples/src/main/java/com/ultikits/docs/town/HomeCommand.java

- The class extends `BaseCommandExecutor` and has `@CmdExecutor`. The first `alias` is the command name; the others are aliases.
- Each `@CmdMapping` method handles one form of input. The value of `<name>` goes to the parameter with `@CmdParam("name")`.
- The constructor can ask for your services; the framework [injects](../advanced/ioc-container) them.
- No permission is set here, so every player can use the command.

In a module there is nothing to register: the framework finds the class. An external plugin calls [`UltiToolsAPI.connect(this)`](../advanced/external-plugin-api) in `onEnable()`, and needs no `commands:` in its `plugin.yml`.

If the command does not appear, check these first:

- Does the module's main class have [`@UltiToolsModule`](../advanced/auto-register)?
- Does the command class extend `BaseCommandExecutor`? If not, the console shows a `WARNING`.
- Does the console show an error that starts with `[ULTI-4…]`? See [command registration](./command/registration).

## Command Format {#format}

| Format | Meaning |
|---|---|
| `set` | A fixed word; case does not matter |
| `<name>` | A required argument |
| `[name]` <Badge type="info" text="7.10+" /> | [An argument that can be left out](./command/arguments#optional-last-parameter), only at the end |
| `<text...>` | Everything that follows, only at the end |
| `""` | The command name with nothing after it |

A fixed word wins over an argument. With the formats `accept` and `<name>`, `/trade accept` always matches the first one.

::: warning Do not use one argument name twice in a format
With `transfer <player> <amount> <player>`, the method receives only the last player, and the console shows just a warning. Use different names, such as `<from>` and `<to>`.
:::

::: danger One wrong format stops the whole module from loading
For an external plugin, the connection fails. See [refused formats](./command/registration#rejected-formats) for the rules.
:::

## Annotations {#annotations}

| Annotation | Where | Attributes |
|---|---|---|
| `@CmdExecutor` | Class | `alias` (required), `permission`, `description`, `requireOp`, `manualRegister` |
| `@CmdMapping` | Method | `format` (required), `permission`, `requireOp`, `description` |
| `@CmdParam` | Parameter | `value` (required), the name in the format; `suggest` for [completion](./command/completion); [`raw`](./command/arguments#raw); [`byName`](./command/arguments#worlds) |
| `@CmdSender` | Parameter | None. Receives the sender, or `null` if the type does not fit |
| `@CmdTarget` | Class, method | `PLAYER`, `CONSOLE` (every sender that is not a player) or `BOTH` (default) |
| `@CmdSuggest` | Class | Classes that hold [completion methods](./command/completion#shared) |
| `@CmdCD` | Class, method | Seconds, or `config` with `key`; see [cooldowns](./command/guards#cooldown) |
| `@UsageLimit` | Class, method | `SENDER`, `ALL` or `NONE`; `ContainConsole`; see [execution locks](./command/guards#lock) |
| `@CmdConfirm` | Method | `seconds`, `message`; see [confirmation](./command/guards#confirmation) |
| `@RunAsync`, `@AsyncCommand` | Method | See [asynchronous commands](./command/async) |

A parameter `@CmdSender Player` does not keep the console out: you receive `null` then. For a player-only command, write `@CmdTarget(CmdTarget.CmdTargetType.PLAYER)`.

## Permissions and Senders {#permissions}

```java
@CmdExecutor(alias = {"home"}, permission = "town.home")
public class HomeCommand extends BaseCommandExecutor {
    @CmdMapping(format = "clear", permission = "town.home.clear")
    public void clear(@CmdSender Player player) { /* … */ }
}
```

- If both the class and the method name a permission, the sender needs both.
- `requireOp = true` requires the sender to have OP.
- `@CmdTarget` on a method can only be stricter than the one on the class. If it is wider, or switches between players and the console, the class is not registered and the log shows `ULTI-4018`.

### Permission Defaults {#permission-defaults}

A permission that nobody declared is granted to OPs only. To let ordinary players use a command without any setup, declare a default. A module does so in its own `plugin.yml` <Badge type="info" text="7.10+" />:

```yaml
permissions:
  town.home:
    description: Use /home
    default: true
  town.home.clear:
    description: Delete all homes
    default: op
```

`default` can be `true`, `false`, `op` or `not op`; without it, the value is `op`. If the operator has already defined the permission in `permissions.yml`, that definition wins and the console shows an `ULTI-6000` warning.

An external plugin declares `permissions:` in its `plugin.yml` or `paper-plugin.yml` as usual, and the server registers them.

::: warning Check this section before upgrading
Before 7.10.0, `permissions:` in a module had no effect. After the upgrade it does: `default: true` gives the permission to everyone, and `default: false` takes it away from OPs as well.
:::

### Numbers in Permissions <Badge type="info" text="7.10+" /> {#permission-numbers}

Operators can set a limit with a permission such as `home.max.5`:

```java
int homes = PermissionLimits.highest(player, "home.max").orElse(3);
```

This returns the largest number granted to the player, or your default if there is none. Being an OP or having `home.max.*` does not count as a number, so check a separate permission for "unlimited". Call it on the server thread.

::: warning Do not declare numbered permissions in plugin.yml
Once `home.max.1` is declared, every OP has it, so OPs get a limit of 1 instead of your default.
:::

### Which Commands Players Can See {#visibility}

Without the permission on the class, the whole command is missing from completion and the server answers that it does not exist. Without the permission on a method, the subcommand is missing from completion, but typing it in full gets a reply that names the missing permission.

::: warning A permission on a method does not hide the subcommand
A player who guesses the name learns from the reply that it exists. To keep a name secret, move it to another command class and put the permission on that class.
:::

When the permissions of an online player change, completion is updated after the player joins again or after `/minecraft:reload`. Running a command always checks the current permissions.

## Help <Badge type="info" text="7.10+" /> {#generated-help}

If you do not override `handleHelp`, the framework answers `/home help`. Add a description to the method:

```java
@CmdMapping(format = "clear", permission = "town.home.clear",
        description = "town:help.clear")
```

```text
Commands of /home:
/home set <name>
/home clear - Delete all homes
```

- The `description` of a method is a key in your [language files](./messages), written as `<namespace>:<path>`. Plain text is not accepted there. The `description` of the class can be plain text.
- Commands that the sender cannot use are left out.
- Entries are sorted by format, without pages. For your own layout, override `handleHelp(CommandSender)`.
- The word `help` is reserved for the help. To use another word, override `getHelpCommand()`.

A module must declare `api-version: 71000` or higher. On older UltiTools versions, asking for help fails if the class has no `handleHelp`.

## Testing Commands {#tests}

The [test kit](../advanced/testing) runs commands without a server:

```java
@UltiToolsTest(TownModule.class)
class HomeCommandTest {
    @Test
    void savesAHome(ServerMock server) {
        PlayerMock player = server.addPlayer();
        player.performCommand("home set base");
        assertEquals("Saved home base", player.nextMessage());
    }
}
```

An external plugin uses `@UltiToolsTest(externalPlugins = TownPlugin.class)`. Calling the command method directly also works, but skips argument reading and permission checks. To see how completion looks on a player's screen, use a real server.

## Pages {#pages}

| Page | Question it answers |
|---|---|
| [Command arguments](./command/arguments) | How do I accept players, items or lengths of time, or a type of my own? |
| [Tab completion](./command/completion) | How do I offer my own suggestions? |
| [Cooldowns, locks and confirmation](./command/guards) | How do I limit a command, ask first, or refuse with a reason? |
| [Asynchronous commands](./command/async) | How do I use a database or the network without freezing the server? |
| [Running configured commands](./command/configured) | How do I run commands that operators write in a configuration file? |
| [Command replies](./command/replies) | What does the framework reply, and how can the texts be changed? |
| [Command registration](./command/registration) | What about name conflicts, names from a configuration, or a refused format? |

A small mark beside a heading shows the version that introduced the feature. Your module's `api-version` must be at least that level: `71000` for `7.10+`, `71300` for `7.13+`. An external plugin needs that UltiTools version or a later one on the server.

## Where Old Links Went {#moved}

The sections that used to be on this page are now on the pages above. An old link takes you to the new place. If it does not, look it up here.

| Page | Former heading |
|---|---|
| This page | [Basic usage](#first-command){#basic-usage .moved-anchor}, [Annotation reference](#annotations){#annotation-reference .moved-anchor}, [Access and feedback](#permissions){#access-and-feedback .moved-anchor}, [Command tests](#tests){#command-tests .moved-anchor} |
| Command Registration | [Command engine](./command/registration){#command-engine .moved-anchor}, [Registration and ownership](./command/registration){#registration-and-ownership .moved-anchor}, [Registration after start-up](./command/registration#late){#registration-after-start-up .moved-anchor}, [Command names from a configuration file](./command/registration#runtime-labels){#runtime-labels .moved-anchor}, [Labels of their own](./command/registration#own-labels){#labels-of-their-own .moved-anchor}, [Rejected formats](./command/registration#rejected-formats){#rejected-formats .moved-anchor} |
| Command Arguments | [Arguments](./command/arguments){#arguments .moved-anchor}, [Optional last parameter](./command/arguments#optional-last-parameter){#optional-last-parameter .moved-anchor}, [Worlds by name](./command/arguments#worlds){#worlds-by-name .moved-anchor}, [Offline player names](./command/arguments#offline-players){#offline-player-names .moved-anchor}, [Finding players by name in your own code](./command/arguments#finding-players){#finding-players .moved-anchor}, [Lengths of time](./command/arguments#durations){#lengths-of-time .moved-anchor}, [Verbatim arguments](./command/arguments#raw){#verbatim-arguments .moved-anchor}, [Enum parameters](./command/arguments#enums){#enum-parameters .moved-anchor}, [Custom type parsers](./command/arguments#custom-type-parsers){#custom-type-parsers .moved-anchor} |
| Tab Completion | [Tab completion](./command/completion){#tab-completion .moved-anchor}, [Values that contain spaces](./command/completion#values-that-contain-spaces){#values-that-contain-spaces .moved-anchor} |
| Command Replies | [Framework replies](./command/replies){#framework-replies .moved-anchor}, [Reply language and message keys](./command/replies#message-keys){#reply-language-and-message-keys .moved-anchor} |
| Cooldowns, Locks and Confirmation | [Validation, cooldown and execution locks](./command/guards){#validation-cooldown-and-execution-locks .moved-anchor}, [Cooldown and execution lock](./command/guards#cooldown){#cooldown-and-execution-lock .moved-anchor}, [Confirmation](./command/guards#confirmation){#confirmation .moved-anchor}, [Refusing with a reason](./command/guards#refusals){#refusals .moved-anchor}, [Command failure handling](./command/guards#failures){#command-failure-handling .moved-anchor}, [Binding the cooldown to a config key](./command/guards#cooldown-from-config){#binding-the-cooldown-to-a-config-key .moved-anchor} |
| Asynchronous Commands | [Execution threads and unload](./command/async){#execution-threads-and-unload .moved-anchor} |
| Running Configured Commands | [Running configured commands](./command/configured){#running-configured-commands .moved-anchor} |
