# Command Replies

When a command does not run, UltiTools replies to the sender by itself. This page lists what it replies in which case, and how to change the texts.

## After a Mistake {#mistakes}

| Case | Reply |
|---|---|
| The first word matches nothing | "Unknown command", followed by the [help](../cmd-executor#generated-help) of the command |
| The beginning matches, but a later argument is wrong or missing | "Correct Usage" with the available formats |
| A parser refused the value | The reason given by the parser; see [custom types](./arguments#custom-type-parsers) |
| The permission on the class is missing, or the sender does not match its `@CmdTarget` | The server's own "unknown command" |
| The sender does not match the `@CmdTarget` of the method | "Unknown command" or "Correct Usage", as if the subcommand did not exist |
| The permission on the method is missing | The name of that permission |
| On cooldown, or the lock is taken | The remaining time, or a request to wait |
| The method threw a [`Refusal`](./guards#refusals) | The sentence you wrote |
| The method threw another exception | "Command execution failed" |

- The server answers some syntax errors directly, without UltiTools, for example a quote that is not closed.
- The client does not always mark wrong input in red. Only the reply shows whether the command ran.
- In the console and the panel, an extra space at the end can make a command fail. Remove it first.

## Language of the Replies {#language}

Players see the texts in the language of their client. The console and the panel use the fallback language; see [messages and languages](../messages). Text that your method sends directly is not translated.

Operators can change any text below in `plugins/UltiTools/messages/<locale>.yml`, written like a [language file](../messages), and then run `/ul reload`.

## All Replies {#message-keys}

| Key | Default text |
|---|---|
| `command.error.op_required` | `You don't have permission to run this command!` |
| `command.error.no_permission` | `Executing this command requires <permission> permission` |
| `command.error.player_only` | `This command can only be performed in GAME!` |
| `command.error.console_only` | `This command can only be performed in CONSOLE!` |
| `command.error.sender_locked` | `Please wait for last Command Processing!` |
| `command.error.server_locked` | `Please wait for last Command Processing which sent by other players!` |
| `command.error.feature_off` | `This feature is turned off.` |
| `command.error.cooldown` | `Frequent operations, please try again in <seconds> seconds` |
| `command.error.player_lookup_busy` | `Too many player lookups. Try again shortly.` |
| `command.error.player_lookup_failed` | `Player lookup failed. Try again later.` |
| `command.error.player_not_found` | `Player not found: <name>` |
| `command.error.world_not_found` | `World not found: <name>` |
| `command.error.execution_failed` | `Command execution failed: <error>` |
| `command.error.invalid_choice` | `<value> is not an accepted value. Accepted values: <accepted>` |
| `command.argument.invalid` | `'<value>' is not a valid value.` |
| `command.argument.duration.invalid` | `'<value>' is not a valid length of time. Write a number before each unit, largest unit first: w (weeks), d (days), h (hours), m (minutes), s (seconds). Example: 1d12h30m` |
| `command.argument.duration.too_long` | `'<value>' is too long.` |
| `command.async.processing` | `Processing...` |
| `command.async.timeout` | `Command execution timed out; no longer waiting. The command continues running in the background.` |
| `command.confirm.title` | `Confirm command` |
| `command.confirm.question` | `Run <command>?` |
| `command.confirm.repeat` | `Not run yet. Repeat the same command within <seconds> seconds to confirm.` |
| `command.confirm.not_run` | `<command> was not run.` |
| `command.confirm.unsupported` | `This command needs confirmation. Only players, the console and the panel can run it.` |
| `command.reply.unknown` | `Unknown command, please enter /<label> <help> for help` |
| `command.reply.usage` | `Correct Usage: /<label> <format>` |
| `command.reply.argument_error` | `<error>` |
| `command.help.title` | `Commands of /<label>:` |
| `command.help.empty` | `You cannot use any command of /<label>.` |
| `command.help.entry` | `<usage>` |
| `command.help.entry_described` | `<usage> - <description>` |
