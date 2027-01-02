---
description: "What to check when a command is missing, how to take command names from a configuration, and how to write a command without annotations."
---

# Command Registration

Command classes are normally registered for you. This page explains what to check when a command is missing, how to take command names from a configuration, and how to write a command without annotations.

## Reading the Error {#errors}

When registration fails, the console shows three lines: what happened, how to fix it, and where to read more.

```text
[ULTI-4013] What happened: Cannot register command for <module>; …
  <class>#<method> [<format>]: greedy parameter must be last: <x...>
How to fix: …
Where to read: META-INF/ultitools-docs/errors/ULTI-4013.md …
```

| Code | Meaning | Result |
|---|---|---|
| `ULTI-4006` | `@CmdCD` or `@UsageLimit` is used, but [its validator was left out](#execute-command) | The module does not load |
| `ULTI-4007` | The `@` key in `suggest` is not registered | The module does not load |
| `ULTI-4008` | The method named by `suggest` has [the wrong parameters](./completion#method) | The module does not load |
| `ULTI-4011` to `ULTI-4016` | [A refused format](#rejected-formats) | The module does not load |
| `ULTI-4017` | [A name conflict](#conflicts) | One command or alias is missing |
| `ULTI-4018` | `@CmdTarget` [contradicts itself](../cmd-executor#permissions) | The class is not registered |
| `ULTI-4019` | Paper did not accept the command name | One command or alias is missing |
| `ULTI-4020` | [Registered after start-up](#late) | Available after `/minecraft:reload` |
| `ULTI-4022` | An error in a handwritten command, or a wrong `@CmdConfirm` | The module does not load |

In an external plugin, "the module does not load" means that `UltiToolsAPI.connect(this)` fails.

## Refused Formats {#rejected-formats}

The two formats in each row cannot be in the same command class:

| Example | Reason |
|---|---|
| `set <name>` and `set <home>` | Arguments in the same place with different names or types |
| `go <name>` and `go <name>` | The same format twice |
| `go <name>` and `go [name]` | One equals the other when the argument is left out or given |
| `go name` and `go <name>` | A fixed word and an argument with the same name |
| `heal all` and `heal [player]` | No fixed word is allowed beside an argument that can be left out |

These are refused on their own:

- `<text...>` or `[name]` that is not at the end, and `[name...]`.
- `[name]` with a primitive type such as `int`.
- `<text...>` with a type other than `String` or an array, and a plain `<name>` with an array.
- An `@CmdParam` name that is not in the format, and a `<name>` without an `@CmdParam`.
- A parameter type that has no [parser](./arguments#custom-type-parsers) and is not an enum.

A word in square brackets without an `@CmdParam` is just a fixed word and causes no error.

## Name Conflicts {#conflicts}

When two UltiTools commands use the same name, the one registered first keeps it:

| What conflicts | Result |
|---|---|
| The command name | The later command is not registered at all; logged as `SEVERE` |
| An alias | Only that alias is dropped and the command still works; logged as `WARNING` |

- The order in which modules load can change, so do not rely on being first. Choose a name that is unlikely to be taken.
- Two command classes of one module cannot share a command name either. Put the subcommands in one class.
- After the module that holds an alias is unloaded, the server must restart before the other command can use it.

If your command has the same name as a vanilla command, yours replaces it and the console shows an `INFO` line. The vanilla command is still available with its prefix, such as `/minecraft:clear`.

## Names from a Configuration {#runtime-labels}

An operator adds a menu to the configuration, and a command should open it. Use one fixed command with an argument, such as `/menu open <name>`:

<<< @/../examples/src/main/java/com/ultikits/docs/menus/MenuCommand.java

`names()` reads the configuration on every call, so a new menu works and appears in completion right after a configuration reload.

### One Command for Each Name {#own-labels}

If you need separate commands such as `/shop`, register a [handwritten command](#brigadier) for each name:

::: details Show the full code
<<< @/../examples/src/main/java/com/ultikits/docs/menus/MenuLabel.java

<<< @/../examples/src/main/java/com/ultikits/docs/menus/MenuModule.java
:::

| Change, followed by `/ul reload <module>` | Result |
|---|---|
| A name is added | It works after `/minecraft:reload` or a restart. The example says so in the reload result |
| A name is removed | It stops working at once, but stays taken until a restart |
| The name is added again before a restart | It works at once |

::: danger A separate command replaces the server command of the same name
If an operator names a menu `stop`, `/stop` no longer stops the server until the name is changed and the server is restarted. Check the names, or use only `/menu open <name>`.
:::

This code is for modules only. An external plugin cannot add commands after it has connected. Use Paper's own `LifecycleEvents.COMMANDS` instead, which runs at start-up and on every `/minecraft:reload`.

## Registration After Start-up {#late}

Paper collects commands once, at start-up. A command that is added later, or whose format has changed, works only after `/minecraft:reload` or a restart. The console shows an `ULTI-4020` warning.

- `/ul reload` reloads configurations only. It neither adds nor replaces commands.
- `/minecraft:reload` reloads all data packs of the server, so the framework never runs it for you.
- Restart the server after updating the JAR of a module. Bukkit's `/reload` and hot-reload plugins are not supported.
- After a module is unloaded, its commands are hidden at once and cannot be run.

## Manual Registration {#manual}

To decide yourself whether a command is registered, write `@CmdExecutor(alias = {"debug"}, manualRegister = true)` and register it in the module's `registerSelf()`:

```java
getCommandManager().register(this, DebugCommand.class);
```

If you forget to, an `INFO` line lists the class after start-up. As of v7.19.0, the line leaves out a class if your module registered a command with the same first name in another way, for example with Brigadier. Only modules can register commands manually; external plugins cannot.

## Handwritten Brigadier Commands {#brigadier}

For a command that annotations cannot express, such as one with a redirect or a Paper-specific argument, build the command tree yourself. Write a bean that implements `BrigadierCommand`, in a module or an external plugin:

<<< @/../examples/src/main/java/com/ultikits/docs/menus/MenuLabel.java

The module creates this one itself, so it has no annotation. Add `@Component` to let the framework create it.

- Permissions, completion, cooldowns and locks are up to you; the command annotations have no effect here.
- You can override `aliases()` and `description()`.
- You can throw a [`Refusal`](./guards#refusals).
- If the tree redirects to another command, that command is not unloaded with your module.

## Changing How a Command Runs {#execute-command}

A [validator](./guards#validators) is enough in most cases. The two ways below need care with locks and cooldowns.

**Overriding `executeCommand`.** Always pass the validation result you received to `super.executeCommand`: the lock belongs to it.

- To cancel the call, throw an exception or a [`Refusal`](./guards#refusals) before calling `super`. The lock is released and no cooldown is left.
- If you `return` without calling `super`, the lock stays taken, and the cooldown of an asynchronous method has already started.
- Refusing after the call to `super` is too late: the sender sees the sentence, but the method still runs.
- If you hand the call to another thread and then throw an exception, the method runs without the lock.

**Replacing the built-in validators.** `super(chain)` uses your chain instead of the default one. Include the matching validators to keep the sender, permission, lock and cooldown checks. If you use `@CmdCD` or `@UsageLimit` without its validator, the module does not load, and the code is `ULTI-4006`.

- In a subclass of `UsageLockValidator`, call `super` in `onComplete`, `onRefused` and `releaseLock`.
- If you extend or wrap `CooldownValidator`, call its `onRefused` for every call that should not leave a cooldown.
- If you call them directly, create a new context with `CommandContext.builder()` for each call, and use the same context to release.
