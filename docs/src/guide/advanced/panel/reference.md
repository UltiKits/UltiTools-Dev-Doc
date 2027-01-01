# Panel Reference

This page lists the names that the framework keeps for itself, and the parts of modules and plugins that the panel uses. How to register a responder is described in [Answering Panel Requests](../panel-integration).

## Reserved Types {#reserved-types}

A message type of the framework cannot be registered for a responder and causes `ULTI-7003`. If the exception leaves `registerSelf()`, the module does not load. If it leaves `onEnable()` of an external plugin, Paper disables the plugin.

You meet this only if your identifier is exactly one of the names in the first column:

| Identifier | Reserved actions |
|---|---|
| `bans` | `list`, `add`, `remove` |
| `command` | `ack`, `complete`, `execute`, `result` |
| `config` | `entries`, `tree`, `update` |
| `files` | `copy`, `create`, `delete`, `list`, `move`, `read`, `write`, `download.open`, `download.chunk`, `upload.open`, `upload.chunk`, `upload.commit`, `transfer.abort` |
| `player` | `action`, `command`, `join`, `leave`, `link.create`, `link.created`, `link.completed`, `link.expired` |
| `players` | `get`, `search`, `snapshot` |
| `properties` | `get`, `update` |
| `schedule` | `list`, `save`, `delete`, `run` |
| `server` | `info`, `power`, `scan` |
| `world` | `save`, `settings.get`, `settings.update` |

These names with `.result` added are reserved too. Also avoid the identifiers `backups`, `credential`, `error`, `history`, `log`, `module`, `op`, `outbox`, `plugins`, `settings`, `snapshot`, `stats`, `upm`, `watch` and `worlds`, which have reserved actions as well.

Other actions under the same identifier are free, for example `schedule.list-entries`. A new version can reserve more actions, so another identifier is the better choice.

## Capability Enum {#capability-enum}

`Capability` lists the switches of the server owner. New versions add constants. Give every `switch` on it a `default` branch. Without one, a new constant causes a `MatchException`.

## Refusing World Changes From the Panel <Badge type="info" text="7.11+" /> {#world-events}

When the panel changes a game rule, the time or the weather, the server fires its own events as usual. To refuse a change from the panel, cancel one of these events:

`WorldGameRuleChangeEvent`, `TimeSkipEvent`, `WeatherChangeEvent`, `ThunderChangeEvent`

The panel shows that another plugin refused the change.

## Configuration Shown in the Panel {#configuration}

The panel lists these settings of modules. It does not list the configuration of external plugins.

- Numbers, switches and text.
- `Duration`, `ConfigText` with a single line, and lists of both <Badge type="info" text="7.13+" />.

A setting that uses your own `Duration` converter is not listed. If one item of a list is not a single line of text, the whole list is not listed and cannot be changed.

A change from the panel goes through [validation](../config-validation) too. A refused value is not written to the file.

## Results of Commands {#command-output}

When the panel runs your command, only text sent to the sender before the method returns appears in the result on the panel. Replies of a `@RunAsync` method, and replies sent later, go only to the server console.

Colours, hover text, and click actions that open a web address, run a command or copy text are kept <Badge type="info" text="7.12+" />.

The panel also asks for [command completion](../../essentials/command/completion) <Badge type="info" text="7.11+" />. If a completion method takes longer than 2.5 seconds, the panel gets no suggestions.
