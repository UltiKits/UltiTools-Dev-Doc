# Managing the Server From the Panel

This page is for server owners. It explains what each panel operation does on the server, its limits, and what to do when something goes wrong. First turn on the switches you need in [Panel Permissions and Logs](./panel-access).

Only the server side is described here. For the buttons of the panel, see the panel itself.

## Player List <Badge type="info" text="7.11+" /> {#players}

The panel can list every player who ever joined, without IP addresses or positions.

- The first time, the server reads all player files. Until that is done, the list is incomplete.
- On an offline-mode server, a player who changes their name counts as another person.
- Player files that you add or delete by hand show up after a restart.
- A server crash can lose one join from the count.

## Bans <Badge type="info" text="7.11+" /> {#bans}

The panel uses the ban list of the server, the same one as `/ban` and `/pardon`. Bans also work without a connection to the panel. The panel does not read or change IP bans, the whitelist or ban lists of other plugins.

Old entries whose name has Chinese characters, spaces or more than 16 characters may show only the UUID. You can still unban them.

### The Panel Says a Ban Was Not Saved {#ban-not-saved}

The ban works now, but was not written to `banned-players.json` and is lost after a restart. If the disk is full, the file may be only partly written, and all bans in it are lost after a restart.

1. Do not restart the server.
2. Free some disk space, or make the file writable.
3. Ban or unban any player. This saves the whole list again, including what was not saved before.

## World Settings <Badge type="info" text="7.11+" /> {#worlds}

The panel can change game rules, difficulty, PvP, time and weather. On Paper before 1.21.11, game rules have names such as `keepInventory`.

- If you change several at once, each is done separately. One that is refused does not affect the others.
- Worlds without time or weather, such as the Nether, do not have those settings. Hardcore worlds accept only the difficulty `hard`.
- With `time.affects-all-worlds` on in `config/paper-global.yml`, changing the time of one world affects others.
- If a change is shown as refused by another plugin, that plugin prevented it.

### Saving a World {#world-save}

::: warning Do not save a very large world at busy times
The server freezes while it saves. If this takes longer than `timeout-time` in `spigot.yml` (60 seconds by default), the server takes itself for hung and shuts down.
:::

- After 25 seconds the panel says that it did not finish in time, but the save goes on.
- Errors such as a full disk appear only in the console. The panel may still show success.
- `A manual (plugin-induced) save has been detected` in the console is normal.

## Performance <Badge type="info" text="7.11+" /> {#performance}

The panel shows the time per tick over the last minute, and the total number of entities and chunks. Below 50 milliseconds per tick, the TPS is 20. The closer to 50, the less room is left.

As of v7.19.0, lag always lowers the TPS, even right after `/tick sprint` or a `/tick rate` above 20. Before, the extra ticks could hide it. The TPS is never above 20. A healthy server shows 20 or a little less, such as 19.9. If the server freezes for one second, the TPS drops by about 0.3 for up to a minute.

If the time per tick is high, use the chunk scan <Badge type="info" text="7.12+" /> to find the chunks with the most entities. The scan is spread over several ticks, takes at most 20 seconds and counts only loaded chunks. With many chunks, one tick takes a few milliseconds longer.

## Why a Plugin Did Not Load <Badge type="info" text="7.12+" /> {#plugins}

The panel lists the JARs in `plugins/` that did not load, with the reason. Modules of UltiTools are not in this list.

| Reason | Meaning |
|---|---|
| `missing_dependency` | A plugin it needs is missing. The panel shows its name |
| `invalid_descriptor` | The `plugin.yml` in the JAR is missing or has errors |
| `api_version` | The plugin needs a newer server version |
| `unknown` | The reason is not known. Files added after the server started are always shown like this |

The panel also receives the versions of Java, the operating system and the server. The start arguments of the server can contain passwords and are not sent.

## Installing and Updating Modules {#pending-changes}

`/upm install`, `/upm update` and `/upm uninstall` wait for the next start. The panel can show changes that are still waiting and revoke them. On the server, use `/upm pending` and `/upm revoke <module>`. As of v7.18.0, operators can also use the [`Pending changes` page](./modules#pages) in the game.

- `/ul reload` does not apply waiting changes.
- A change that failed at the last start cannot be revoked from the panel, see [What happens at the restart](./modules#restart).
- If revoking times out, refresh the list before you try again. It may already be revoked.

## Changing Module Settings {#module-settings}

When you change a setting from the panel, the server checks the new value first. A refused value is not written to the file. Everything else in the file, including comments, stays as it is, see [Editing Configuration Files](./configuration).

The panel lists only settings of modules, not those of ordinary plugins. Change those with the file features.

## Creating, Moving and Copying Files <Badge type="info" text="7.11+" /> {#file-changes}

- Existing files are never overwritten.
- Directories cannot be moved or copied, and a file cannot be moved to another disk. Copy the file, then delete the original.
- A file cannot be renamed to `.jar`.
- Plugins and modules do not know that a file changed. Usually they need a reload or a restart.
- While a large file is copied, other file operations of the panel wait. After 25 seconds the copy is given up and leaves no file.

## Downloads and Uploads <Badge type="info" text="7.12+" /> {#transfers}

A file can have at most 10 MiB. An upload can only create a file, not replace one. Databases and compressed old logs can be downloaded, and downloads are not recorded in the action log.

- At most two transfers run at once. One is cancelled after 60 seconds without activity.
- A downloaded database that is in use may lack recent changes. To back up a database, see [Running Data Storage](./data-storage).

### After a Crash or Power Failure {#after-a-crash}

| What you see | What to do |
|---|---|
| `.ultitools-copy-<number>.tmp` beside a file | Delete it if no copy or upload is running |
| An empty file with the target name | Happens only on disks without hard links. Delete it, then upload or copy again |
| A file copied just before is incomplete | It may not have reached the disk before the power failure. Copy it again |

## While Nobody Is Online {#paused-server}

Paper can pause the server while it is empty (`pause-when-empty-seconds` in `server.properties`). Commands and operations from the panel still work while it is paused <Badge type="info" text="7.12+" />. Some commands need several steps, and the later steps wait until somebody joins.

During the few seconds in which the server stops, requests from the panel can fail.
