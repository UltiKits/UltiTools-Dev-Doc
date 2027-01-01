# Cooldowns, Locks and Confirmation

UltiTools can check several things before your command method runs. Add an annotation to the method, or throw a `Refusal`, to turn a call down and tell the sender why. Modules and external plugins can both use everything on this page.

## Choosing a Method {#choosing}

| What you need | What to use |
|---|---|
| A wait between two uses | [`@CmdCD`](#cooldown) |
| No second run until the first one has finished | [`@UsageLimit`](#lock) |
| A question before something is deleted or overwritten | [`@CmdConfirm`](#confirmation) |
| A reason for the sender when a condition is not met | [`Refusal`](#refusals) |
| The same check for many commands | [A validator](#validators) |
| A permission check, or a command for players only | [Permissions and senders](../cmd-executor#permissions) |
| A reward that can be claimed once a day | [The database](../data/operations#modify), not a cooldown |

## Steps of a Call {#order}

![Steps of one command call. The arguments are read, the sender and permission are checked, the lock is taken, the cooldown is checked, and the method runs. The lock is held from the moment it is taken until the method ends. The cooldown of a synchronous method starts when the method ends. The cooldown of an asynchronous method starts when the checks pass, and starts again when the method ends.](./command-call.svg)

If any step fails, the method does not run, and neither a lock nor a cooldown is left behind. If the method throws an exception, the lock is still released and the cooldown still starts.

## Cooldowns {#cooldown}

After sending a message to the staff, a player has to wait before sending another:

<<< @/../examples/src/main/java/com/ultikits/docs/town/CallStaffCommand.java#cooldown

The waiting time is in the [configuration](#cooldown-from-config). If operators do not need to change it, write the seconds directly: `@CmdCD(60)`.

- Each player and each method has a separate cooldown. On a class, the annotation is the default for every method in it.
- Only players are limited. The console, command blocks and the panel are not.
- The reply shows the remaining whole seconds plus one, so `@CmdCD(5)` can show 6 seconds.

::: warning A cooldown is lost when the player leaves
Cooldowns are kept in memory only. After leaving and joining again, or after a server restart, the player can use the command at once. For daily rewards and kits, store the time of the last claim in the [database](../data/operations#conditional-update).
:::

The cooldown of an asynchronous method starts when the checks pass, and starts again when the method ends. If the method is slower than its cooldown, two calls can still overlap. Add [`@UsageLimit`](#lock) as well.

### Reading the Cooldown from the Configuration {#cooldown-from-config}

Set `config` to the configuration class and `key` to the path of the `@ConfigEntry`, and leave out `value`. The default belongs in the configuration class:

<<< @/../examples/src/main/java/com/ultikits/docs/town/TownConfig.java#cooldown

- The type can be a [`Duration`](../config/types#durations) <Badge type="info" text="7.13+" />, or an `int` or `long` that counts seconds. A `Duration` must be whole seconds; `1500ms` is refused.
- The configuration class must be registered exactly once for your module or plugin. It cannot be a [directory configuration](../config-file#directory).
- `0` means no cooldown.
- If the key does not exist, or its type or length is not allowed, the module does not load, or the external plugin's connection fails.

After a configuration reload, the new time applies to later cooldowns. Cooldowns that have already started do not change. If the new value is invalid, the old time stays in use and the reload result says so. Do not put `@Range` on this field: it makes the reload of the whole file fail.

### Reading and Clearing a Cooldown {#cooldown-api}

Call `getCooldownValidator()` in the command class:

- `getRemainingCooldown(playerId, this, method.toString())` returns the remaining time.
- `clearCooldown(playerId, this, method.toString())` clears the cooldown of that command.

`method` is the `java.lang.reflect.Method` that has the `@CmdMapping`. To limit something other than a command, use [`Cooldowns`](../../advanced/player-cache#cooldowns-outside-commands).

## Execution Locks {#lock}

`@UsageLimit` makes sure that the same command does not run twice at the same time. It is mostly useful on asynchronous methods:

<<< @/../examples/src/main/java/com/ultikits/docs/town/ReportCommand.java#async

| Value | Effect |
|---|---|
| `LimitType.SENDER` | A player waits for that player's own previous call to finish |
| `LimitType.ALL` | Everyone waits for the previous call to finish |
| `LimitType.NONE` | No limit; cancels a default set on the class |

- The lock is released when the method returns or throws an exception, not before. A player leaving or an `@AsyncCommand` timeout does not release it.
- If the method never returns, the lock is held until the module is unloaded. With `ALL`, nobody can use the command until then. Set a timeout on every network request in the method.
- The console, command blocks and the panel never hold a lock. With `ALL` they wait for a player's call by default. Add `ContainConsole = false` to let them through.
- Calls do not queue. A call that cannot take the lock is refused at once.

## Confirmation Before Running <Badge type="info" text="7.10+" /> {#confirmation}

Add `@CmdConfirm` to a command that deletes or overwrites something:

<<< @/../examples/src/main/java/com/ultikits/docs/town/WarpCommand.java#confirm

| Sender | How to confirm |
|---|---|
| A player | Chooses "Yes" in a dialog |
| The console, remote console or panel | Enters exactly the same command again within the time limit |
| Command blocks and other senders | Cannot confirm; the command is refused |

- `seconds` is the time limit. The default is 30 seconds, and 1 to 43200 is allowed.
- `message` is a key in your [language files](../messages), written as `<namespace>:<path>`. The text can use `<command>` for the command as it was entered. Without it, the framework asks "Run `<command>`?".
- All checks run once before the question and again after the answer. While the answer is pending, no lock is held and no cooldown starts.
- People who use the same console share one pending command. A program that runs the same command again as the console also confirms it.
- A handwritten [`BrigadierCommand`](./registration#brigadier) cannot use this annotation.

::: warning Check again inside the method
Before the player answers, someone else may have changed the data, or the target player may have left. Read the current state again inside the method, as the example above does.
:::

::: danger Older versions run the command without asking
UltiTools before 7.10.0 does not know this annotation. A module must declare `api-version: 71000` or higher. An external plugin must check the UltiTools version on the server and not register the command below 7.10.0.
:::

## Refusing with a Reason <Badge type="info" text="7.13+" /> {#refusals}

A `Refusal` means "no, and this is why". The command method and the services it calls can throw it:

<<< @/../examples/src/main/java/com/ultikits/docs/town/HomeService.java#refuse

The sender sees this sentence in their own language, without "Command execution failed" in front. The framework logs no error, starts no cooldown and releases the lock. If a method with [`@Transactional`](../../advanced/transactions) throws it, the transaction is rolled back.

For one fixed sentence, write `Refusal.of(Text.plain("…"))`. Do not use it for a real failure. Let the original exception through instead; see [refusals and failures](../../advanced/exception-handling#refusals).

A `Refusal` is answered only in `@CmdMapping` methods, handwritten `BrigadierCommand` trees and click actions of a screen. In a scheduled task or a listener it is an ordinary exception.

### Refusing in Asynchronous Code {#refusals-async}

A `Refusal` thrown in a `CompletableFuture` callback reaches the sender only if the command method calls `join()`:

```java
@RunAsync
@CmdMapping(format = "visit <name>")
public void visit(@CmdSender Player player,
                  @CmdParam("name") String name) {
    Location home = homes.load(player.getUniqueId(), name)
            .thenApply(found -> found.orElseThrow(() -> Refusal.of(
                    messages.text("home.not_found",
                            Arg.string("home", name)))))
            .join();
    scheduler.entity(player).run(() -> player.teleportAsync(home));
}
```

::: warning A refusal without join() is lost
The sender sees no message and the log shows nothing. Returning the `CompletableFuture` from the method does not help. If you do not want to wait, send the sentence yourself in the callback.
:::

### Notes on `Refusal` {#refusal-limits}

- A refused command can be sent again at once. If you need a database query or a network request to find the answer, send the message yourself and `return`, so that the cooldown still applies.
- Do not wrap it in another exception. The framework only looks inside the wrappers that `join()`, `get()` and reflection add.
- For an argument that cannot be read, use [`TypeParseException.localized`](./arguments#custom-type-parsers).
- If one handwritten command redirects to another, a refusal thrown there gets no reply.
- If an asynchronous method refuses after its module has been unloaded, the sender may see only the key of the message.

## Writing a Validator {#validators}

When many commands need the same check, write a `CommandValidator`. This one blocks commands in some worlds:

<<< @/../examples/src/main/java/com/ultikits/docs/town/WorldRestriction.java

Add it in the constructor of the command class. Every command in the class then passes through it:

```java
public WarpCommand(WarpService warps) {
    this.warps = warps;
    addValidator(new WorldRestriction("world_nether", "world_the_end"));
}
```

Validators with a smaller `getOrder()` run first. The default is `0`:

| Order | Check |
|---|---|
| 100 | Sender type |
| 200 | Permission |
| 250 | Execution lock |
| 300 | Cooldown |

`context` holds the sender, the command name and the arguments. Use `getParam("name")` to get an argument that has already been read, instead of parsing `getRawArgs()` again. With an [`OfflinePlayer` argument](./arguments#offline-players), your validator runs after the player has been found.

### Holding a Resource in a Validator {#validator-resources}

If `validate` takes a place or a lock, override both methods below and give it back in both. After a call passes your validator, only one of them runs:

| Method | When it runs |
|---|---|
| `onComplete` | The method finished or threw an ordinary exception |
| `onRefused` | A later check failed, the call was cancelled, or the method threw a `Refusal` |

When a `Refusal` is thrown, part of the method may already have run. Do not assume in `onRefused` that nothing happened.

To replace a built-in validator or override `executeCommand`, see [changing how a command runs](./registration#execute-command).

## Exceptions Thrown by a Method {#failures}

When a command method throws anything other than a `Refusal`, the sender sees "Command execution failed", the console logs one `SEVERE` entry, the lock is released and the cooldown starts as usual. If the operator has turned on error reporting, the error is reported once.
