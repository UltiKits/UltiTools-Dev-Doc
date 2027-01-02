# Running Data Storage

This page is for server owners. It shows where modules and plugins keep their data, and how to configure, back up, and restore it. All settings are in `plugins/UltiTools/config.yml`. Restart the server after you change them.

## Choosing the Storage {#choosing}

`datasource.type` decides where the data goes. It must be one of these three values, in lower case:

| Value | When to use it | Where the data is |
|---|---|---|
| `sqlite` (default) | One server | `plugins/UltiTools/sqliteDB/<module>.db`, and `plugins/<plugin name>/data.db` for plugins |
| `mysql` | Several servers share the data | The MySQL database that you configure |
| `json` | One server with little data, and you want to open the files and read them | `plugins/UltiTools/data/<module>/`, and `plugins/<plugin name>/data/` for plugins |

::: danger Changing the storage does not move the data
After you change `datasource.type`, the server starts with empty storage. The old data is still in its old place. Change the setting back to see it again.
:::

The start-up log shows which one is in use, in the line with `Data Storage Method`.

An SQLite file or a JSON directory can be used by one server only. If two servers use it at the same time, the data is damaged.

## SQLite Settings {#sqlite}

With the default settings, a crash of the server loses no saved data. A power cut can lose the last writes. To be safe against that too, use `FULL`, which makes writes a little slower:

```yaml
sqlite:
  synchronous: FULL
```

## MySQL Settings {#mysql}

Create the database in MySQL first, and then fill in:

```yaml
datasource:
  type: mysql
mysql:
  enable: true
  host: localhost
  port: 3306
  username: ultitools
  password: "your password"
  database: ultitools
```

The account must be able to create and alter tables and create indexes. You rarely need to change the settings below. All times are in milliseconds:

| Setting | Default | Effect |
|---|---|---|
| `connectionTimeout` | `3000` | How long to wait for a free connection |
| `connectTimeout` | `3000` | How long making a network connection may take |
| `socketTimeout` | `30000` | How long to wait for an answer of the database. `0` means no limit |
| `failFastMillis` | `5000` | After two failures in a row to get a connection, report errors at once for this long instead of waiting. `0` turns it off |
| `maximumPoolSize` | `8` | How many connections can be open at the same time |
| `keepaliveTime` | `60000` | How often an idle connection is checked |
| `maxLifetime` | `1800000` | How long one connection is used |
| `connectionTestQuery` | `select 1` | The statement that checks a connection |
| `cachePrepStmts`, `prepStmtCacheSize`, `prepStmtCacheSqlLimit` | `true`, `250`, `2048` | Keep often-used statements ready |

- If the database is far away and connecting is slow, raise both `connectionTimeout` and `connectTimeout`.
- If the log shows query timeouts, you can raise `socketTimeout`. A write that timed out may still have succeeded, so check before you repeat it. With an encrypted connection, the wait can be twice as long.
- Adding a column or an index to a large table can also time out. Let MySQL finish, and then restart the server.

### Changing Tables by Hand {#manual-changes}

If the release notes of a module or the log ask you to change a table, stop all servers that use this database, back up, try it on a copy, and only then change the real table. An `ALTER TABLE` in MySQL cannot be undone.

Very old tables may not support emoji and other four-byte characters. The log has a warning then. After you have stopped the servers, backed up, and made sure that there are no duplicate keys, you can convert a table like this:

```sql
ALTER TABLE table_name ROW_FORMAT=DYNAMIC,
  CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_520_ci;
```

## UltiTools Did Not Start {#unavailable-backend}

If the configured storage cannot be used, UltiTools does not start. The server keeps running, but no module and no plugin that depends on UltiTools is enabled. Protection such as login does not work either. The console shows the reason:

```text
UltiTools did not start. datasource.type in config.yml is '<configured>',
but this data store cannot be used. Reason: <reason>
```

Common reasons:

- MySQL cannot be reached, or the username or password is wrong. UltiTools tries three times and gives up after about 17 seconds by default.
- `type` is `mysql`, but `mysql.enable` is still `false`.
- `type` is misspelled, for example `MySQL`. It must match exactly, in lower case.
- A value under `mysql` is not allowed, for example `connectionTimeout: 100`.

Fix it and restart. If this start was installing or updating a module, that operation was undone. Run `/upm install` or `/upm update` again.

### Using JSON for a While {#json-fallback}

If the database cannot be repaired soon and the server must open, you can let UltiTools start on JSON instead:

```yaml
datasource:
  type: mysql
  allow-json-fallback: true
```

::: danger Players will see empty data
JSON does not have the data from MySQL. What is written to JSON in the meantime is never merged back into MySQL.
:::

Set it back to `false` after the database works again.

## config.yml Cannot Be Read {#unreadable-config}

If `config.yml` exists but cannot be read, UltiTools does not start either. Otherwise it would open empty storage with the default settings. The console names the file and the reason, and for a format error also the line. The mistake is on that line or before it. Common reasons:

- The indentation or a colon is wrong.
- The file was not saved as UTF-8.
- The file is empty, for example after a full disk or a power cut.
- The server may not read it, or it is a directory.

Repair the file or restore it from a backup, and restart. To use the default settings, delete the file and restart. UltiTools never changes a file that it cannot read.

If the file cannot be read when you run `/ul reload`, the earlier settings stay in effect.

If there is no such file and it cannot be created, UltiTools starts with the default settings and logs a warning.

## Backups {#backup}

Stop the server before you back up. If you copy files one by one while it runs, you may copy half of a write, and the next start does not always report that. If you cannot stop it, use a snapshot of ZFS, Btrfs, or LVM, which captures the whole directory at one moment.

