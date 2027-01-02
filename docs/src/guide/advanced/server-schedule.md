# Server Scheduled Tasks <Badge type="info" text="7.12+" />

This page is for server owners. It shows how to let the server restart, run commands or send announcements at set times. You create the tasks in the UltiCloud panel. The server runs them by itself, even without a connection to the panel.

To run something at set times in your own code, see [Scheduled Methods](./scheduled-tasks).

## Creating a Task {#create}

1. Turn the switches on in `plugins/UltiTools/config.yml`:

   ```yaml
   ultipanel:
     capabilities:
       schedule: true
       commands: true       # if a task runs commands
       power-actions: true  # if a task restarts the server
   ```

   The last two switches also let the panel run commands and restart the server directly, see [Panel Permissions](../server/panel-access#switches).
2. Run `/ul reload`.
3. Create the task in the panel.

Turning `schedule` off only stops changes from the panel. Existing tasks keep running. To stop them, [disable them](#disable).

## Contents of a Task {#contents}

| Part | Limits |
|---|---|
| Name | One line, at most 64 characters |
| Time | Days of the week with one time of day, or an interval of 5 minutes to 7 days |
| Only when empty | Optional. The task is skipped if a player is online when it starts |
| Actions | 1 to 10, performed in order |

A server has at most 50 tasks. There are three kinds of action:

- **Command:** one command, at most 1,000 characters. The [command blocklist](../server/panel-access#blocklist) applies to it.
- **Announcement:** one line, at most 1,000 characters, sent to all players and the console. Colour codes do not work and appear as typed.
- **Restart:** a restart after a countdown of 0 to 30 minutes. It has to be the last action.

All commands and announcements of one task together have at most 4,096 characters.

::: warning No passwords in commands
Everyone who can see the task list in the panel sees the commands as typed, including arguments that are hidden elsewhere.
:::

Example for a restart every day at 05:00 when nobody is online: choose all seven days, the time 05:00 and "only when empty", and add one restart action.

## Times {#times}

Times use the time zone of the server. An interval starts when the task is enabled or its time was last changed. A server restart does not start it again.

- Times missed while the server was down are not made up. A delay of more than 60 seconds counts as missed.
- If daylight saving skips the time, the task runs as soon as the skipped period ends. If the time occurs twice, the task runs once.
- If the clock is set back by up to one day, a run is not repeated.
- If the previous run has not finished, the new one is skipped.
- Tasks also run while the server is paused because nobody is online. Some commands then take effect only after a player joins, even if the task shows success.

## Checks Before a Run {#checks}

If one of these fails, the whole task does not run:

- With commands: `commands` is on, and no command is on the blocklist.
- With a restart: `power-actions` is on, and the script named by `settings.restart-script` in `spigot.yml` exists. On Paper 26.4, the setting is `watchdog.restart-script` in `config/paper-global.yml`.
- With "only when empty": no player is online.

The framework checks only that the script exists, not that it starts the server. Before you schedule a restart, run `/restart` yourself once and make sure the server comes back.

If a command fails or is refused, the actions after it are not performed. A command that only replies with an error message can still count as success.

## Restarts {#restarts}

Players see a reminder when the countdown starts, and at 10, 5, 3, 2 and 1 minutes and 30 and 10 seconds. A countdown of 0 restarts at once without a reminder. Players who join during the countdown do not stop it.

When the time is up, the switch and the script are checked again. If that check fails, or the result of the task cannot be saved, the server does not restart and players are told that the restart was cancelled.

## Viewing Tasks and Results {#commands}

As of v7.18.0, run `/ul schedule` in the game to open the list of tasks. It shows the next run and the last result of each task. Click a task for the details. `Disable all` [stops all tasks](#disable).

![The Scheduled tasks page with five of seven tasks. Each row shows the next run or Disabled, and the last run. The Disable all button is at the bottom right](./server-schedule/tasks.webp)

Tasks are created, changed and enabled only in the web panel. The page works without a connection to the panel, and with or without the [dialog resource pack](../server/ui-and-items#panel).

These commands do the same as text. They also work in the console:

| Command | What it does |
|---|---|
| `/ul schedule list` | Lists the next run and the last result of each task |
| `/ul schedule disable all` | Disables all tasks and cancels all restart countdowns, without asking |

Only operators can open the page, and only operators and the console can run the commands. There is no new permission.

If the last result is `skipped` or `failed`, a reason follows:

| Reason | What to do |
|---|---|
| `players were online` | The task runs only when the server is empty |
| `panel commands are turned off in config.yml` | Turn on `commands` |
| `panel power actions are turned off in config.yml` | Turn on `power-actions` |
| `the restart script was not found` | Check `settings.restart-script` in `spigot.yml` |
| `a command is on the blocklist` | Check `ultipanel.commands.blocklist` |
| `the previous run had not finished` | The task was still running at its next time |
| `cancelled during the countdown` | The task was disabled, deleted or changed, or the server stopped |
| `an error` | See the details below this entry and the server log |

### Disabling Tasks {#disable}

`Disable all` on the page <Badge type="info" text="7.18+" /> asks first. None of the tasks runs until it is enabled again, and a countdown to a restart is cancelled. To undo this, enable the tasks one by one in the web panel. If someone changed a task in the meantime, nothing is disabled and the page shows the new list.

`/ul schedule disable all` works at once. If the page or the reply says that the change was not saved, the tasks are enabled again after the next restart. Solve the problem with the disk first.

Disabling or deleting one task in the panel also cancels its countdown. The exception is a task that was already disabled and was started by hand. Disabling it once more does not cancel the restart, but the command above does. While no task is enabled, the page has no `Disable all` button, so use the command then.

### Starting by Hand {#run-now}

The panel can start a task at once, even a disabled one. The same checks apply. If one fails, the panel shows the reason.

## Several People at Once {#revisions}

If somebody else changed the tasks after you opened the page, your change is not saved. Reload the list and try again.

If `/ul schedule disable all` could not be saved and the server restarted afterwards, a panel page opened before the restart can overwrite changes of others without a notice. Reload such pages after the restart.

## Damaged Task File {#file}

Tasks are stored in `.ultikits/schedule.json` in the server root. Do not edit this file. If it cannot be read at startup, no task runs, and the log has a warning.

1. Stop the server.
2. Restore the file from a backup. Without a backup, move it away and create the tasks again later.
3. Start the server and check with `/ul schedule` in the game <Badge type="info" text="7.18+" /> or `/ul schedule list` in the console.

## Action Log {#log}

Every change and every run of a task is recorded in the [action log](../server/panel-access#action-log). Frequent tasks push older entries out sooner. Make the log larger if you need to.

## For Developers {#developers}

A scheduled task can run your command when no player is online. The sender has console permissions, but is neither a `Player` nor the console, see [Permissions and Senders](../essentials/cmd-executor#permissions).
