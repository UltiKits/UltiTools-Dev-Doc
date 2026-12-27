# Panel Integration

This page describes the framework side of UltiPanel integration from v7.0.0 onward; see the [7.0.0 release notes](/guide/release-notes/7.0.0) for an overview of that release. For server linking and connection status, see [Cloud Login](/guide/advanced/cloud-login).

With the [current device-code login](./cloud-login.md), the English console message for `/ulticloud login` is `Requesting a device code from UltiCloud...`. When the code arrives, the console prints the verification address and code, followed by ` Or open this link directly: <uri>` and `The code expires in <minutes> minutes. Waiting for confirmation...`. As of v7.7.3, the Chinese catalogue translates these prompts and preserves the address, code and direct link.

## UltiCloud protocol 2.1.0 history {#ulticloud-protocol-2-1-0}

UltiTools 6.3.1 introduced the device-code login and protocol 2.1.0. See the [archived 6.5.0 panel guide](/v6.5.0/guide/advanced/panel-integration.html#ulticloud-protocol-2-1-0) for the original protocol changes, including [sensitive commands](/v6.5.0/guide/advanced/panel-integration.html#sensitive-commands) and [responder registration](/v6.5.0/guide/advanced/panel-integration.html#owning-a-request-response-type-panelresponderregistry). The sections below describe what the framework handles, not which controls a particular panel deployment exposes.

## Capabilities {#capabilities}

The framework reads these switches under `ultipanel.capabilities` in `plugins/UltiTools/config.yml`:

| Key | Default | Framework behavior when enabled |
|---|---|---|
| `monitoring` | `true` | Sends server metrics and player, plugin and world snapshots. As of v7.9.0, also records minute readings and hourly totals in the local history. As of v7.11.0, also adds [performance readings](#performance-readings) and lets the panel read [all players](#player-directory), [bans](#player-bans) and [world settings](#world-settings). As of v7.12.0, also covers [server and plugin information](#server-and-plugin-information), the [chunk scan](#chunk-scan) and reading the list of [scheduled tasks](./server-schedule). |
| `logs` | `true` | Sends console log lines. As of v7.9.0, also records them and commands sent from the panel in the local history. |
| `player-events` | `true` | Sends player join, leave and command events. As of v7.9.0, also records joins and leaves in the local history. |
| `file-read` | `true` | Allows file reading and listing, and reading module configuration. As of v7.12.0, also allows [downloading files](#file-transfer) of up to 10 MiB. |
| `file-write` | `false` | Allows file and module configuration writes and, as of v7.11.0, [creating, moving and copying files](#file-changes) and, as of v7.12.0, [uploading new files](#file-transfer) of up to 10 MiB, except for [UltiTools' own `config.yml`](#remote-file-api-boundary). |
| `file-delete` | `false` | Allows remote file deletion, except of [UltiTools' own `config.yml`](#remote-file-api-boundary). |
| `commands` | `false` | Allows remote commands and, as of v7.11.0, [command completion](#command-completion), subject to the command blocklist. As of v7.12.0, [scheduled tasks](./server-schedule#checks) that run commands need it too. |
| `server-properties` | `false` | Allows reads and edits of permitted `server.properties` keys. |
| `power-actions` | `false` | Allows structured stop and restart requests, separate from remote commands. As of v7.12.0, [scheduled tasks](./server-schedule#checks) that restart the server need it too. |
| `player-actions` | `false` | Allows kick, game mode and teleport requests. |
| `player-bans` | `false` | As of v7.11.0, allows [banning players and lifting bans](#player-bans). |
| `world-settings` | `false` | As of v7.11.0, allows [changing world settings and saving a world](#world-settings). |
| `schedule` | `false` | As of v7.12.0, allows [creating, changing, deleting and starting scheduled tasks](./server-schedule#create). Tasks that already exist keep running while it is off. |

To change a switch, edit the file on the server and run `/ul reload`. The first start on v7.11.0 or later adds `player-bans: false` and `world-settings: false` with their comments to an existing `config.yml`. v7.12.0 adds `schedule: false` in the same way. The rest of the file stays as it is. If the framework cannot add a line without changing other parts of the file, for example because values are aligned by hand, it leaves the file alone and logs a warning. The switch then counts as off, and you add the line yourself.

Switches that already exist keep their values, so a server that has one of them on also allows its new operations after the upgrade. In v7.12.0 this includes downloads, because `file-read` is on by default.

`player-bans` and `world-settings` are independent of remote commands. While `commands` is on, the panel can run commands such as `/ban` and `/gamerule` even if these two switches are off, because the default [blocklist](#remote-command-blocklist) does not contain them. The blocklist in turn does not limit what these two switches allow.

As of v7.9.0, a linked server keeps a recent history in `.ultikits/history` on its own disk, whether or not the panel is connected. Turning off `monitoring`, `logs` or `player-events` also stops recording that data. The [7.9.0 release notes](../release-notes/7.9.0#uploads-to-ulticloud-only-while-someone-is-watching) list what is kept and for how long.

The framework checks applicable capabilities when admitting requests. If a capability was not accepted for the session or its switch is off, the framework returns a correlated `error` with code `capability_not_accepted` and the capability name in `details.capability`. Error reporting uses the separate `ultipanel.logging.error-reporting.enabled` switch (default `true`). `/ul reload` reloads the configuration; an established session reconnects if the set of capabilities it offered has changed. This includes changes to the advertised module capabilities. Reload does not re-read the command blocklist or apply pending module changes.

In the few seconds in which the server stops, read-only requests that need the server thread get no answer or fail. The [compatibility notes](https://github.com/UltiKits/UltiTools-Reborn/blob/v7.12.0/COMPATIBILITY.md#shutdown-window) list them.

### Requests while an empty server is paused {#paused-server}

As of v7.12.1, panel requests that need the server thread are carried out and answered while Paper has paused an empty server (`pause-when-empty-seconds` in `server.properties`). This covers commands and their suggestions, the player directory, player actions, bans, world settings and saves, module configuration, requested snapshots, and stop and restart. In earlier versions these requests wait until the server runs again, for example until a player joins.

Modules and external plugins need no change. Their commands, configuration changes and [`PanelMessageEvent`](#observing-every-message-panelmessageevent) handlers that the panel triggers now also run during the pause. Work that they give to `scheduler.global()` still waits until the server runs again, as it does for a command typed at the console.

### Capabilities added in v7.11.0 {#capabilities-7-11}

The capabilities in this table are always declared, so their presence does not mean that the switch is on. While the switch is off, a request is answered `disabled_by_config`, and `details.setting` contains the full key. The panel has to support a capability as well. Until it does, it sends none of these requests.

| Capability | Requests | Switch |
|---|---|---|
| `players:directory` | `players.search`, `players.get` | `monitoring` |
| `players:bans` | `bans.list` | `monitoring` |
| `players:bans` | `bans.add`, `bans.remove` | `player-bans` |
| `worlds:settings` | `world.settings.get` | `monitoring` |
| `worlds:settings` | `world.settings.update`, `world.save` | `world-settings` |
| `telemetry:performance` | None; adds `performance` to `status` and to the stored minutes | `monitoring` |
| `commands:complete` | `command.complete` | `commands` |
| `files:manage` | `files.create`, `files.move`, `files.copy` | `file-write` |

The two new switches also add the constants `PLAYER_BANS` and `WORLD_SETTINGS` to the public enum `Capability`. In a module or external plugin compiled against an earlier version, a `switch` expression over `Capability` without a `default` throws `MatchException` when it meets one of them. Add a `default` branch and recompile. Other code needs no change.

### Capabilities added in v7.12.0 {#capabilities-7-12}

These capabilities are always declared as well. While a switch is off, a request that needs it is answered `disabled_by_config`, with the full key in `details.setting`.

| Capability | Requests | Switch |
|---|---|---|
| `schedule` | `schedule.list` | `monitoring` |
| `schedule` | `schedule.save`, `schedule.delete`, `schedule.run` | `schedule` |
| `files:transfer` | `files.download.open`, `files.download.chunk` | `file-read` |
| `files:transfer` | `files.upload.open`, `files.upload.chunk`, `files.upload.commit` | `file-write` |
| `files:transfer` | `files.transfer.abort` | None; also accepted with both switches off |
| `server:info` | `server.info` | `monitoring` |
| `telemetry:plugin-details` | None; adds `details` and `notLoaded` to `plugins.snapshot` | `monitoring` |
| `server:scan` | `server.scan` | `monitoring` |
| `commands:formatted` | None; adds `formatted` to `command.result` | `commands` |

The new switch adds the constant `SCHEDULE` to the enum `Capability`. The advice above about `switch` expressions without a `default` applies to it as well.

As of v7.8.0, periodic panel sampling stops while the connection is down or `monitoring` is off. When monitoring is enabled, each new connection takes a fresh sample on the server thread before sending the initial status and snapshots.

## Remote command blocklist {#remote-command-blocklist}

Keep `ultipanel.capabilities.commands: false` for untrusted operators. When commands are enabled, `ultipanel.commands.blocklist` is read at startup. Stop, edit `plugins/UltiTools/config.yml`, then start the server to change it; `/ul reload` is not enough.

The default list is `op`, `deop`, `stop`, `restart`, `reload`, `ban-ip`, `pardon-ip`, `whitelist`, `save-off`, `save-all`, `execute`, `return`, `function`. A missing key uses the default. A malformed list is rejected as a whole. An existing valid list is not extended, and `[]` disables the configurable list. The framework still refuses panel-issued `/ulticloud login`, `/ulticloud login <code>` and `/ulticloud logout` independently of that list.

### Aliases and nested commands {#aliases-and-failures-as-of-v6-5-0}

The framework checks the command name without its namespace and ignores case. Before dispatch it also checks the resolved command's registered spellings: listing one alias can block the other spellings of that command. A directly blocked request returns `command_blocked`, with the matched name in `details.matched`.

Synchronous nested calls entering the framework's command executor are checked again. A nested refusal is ordinary command feedback, not a new `command_blocked` result. If a wrapper changes the sender, that feedback need not appear in the outer command result. The blocklist is not a sandbox for arbitrary wrappers, datapack functions or commands dispatched in a later tick.

### Remote command results {#remote-command-results}

The framework dispatches panel commands on the server thread, as of v7.12.1 also [while an empty server is paused](#paused-server). Paper's capturing sender has console permissions but is not the actual console sender. Commands that require the actual console can refuse it; the framework does not retry as the console.

`command.result` contains the immediate feedback captured during dispatch in `data.output` on success. When dispatch is refused, captured feedback is returned in the `command_failed` error's `message` instead. Immediate feedback is not also echoed to the console. Later feedback from the capturing sender goes to the console for up to ten minutes after the result, not into that result. The framework logs a separate audit echo. The message body after the logger prefix is `[Remote command] > <command>` in English and `[远程命令] > <command>` in Chinese. With `language: auto`, framework command feedback uses `fallback-language` for panel senders.

As of v7.0.0, synchronous framework command bodies run on the global tick thread. `@RunAsync` and `@AsyncCommand` bodies use the framework's `async()` context; their later replies are not part of dispatch's immediate result. The panel command handler trims the input before dispatch. If you dispatch commands yourself, trim the input as well: a literal with a trailing space can fail in the new parser before recovery runs.

#### Colours, hover text and click actions {#command-output-formatted}

As of v7.12.0, the result of a panel command keeps the colours, text decorations, hover text and click actions of what the command printed, in addition to the plain lines. Earlier versions send the plain lines only. Modules and external plugins need no change: whatever a command sends to its sender is carried over, as a component or as a string with `§` codes.

- The plain lines come first. If both versions together exceed the output limit of the connection (65,536 bytes), or one line has more than 200 pieces of different style, the result has no colours at all.
- Click actions that open an `http://` or `https://` address, run or suggest a command, or copy text are kept. Other actions are dropped, and so are values over 1,000 characters and addresses in which `http` or `https` is not in lower case. The text itself always stays.
- Hover text is sent as plain text of at most 1,000 characters. For an item it is the ID and count, for an entity the name, type and UUID.
- Obfuscated text, fonts and shadow colours are not carried over.

If UltiCloud does not accept `commands:formatted`, the panel gets the plain lines as before. The console line about capabilities that were not accepted does not name it.

### Command completion {#command-completion}

As of v7.11.0, the panel console can complete a command as the server console does with Tab. The `commands` switch covers this.

A command on the blocklist gets no suggestions and is not suggested, in any spelling that the list also refuses to run. The command after `execute ... run` or `return run` is checked too. As when a command is run, a Brigadier redirect such as `tp` for `teleport` has to be listed itself. Suggestions that another plugin supplies through an event for the command after `run` are not checked.

Completers of modules and external plugins, and their `AsyncTabCompleteEvent` and `TabCompleteEvent` listeners, need no change. They are asked with the same sender that runs panel commands. It has the console's permissions and is not a `Player`.

- An answer holds at most 100 suggestions of at most 256 characters each.
- If a completer or listener takes longer than 2.5 seconds, the panel gets no suggestions. A completer runs on the server thread and cannot be interrupted.
- When a listener handles or cancels `AsyncTabCompleteEvent`, the panel shows only what the event holds, or nothing. Paper's own console then still adds Brigadier's suggestions, unless that is switched off in Paper's configuration.

The typed text can hold a password. The framework never writes it to the log, the remote action log, the command history or an error report. When a completer or listener fails or an answer takes too long, the framework logs at most one line a minute, with the command or plugin and the exception type. A failing `@CmdParam(suggest = ...)` method is logged each time, with the method name and the exception type only. A plugin that logs the text itself still does so.

## Players and bans {#players-and-bans}

### All players {#player-directory}

As of v7.11.0, the panel can list everyone who ever played on the server, search them by name and open one player's details: first and last visit, play time, deaths, kills, visits, whether they are an operator, and the ban in force. Earlier versions report only the players online. The `monitoring` switch covers this and is on by default. IP addresses and locations are never sent.

The first request reads each file in `players/data` of the main world once, on a background thread. Until that is done, the panel is told that the list is incomplete. After that, joins and quits keep it current.

The list has these limits:

- Players are told apart by UUID. On an offline-mode server a new name is a new UUID, so that person is listed twice.
- Player files that are added or deleted by hand while the server runs show up after a restart, or once that player joins.
- The list keeps its order while the panel pages through it. Someone who joins meanwhile appears when it is reloaded.
- The number of visits is what the server counted as finished (`LEAVE_GAME`), plus the current one. A crash loses one.
- Deaths, play time and the other counters of someone who has not joined since Minecraft 1.12 are unknown until they do.

### Player bans {#player-bans}

As of v7.11.0, the panel can read the server's own player ban list, ban online and offline players, and lift bans. Reading needs `monitoring`. Banning and lifting need `player-bans`, which is off by default.

A panel ban is an ordinary server ban with the source `UltiPanel`. It stays in force without UltiCloud, and `/pardon` lifts it. The panel can also lift bans made in game. Bans that modules and external plugins make through Bukkit's ban list appear with the source they were given. IP bans, the whitelist and ban lists that other plugins keep themselves are neither read nor changed. If a plugin cancels the kick, the player stays online until they disconnect. The ban is in force, and the panel is told `kicked: false`.

Each ban or lift, made or refused, is recorded in the remote action log.

Paper 26.3 does not let a player join whose name is longer than 16 characters, has a space or has other characters outside printable ASCII, such as Chinese characters. This also applies on offline-mode servers. Older records (`usercache.json`, player files and `banned-players.json`) can still hold such names, and Paper builds no profile for them. A ban then uses the name the server still remembers in `usercache.json`, or the UUID alone if it remembers none. The panel lists every such ban and can lift it, but shows no name unless the UUID is the offline-mode one of the name.

#### A ban that could not be saved {#ban-not-saved}

Paper changes its ban list in memory before it writes `banned-players.json`, so a ban or lift takes effect even if the write fails, as with `/ban`. The framework reads the file back after each panel change. If the change is not there, the panel shows a failure whose message says that the change is in force but not saved. Trying again answers `already_banned` or `not_banned`. The remote action log records the change as made.

A restart undoes such a change. A full disk can also leave the file cut short, and a restart then loses every ban in it. Before you restart, free disk space or make the file writable, then ban or lift any one player. That write saves the whole list, earlier changes included.

## World settings {#world-settings}

As of v7.11.0, the panel can read and change a world's game rules, difficulty, PvP, time and weather, and save one world. Reading needs `monitoring`. Changing and saving need `world-settings`, which is off by default.

- The panel lists the true/false and whole-number rules that the server has registered, with their defaults. It shows the range of a whole-number rule if the server limits it.
- A world without a clock, such as the Nether, has no time setting. A world in which the server runs no weather has no weather setting. In a hardcore world the only accepted difficulty is `hard`.
- Each change of a request is applied on its own. A refused change does not stop the others and keeps its old value, unless another plugin replaced the value with its own.
- While `time.affects-all-worlds` is on in Paper's `config/paper-global.yml`, changing the time of one world also changes it in every world that uses the same clock.
- Changes, saves and refused attempts are recorded in the remote action log with the world and the names of the settings, without the values. Rule ids that the server does not know are only counted. Reads are not recorded.

A plugin that cancels or replaces a change of a game rule, the time or the weather is respected. The panel then shows the change as refused by another plugin (`managed_by_plugin`). This covers listeners of modules and of external plugins, and neither needs a change. The events are the server's own, such as `WorldGameRuleChangeEvent`, `TimeSkipEvent`, `WeatherChangeEvent` and `ThunderChangeEvent`. They are called on the server thread.

### Saving a world {#world-save}

A save is answered `ok` when the server has finished the save call. A write error, for example on a full disk, appears only in the console. While automatic saving is on, the server logs the following warning the first time. It is expected and does not affect the save: `A manual (plugin-induced) save has been detected while server is configured to auto-save`.

The save occupies the server thread. How long it takes depends on how much of the world is loaded and changed. After 25 seconds the panel is told that the save did not finish in time, but the save continues. If it takes longer than `timeout-time` in `spigot.yml` (60 seconds by default), the server's watchdog treats the server as hung and shuts it down.

## Performance readings {#performance-readings}

As of v7.11.0, a linked server also reports how busy it is before the TPS drops: the average and the longest tick time of the last minute, and how many entities and loaded chunks all worlds have together. Earlier versions report 20 TPS both for 10 ms and for 48 ms a tick. The values are part of the live status and of the minute readings behind the panel's 7-day curves. The `monitoring` switch decides whether they are recorded and sent.

- If the panel does not support these values, they are not sent. The console line about capabilities that the cloud did not accept then names `telemetry:performance`.
- A value the server cannot give is `null`, not 0. Tick times are `null` until the first tick is measured and once the server has been paused for a minute. A tick counts when it ends, so a freeze shows only after it is over.
- Minutes stored before the upgrade have no such values. After a downgrade to 7.10.x, the stored minutes are still read in full and the new values are ignored.

## Server and plugin information {#server-and-plugin-information}

As of v7.12.0, the panel can show what a linked server runs on, what its plugins depend on, and which files in the plugin folder did not load. Earlier versions report only the name, version, description and state of each plugin. The `monitoring` switch covers this.

**Server.** The answer contains the Java version, vendor and garbage collectors, the operating system, the number of processors, and the server software with its Minecraft version, build and channel. It also names the Paper build that this UltiTools version was compiled and tested against. The start parameters of the server can contain passwords, so the framework neither reads nor sends them.

**Loaded plugins.** For each plugin the panel gets the authors, the website, the required and optional dependencies, and the required ones that are not loaded. They come from the plugin's own `plugin.yml` or `paper-plugin.yml`. Only a website that starts with `http://` or `https://` is sent.

**Files that did not load.** The panel gets the name of each JAR directly in the server's `plugins/` folder that no loaded plugin came from, never its path. The reason is one of the following:

| Reason | Meaning |
|---|---|
| `missing_dependency` | A required plugin is not loaded. The answer names it. |
| `invalid_descriptor` | The descriptor is missing, is not valid YAML or lacks a required entry. |
| `api_version` | The server does not accept the `api-version` of the plugin. |
| `unknown` | The reason cannot be told. This is always the case for a file that was added or changed after the server started. |

UltiTools modules in `plugins/UltiTools/plugins/` are not Paper plugins and appear in neither list. Modules and external plugins need no change. If UltiCloud does not accept `telemetry:plugin-details`, the plugin list is sent as before.

## Entities by chunk {#chunk-scan}

As of v7.12.0, the panel can ask which loaded chunks hold the most entities and block entities, and of which types. This shows where the load comes from when the [tick times](#performance-readings) are high. The `monitoring` switch covers this.

- Nothing runs until a request arrives. A scan uses about 2 ms of each tick and answers after 20 seconds at the latest. If it is not finished by then, the answer holds what was counted so far and has `complete: false`. Requests that arrive during a scan get its result.
- One tick of a scan is longer, because the server lists all loaded chunks of a world in a single call. With 10,000 loaded chunks this takes about 7 ms, at most some 15 ms, in the first scan after a server start, and about 1 to 2 ms in later ones.
- Only loaded chunks are counted. A scan never loads a chunk.
- The world keeps changing during a scan. An entity that moves to another chunk can be counted twice or not at all. A chunk that unloads before its turn counts as scanned and empty.
- The entities include online players, dropped items and other entities that are not animals or monsters.

Modules and external plugins need no change.

## Pending module changes {#pending-module-changes}

As of v7.0.0, `/upm install`, `/upm update` and `/upm uninstall` queue changes for the next start instead of modifying running modules. The framework handles requests to list pending changes and revoke eligible entries individually on a connected session. It advertises `upm:pending` without a separate configuration switch. Failed, unfinished or manual-attention entries cannot be revoked through this interface.

A revocation delayed behind another request on the same connection can still run after a timeout. Refresh the pending list before retrying. You can also inspect the list with `/upm pending` and revoke an eligible entry with `/upm revoke <module>` on the server. `/ul reload` does not apply the queue; see [Applying changes and recovery](/guide/advanced/upgrading-to-7#apply-and-recover).

As of v7.7.0, new failure reasons use the server's configured language and include only the filename when they refer to a JAR. The `failure` field is still a string or `null`. Existing reason text remains readable, and the startup log retains the details needed for manual recovery.

## Remote files and configuration {#remote-file-api-boundary}

`ultipanel.files.editable-roots` defaults to `plugins` and `logs`, relative to the server root. The file capabilities still apply, and widening the roots does not expose the framework's private state or remote action log. The saved cloud credential is in `<server root>/.ultikits/credentials.json`, outside every default editable root, and the remote file API also refuses that file by name. Directory listings are capped at 2,000 entries and marked as truncated when they exceed that limit. The remote file API does not delete directories. A request refused by path policy returns `path_not_allowed`; the `message` gives the reason. A successful directory listing omits children that the path policy refuses.

As of v7.10.1, the panel cannot write or delete UltiTools' own `config.yml`, whatever the editable roots and capabilities are. It can still read the file when `file-read` is on. The same applies to files beside it whose name starts with `config.yml.`, such as a backup. These requests return `path_not_allowed`. Edit the file on the server, then run `/ul reload` or restart; a changed `ultipanel.commands.blocklist` needs a restart. The configuration of other plugins and modules is not affected.

As of v7.11.0, reading, writing and deleting a file check the name the file has on disk as well as the name in the request. If the server may not list the directory of a file, it cannot determine that name and refuses the request with `path_not_allowed`. A path that the server's file system cannot represent gets the same answer and is recorded in the remote action log. Earlier versions answer `internal_error` and do not record it.

### Creating, moving and copying files {#file-changes}

As of v7.11.0, the panel can create an empty file or a directory, move or rename a file, and copy a file inside the editable roots. The `file-write` switch covers this. If it is already on, the panel can do this after the upgrade. To keep the panel from changing files, set it to `false` and run `/ul reload`.

- Nothing is overwritten. If the target name exists, the answer is `already_exists` and nothing changes. On a file system that ignores case, a rename that changes only the case is refused the same way.
- Source and target are both checked against the editable roots and the protected files, so `a.txt` cannot become `a.jar`.
- A directory cannot be moved or copied (`is_directory`), and a symbolic link cannot be moved. A copy of a link inside the roots is a copy of the file it leads to.
- A move needs only `file-write`. Setting `file-delete` to `false` does not keep the panel from moving a file to another place in the editable roots. Its content is kept.
- A move to another file system is refused. Copy the file, then delete the original.
- Nothing new can be put where the framework deletes files by their name (`path_not_allowed`). This covers names that end in `.jar.part` or in `.tmp-` and 16 hexadecimal digits, the directories `plugins/UltiTools/bootstrap` and `messages/reference`, and directories whose name ends in `.ultitools-journal`.
- UltiTools' own `config.yml`, and any file beside it whose name starts with `config.yml.`, cannot be created, moved or replaced this way. It can still be copied.

Each request that is decided is one entry in the remote action log. For a move or copy, its target is `<from> -> <to>`. Modules and external plugins need no change. They are not told about these changes and see them when they next read the file.

A copy keeps the permissions of its source. It is first written to a file named `.ultitools-copy-<number>.tmp` beside the target and gets its name when it is complete. The copy is given up after 25 seconds, when the server stops, when there is not enough free space, or when the source changes meanwhile, and nothing is left then. A source above the panel's file limit may grow, as a log does: the copy ends where the file ended when copying began. Until a copy has ended, other file requests of the panel wait, and so do requests for `server.properties` and for [pending module changes](#pending-module-changes) and, as of v7.12.0, requests to manage [scheduled tasks](./server-schedule). The tasks themselves run on time.

A crash or power failure can leave traces:

- A crash during a copy leaves its temporary file, which is never deleted by itself. Delete it once no copy is running.
- On a file system without hard links, a crash at the moment a file gets its new name can leave an empty file of that name. What another program writes into that file at that moment is lost.
- After a power failure, a file that was just copied can be incomplete, because a copy is not forced to the disk.

### Downloading and uploading files {#file-transfer}

As of v7.12.0, the panel can download a file of up to 10 MiB (10,485,760 bytes) inside the editable roots, and upload one there as a new file. Protected files are refused in both directions. UltiTools' own `config.yml` can be downloaded but not uploaded. Downloads need `file-read`, which is on by default. Uploads need `file-write`, which is off by default. To refuse a direction, set its switch to `false` and run `/ul reload`. This also turns off everything else the switch covers.

The panel can open only text files of up to 384 KiB, but a download takes any content, such as a database under `plugins/` or a compressed old log under `logs/`. It leaves no entry in the remote action log. With `file-read` off, the panel also cannot list directories, open files or show module configuration. It therefore cannot edit an existing file or a module setting either, even with `file-write` on.

- An upload never replaces a file. If the target name exists when the upload starts or when it ends, the answer is `already_exists` and nothing changes.
- The target of an upload follows the same rules as the target of a [copy](#file-changes). A `.jar` or another protected file, UltiTools' own `config.yml` and names that the framework cleans up are refused (`path_not_allowed`).
- An upload is kept in memory until the panel ends it. The framework then checks its length and SHA-256 and writes the file, which appears complete or not at all. The exception is a crash on a file system without hard links, described below.
- A download is the file as it was when the download started.
- At most two transfers run at a time for one server. A third is answered `rate_limited`. The two together hold up to 20 MiB of memory.
- A transfer ends when it is aborted, after 60 seconds without a request, and when the connection or the framework stops. Nothing is left then, and it cannot be continued.

Each upload that the panel ends is one entry `files.upload.commit` in the remote action log, refused or not. Downloads, and uploads that never get that far, are not recorded. Modules and external plugins need no change. They are not told about an uploaded file and see it when they next look.

Uploads have these known limitations:

- A crash while a finished upload is being written leaves the file `.ultitools-copy-<number>.tmp` beside the target. It is never deleted by itself. Delete it once no upload or copy is running.
- On a file system without hard links, a crash at the moment a file gets its new name can leave an empty file of that name. What another program writes into that file at that moment is lost.
- The panel's requests for files, `server.properties`, pending module changes and scheduled tasks are handled one after the other, so they also wait during a transfer. When 64 of them are already waiting, the next is refused (`rate_limited`). If it was the one that ends an upload, the upload stays open and can be ended again within 60 seconds.

### Module configuration {#module-configuration}

Module configuration edits are distinct from raw file writes. The module configuration handler does its work on the server thread and uses the framework's configuration write rules. See [Config File](/guide/essentials/config-file) for validation, write refusals and when configuration changes take effect.

As of v7.13.0, `config.entries` lists a module's [`Duration`](/guide/essentials/config-file#durations) settings with the type `string`. The value is the text in the file, even if it is not a valid length. A number without a unit is shown with the unit that the setting declares, such as `30s` for `30`. An edit that is not a valid length is refused for that key. Settings that use the author's own converter for `Duration` are still not listed, and neither are the configuration files of external plugins.

As of v7.13.0, a [`ConfigText`](/guide/essentials/config-file#config-texts) setting also has the type `string`, and a list of `ConfigText` or `Duration` has the type `string_list`. A key or item without a value is shown as an empty text. A text that contains a line break is not listed. If one item in the file is not one line of text, for example a map, the whole list is not listed and cannot be edited.

As of v7.7.2, when a setting and a key inside it both pass validation in one panel save, the framework rejects the whole save without writing. A child edit that fails validation does not block an otherwise valid parent edit. For repeated edits to the same key, the last accepted value wins.

## Remote action log and live logs {#live-log-stream}

The framework records remote command decisions in the remote action log, separate from the command's reply and the live log stream. The active file is `plugins/UltiTools/security/action.log.0`, relative to the server root. The bundled action log rotation settings are `ultipanel.logging.action-log.max-size-bytes: 1048576` and `ultipanel.logging.action-log.max-files: 5`; there is no disable switch for the action log. As of v7.7.1, `/ul reload` applies changes to both rotation settings without a server restart.

As of v7.12.0, [scheduled tasks](./server-schedule#log) write to this log too: `schedule.run` with the actor `schedule`, and one entry with the actor `schedule:<task name>` for each of their commands.

As of v7.7.0, a remote teleport that exceeds its 25-second reply deadline is recorded as `UNKNOWN` in the action log. The deadline does not cancel the teleport. Its eventual success or failure is logged separately and does not produce a second panel reply.

The `logs` capability controls forwarding of live console lines. Forwarded lines retain their rendered language; the framework does not translate them again. As of v7.7.0, the bundled `config.yml` omits the unused `ultipanel.logging.batch` keys. Existing values remain ignored. The cloud stream still sends `log.lines` roughly once a second or when a batch fills. The default levels are `info`, `warning` and `error`; there are no configured logger exclusions by default. As of v7.7.1, `/ul reload` applies `ultipanel.logging.levels` to the active live stream and `ultipanel.logging.excluded-loggers` to both live logs and log-based error reporting. Use the server log as the authoritative local record, not the live stream.

As of v7.7.2, the startup backlog replays oldest first using capacity left by live logging. Sustained live traffic may delay replay. Closing or replacing the connection discards any remaining backlog. Java log messages use indexed parameters such as `{0}` and resource bundles; percent signs are literal.

The stream is not redacted in general. It forwards console lines as the server printed them, including player command lines with their arguments, such as `<player> issued server command: /login <password>`. Only a command registered as sensitive has its arguments replaced with `***` (see [Sensitive commands](#sensitive-commands)). The bundled `config.yml` sets `ultipanel.capabilities.logs: true`; set it to `false` if the panel must not receive console lines.

Some framework diagnostics, including server console, panel and UltiCloud diagnostics, show only the message key (`namespace:path`) without its arguments if message service lookup or rendering throws a `RuntimeException`. This can happen after a dependency fails to start or when a background task logs late in shutdown. An `Error`, such as a class-loading failure, still propagates.

Enabled error reporting collects exceptions from `java.util.logging` records at `SEVERE` and mirrored Log4j records at `ERROR`, including Paper command errors. It works with `logs` off. If Log4j uses asynchronous loggers or Paper's JUL forwarder is missing, native Log4j records are neither streamed nor used for error reports. `java.util.logging` records remain eligible for both.

As of v7.7.1, a valid cloud credential saved in the current location lets collection start in `onLoad`, before the connection is ready. When upgrading directly from before v6.3.0, errors before the old credential layout is migrated are logged only locally. Without a valid cloud credential, the framework queues nothing for the cloud, including before first pairing and after administrator logout; logout discards the previous link's backlog. Before v7.7.1 the collector could queue reports even on an unpaired server. Local logging is unchanged.

Before connection or after a detected disconnect, reports for the same link remain in a bounded in-memory queue until the gateway accepts `errors`. The queue retains a report if the socket refuses it. The gateway does not acknowledge individual reports, so reports accepted by the socket after the network stops carrying traffic but before the heartbeat detects the disconnect (about 90 seconds) may be lost.

`ultipanel.logging.error-reporting.enabled` controls collection. `/ul reload` applies changes to the error-report settings, including rescheduling the periodic reset when `dedup-window-seconds` changes.

As of v7.4.0, when the collector fills a batch, the first report beyond its read limit stays queued for a later batch.

As of v7.6.0, when the 200-report queue first rejects an error report, the collector logs the drop without waiting for a drain or an active panel connection. The count includes reports that could not be put back after selecting a batch. The collector logs at most one line per second; drops within that interval are counted in the next eligible rejection or drain.

As of v7.7.0, the periodic deduplication reset also reports any pending drops when the same rate limit permits. The reset runs every five minutes by default, so a burst's pending count can be logged even when no further report arrives and no batch is drained.

As of v7.5.0, an unresolved command cooldown still logs its failure, but produces only one error report with module attribution when the executor belongs to a loaded module.

As of v7.7.2, repeats after delivery count toward the next deduplication window, subject to sampling and queue limits. Under `ultipanel.logging.error-reporting`, use unquoted YAML numbers: positive 32-bit integers for `max-errors-per-batch` and `dedup-window-seconds`, a non-negative 32-bit integer for `sample-after-count`, and a number in `[0, 1]` for `sample-rate`. Invalid values keep the last valid setting or the startup defaults (`10`, `300`, `10` and `0.1`, respectively). An invalid deduplication window leaves all collector settings unchanged.

## Sensitive commands {#sensitive-commands}

Register the name and every alias of any module command that takes sensitive arguments. Registration is idempotent and persists until restart; the framework's registry already includes `ulticloud`.

<!-- UltiCloudDocSnippetsTest: sensitive-commands -->
```java
// In registerSelf(): names and aliases, not full command lines.
UltiTools.getInstance().getSensitiveCommandRegistry().register("privateaction", "paction");
```

As of v7.10.0, you can also inject `SensitiveCommandRegistry` into a managed bean of a module or connected external plugin and call `register` from its `@PostConstruct` method.

`com.ultikits.ultitools.websocket.SensitiveCommandRegistry` matches names case-insensitively, without the namespace prefix. The framework replaces matched arguments with `***` in forwarded log text and in its own remote-command echo, refusal and audit records. It does not rewrite console lines that other plugins print locally. Do not print sensitive values in command replies or log messages; registration is not general-purpose secret filtering.

As of v7.9.0, the framework recognizes a registered command in spellings that earlier versions missed. A longer name, such as `/privateactions`, is still a different command. This applies to commands registered by modules and by external plugins.

As of v7.9.0, if a remote-console command throws and the framework redacts its arguments, the log and the panel's reply keep the exception types without the exception messages, because a message can repeat an argument. The log also keeps the stack frames. If you need more detail for diagnosis, log it in the command yourself without its arguments.

### Output of sensitive commands {#sensitive-command-output}

As of v7.12.0, when the panel runs a registered command, every argument of that command is also replaced with `***` in the output lines, in the reply of a refused command, and in hover text and click values. Earlier versions send the output as printed. The output of other commands does not change. Commands that modules and external plugins have already registered are covered without a change.

- Every word after the registered name counts, including a subcommand or a player name. After `logadmin reset Steve pw`, the panel shows `*** password of ***`. The framework registers `ulticloud` itself, so `ulticloud help` shows `***` wherever its output says `help`.
- An argument of one or two characters is hidden together with the whole word it is in. For `pin 7`, the output `PIN7 is 7, not 17` becomes `*** is ***, not ***`.
- Arguments are recognized as they were typed, with or without quotes around them. If the command prints an argument in another form, such as upper case, only a part of it, encoded or without its escaped quotes, it is not recognized.
- Lines that the command prints after it returned go to the server console and the log stream. There, only text after a registered `/command` is redacted.

A command should still not print a secret.

### The server's own log {#server-command-log}

The server writes a `<player> issued server command: ...` line to its console and `logs/latest.log` for each command a player sends. Before v7.10.0 that line always kept the command as typed.

As of v7.10.0, the framework redacts that line too, for the same registered commands: `Steve issued server command: /privateaction ***`. This works for commands registered by modules and by external plugins, with no extra call. Register while your module or plugin enables, before a player can use the command. A line logged earlier keeps its text. Commands you did not register, and all other lines, are logged as before.

This includes a command that only mentions a registered one. `/msg Alex try /privateaction first` stays whole in the server's log, while the panel's stream treats the line as free text and shows `/msg Alex try /privateaction ***`. A registered command run through `/execute ... run` is redacted in both.

It is on by default. To log these commands as typed, set this in `plugins/UltiTools/config.yml` and run `/ul reload`. The text sent to the panel stays redacted.

```yaml
logging:
  redact-sensitive-commands: false
```

Some places can still hold the original text:

- the server's error lines when a command throws or the server refuses it as unsigned;
- lines that other plugins log, for example from a command event;
- a command logged in the instant in which the server's Log4j configuration is being replaced;
- every line on a server whose whole Log4j logger context is asynchronous. That is not Paper's default, and the framework logs one warning.

To keep a secret out of commands altogether, ask for it in a [`Form`](./ui-service.md#form) with a `TextInput`. The answer is not a command, so the server logs no command line for it. Paper logs what a dialog submits only at level `DEBUG`, which is off by default. The input is not masked on the player's screen.

## Module extension points {#module-extension-point}

### Request observation: `PanelMessageEvent` {#observing-every-message-panelmessageevent}

The framework publishes `com.ultikits.ultitools.events.PanelMessageEvent` on the [module event bus](/guide/advanced/module-eventbus) for a `module.request` handed off to a responder. `getType()`, `getData()` and `getRawMessage()` expose its resolved type, its responder input and its request envelope; the JSON objects are copies. A request with no matching responder and framework protocol messages outside the module request path do not produce this event.

Subscribe with `@ModuleEventHandler`. The framework publishes the event on the server thread, as of v7.12.1 also [while an empty server is paused](#paused-server). Work that a handler gives to `scheduler.global()` then waits until the server runs again. Keep handlers short. The event is observational and cannot be cancelled; the responder need not have finished when the event is delivered.

### Responder registration: `PanelResponderRegistry` {#owning-a-request-response-type-panelresponderregistry}

Use `UltiTools.getInstance().getPanelResponderRegistry()` in `registerSelf()`. Register the type as `<identifier>.<action>` using the module's UltiCloud identifier. The identifier comes from `identify-string`, trimmed and lowercased. As of v6.5.0, if that is missing or invalid, the framework uses the `plugin.yml` name after the same normalization, provided it forms a valid identifier. The framework uses `identify-string` when both values are valid and differ.

The framework routes only to a responder owned by the requested module. The module capability is offered as `modules:<identifier>@<X.Y.Z>`; version suffixes do not provide version components. If that capability was not accepted at handshake, the framework refuses the request before invoking module code.

<!-- UltiCloudDocSnippetsTest: module-responders -->
```java
@Override
public boolean registerSelf() {
    UltiTools.getInstance().getPanelResponderRegistry().registerResponder(
            "example.status", data -> CompletableFuture.completedFuture(new JsonPrimitive("ready")),
            getPluginName(), this);
    return true;
}
```

This example assumes the module identifier is `example`; `CompletableFuture` is from `java.util.concurrent` and `JsonPrimitive` is from `com.google.gson`. The third argument is the owner module name; the fourth explicitly binds the registration to this instance. The three-argument form uses the current load scope on the calling thread or the loaded instance matching the owner name, if one exists. Avoid name-only registration in the constructor. The framework releases instance-owned responders on unload; framework-reserved types and duplicate registrations are refused.

As of v7.11.0, the framework also owns the types `files.create`, `files.move`, `files.copy`, `command.complete`, `server.info`, `server.scan`, `players.search`, `players.get`, `bans.list`, `bans.add`, `bans.remove`, `world.settings.get`, `world.settings.update` and `world.save`, and each of these names followed by `.result`. Registering a responder under one of these exact names throws `ULTI-7003`, for modules and external plugins alike. If the exception leaves `registerSelf()`, the module is not loaded. If it leaves an external plugin's `onEnable()`, Paper disables that plugin. Rename the action, and have the panel side send the new name. Other actions under the same prefix keep working.

As of v7.12.0, the same applies to ten more types and their `.result` names: `files.download.open`, `files.download.chunk`, `files.upload.open`, `files.upload.chunk`, `files.upload.commit`, `files.transfer.abort`, `schedule.list`, `schedule.save`, `schedule.delete` and `schedule.run`. For example, a module with the identifier `schedule` registers `schedule.list-entries` instead of `schedule.list`.

The responder receives a copy of `params`, with `actor` replaced by the request's separate, validated actor object. Return a future of a JSON value; completion with `null` is success with `data: null`, while returning no future, throwing or failing the future is an error. A missing responder yields `module_not_found`; a missed deadline yields `deadline_exceeded`. A result is sent only on the admitting connection, not redirected after reconnect.

Responders run on registry workers, not the global tick thread or the connection reader. Calls may overlap, even for the same type. The registry allows four worker calls and 64 waiting requests; the three-second deadline includes queueing, the call and future completion. A timeout does not interrupt a blocked worker. For server API calls, switch through the module's injected `Scheduler` to the context that owns the state, for example `scheduler.global().supply(...)` for global state or `scheduler.entity(player)` for player state. While an empty server is paused, `scheduler.global()` does not run its tasks, so a responder that waits for one misses the deadline.

As of v7.8.0, the connection thread encodes and sends replies for both modules and external plugins. Build the complete JSON result before completing the future and leave it unchanged afterwards. Replies to concurrent requests can arrive out of order. Use `replyTo` to match each reply to its request.

### Limit on capability names {#capability-name-limit}

A connection declares at most 64 capability names. The framework's own names come first, followed by one for each module or external plugin that answers panel requests. The framework uses six more names in v7.11.0 than in v7.10.1, and again six more in v7.12.0:

| Framework version | Names left with the default switches | Names left with every switch on |
|---|---|---|
| 7.10.1 | 53 | 46 |
| 7.11.0 | 47 | 40 |
| 7.12.0 | 41 | 34 |

Modules and external plugins that no longer fit have no panel functions. These are the last in alphabetical order of their identifiers, and the log does not say which they are.

### External plugins {#external-plugins}

After `UltiToolsAPI.connect(this)` succeeds in your `JavaPlugin`, get the registry via `UltiTools.getInstance().getPanelResponderRegistry()`. Use the three-argument `registerResponder` overload. Pass the name returned by `getName()` as the third argument, not the normalized identifier or the raw `plugin.yml` value. Bukkit replaces spaces in the `plugin.yml` name with underscores. Disconnect removes registrations by plugin name, so it cannot remove a responder registered under a different name. If the wrong name forms a valid identifier but matches no loaded module or connected plugin, the handshake declares version `0.0.0` for it.

<!-- UltiCloudDocSnippetsTest: external-plugin-responders -->
```java
private void registerPanelResponders() {
    UltiTools.getInstance().getPanelResponderRegistry().registerResponder(
            "example-plugin.status", data -> CompletableFuture.completedFuture(new JsonPrimitive("ready")),
            getName());
}
```

Import `com.ultikits.ultitools.UltiTools`, `java.util.concurrent.CompletableFuture` and `com.google.gson.JsonPrimitive` for this example.

This example assumes `name: Example-Plugin`. UltiTools trims the name and converts it to lowercase to form the identifier used in `<identifier>.<action>`. An identifier is at most 64 characters, starts with an ASCII letter, and consists of lowercase letters and digits in segments separated by single dots or hyphens. `My_Plugin`, `My Plugin` and `2Plugin` cannot form identifiers; UltiTools logs a warning and omits their responders from the handshake. Use a name and identifier distinct from those of UltiTools modules and other external plugins.

As of v7.2.0, the handshake offers `modules:<identifier>@<X.Y.Z>` using the connected plugin's own descriptor version, normalized to `X.Y.Z`. While connected, UltiTools checks the offered capability set every five seconds. Two consecutive checks of the same changed set trigger one reconnect, usually within about ten seconds of the change plus the normal reconnect delay. This covers late registration and disconnect without `/ul reload`. Adding another responder for an already declared capability does not trigger a reconnect.

An external plugin can observe [PanelMessageEvent](#observing-every-message-panelmessageevent) with a `@ModuleEventHandler` method on a managed bean. The panel's Plugins page lists Bukkit plugins, including external plugins. As of v7.12.0, it can also show the [authors, website and dependencies](#server-and-plugin-information) in your plugin's descriptor. It does not list responders: the module web feature is not available yet.

#### Player links {#external-plugin-player-links}

As of v7.2.0, get `CloudPlayerLinks` from `UltiTools.getInstance().getCloudPlayerLinks()` and pass your `JavaPlugin` instance as the first argument. `create` returns a future for the one-time link request. See [Player Links](/guide/advanced/player-link) for the request inputs, result and handler contract.

<!-- UltiCloudDocSnippetsTest: external-plugin-player-links -->
```java
private CompletableFuture<CloudPlayerLinks.LinkCreation> requestPlayerLink(
        UUID playerUuid, String playerName, CloudPlayerLinks.GameAuth gameAuth,
        Set<CloudPlayerLinks.LinkProof> offeredProofs) {
    CloudPlayerLinks links = UltiTools.getInstance().getCloudPlayerLinks();
    return links.create(this, playerUuid, playerName, gameAuth, offeredProofs);
}

private void registerPlayerLinkHandler(CloudPlayerLinks.LinkEventHandler handler) {
    CloudPlayerLinks links = UltiTools.getInstance().getCloudPlayerLinks();
    links.setHandler(this, handler);
}
```

Import `com.ultikits.ultitools.UltiTools`, `com.ultikits.ultitools.websocket.CloudPlayerLinks`, `java.util.UUID`, `java.util.Set` and `java.util.concurrent.CompletableFuture` for this example.

Call `setHandler` after a successful `UltiToolsAPI.connect(this)`. It throws `IllegalStateException` if the plugin is not connected or a different owner already has the handler. There is one handler per server: a module and an external plugin cannot hold it at the same time. Its callbacks run on a dedicated worker, not the server's main thread. Schedule any server API work in the context that owns the state.

Call `links.removeHandler(this)` to give up ownership explicitly. UltiTools also releases the handler when the plugin disconnects from the framework, including automatic disconnect when Paper disables the plugin. Disconnect cannot perform this cleanup if the framework's plugin manager is already unavailable.
