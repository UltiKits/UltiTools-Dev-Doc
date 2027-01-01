# Running Configured Commands <Badge type="info" text="7.10+" />

Many features let operators write commands in a configuration file, such as `give {player} diamond 3` after a vote. `ConfiguredCommands` fills in the placeholders, runs the commands and tells you which lines did not run. Modules and external plugins can both use it.

## Running a List of Commands {#run}

<<< @/../examples/src/main/java/com/ultikits/docs/town/VoteRewards.java#run

`config.getVoteCommands()` returns the list from the configuration, and `scheduler` is the injected [`Scheduler`](../../advanced/scheduled-tasks).

- `runAsConsole(scheduler)` runs the commands as the console. `runAsPlayer(scheduler, player)` runs them as that player, with that player's permissions.
- The commands run in order on the next tick, so you can call this from click events and command methods.
- A leading `/` is optional and empty lines are skipped. If one line does not run, the following ones still do.

## Placeholders {#placeholders}

`with("player", …)` sets the value of `{player}`. A value must be a number, or one word made of letters, digits, `_`, `.` and `-` that does not start with `-`. Any other value keeps that line from running.

::: danger Do not insert text from players yourself
On a server without authentication, a player can be named `@a`, and spaces in a text become extra arguments. In a command run by the console, that lets players rewrite the command. Always use `with(...)`.
:::

The check cannot exclude words that have a special meaning in some commands, such as `all`. Tell operators:

- If a command accepts a UUID, use it instead of the player name.
- Do not write a placeholder after `@` or in the place of a command name, as in `execute run {name}`.

Placeholders such as `%name%` are passed to the command unchanged. If you need them, replace them first and pass the result with `with(...)`.

## Reading the Result {#report}

`report.notRun()` lists the lines that did not run, each with `command()`, `reason()`, `message()` and `cause()`:

| `reason()` | Cause |
|---|---|
| `NOT_ACCEPTED` | The command does not exist, or the sender has no permission |
| `FAILED` | The command threw an exception, available from `cause()` |
| `UNKNOWN_PLACEHOLDER` | A `{name}` in the line was not set with `with` |
| `UNSAFE_PLACEHOLDER` | The value does not meet the rule above, or the placeholder is in the place of the command name |
| `PLAYER_LEFT` | The player who should run the command has left |

Later versions may add reasons, so write a `default` in a `switch`.

::: warning Accepted does not mean successful
`report.accepted()` only says that the server accepted the command. It may have printed its usage, found no player, or still be running in the background. A command with [`@CmdConfirm`](./guards#confirmation) is accepted too, although it only asked a question and did not run.
:::

If the module is unloaded before the next tick, none of the commands run, and the `CompletableFuture` fails with a `CancellationException`. That is why the example uses `whenComplete`, which also runs after a failure.
