# Server Scheduled Tasks

As of v7.12.0, UltiTools can run tasks for the server owner at a time of day or at an interval: run commands, announce a line to the players, and restart the server. You create the tasks in the UltiCloud panel. After that, the server runs them by itself, also without a panel connection.

These tasks belong to the server. They have nothing to do with `@Scheduled` or the `Scheduler` that modules and plugins use, and there is no API for them. For work in your own code, see [Scheduled Tasks](./scheduled-tasks).

## Creating tasks in the panel {#create}

Creating, changing, deleting and starting tasks from the panel needs a switch that is off by default. The panel also has to support the feature.

1. In `plugins/UltiTools/config.yml` on the server, set `schedule` to `true` under `ultipanel.capabilities`.
2. If a task runs commands, also set `commands` to `true`. If a task restarts the server, also set `power-actions` to `true`. Both switches also allow the panel to do these things directly, see [Capabilities](./panel-integration#capabilities).
3. Run `/ul reload`.

```yaml
ultipanel:
  capabilities:
    schedule: true
    commands: true
    power-actions: true
```

The first start on v7.12.0 or later adds `schedule: false` with its comments to an existing `config.yml` and leaves the rest of the file as it is. If the framework cannot add the line without changing other parts of the file, for example because values are aligned by hand, it leaves the file alone and logs a warning. The switch then counts as off, and you add the line yourself.

With `schedule` off, the panel can still show the list if `monitoring` is on. Tasks that already exist keep running. To stop them, [disable them](#disable).

## Contents of a task {#contents}

| Part | Limits |
|---|---|
| Name | One line of at most 64 characters |
| Time | Either days of the week with one time of day, or an interval of 5 minutes to 7 days |
| Only when empty | Optional: the task runs only if no player is online when it starts |
| Actions | 1 to 10, performed in order |

A server has at most 50 tasks. There are three kinds of action:

- **Command:** one command of at most 1,000 characters. It runs with the same kind of sender as a [command from the panel](./panel-integration#remote-command-results) and obeys the same [blocklist](./panel-integration#remote-command-blocklist).
- **Announcement:** one line of at most 1,000 characters for all players and the console. It is shown as plain text, and `&` codes and MiniMessage tags appear as you typed them.
- **Restart:** a restart after a countdown of 0 to 30 minutes. It has to be the last action.

The commands and announcements of one task together have at most 4,096 characters.

::: warning No passwords in scheduled commands
Everyone who may read the list in the panel sees the commands exactly as they were entered, including arguments that are hidden elsewhere.
:::

For a task that restarts an empty server every day at 05:00, choose all seven days, the time 05:00, the condition that no player is online, and one restart action.

## Times {#times}

Times are in the time zone of the server. An interval is counted from the moment the task was enabled or its time was last changed. A server restart does not start it again.

- A time that passes while the server is stopped is not made up. The same applies if the server cannot start the task within 60 seconds.
- If daylight saving skips the time, the task runs at the first moment after the gap. If the time occurs twice, the task runs once.
- If the clock is set back by up to one day, a run is not repeated. After a larger step, the schedule starts again from the new time.
- If the previous run of the task has not finished, for example because its countdown is still running, the new run is skipped.
- Tasks also run while Paper has paused an empty server (`pause-when-empty-seconds`). The world and the framework scheduler stand still then. If a command needs later ticks to take effect, that happens only after a player joins, even though the task already counts as successful.

## Checks before each run {#checks}

Before the first action, the framework checks the following. If one check fails, no action of the task is performed.

- `commands` is on, if the task runs commands.
- None of its commands is on the blocklist, under any of the command's names.
- `power-actions` is on, if the task restarts the server.
- The script named by `settings.restart-script` in `spigot.yml` exists, if the task restarts the server.
- No player is online, if the task runs only when the server is empty.

For the script, the framework only checks that the file exists, not that it can start the server. Before you schedule a restart, run `/restart` once and confirm that the server comes back.

A switch counts as it is after the last `/ul reload`. A change of the blocklist needs a server restart. The blocklist entries `stop` and `restart` do not affect the restart action, which has its own switch.

The switches and the blocklist are also checked when an enabled task is saved. A disabled task is saved without these checks, so they never prevent turning a task off.

If a command is refused or fails while the task runs, the remaining actions are not performed. A command that only prints an error message can still count as successful, because the framework does not interpret or keep the output.

## Restarts {#restarts}

Players and the console see how much time is left when the countdown starts, then at 10, 5, 3, 2 and 1 minutes and at 30 and 10 seconds. A countdown of 0 minutes restarts at once without a warning. Players who join during the countdown do not stop it, even if the task runs only on an empty server.

The framework saves the result of the task before it restarts the server. If the result cannot be saved, the server does not restart, and the log says why.

Right before the restart, the framework checks `power-actions` and the script again. If the switch is off or the script is missing by then, the server does not restart, and the result is `failed`.

If the restart does not happen after it was announced, the players are told that it was cancelled. If the server process dies during a countdown, that run leaves no result and is not made up.

## Commands and results {#commands}

These commands need operator status. They also work in the console, without a panel connection.

| Command | Effect |
|---|---|
| `/ul schedule list` | Lists each task with its next run and last result |
| `/ul schedule disable all` | Disables every task and cancels every countdown to a restart |

The last result is `succeeded`, `skipped` or `failed`. The list gives the reason for the last two:

| Text in the list | Meaning |
|---|---|
| `players were online` | The task runs only when the server is empty |
| `panel commands are turned off in config.yml` | `commands` is off |
| `panel power actions are turned off in config.yml` | `power-actions` is off |
| `the restart script was not found` | Check `settings.restart-script` in `spigot.yml` |
| `a command is on the blocklist` | See `ultipanel.commands.blocklist` |
| `the previous run had not finished` | The task was still running at its next time |
| `cancelled during the countdown` | The task was disabled, deleted or lost its restart action, or the server stopped |
| `an error` | See the details below the entry and the server log |

A missed run is not a result. The log has one line for it.

### Disabling tasks {#disable}

`/ul schedule disable all` takes effect at once, even if the disk cannot be written. The reply comes after the write, so it can be late on a slow disk. If the change could not be saved, the reply says that the tasks are enabled again after the next restart.

Disabling or deleting a single task in the panel cancels its countdown too. There is one exception: if somebody started a disabled task by hand, saving it as disabled again does not cancel that restart. `/ul schedule disable all` does.

### Starting a task by hand {#run-now}

The panel can start a task at once, even a disabled one. The same checks apply. If one of them fails, the panel shows the reason and the last result stays as it was.

## Two people at once {#revisions}

Each change names the version of the list it was made from. If somebody else changed the tasks in the meantime, nothing is saved, and the panel is told `schedule_changed`. Reload the list and make the change again. The same rule keeps a request that is repeated after a lost connection from creating a second task.

There is a known limitation. If `/ul schedule disable all` could not be saved and the server restarts, the list has its earlier version number again. A panel page that was open since before that restart may then, after one more change, save over that change without a warning. Reload such a page after the restart.

## The task file {#file}

The tasks are kept in `.ultikits/schedule.json` in the server root. The file belongs to the framework, and the panel's file manager cannot open it. Do not edit it. When the server stops, the framework waits up to 3 seconds for changes to the tasks to be saved.

If the file cannot be read at startup, no task runs and none can be changed. One warning in the log names the file, and the framework leaves it unchanged. `/ul schedule list` and the panel report the problem as well.

1. Stop the server.
2. Restore the file from a backup or repair it. If you cannot, move it away. The server then starts with an empty list, and you create the tasks again.
3. Start the server and check `/ul schedule list`.

## Action log {#log}

The [remote action log](./panel-integration#live-log-stream) records each change made in the panel with the name and ID of the task. It does not contain the text of commands and announcements.

A run is recorded as `schedule.run` with the actor `schedule`, or `panel` if it was started by hand. Each command has its own entry with the actor `schedule:<task name>`. Arguments of [sensitive commands](./panel-integration#sensitive-commands) are hidden there, as for commands from the panel.

Skipped runs are recorded too. These entries share the log's space with all other panel actions, 5 MiB by default, so frequent tasks push out older entries sooner. To keep more, raise `ultipanel.logging.action-log.max-size-bytes` or `max-files`.

## Notes for developers {#developers}

Module authors and external plugin developers do not need to change anything. A scheduled command can reach your command at any time, possibly with nobody online. Its sender has the console's permissions but is neither a `Player` nor the actual console sender. While Paper has paused an empty server, work that your command puts off to a later tick with `scheduler.global()` waits until a player joins.
