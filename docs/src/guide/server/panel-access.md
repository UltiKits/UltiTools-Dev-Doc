# Panel Permissions and Logs

This page is for server owners. It explains what the UltiCloud panel can do to your server, how to limit it, and which logs are sent to the panel. To link the server, see [Cloud Login](../advanced/cloud-login). For details of each feature, see [Managing the Server From the Panel](./panel-operations).

## Choosing What the Panel Can Do {#switches}

The switches are under `ultipanel.capabilities` in `plugins/UltiTools/config.yml`. Run `/ul reload` after a change.

| Switch | Default | When on, the panel can |
|---|---|---|
| `monitoring` | On | View performance, online players, plugins and worlds, and view all players who ever joined, bans, world settings and scheduled tasks |
| `logs` | On | View the console log |
| `player-events` | On | See who joins and leaves, and which commands players use |
| `file-read` | On | List, open and download files, and view module settings |
| `file-write` | Off | Create, change, move, copy and upload files, and change module settings |
| `file-delete` | Off | Delete files |
| `commands` | Off | Run commands |
| `server-properties` | Off | View and change some settings in `server.properties` |
| `power-actions` | Off | Stop and restart the server |
| `player-actions` | Off | Kick and teleport players, and change their game mode |
| `player-bans` | Off | Ban and unban players |
| `world-settings` | Off | Change game rules, difficulty, PvP, time and weather, and save worlds |
| `schedule` | Off | Create, change, delete and start [scheduled tasks](../advanced/server-schedule) |

::: warning Check the switches that are on after updating UltiTools
New features are added to existing switches. A switch that is already on then allows more. Since 7.12, for example, `file-read` also allows downloads.
:::

- With `commands` on, the panel can run commands such as `/ban` and `/gamerule`, even if `player-bans` and `world-settings` are off.
- Turning `file-delete` off does not stop the panel from moving a file elsewhere. To prevent all changes to files, turn `file-write` off too.
- After an update, the framework adds new switches to your file, turned off. If it cannot, the log has a warning and the switch counts as off. Add the line yourself if you need it.
- `file-read` is on by default, so databases and the settings of other plugins under `plugins/` can be downloaded. Turn it off if you do not want this. The panel then cannot change existing files or module settings either.

## Limiting Commands {#blocklist}

If you do not fully trust everyone who can use the panel, leave `commands` off.

When it is on, the commands in `ultipanel.commands.blocklist` still cannot be run. The default list is `op`, `deop`, `stop`, `restart`, `reload`, `ban-ip`, `pardon-ip`, `whitelist`, `save-off`, `save-all`, `execute`, `return` and `function`. Restart the server after changing it. `/ul reload` does not update it.

- Upper and lower case and a `plugin:` prefix make no difference, and aliases of a command are checked too.
- Some vanilla commands have several names that do not count as aliases of each other, such as `tp` and `teleport`. To block such a command, put every name on the list.
- If the list is malformed, the startup log has a warning and the default list is used. `[]` means that no command is blocked.
- `/ulticloud login` and `/ulticloud logout` can never be run from the panel.

::: warning The blocklist cannot stop every way around it
Commands of other plugins, functions in data packs and commands that run later can all get around it. The real limit is to leave `commands` off.
:::

A command from the panel has the permissions of the console, but some commands accept only the real console and refuse it. The result contains only text that the command sends at once. Replies within the next ten minutes appear in the server console. The console also records every command run from the panel.

## Limiting Files {#files}

The panel sees only the directories in `ultipanel.files.editable-roots`, by default `plugins` and `logs`.

Whatever the settings, the panel cannot:

- Change or delete the `config.yml` of UltiTools or its backups. Edit that file on the server.
- Read the UltiCloud credential or internal files of the framework.
- Upload or create `.jar` files.
- Delete directories.

The credential is stored in `.ultikits/credentials.json` in the server root. Do not give it to anyone, and do not copy it to another server.

## Logs Sent to the Panel {#logs}

With `logs` on, every console line is sent to the panel as it is, including the commands that players type, for example `<player> issued server command: /login <password>`.

Arguments become `***` only for commands that a plugin or module registered as sensitive. If your login plugin did not register its commands, passwords appear in the panel. Set `logs` to `false` if you do not want this.

| Setting | What it does |
|---|---|
| `ultipanel.logging.levels` | Levels to send, by default `info`, `warning` and `error` |
| `ultipanel.logging.excluded-loggers` | Sources whose logs are not sent. Also used for error reports |

`/ul reload` applies both. Some lines can be missing after a network problem, so the log on the server is the one to rely on.

Once linked, the server also keeps recent performance readings, logs and joins in `.ultikits/history`, even without a connection to the panel. Turning a switch off stops the matching records. For how long they are kept, see the [7.9.0 release notes](../release-notes/7.9.0).

As of v7.19.0, these records stay if UltiCloud rejects the credential, for example after `Revoke and re-pair` in the panel. The server only stops recording, and goes on with them when it is linked to the same server again, also after a restart.

- `/ulticloud logout` deletes the records, and a link to another server removes the old ones.
- If you revoked the credential and do not want to link the server again, run `/ulticloud logout`. It answers that the server is not linked, and deletes the records all the same. Until then, entries older than seven days can stay.

## Hiding Passwords in the Server Log <Badge type="info" text="7.10+" /> {#redaction}

Registered sensitive commands also appear as `***` in the server's own console and in `latest.log`. If you need the original text there, set this and run `/ul reload`:

```yaml
logging:
  redact-sensitive-commands: false
```

This setting does not affect text sent to the panel, which stays hidden.

Error messages of the server and lines written by other plugins can still contain the original text.

## Action Log {#action-log}

What the panel did is recorded in `plugins/UltiTools/security/action.log.0`, including refused requests. This log cannot be turned off.

By default there are 5 files of 1 MiB each. To keep more, raise `max-size-bytes` or `max-files` under `ultipanel.logging.action-log` and run `/ul reload`.

- Downloads and requests that only view something are not recorded.
- Teleporting a player for longer than 25 seconds is first recorded as `UNKNOWN`. The result is recorded when it finishes.

## Error Reports {#error-reports}

Severe errors in the server log are reported to the panel. Turning `logs` off does not change this. It has its own switch:

```yaml
ultipanel:
  logging:
    error-reporting:
      enabled: false
```

Other settings:

| Setting | Default | What it does |
|---|---|---|
| `dedup-window-seconds` | `300` | The same error is reported once within this time |
| `max-errors-per-batch` | `10` | Most reports sent at once |
| `sample-after-count` | `10` | After this many times, only some reports of the same error are sent |
| `sample-rate` | `0.1` | The share that is sent, from `0` to `1` |

Write these values without quotes. With an invalid value, the previous one stays in use. Nothing is collected while the server is not linked, and `/ulticloud logout` discards reports that were not sent yet.

## When a Request Is Refused {#refusals}

Error codes shown in the panel:

| Error code | Reason |
|---|---|
| `disabled_by_config`, `capability_not_accepted`, `power_disabled` | The switch is off. The message names it. After the change, run `/ul reload`, and the connection is made again by itself |
| `command_blocked` | The command is on the blocklist |
| `path_not_allowed` | The file is outside the allowed directories, or is protected |
| `already_exists` | The target file already exists. Nothing was changed |
| `rate_limited` | Too many requests at once. Try again later |