| Storage | What to back up |
|---|---|
| SQLite | `<name>.db`, and also `<name>.db-wal` and `<name>.db-journal` next to it. The `.db` file alone opens, but the newest data is missing |
| JSON | The whole data directory with the hidden `.ultitools-journal`. `cp dir/*` leaves it out |
| MySQL | Export it with `mysqldump` |

Keep backups on another disk or another machine.

## Restoring {#restore}

Stop the server, move the current data somewhere else, and then put the backup in place. Do not copy a backup over existing files.

- SQLite: move `<name>.db` away together with `-wal`, `-shm`, and `-journal`. An old `-wal` that stays behind can damage the restored database.
- JSON: replace the whole directory. For a module it is `plugins/UltiTools/data/<module>`, and for a plugin `plugins/<plugin name>/data`. If an old `.ultitools-journal` stays behind, its changes are written into the restored data at the next start.

Worlds and inventories do not go back with it. Items that players bought after the backup are still there, and the money they spent is back too. For modules that depend on each other, such as economy and shop, restore backups from the same time.

## Everyday JSON Maintenance {#json}

`datasource.flushRate` is how often changes are written to the files, in seconds. The default is `10`. If the server crashes, at most the changes of this period are lost. A negative number means only at a normal shutdown. A crash then loses all changes since the start, so this is not recommended.

- Stop the server before you change data files. After a crash, start it once and stop it again before you change anything. Otherwise the recovery at start-up overwrites your changes.
- Never delete `.ultitools-journal`. It has changes that are saved but not yet in the data files.
- Only files that end in exactly `.json` are read. Give backup files another extension. Do not use symbolic links.
- If the log says that a row cannot be read, stop the server, repair the file or restore it from a backup, and start again. Until then, the data of this player seems to be missing.
- If the log says that a file cannot be written, check whether antivirus or backup software is using it. While it cannot be written, changes pile up and starting takes longer.
- If the log says that a journal record is damaged, the data of that module stays closed. The usual cause is a power cut with an unreliable disk. Move the file that the log names somewhere else and restart. The changes in that record are lost.

Before you move from Linux to Windows, look for file names with `<`, `>`, `:`, `"`, `|`, `?`, or `*`, and for names that differ only in case. Windows cannot store them.

## Data Snapshots {#data-snapshots}

UltiTools saves copies of SQLite and JSON data by itself. They are in `plugins/UltiTools/snapshots/`, one directory for each.

| Kind | When it is saved | How many are kept |
|---|---|---|
| `-daily` | Every 24 hours. The first check is 5 minutes after the start | 3 |
| `-upgrade` | When a module, a plugin, or UltiTools has a new version, before its data is opened | 2 for each module or plugin |

To restore one, follow the steps in its `RESTORE.txt`. To restore several modules together, use the same `-daily` copy. If data is damaged or lost later, the last good copy is kept longer.

To keep a copy for good, rename its directory. If you do not want snapshots, set `snapshots.enabled: false` and run `/ul reload`. Existing copies stay.

### Copies Before a Conversion {#step-backups}

As of v7.17.0, when an update converts old data, UltiTools first saves a copy of the SQLite or JSON data in `plugins/UltiTools/step-backups/`. If the new version then loads normally, the conversion succeeded.

The log names the directory of the copy in the line with `Saved data step backup`. If a line with `Final data step backup` follows, the directory was renamed, so use the one in that line. It appears after a successful conversion when you replaced the JAR yourself or updated an external plugin. After `/upm` updates a module, there is no such line, even if everything went well.

The free disk space must be at least twice the size of the data. Otherwise nothing is converted, and the new version does not load. What to do next depends on how you updated:

- You replaced the JAR yourself, or updated an external plugin: free some space and restart.
- You updated with `/upm`: the old version is put back. Free some space and restart so that it loads. Then run the update again and restart once more.

The 1 GB limit of data snapshots does not apply to this copy, and it is saved even with `snapshots.enabled: false`.

There is no `RESTORE.txt` here. To go back, stop the server, install the old version, and replace the data as in [Restore](#restore). Use `data.db` for SQLite, or the contents of `data.zip` for JSON. `source` in `manifest.json` is the original place of the data.

UltiTools saves a new copy on every attempt, so there can be several. Choose by the entries in `manifest.json`:

1. Find the copies of this module or plugin. `owner` is `module:<name>` or `plugin:<name>`, and `source` is the place of the data.
2. Of these, keep the ones whose `done` is the number of steps in the old version. Ask the author for this number.
3. Take the one with the largest `created`. An older copy lacks everything that was saved after it.

Replace the whole data directory or file, not single rows.

### Limits of Snapshots {#snapshot-limits}

- They are on the same disk as the data and do not replace your own backups.
- They do not include MySQL data. After a module update, the log shows a `mysqldump` command that you can use before the next one.
- They do not include worlds, inventories, or files that a module writes by itself.
- They take about 5 times the size of the data, and 6 times while one is being saved. Nothing is saved if the data is larger than 1 GB, or if the free disk space is less than twice the size of the data.
- Restoring `UltiTools.db` also takes [items owed to players](../essentials/items#owed-items) and [player toggles](../advanced/player-toggles) back to that time.
- The file manager of the panel cannot open the snapshot directory. Copy it on the server itself.

With a lot of data, the first start after an update takes a little longer, because the copy is saved first.

## After Copying a Server Directory {#copied-server}

If you copy a whole server directory to make a second server, both have the same ID. If they share a MySQL database, rewards and similar things may be handed out twice.

1. Stop the copy.
2. Delete the `.ultikits` directory in the copy only. Do not touch the original server.
3. Start the copy. It gets a new ID.
4. To connect it to UltiCloud, run `/ulticloud login` on the copy.

`/upm` operations in the copy that have not taken effect yet are lost too. Run them again. Rows that the copy has already written to the database cannot be told apart from those of the original.
