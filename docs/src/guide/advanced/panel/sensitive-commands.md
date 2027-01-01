# Sensitive Commands

For every command of a player, the server writes the whole line to the log, and the log is sent to the panel. If an argument of your command is a password, register the command. Its arguments then appear as `***`.

## Better: Ask in a Form {#form}

Avoid a command if you can. Ask the player in a [form](../ui-service#form) with a `TextInput`. The answer is not a command and does not appear in the command log. While typing, the text is still visible on the screen of the player.

## Registering a Command {#register}

Register the name and all aliases of the command when you start:

<!-- UltiCloudDocSnippetsTest: sensitive-commands -->
```java
// In registerSelf(): names and aliases, not full command lines.
UltiTools.getInstance().getSensitiveCommandRegistry().register("privateaction", "paction");
```

An external plugin does this in `onEnable()`. You can also inject `SensitiveCommandRegistry` into a bean and register in a `@PostConstruct` method <Badge type="info" text="7.10+" />.

- Register before a player uses the command for the first time. Log lines written earlier keep the original text.
- Upper and lower case and a `plugin:` prefix make no difference: `/PAction` and `/mymine:paction` both match.
- The name has to be exactly the same. `/privateactions` is another command.
- Registering twice does no harm. A registration lasts until the server restarts and cannot be undone.

## What Is Hidden {#scope}

| Where | What it shows |
|---|---|
| The `issued server command` line in the server console and `latest.log` <Badge type="info" text="7.10+" /> | `Steve issued server command: /privateaction ***`. Server owners can [turn it off](../../server/panel-access#redaction) |
| The log sent to the panel | If it is written as `/command …`, everything after the command name becomes `***`. Leave the arguments out of your own log lines |
| The records of a command run from the panel | Everything after the command name becomes `***` |
| The output of a command run from the panel <Badge type="info" text="7.12+" /> | Every argument that appears in the output becomes `***` |

When a sensitive command run from the panel throws an exception, the log and the panel show only the type of the exception, without its message. If you need more to find the problem, log it yourself without the arguments.

## Output of a Command {#output}

The framework looks for the arguments as they were typed, so it does not find them in a changed form:

- An argument in upper case, a part of it, or an encoded form is not hidden.
- Every word after the command name counts as an argument, including subcommands and player names. After `logadmin reset Steve pw`, the panel shows `*** password of ***`.
- For an argument of one or two characters, the whole word that contains it is hidden.
- Text sent after the command has returned is not treated this way.

Do not rely on this. The reply of a command should not contain a password in the first place.

## Where the Original Text Can Still Appear {#limits}

- In error lines of the server, when the command throws an exception or the server refuses it.
- In lines that other plugins log, for example in command events.
- In a command written at the moment when the server reads its Log4j settings again.
- In every line, if the whole log of the server is asynchronous. This is not the default of Paper, and the framework warns once.

Registering hides only the arguments of the command. It does not check other log lines, so keep passwords out of your own.
