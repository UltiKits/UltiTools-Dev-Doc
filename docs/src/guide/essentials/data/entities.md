# Entities and Columns

One entity class is one table, and one field is one column. This page shows how to write an entity class and which column type to use for each kind of data.

<<< @/../examples/src/main/java/com/ultikits/docs/storage/Account.java

This example uses [Lombok](../../quick-start#lombok) for its `get` and `set` methods. Without Lombok, write them yourself as in [Your First Entity](../data-storage#first-entity).

## Table Name {#table}

The value of `@Table` is the table name, or the directory name on JSON. Use lower-case letters, digits, and underscores, and start with the name of your module or plugin, for example `my_module_accounts`. Do not use SQL keywords such as `order`.

Do not change the table name after a release. UltiTools treats the new name as a new, empty table.

## Columns {#column}

The value of `@Column` is the column name. It can differ from the field name. Queries and `update(column, value, id)` need the column name.

Fields without `@Column` are stored on JSON, but not on SQLite and MySQL. Put `@Column` on every field that you want to store, and make the others `transient`.

### Column Types {#column-types}

`type` is the SQL type used when the table is created. The default is `VARCHAR(255)`. JSON ignores it. Numbers can be stored without a `type`, but they are then stored as text. MySQL cannot use an index to look them up by number, and it compares very large integers wrongly.

| What to store | Field type | `type` |
|---|---|---|
| Short text, a player UUID | `String` | Leave it out. Up to 255 characters |
| Long text | `String` | `TEXT`, or `MEDIUMTEXT` for longer text on MySQL |
| Integers | `int`, `long` | `INT`, `BIGINT` |
| Decimals | `double` | `DOUBLE` |
| Yes or no | `boolean` | `BOOLEAN` |
| Money | `long`, in cents | `BIGINT` |
| Time | `long`, the value of `System.currentTimeMillis()` | `BIGINT` |
| Lists, sets, nested objects | `List`, `Map`, your own class | `TEXT` or `MEDIUMTEXT` |
| Items | `String`, see [Items](../items#storing-items) | `TEXT` or `MEDIUMTEXT` |

- Lists and nested objects become JSON text. You cannot query what is inside. Give a value that you want to query its own column.
- Do not use `java.util.Date`. Stored as text, it loses the milliseconds and the time zone.
- Do not use `FLOAT`. It loses digits on MySQL, and [`modify`](./operations#modify) refuses such a table.
- On SQLite, a `double` without a `type` keeps only 15 significant digits.

If a field such as a `String` or an `Integer` is stored as `null`, it is read as `null`. It does not become the initial value that you wrote on the field.

## Money {#money}

Store money as a `long` in cents, with the column type `BIGINT`. Adding and subtracting is then exact. `double` cannot calculate decimals exactly: `0.1 + 0.7` is `0.7999999999999999`. The player sees `0.80` but cannot pay `0.80`.

Convert only when you show or read an amount:

```java
// 1234 becomes "12.34"
String shown = BigDecimal.valueOf(cents, 2).toPlainString();

// "12.34" becomes 1234. Amounts with a part of a cent throw an exception
long parsed = new BigDecimal("12.34").movePointRight(2).longValueExact();
```

Before you multiply or divide, decide how to round. `cents * 3 / 100` is 3% interest without the part below one cent. The [economy](../../advanced/economy) API uses `double`, so convert where you call it.

Entities that already use `BigDecimal` can keep the default text column. The values stay the same. But do not use such a column in a condition: SQLite and MySQL compare it as text, and `10` does not find `10.00`. Read the rows and compare them with `compareTo`.

## ID {#id}

`id` is the primary key of a row. It is a `String` that comes from `BaseDataEntity`. Do not declare another `id` field in your class.

If the ID is empty when you insert, UltiTools fills in a random UUID. If each player has one row, use the player's UUID as the ID. See [Choosing the ID](./operations#business-key-id).

An ID cannot be changed. To copy a row into another one, use a new object or `copyWithoutId()`, which needs your class to implement `Cloneable`.

## Creation Time and Author {#audit}

Extend `AuditableDataEntity<String>` to get four more columns:

<<< @/../examples/src/main/java/com/ultikits/docs/data/AuditEntry.java

| Column | Content |
|---|---|
| `created_at`, `created_by` | When the row was inserted and by whom |
| `updated_at`, `updated_by` | When the row was last changed and by whom |

The times are filled in for you. So is the user while a player runs one of your annotated commands. In event listeners and scheduled tasks, set the user yourself:

<<< @/../examples/src/main/java/com/ultikits/docs/storage/AuditLog.java#record

::: warning Always clear the user in finally
The user belongs to the current thread. If you do not clear it, every later write on that thread is recorded under this person.
:::

`getAge()` and `getTimeSinceUpdate()` return the time since the row was created or changed, or `null` for an entity that was never stored. `wasModified()` tells whether it has changed since it was created.

## Methods That Run on Reads and Writes {#hooks}

Override these methods to run your own code:

| Method | When it runs | Which calls run it |
|---|---|---|
| `onCreate()` | Before the write | `insert`, `insertAll`, `insertIfAbsent` |
| `onUpdate()` | Before the write | `update(entity)`, `updateAll`, `updateCounted(entity)`, `updateIf`, `modify` |
| `onDelete()` | Before the deletion | `delById`, `deleteById`, `query()...delete()` |
| `onLoad()` | After the read | Every read that returns entities, and each read of `modify` |

- `onCreate()` and `onUpdate()` can run even if nothing is written in the end. Do not send messages or give items in them.
- `update` and `updateCounted` for one column, and `del` with conditions, do not run these methods. So changing one column also leaves `updated_at` and `updated_by` as they are.
- `validate()` does not run by itself. Call it before you write if you need it.

## Common Column Mistakes {#common-mistakes}

When UltiTools opens a table, it logs a warning for the first three of these problems. It does not change the table.

| What you see | Cause and remedy |
|---|---|
| Inserts fail after you changed the entity | An old column is `NOT NULL` without a default, and the new entity no longer has it. Ask the server owner to stop the server, back up, and change the old column as the log says |
| Times lose their milliseconds and sort wrongly | The field is a `Date`. Use a `long` |
| A value is there on JSON but not on SQLite and MySQL | The field has no `@Column` |
| MySQL says that a value is too long or out of range | The column is too narrow. The error names the table and the column. See [Widening a Column](./upgrades#widen-column) |
