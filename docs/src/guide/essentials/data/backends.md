# Storage Backend Differences

The same code mostly gives the same results on SQLite, MySQL, and JSON. This page lists where it does not. A server owner may choose any of them, so test at least on SQLite and JSON before you release.

## Overview {#overview}

| Case | SQLite | MySQL | JSON |
|---|---|---|---|
| Can several servers share it | No | Yes | No |
| When a write outside a transaction is saved | When the method returns | When the method returns | [Within 10 seconds](#json) |
| `insert` with an existing ID | Throws an exception | Throws an exception | No error, and not stored |
| `Base` and `base` as IDs | Two rows | The same row by default | Two rows on Linux, a conflict on Windows |
| `getAll(emptyArray)`, `page` without conditions | Returns rows | Returns rows | An empty list |
| `exist()` without conditions | `true` if the table has a row | The same | `false` |
| Fields without `@Column` | Not stored | Not stored | Stored |
| Name used for storing | Column name | Column name | Java field name |
| `@Index` | Works | Works | Ignored |
| A row cannot be read | The query fails | The query fails | [The row is skipped](#unreadable-rows) |

Comparing text and numbers also differs. See [Comparing Text and Numbers](../query-dsl#comparison).

On SQLite and MySQL, when you first get an operator while another thread is getting the same one, it may throw a `DataAccessException` with `Retry later` in the message. Get it again a little later.

## SQLite {#sqlite}

- Only one place can write at a time. While another one writes, a write waits up to 3 seconds and then throws an exception. Keep transactions short, and do not wait for the network or a player in one.
- To read and then write in a transaction, use [`writeTransaction`](../../advanced/transactions#reading-before-writing) <Badge type="info" text="7.10+" />. A plain `transaction` can fail at once when it writes.
- With the default settings, a crash of the server process loses no committed data. A power cut or a system crash can lose the last commits. The server owner can choose [a safer setting](../../server/data-storage#sqlite).
- Do not let two servers use the same file, and do not change it with another program while the server runs. That damages the data.

## MySQL {#mysql}

- If the database does not answer for 30 seconds, the call throws an exception, but the database may have done the work. For payments and deliveries, read and check before you decide to repeat it.
- The same goes for a broken connection. If it breaks during a commit, see [When a Commit Fails](../../advanced/transactions#commit-outcome-unknown).
- By default, text ignores case and accents, and also spaces at the end.
- Every read and write goes over the network. Do not do it on the main thread.
- If several servers share it, caches become out of date. See [Several Servers, One Database](./shared-database).

## JSON {#json}

Each row is a file, and all rows are in memory.

![Timeline of JSON writes. A write outside a transaction stays in memory and reaches the file within 10 seconds, and a crash in between loses it. A write in a transaction is on disk before the method returns, and a restart after a crash restores it.](./json-write.svg)

### When Plain Writes Are Saved {#json-plain-writes}

When `insert`, `update`, or `modify` returns, the change is only in memory. By default the files are written every 10 seconds, and also at a normal shutdown. If the server crashes or is killed, changes that are not in a file yet are lost. The server owner can change the interval or turn it off. Then files are written only at shutdown.

Put writes that must not be lost in a transaction:

```java
accounts.transaction(() -> accounts.insert(account));
```

Before the transaction returns, UltiTools writes the changes to a journal and forces it to disk. After a crash, the next start restores them. This waits for the disk, so using it often on the main thread makes the server lag.

On Linux with a reliable disk, a power cut loses no committed transaction. Windows and macOS only guarantee this when the process crashes. A power cut can lose the last commits.

### Unreadable Rows <Badge type="info" text="7.9+" /> {#unreadable-rows}

If the file of a row is damaged, or an integer in it does not fit the field, UltiTools logs that and skips the row. `getById` returns `null`, as if the row did not exist.

Do not create a new row then. The player would start from zero, and the old data would be harder to get back. If you find nothing, look at `unreadableIds()` first:

<<< @/../examples/src/main/java/com/ultikits/docs/storage/AccountService.java#find

- It returns text IDs. `contains(uuid)` is always `false`. Write `contains(uuid.toString())`.
- If you look up by another column, you cannot know whose row is damaged. Do not create a row while `unreadableIds()` is not empty.
- Inserting with a damaged ID throws an exception, updates write nothing, and deleting does not remove the file. The server owner has to stop the server, repair the file, and start again.
- On SQLite and MySQL it is always empty.

Before you change a `long` field to an `int`, make sure that the existing numbers fit.

### IDs on JSON {#json-ids}

When you insert a new row, the framework checks whether the ID can be a file name. If not, it throws a `DataAccessException` (`ULTI-3007`). An ordinary UUID is fine everywhere. If you build IDs yourself, use only lower-case English letters, digits, `-`, and `_`. These are refused:

| ID | On which systems |
|---|---|
| Empty text, or text with `/`, `\`, or control characters | All |
| Ends with a dot or a space | All |
| Windows device names such as `con`, `nul`, `aux`, `prn`, `com1`, and `lpt1`, and also `con.txt` | All |
| More than 255 bytes with `.json` added. A Chinese character takes 3 bytes | All |
| Contains `<`, `>`, `:`, `"`, `\|`, `?`, or `*` | Windows |

A player can be called `Con`, so do not use player names as IDs directly. Also, do not use IDs that differ only in case. On Windows and macOS they are the same file.
