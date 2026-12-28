# Data Storage

This page describes behaviour as of v7.0.0; see the [release notes](../release-notes/7.0.0). For 6.x, see the [v6.5.0 data storage archive](/v6.5.0/guide/essentials/data-storage.html).

UltiTools provides one entity API for MySQL, SQLite and JSON. A module or external plugin defines and registers its entities, then explicitly reads and writes them through a `DataOperator<T>`. The server operator selects the backend for the whole server.

## Backend Selection

In the UltiTools `config.yml`, set `datasource.type` to `sqlite`, `json`, or `mysql` (case-sensitive; whitespace is not trimmed). If you remove the key from the server's file, Bukkit's configuration uses the bundled default `sqlite`. For MySQL, also set `mysql.enable` to `true`, set `mysql.host`, `mysql.port`, `mysql.username`, `mysql.password`, and `mysql.database`, and create the database beforehand. Restart after changing this configuration. Switching backends does not move existing data. The storage choice is separate from your module's own [configuration files](./config-file).

The shipped MySQL pool settings under `mysql` are `connectionTimeout` (`3000`), `failFastMillis` (`5000`), `keepaliveTime` (`60000`), and `maxLifetime` (`1800000`) in milliseconds, `maximumPoolSize` (`8`), and `connectionTestQuery` (`select 1`). Prepared-statement settings are `cachePrepStmts` (`true`), `prepStmtCacheSize` (`250`), and `prepStmtCacheSqlLimit` (`2048`). Files generated before 7.7.2 retain an existing `30000` timeout.

| Backend | UltiTools module | External plugin |
|---|---|---|
| SQLite | `plugins/UltiTools/sqliteDB/<module name>.db` | `data.db` in the plugin's data folder |
| JSON | `plugins/UltiTools/data/<module name>/<table>/<id>.json` | `data/<table>/<id>.json` in the plugin's data folder |
| MySQL | Shared database selected by `mysql.database` | Same database; no automatic plugin prefix on the table name |

The startup log names the backend in use as `Data Storage Method: <store>`, in the console language. As of v7.10.0, UltiTools does not start if it cannot use the backend you configured. See [Unavailable Backend](#unavailable-backend).

SQLite's default busy wait is 3000 ms, measured against a monotonic clock. An upgrade from a read to a write lock can still fail immediately with `SQLITE_BUSY`. As of v7.10.0, [`writeTransaction(...)`](../advanced/transactions#reading-before-writing) takes the write lock before the first read. As of v7.12.1, [`PlayerData#change`](../advanced/player-cache#player-data-change) repeats a change for about 30 seconds while the write lock is held elsewhere. The busy wait stays at 3000 ms, and direct `DataOperator` calls are not repeated. Keep transactions short and do not share a live SQLite file across servers or modify it externally.

As of v7.7.2, `mysql.connectionTimeout` defaults to 3,000 ms. An existing configured value is retained. After two consecutive acquisition failures, new attempts fail immediately for `mysql.failFastMillis` (5,000 ms by default; `0` disables the guard). One caller can probe the database after that interval. Restart the server after changing either setting because `/ul reload` does not rebuild the connection pool. The validation timeout is half the acquisition timeout, with a minimum of 250 ms and a maximum of 5,000 ms. Acquisition and validation can both take time, so the acquisition setting is not a hard wall-clock deadline. The guard covers framework operators and transactions and `MysqlDataStore.getDataSource(DataScope)`, not calls directly on the raw pool returned by `getDataSource()`.

As of v7.8.0, connecting a module or external plugin to the framework creates no SQLite pool or database file. The first operator lookup, database transaction or direct data source request opens the database. Each file has one pool with a minimum of one idle connection and the same maximum of ten connections. If the directory is unwritable, pool creation raises a `DataAccessException` with the original cause at first use. As of v7.10.0, tables of entities that declare [`@Unique`](#unique-constraints) are opened while the module loads or the plugin connects. If the database cannot be opened, the module does not load, or `connect` throws. An invalid `sqlite.synchronous` value triggers one warning per database and selects `FULL`. The framework reuses resolved data paths for the lifetime of a registration. Stop the server before moving directories or changing symbolic links.

With write-ahead logging (WAL), SQLite now defaults to `sqlite.synchronous: NORMAL`. Committed writes survive a process crash. A power loss or operating system crash can lose the most recent commits while leaving the database consistent. To restore the previous per-commit sync, set `sqlite.synchronous` to `FULL` and restart. SQLite keeps `FULL` when WAL is unavailable or the configured value is unrecognized.

As of v7.14.0, the framework [saves copies of SQLite and JSON data by itself](#data-snapshots). They do not replace a full backup of the server.

For your own backup, copy SQLite files with the server stopped, or with a file system snapshot that captures the whole data folder at one instant. If a `<name>.db-wal` or `<name>.db-journal` file exists, keep it with `<name>.db`: recent commits can be only in the `-wal` file, and a copy of the `.db` file alone opens without an error but lacks them. To restore, stop the server and first move the present `<name>.db` away together with its `-wal`, `-shm` and `-journal` files. A file of these left beside the restored database can change or damage it.

As of v7.8.0, the MySQL driver has two additional timeouts in milliseconds. Upgrades use the defaults for missing keys and preserve existing values. Restart the server after changing them.

| Setting | Default | What it limits |
|---|---|---|
| `mysql.connectTimeout` | `3000` | One TCP connection attempt. The pool uses `mysql.connectionTimeout` to wait for a connection and rounds it to whole seconds for the JDBC login timeout. The driver uses the shorter of the remaining login time and the positive TCP limit. At `0` the login timeout still applies. |
| `mysql.socketTimeout` | `30000` | Waiting for the next network read. Even a valid query can be interrupted if it sends no data for 30 seconds. |

To allow more than the default three seconds to connect, raise both `mysql.connectTimeout` and `mysql.connectionTimeout`. For long silent queries, increase `mysql.socketTimeout` or set it to `0` for unlimited reads. This limit applies per read, so a query can run longer. Over TLS, the calling thread can wait up to about twice the configured value, about 60 seconds by default, because the driver waits for one more read when it closes the connection. The driver uses TLS whenever the server offers it. Framework table creation and column additions can time out on large tables or while waiting for a metadata lock. MySQL may still finish the operation. Wait for it to finish and check the schema before retrying operator creation or restarting. Check other timed-out writes before retrying too.

SQLite and MySQL commit each write synchronously on the calling thread outside a transaction. Group related writes in one transaction or use `insertAll` or `updateAll`. A lookup by a non-key column can scan the whole table. As of v7.8.0, you can [declare indexes](#declared-indexes) for frequent lookups.

### Unavailable Backend {#unavailable-backend}

As of v7.10.0, UltiTools does not start if it cannot use the backend named by `datasource.type`. Earlier versions started on JSON instead, which does not contain the data of the configured backend. UltiTools refuses to start in these cases:

- MySQL cannot be reached or rejects the login.
- `datasource.type` is `mysql`, but `mysql.enable` is `false`.
- The type is unknown or written in another letter case, such as `MySQL`.

If the type is `mysql`, UltiTools tries to connect three times, about one second apart. Each failed attempt logs `MySQL connection failed: <error>`. An attempt ends after `mysql.connectionTimeout` plus two seconds at the latest, so the default settings give up within about 17 seconds. A higher `mysql.connectionTimeout` extends each attempt: with the `30000` that files generated before 7.7.2 can contain, one attempt takes up to about 32 seconds. `0` removes the limit.

As of v7.10.0, a `mysql.*` value that the connection pool does not accept, such as a `connectionTimeout` of `100`, counts as a failed connection. If `mysql.enable` is `true` but another backend is selected, a failed connection is only logged, and UltiTools starts. SQLite files are opened on first use, so a file that cannot be opened does not stop UltiTools.

If the backend cannot be used, UltiTools disables itself. The server keeps running, but modules are not loaded and plugins that depend on UltiTools are not active, so what they provide, such as login protection, does not work. The console says so in three `SEVERE` messages (angle brackets stand for the actual values):

```text
UltiTools did not start. datasource.type in config.yml is '<configured>', but this data store cannot be used. Reason: <reason>
The server keeps running, but the modules and plugins that depend on UltiTools are not active. The protection they provide, such as login protection, is not in effect. Errors they report next about missing com.ultikits.ultitools classes have the same cause.
Fix config.yml or the database, then restart the server. datasource.type must be exactly json, sqlite or mysql. To start on the json store instead, set datasource.allow-json-fallback to true: json does not contain the data of the configured store, and what is written to it is not merged back later.
```

Correct `config.yml` or the database, then restart the server. A module update or new install that was applied at the refused start is rolled back at the next start, so run `/upm update` or `/upm install` again. For the effect on external plugins, see [Connection and disconnection](/guide/advanced/external-plugin-api#_3-connection-and-disconnection).

To start on JSON in this case, as earlier versions did, set `datasource.allow-json-fallback` to `true` in the UltiTools `config.yml`:

```yaml
datasource:
  type: mysql
  allow-json-fallback: true
```

The default is `false`. It also applies if an existing `config.yml` does not contain the key. Backends do not share data: records written to JSON are not copied to the configured backend later. Whenever UltiTools falls back to JSON, in earlier versions too, it logs two `SEVERE` messages (angle brackets stand for the actual values):

```text
Data store downgraded: datasource.type in config.yml is '<configured>', but '<actual>' is actually in use. Reason: <reason>
Player data will be read from and written to the '<store>' store. Data is not shared between backends - if this is not what you want, stop the server, fix config.yml and restart.
```

### Unreadable config.yml {#unreadable-config}

As of v7.10.1, UltiTools does not start if `plugins/UltiTools/config.yml` exists but its settings cannot be read. Earlier versions started on the default settings, so a server configured for MySQL started on an empty SQLite store and wrote new data there. UltiTools refuses to start in these cases:

- The file is not valid YAML.
- It does not contain `key: value` settings saved as UTF-8, for example because it was saved as UTF-16.
- It is empty (0 bytes), which a full disk or a power loss can cause.
- It cannot be opened, for example because the server has no read permission.
- It is a directory, or a link whose target does not exist.

UltiTools disables itself before it loads modules, and the server keeps running, as with an [unavailable backend](#unavailable-backend). The console names the file and the reason in English and Chinese. For invalid YAML it also gives the line and column; the mistake is there or above it. UltiTools does not change the file.

Fix the file or restore it from a backup, then restart the server. For the default settings, delete the file and restart. A missing file is created from the defaults, and a file with only comments or blank lines still starts on them.

If the missing file cannot be created, for example because the folder is read-only, UltiTools still starts on the default settings. As of v7.12.1, it logs a warning with the file, the reason and the data store type in use. Let the server's user write to the folder, or restore the file from a backup, then restart the server.

If the file cannot be read during `/ul reload`, UltiTools keeps the settings it is running with and reports the reason. Modules and external plugins are still reloaded. Fix the file, then run `/ul reload` again.

## Create Entity Class

### BaseDataEntity

Create a class that extends `BaseDataEntity<String>`, and use the `@Table` and `@Column` annotations to mark your entity class.

<<< @/../examples/src/main/java/com/ultikits/docs/data/UserData.java

::: warning Tables created from earlier versions of this example
Earlier versions stored a decimal `balance`. With the entity above, those rows read as a balance of `0` until you [fill the new column](#mysql-balance).
:::

The `UserData` example uses [Lombok](../quick-start#lombok) to generate its accessors, constructors, builder, and equality methods. Here is a complete entity without Lombok. Save it as `PlayerNote.java`:

```java
package com.example.mymodule.data;

import com.ultikits.ultitools.abstracts.data.BaseDataEntity;
import com.ultikits.ultitools.annotations.Column;
import com.ultikits.ultitools.annotations.Table;

@Table("my_module_player_notes")
public class PlayerNote extends BaseDataEntity<String> {
    @Column("note_text")
    private String text;

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }
}
```

Package `PlayerNote` in the owning module's JAR. During enable, UltiTools [registers the entity in the module's data scope](#entity-registration) by scanning the entire JAR for `@Table`; this scan does not register the entity as an IoC bean and is independent of `scanBasePackages`. As of v7.1.0, a module loaded from a class directory discovers entities only in its component scan packages (the main class's package and subpackages by default). As of v7.2.0, [discovery checks the class's code source](../advanced/ioc-container#automatic-scanning), so a same-named class resolved from a different location is not registered by the scan.

`BaseDataEntity<String>` declares an `@Column("id")` field. On `insert`, a null ID is filled through `setId` with a UUID string before `onCreate()`. In SQL, `id` is the primary key and is written from `getId()`; JSON uses `getId()` to key the entry and name its file. Do not redeclare the `id` field. If you override its accessors, ensure they report the same ID on write and read.

| Method | Description |
|--------|-------------|
| `onCreate()` | Called before the entity is first persisted |
| `onUpdate()` | Called before the entity is updated |
| `onDelete()` | Called before the entity is deleted |
| `onLoad()` | Called after the entity is loaded from the data store |
| `validate()` | Returns `true` by default; built-in operators do not invoke this entity validation hook automatically. |
| `isNew()` | Returns `true` if the entity has no ID |
| `copyWithoutId()` | Makes a shallow copy and clears its ID; the concrete entity class must implement `Cloneable`. |

The built-in operators call the hooks on these paths:

| Hook | Called by |
|------|-----------|
| `onCreate()` | `insert` and `insertAll`, on each entity, before its fields are written. As of v7.10.0 also `insertIfAbsent`, whether or not the row is then stored |
| `onUpdate()` | `update(entity)`, `updateAll`, `updateCounted(entity)` and `updateIf`, on the entity passed in, before its fields are written, whether or not a row is then written; as of v7.10.0 also `modify`, on the row your function edited, before each attempt to write it |
| `onDelete()` | `delById`, `deleteById` and the Query DSL's `delete()`, on the stored entity, before it is removed; not called when no row has the id |
| `onLoad()` | `getById`, `getAll`, `page`, and `getLike`, for each entity returned by those reads, `insertIfAbsent` for a row that already existed, and as of v7.10.0 also `modify`, before each run of your function, and `forEachBatch`, once for each row it reads. The Query DSL can filter or slice those results after loading. As of v7.8.0, for unordered SQLite and MySQL queries with no filters or only `eq`, `first()` calls the hook only for the returned entity and `count()` skips it. |

`update(column, value, id)`, `updateCounted(column, value, id)`, `del(conditions)`, and `exist(...)` call no entity lifecycle hooks.

### AuditableDataEntity

For entities that require audit tracking of creation and modification, use `AuditableDataEntity`:

<<< @/../examples/src/main/java/com/ultikits/docs/data/AuditEntry.java

In SQLite and MySQL, `AuditEntry` uses `audit_entry`, while the transaction example's `AuditLogEntity` uses `audit_log`. The two entities require different columns.

If you used `audit_log` for an earlier example, stop writes and back up the database before starting the updated module. Check the columns even if the table is empty. If only the `AuditEntry` columns (`action` and `details`) are present from the two sets, run `ALTER TABLE audit_log RENAME TO audit_entry`. If only the `AuditLogEntity` columns (`message` and `timestamp`) are present from the two sets, keep the table name.

If the table has both sets of columns, identify the `AuditEntry` rows and copy them to a separate `audit_entry` table with matching columns. Verify the copied data, then remove only those verified rows from `audit_log` by ID. Check that the row count in each table matches the original count for that entity.

For JSON storage, shut down the server normally and back up the data before updating the module. Move only the `AuditEntry` files from `audit_log/` to `audit_entry/` in the same parent directory. Leave `AuditLogEntity` files in `audit_log/`. After restarting, check that each entity can read its own records by ID.

`AuditableDataEntity<String>` extends `BaseDataEntity<String>` and automatically manages:

| Field | Type | Description |
|-------|------|-------------|
| `createdAt` | `LocalDateTime` | Entity creation timestamp (auto-set in `onCreate()`) |
| `updatedAt` | `LocalDateTime` | Last modification timestamp (updated in `onUpdate()`) |
| `createdBy` | `UUID` | User ID who created the entity (from thread-local context) |
| `updatedBy` | `UUID` | User ID who last modified the entity (from thread-local context) |

All four fields are pre-configured with `@Column` annotations and do not need to be declared in subclasses.

An insert sets `created_at` and `updated_at`; if a user is set on the current thread, it also sets `created_by` and `updated_by`. An entity update sets `updated_at` and, if a user is set, `updated_by`, leaving the creation time and user unchanged. UltiTools annotation commands set a player sender’s UUID on the thread executing the command and restore the previous value afterward. For other entry points, such as listeners or scheduled work, set the context yourself as shown below.

#### User Context Management

To track which user performed operations, set the current user before database operations:

```java
import com.ultikits.ultitools.abstracts.data.AuditableDataEntity;

UUID currentUserId = player.getUniqueId();
AuditableDataEntity.setCurrentUser(currentUserId);

try {
    DataOperator<AuditEntry> op = plugin.getDataOperator(AuditEntry.class);
    AuditEntry entry = AuditEntry.builder()
        .action("login")
        .details("Player signed in")
        .build();
    op.insert(entry);  // createdBy and updatedBy automatically set
} finally {
    AuditableDataEntity.clearCurrentUser();
}
```

::: warning Always clear the context
Use a try-finally block to ensure `clearCurrentUser()` is called, otherwise the ThreadLocal context persists across requests and may leak user identity.
:::

#### Utility Methods

`AuditableDataEntity` provides convenience methods for time-based queries:

| Method | Returns | Description |
|--------|---------|-------------|
| `getAge()` | `Duration` or `null` | Time elapsed since entity creation |
| `getTimeSinceUpdate()` | `Duration` or `null` | Time elapsed since last modification |
| `wasModified()` | `boolean` | Whether entity was modified after creation |

Example usage:

```java
AuditEntry entry = op.getById("some-id");
if (entry != null && entry.wasModified()) {
    System.out.println("Modified " + entry.getTimeSinceUpdate().getSeconds() + " seconds ago");
}
```

::: info Null-safety
`getAge()` and `getTimeSinceUpdate()` return `null` if the entity has not been persisted (missing `createdAt` or `updatedAt`). Always check for null before calling methods on the returned `Duration`.
:::

### @Table

`@Table.value` names the MySQL or SQLite table and the JSON directory holding the entity files. Use a stable, simple name such as `my_module_user_data`, with no SQL reserved word or path separator. MySQL tables share a database, so choose a name that does not collide with another plugin's tables.

### @Column

`@Column.value` specifies the column name, which can differ from the Java field name. Use the mapped column name in queries. `@Column.type` defaults to `VARCHAR(255)` and is used in the SQL table definition; it does not control JSON types. The SQL stores map annotated fields, including inherited fields, and store non-simple values as JSON text without querying inside them. JSON files use Gson's Java field names; the operator translates mapped column names to those fields. Ordinary JSON conditions can also query nested paths. For portable queries, use simple field types and mapped column names.

As of v7.14.1, opening a table can produce three warnings for module authors and external plugin developers. The checks leave the schema and data unchanged. Server owners should forward the warning to the author. Stop the server and back up the database before changing the schema manually.

- An unmapped SQL column marked `NOT NULL` without a default can block inserts. SQLite treats `DEFAULT NULL` as having no usable default. Before changing or dropping an old column, check that no other entity class uses it and migrate existing values.
- `java.util.Date` and its subclasses can lose milliseconds and time zone information in text. Use `long` epoch milliseconds for new timestamps and migrate existing data explicitly.
- SQL ignores fields without `@Column` that JSON can store. Add `@Column` for stored fields or mark temporary fields `transient`.

The checks for date types and missing `@Column` annotations include fields inherited from module or external plugin classes, including abstract classes. Each warning names the class that declares the field. Both checks skip framework base classes.

In UltiTools-API 7.7.1, SQLite and MySQL can write populated collections, maps, and nested objects as JSON text. Entity reads fail when the SQL reader passes that text to Gson as a string instead of decoding it as an array or object.

As of v7.7.2, SQLite and MySQL decode JSON text back into collections, maps, nested objects and Gson tree fields. On 7.7.1, use a mapped `String` and serialize and deserialize it yourself. For `JsonElement` or `JsonPrimitive`, verify old bare values such as `true` before resaving: that text may represent either a string or a JSON literal. New writes quote strings that would otherwise change type or value. Allow space for quotes and escapes, and widen existing MySQL columns separately where needed. On MySQL, use `MEDIUMTEXT` if `TEXT` is too small.

As of v7.7.2, JSON, SQLite and MySQL preserve explicitly stored nulls in reference fields, even when the field has an initializer. Missing properties in older JSON files and nulls for primitive fields leave the value Gson constructed. Supply a no-argument constructor if you rely on initializers. If an added SQL column contains `NULL` for existing rows, backfill the intended values rather than relying on a Java initializer.

On SQLite, the default `VARCHAR(255)` column has TEXT affinity, so a numeric field such as `int` or `long` is stored as text unless you declare a numeric column type. For tables you plan to query outside UltiTools, use a numeric type when defining new columns. For hand-written SQL against an existing default-typed column, use a numeric `CAST` when comparing or sorting values numerically; otherwise comparisons and sorting can use text order. The SQLite operator adds a numeric `CAST` based on the Java field type only for `WhereCondition` comparisons using `GREATER` or `LESS` on supported numeric fields; `EQUAL` does not get that cast. The query DSL evaluates `gt`, `lt`, `gte`, `lte` and `orderBy` on Java values in memory; `count()` reports the size of the resulting list.

### Money Columns {#money-columns}

Store money as a `long` in the smallest unit you use, such as cents, and declare the column as `BIGINT`. `UserData` above does this. Values read back unchanged on MySQL, SQLite and JSON, and adding or subtracting them is exact.

Do not store money as a `double`. Most decimal fractions have no exact `double` value: `0.1 + 0.7` gives `0.7999999999999999`. A player is then shown `0.80` but cannot spend `0.80`.

Convert only when you show or parse an amount:

```java
String shown = BigDecimal.valueOf(cents, 2).toPlainString();                // 1234 -> "12.34"
long parsed = new BigDecimal("12.34").movePointRight(2).longValueExact();   // throws on a fraction of a cent
```

Choose a rounding rule wherever you multiply or divide. `cents / 100`, for example, is 1% with the fraction of a cent dropped. Vault and [`EconomyUtils`](/guide/advanced/economy) use `double` amounts, so convert at that call and keep your own stored value in cents.

A `BigDecimal` field also works, but not the same way on every backend. These results were measured with UltiTools-API 7.9.0, MySQL 9.1.0 and SQLite 3.49.1:

| Backend and column | Value read back | `eq` and `gt` on the column |
|---|---|---|
| MySQL or SQLite, default `VARCHAR(255)` | Unchanged, including trailing zeros | `WhereCondition` and `Query` `eq` compare text: `gt` `9.75` does not find `10.00`, and `eq` `10` does not find `10.00` |
| MySQL, `DECIMAL(38,2)` | Rounded to two decimals; `100` reads back as `100.00` | Compares numbers |
| SQLite, `DECIMAL(38,2)` | Stored as floating point: `99999999999999.99` reads back as `99999999999999.98`, and `12.30` as `12.3` | Compares numbers, after the same loss |
| JSON, any declared type | Unchanged, including trailing zeros | Compares numbers as `double` |

If you need `BigDecimal`, keep the default text column and compare the values in Java with `compareTo`.

### @Index (experimental) {#declared-indexes}

As of v7.8.0, module authors and connected Paper plugins can declare non-unique indexes on an entity for SQLite and MySQL. JSON ignores the declarations. Modules that rely on this feature should set `api-version: 780`.

<<< @/../examples/src/main/java/com/ultikits/docs/data/Home.java

Use the mapped column names in index order. Here the first index supports lookups by `owner_id`, and the second supports lookups by `world` and `owner_id` together. Each index adds storage and write costs. For uniqueness, see [`@Unique`](#unique-constraints).

For numeric lookups on MySQL, declare a numeric column first, for example `@Column(value = "lvl", type = "INT") int level`. Comparing the default `VARCHAR(255)` to a number converts each row, so `WhereCondition.eq("lvl", 77)` cannot use that index to locate rows. The framework warns and builds the index anyway. It never changes existing column types. SQLite casts numeric columns for `GREATER` and `LESS`, so a plain column index cannot locate the range. The query DSL evaluates `gt`, `lt`, `like`, `in` and `orderBy` in memory, where database indexes cannot help those operations.

Put each `@Index` directly on the `@Table` class. Subclasses do not inherit index declarations. The default name is stable for the table and ordered columns. An explicit name can contain up to 64 ASCII letters, digits or underscores and must start with a letter or underscore. SQLite index names must be unique across the database. To reuse a manual index with the same ordered columns, specify its `name`. A different name creates a second index.

The first operator open adds missing columns and builds missing indexes synchronously, blocking the calling thread. Doing this on the main thread pauses the server. Other writes may wait for locks. For scale, on one machine SQLite took 1.8 seconds for 6 million rows and MySQL took 4.5 seconds for 1 million. Open operators at startup (for example, in `onEnable`). Schedule large upgrades in a maintenance window. Avoid first opens in commands, event handlers or transactions.

SQLite has no fixed time limit for an index build. MySQL needs room for the full key, up to 1,020 bytes per default `VARCHAR(255)` under `utf8mb4`. For a large composite key, choose narrower columns when designing the table. Use a bounded scalar column for lookups on `TEXT` or `JSON` data.

Ordinary creation failures log a warning naming the table and columns and leave the operator usable. If SQLite cannot roll back to a savepoint, the framework throws an exception. Abort the transaction. `mysql.socketTimeout` limits individual socket reads (30 seconds by default). The whole call can take longer. A connection timeout skips the remaining indexes for this open, but MySQL may still finish the current build. A build in progress may be absent from `SHOW INDEX`. Before retrying manually, confirm that the original statement has finished, then check `SHOW INDEX FROM travel_homes`. On the next start, the operator reads the current indexes and skips a matching name and column order. A conflicting name produces a warning and leaves the existing index intact. Removing the annotation leaves the index in place.

### @Unique (experimental) {#unique-constraints}

As of v7.10.0, `@Unique` allows one row for each combination of values in the listed columns. It works on SQLite, MySQL and JSON, for modules and connected external plugins:

```java
@Table("blocked_players")
@Unique({"player_uuid", "blocked_uuid"})
public class BlockedPlayer extends BaseDataEntity<String> {
    @Column("player_uuid")
    private String player;

    @Column("blocked_uuid")
    private String blocked;
}
```

An insert or update that would store a second such row stores nothing and throws `UniqueConstraintException`. You do not need to look for the row first:

```java
try {
    blocks.insert(block);
} catch (UniqueConstraintException e) {
    player.sendMessage("Already blocked.");
}
```

`e.columns()` returns the columns of the constraint. The exception extends `DataAccessException`. Repeat the annotation to declare more than one constraint.

SQLite and MySQL use a unique index. On MySQL the rule therefore also holds between servers that share the database. JSON checks each write under the table lock and compares it with every row, so large JSON tables take longer to write.

#### Existing Rows {#unique-existing-rows}

Adding `@Unique` to an entity can meet a table that already repeats a combination. The framework then does not open the table and never changes or deletes a row. The module that declares the entity does not load. For an external plugin, `UltiToolsAPI.connect(this)` throws. Other modules are not affected.

The error lists the repeated values with the row IDs, up to 20 rows, and the total number. Tell your users what to do in your release notes: stop the server, back up the data, delete or change the rows they do not want to keep, and start the server again.

The table also stays closed if the database cannot create the index for another reason, such as an index that is too long. This differs from `@Index`, which only logs a warning. The index is built when the module loads or the plugin connects, so a large table delays that start.

#### Which Values Are the Same {#unique-comparison}

| Values | SQLite, JSON | MySQL |
|--------|--------------|-------|
| `null` in one of the columns | Never compared, so any number of rows | Never compared, so any number of rows |
| `Bob` and `BOB` | Different, except in a SQLite column declared `COLLATE NOCASE` | The same under the default `utf8mb4_unicode_520_ci` |
| `Bob` and `Bob` with a trailing space | Different | The same under the default collation |

On MySQL and SQLite the collation of the column decides. For the same result on every backend, store UUIDs, or normalize text before you store it.

Declare `type = "DOUBLE"` for a `double` field in `@Unique`. A SQLite column of the default type keeps only 15 significant digits, so nearly equal numbers can count as the same.

#### Limits {#unique-limits}

A MySQL index holds up to 3,072 bytes. Three columns of the default type `VARCHAR(255)` fit and four do not. For more columns, declare shorter types such as `@Column(value = "player_uuid", type = "VARCHAR(36)")`. MySQL cannot use `TEXT`, `BLOB` or `JSON` columns in `@Unique`.

Put `@Unique` directly on the `@Table` class. Subclasses do not inherit it. Removing the annotation leaves the index in the database. Drop the index yourself when the rule no longer applies.

For one column you can also keep `@Column(value = "code", type = "VARCHAR(64) UNIQUE")`. That applies only when the table is created or MySQL adds the column, and JSON ignores it. `@Unique("code")` also protects existing tables and JSON. If the column already has a unique index, `@Unique` uses it.

### SQL Schema Upgrades

In UltiTools-API 7.7.1, SQLite and MySQL create a table from the entity only when the table is absent. Adding `@Column("world") String world` leaves existing tables unchanged. Old rows can still be read. A missing column supplies no value for that field, so its value depends on how Gson constructs the entity. Inserts, full-entity updates, and queries that refer to the missing column fail.

As of v7.7.2, opening an operator checks for missing mapped columns and adds them. The database account must be allowed to add columns; if an addition fails, opening the operator fails and reports the table and column. As of v7.9.0, the operator reads the table again after a failure and still opens if another server sharing the database has added the column. Existing columns are never renamed, changed or dropped. Make a new column nullable or specify a SQL `DEFAULT` for existing rows in `@Column(type = ...)`; a Java initializer is not a SQL default. On SQLite, schema initialization joins an active transaction for the same store and rolls back with it.

As of v7.10.0, opening an operator on MySQL also compares existing columns with the entity. If a column is narrower than its `@Column` type, for example `TEXT` where the entity now declares `LONGTEXT`, the log shows one warning with the exact `ALTER TABLE` statement. The framework never runs it, because changing a large table can lock it for a long time and cannot be undone. The server owner stops the server, backs up the table and runs the statement. The statement replaces the column's own character set, collation, default and nullability, so first compare it with `SHOW CREATE TABLE` and add what you want to keep. It leaves out `UNIQUE`, because the existing index stays. If you widen a column in an update of your module or plugin, say so in your release notes. The comparison covers text, binary, integer, decimal and floating-point types of the same kind. It reports a column only when the declared type holds everything the column can hold and more. Changes such as `INT` to `VARCHAR`, `INT` to `INT UNSIGNED` or `VARBINARY` to `BINARY` are not reported. Before widening `FLOAT` to `DOUBLE`, read [Existing MySQL balance columns](#mysql-balance). SQLite does not enforce declared lengths and never warns.

When MySQL refuses a value because it is too long or out of range, the message of the `DataAccessException` names the table and the column as of v7.10.0. Retrying the same value cannot succeed.

If you add columns yourself, for example when the server account lacks permission, stop writes and back up the database first. On a copy, add the missing column with a database tool or JDBC, backfill values as needed and verify existing rows and new writes before repeating the change on production. With no active transaction, close a connection acquired through `JdbcTransactionManager.getConnection()` after use. In an active transaction, the manager owns its connection. MySQL implicitly commits `ALTER TABLE`.

As of v7.7.2, new MySQL tables use `utf8mb4_unicode_520_ci`. Existing tables retain their collation. Check index limits (the default `VARCHAR(255)` primary key can take 1,020 bytes) and the 65,535-byte row limit when choosing column widths. Use a type such as `MEDIUMTEXT` for 20,000 four-byte characters. Before converting an existing table, back it up, check for unique key collisions under the new collation, and schedule downtime for a possible rebuild. For a planned conversion, substitute the table name in `ALTER TABLE table_name ROW_FORMAT=DYNAMIC, CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_520_ci;`.

#### Existing Balance Columns {#mysql-balance}

The `UserData` example first mapped `balance` to `FLOAT` and later to `DOUBLE`. It now maps `balance_cents` to `BIGINT`. UltiTools adds the new column when it opens the table but does not fill it. Existing rows then read as `0`. On MySQL and SQLite, `updateIf` with that `0` as the expected value does not match them. On JSON it does match.

To keep the balances, stop the server, back up the database and run these statements on a copy before you install the new version. They work on MySQL and SQLite:

```sql
ALTER TABLE user_data ADD COLUMN balance_cents BIGINT;
UPDATE user_data SET balance_cents = ROUND(balance * 100) WHERE balance_cents IS NULL;
```

Check the results against trusted records, then repeat the steps on the live database. Do this before the new version runs, because any row it saves first gets a balance that started from `0`. The old `balance` column can stay; the entity ignores it. On JSON there is no SQL step: keep the old `balance` field mapped next to the new one until your module has converted every record. If the entity no longer maps `balance`, the first write to a record permanently removes its old value from the file.

A `FLOAT` column on MySQL has already lost digits, and converting it does not restore them. In a test on MySQL 9.1.0, a stored `1234567.89` became `123456788` cents.

The first version of the example mapped a Java `double` to a single-precision `FLOAT`. In a MySQL 9.1.0 test with Connector/J 9.2.0, reads returned about six significant digits. For example, the driver returned `100000.0` after the application wrote `99999.99`. Updating the annotation leaves existing columns unchanged.

If you keep a decimal column instead of moving to cents, change `FLOAT` to `DOUBLE`. Doing so can expose the approximation already stored in `FLOAT`. In the same test, a balance that read as `12.34` before conversion read as `12.34000015258789` afterwards. Conversion cannot recover lost digits.

Module authors and external plugin developers who shipped the earlier mapping should include the affected table name and balance precision rules in their release notes. Each server operator manages the table in their own MySQL database. Before migrating it, pause writes, back up the database and test on a copy. For the original `user_data` table, run the first statement on the copy. If balances use two decimal places, use the second statement to preview rounding.

```sql
ALTER TABLE user_data MODIFY balance DOUBLE;
SELECT id, balance, ROUND(balance, 2) AS proposed FROM user_data;
```

The `SELECT` previews rounded values without updating any rows. Compare them with trusted records before applying any corrections. In the test, `12.34000015258789` rounded to `12.34`, but `1234567.89` became `1234567.875` after conversion and rounded to `1234567.88`. Resolve discrepancies and verify new writes on the copy before repeating the tested migration on the live database.

## CRUD Operations

UltiTools encapsulates a semantic CRUD operation API. You only need to call the corresponding method to complete the addition, deletion, modification and query of the data.

### DataOperator

A module calls `getDataOperator(Class<T>)` on its loaded `UltiToolsPlugin` instance. This example uses `UserData` packaged with the module:

<<< @/../examples/src/main/java/com/ultikits/docs/data/UserDataService.java

The complete caller for `PlayerNote` goes in `PlayerNoteStore.java` in the same package:

```java
package com.example.mymodule.data;

import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.interfaces.DataOperator;

public class PlayerNoteStore {
    private final DataOperator<PlayerNote> notes;

    public PlayerNoteStore(UltiToolsPlugin plugin) {
        this.notes = plugin.getDataOperator(PlayerNote.class);
    }

    public String addNote(String text) {
        PlayerNote note = new PlayerNote();
        note.setText(text);
        notes.insert(note);
        return note.getId();
    }

    public PlayerNote findNote(String id) {
        return notes.getById(id);
    }
}
```

Create `new PlayerNoteStore(this)` from the owning module after the framework has assigned its data scope, not in the module constructor. Pass the ID returned by `addNote` to `findNote`; it returns `null` if no record has that ID. Use the operator within the owning plugin's lifetime; do not pass it from an old module instance to its replacement. See [`UltiToolsPlugin#getDataOperator`](https://github.com/UltiKits/UltiTools-Reborn/blob/v7.2.0/src/main/java/com/ultikits/ultitools/abstracts/UltiToolsPlugin.java#L729).

As of v7.7.2, when two callers request the same SQLite or MySQL operator for one module or external plugin, a caller can receive `DataAccessException` while the other initializes it. Retry after initialization finishes if the store is still open. If initialization failed, the next lookup starts a new attempt.

### Entity Registration {#entity-registration}

As of v7.8.0, entity discovery still checks the entire JAR of a module or connected external plugin. It skips loading classes whose bytecode rules out `@Table`. These classes no longer contribute to `ULTI-6017` or the warning at more than 1,000 candidates during entity discovery. If the scanner cannot inspect a class file, it still tries to load the class. Component scanning can report separate failures.

- On enable, the framework automatically registers loadable `@Table` classes packaged in the module's own JAR. If an entity your module owns is in a separate library JAR, add it with `@UltiToolsModule(additionalEntities = {UserData.class})` on the main class. The automatic scan still runs.
- An ordinary Paper plugin calls `UltiToolsAPI.connect(this)` in `JavaPlugin.onEnable()`. The framework scans the plugin's own JAR; to include an owned entity in a library JAR, use `UltiToolsAPI.connect(this, UserData.class)` instead. After connecting, call the static `UltiToolsAPI.getDataOperator(this, UserData.class)`; do not construct an `UltiToolsPlugin`. Call `UltiToolsAPI.disconnect(this)` when the plugin disables. See the [External Plugin API](../advanced/external-plugin-api).
- If either additional-registration mechanism names an entity that belongs to another known plugin, registration throws `PluginModuleException` with `ENTITY_NOT_OWNED` (`ULTI-3010`). The module fails to load; `UltiToolsAPI.connect` wraps that cause in `IllegalStateException`. This is a registration error, before any operator lookup. Use its exposed service or the `EventBus`, not its data operator.

As of v7.2.0, UltiTools reserves entities before constructing components. A `connect` call from an initializer cannot claim an entity already reserved by the plugin being loaded. A failed load, unload or disconnect releases that data scope's claim. Another plugin can claim an entity in a shared library once no scope of the previous owner remains; unloading a superseded module does not release the replacement's claim. An entity defined in another plugin's own JAR still cannot be claimed through `additionalEntities`.

If the caller has a data scope but the requested class is not registered in it, the operator lookup throws `DataAccessException` with `ENTITY_NOT_OWNED` (`ULTI-3010`). The message from `getMessage()` depends on ownership and how the caller was loaded (placeholders are replaced by their values):

- Known owning module: `Entity <fully-qualified class name> belongs to module '<owner>', not '<requesting plugin>' -- use <owner>'s exposed service or the EventBus instead.`
- No known owning module and neither class-directory case below applies: `Entity <fully-qualified class name> is not registered to '<requesting plugin>' -- use the owning module's exposed service or the EventBus instead.`

As of v7.1.0, an unregistered `@Table` entity with no known owner gets a more specific message if it is in the entry class's compiled output directory but outside every scan package and its subpackages:

- Module: `Entity <fully-qualified class name> is not registered to '<requesting plugin>'. In a class directory, automatic discovery covers only these scan packages and their subpackages: <scan packages>. A module JAR is scanned in full. Add the class to @UltiToolsModule(additionalEntities = {<simple class name>.class}), keeping existing entries, or move the entity under one of the listed scan packages.`
- External plugin: `Entity <fully-qualified class name> is not registered to '<requesting plugin>'. In a class directory, automatic discovery covers only <entry package> and its subpackages; this entity is outside that package. Use UltiToolsAPI.connect(plugin, <simple class name>.class) or move the entity under <entry package>.`

The module message lists all scan packages, separated by commas. The message does not change which entities are discovered or registered. Explicit registration and moving the class are options for your own entities, not ways to claim another plugin's entity. There is no scan-package advice for a module loaded from a JAR or for an entity in a separate output directory such as `target/test-classes`.

Check that the class can load, has `@Table`, and is packaged or explicitly registered with the caller. A module instance without a scope also gets `ULTI-3010`, but with a different message. An external plugin that has not connected gets `IllegalStateException`: `Plugin <plugin name> is not connected to UltiTools`. See [Exception Handling](../advanced/exception-handling) for error codes and formatted messages.

### Insert

```java
UserData entity = UserData.builder()
    .playerName("test")
    .balanceCents(4200) // 42.00
    .build();
dataOperator.insert(entity);
```

`insert` is not an upsert: a duplicate ID fails the SQL insert, whereas JSON keeps the existing entry. Use `update` to change an existing entry.

#### Choosing the ID to Keep Rows Unique {#business-key-id}

As of v7.10.0, [`@Unique`](#unique-constraints) keeps other columns unique on every backend, and rows that already have random IDs can keep them. Without `@Unique`, only the ID is unique on every backend. If your code then searches by another column and inserts a row with a generated ID when it finds none, two calls at the same time can each insert a row. To avoid that without `@Unique`, build the ID from whatever makes the record unique:

| One row per | ID |
|---|---|
| Player | `playerId.toString()` |
| Player and target player | `playerId + "_" + targetId` |
| Player and home name | `playerId + "_" + homeName.toLowerCase(Locale.ROOT)` |

Set it with `setId` before `insert`. A second insert with the same ID never creates a second row, but the backends report it differently:

| Backend | `insert` when the ID exists |
|---|---|
| MySQL, SQLite | Throws `DataAccessException` (`ULTI-3008`); the stored row is unchanged |
| JSON | Returns normally; the stored row is unchanged and your values are not saved |

After an insert, do not assume that your values are the stored ones. [`PlayerSettingsService`](/guide/advanced/player-cache#caching-stored-data) handles both cases: it looks the row up again after a `DataAccessException`, then writes the changed column by ID.

Choose IDs that behave the same everywhere:

- Join the parts with `_`, not `:`. JSON uses the ID as a file name, and Windows does not allow `:` there. JSON refuses `/` and `\` on every system. See [JSON Entity Ids](/guide/advanced/transactions#json-entity-ids).
- Lowercase any name in the ID and check it before use; ASCII letters, digits, `-` and `_` are safe on every backend. With the default MySQL collation, `Base`, `base` and `báse` are the same ID; SQLite and JSON on Linux keep them apart.
- Leave out anything that can change, such as a player's name. An ID cannot be updated.

#### Moving Existing Rows to Chosen IDs {#moving-to-chosen-ids}

Choosing the ID protects only the rows you insert that way. Rows that already have random IDs keep them, `getById` with the new ID does not find them, and existing duplicates stay. UltiTools does not merge or rename them.

To move a table, stop all servers that write to it and back it up. The copying needs a running module, so do it once on a single server with no players online. Read and insert with the old entity class, which still maps the column that identifies the player, such as `player_id`. For each player or other key, decide which duplicate to keep, copy its values to a new entity instance with the chosen ID, and insert that. Delete the old rows only after you have checked the new ones, then switch to the new entity class. Use a new instance because SQLite and MySQL [refuse to insert a loaded one under another ID](#update).

As of v7.7.2, SQLite and MySQL write string IDs literally. Typed conditions and single-column updates use the same value representation as entity writes; you can still pass stored text directly. Old escaped IDs remain unchanged. If they need repair, stop writers and back up first, check stored IDs against trusted originals and test for collisions under the database collation. Rename only confirmed keys and their references in a transaction and verify lookups before committing.

As of v7.7.3, SQLite and MySQL bind a `java.util.UUID` passed to `update(column, value, id)` or `WhereCondition` for a mapped `String` field as `uuid.toString()`. On earlier versions, pass `uuid.toString()` explicitly to avoid MySQL write or lookup errors. Upgrading does not retry failed writes or repair damaged rows.

As of v7.9.0, SQLite and MySQL bind a `Character` as text, both for mapped `char` and `Character` fields and for arguments to `update(column, value, id)` and `WhereCondition`. On earlier versions MySQL rejects these writes on UTF-8 tables, including the ones the framework creates, so map the field as a `String` there. A `latin1` table accepted them but stored Java-serialized bytes that cannot be read as a character. Back up such a table and correct those values with SQL.

MySQL drops trailing spaces from `CHAR` columns. As of v7.9.0, the framework reads such an empty value back into a character field as a space. If the column uses a NO PAD collation such as `utf8mb4_0900_ai_ci`, `eq`, `exist`, `del` and `updateIf` do not match that space. Use `VARCHAR(1)` or the framework's default collation if you compare spaces. Conditions on MySQL follow the column's collation, so `'a'` can also match `A`.

### Insert if Absent

As of v7.10.0, `insertIfAbsent(entity)` stores a row unless its ID is already stored, and reports what happened. It works on JSON, SQLite and MySQL. When several callers insert the same new ID at once, only one of them gets `CREATED`, also across servers that share a MySQL database.

```java
InsertResult<Account> result = accounts.insertIfAbsent(account);
switch (result.outcome()) {
    case CREATED -> giveStarterBalance(result.row());
    case EXISTED -> useAccount(result.row());
    case UNKNOWN -> logger.warning("Read the account again: " + result.failure());
}
```

| Outcome | Meaning | `row()` |
|---------|---------|---------|
| `CREATED` | This call stored the row. `created()` is `true` only here. | The entity you passed |
| `EXISTED` | A row with this ID was already stored. Nothing was written. | A copy read from storage |
| `UNKNOWN` | The MySQL connection was lost before the answer arrived. The row may be stored now or shortly afterwards. | Throws `DataAccessException` |

After `UNKNOWN`, read the row again before you act on it. A row that you find then does not tell you which caller stored it. Any other failure throws `DataAccessException`, and the call stored nothing.

Only the ID decides whether a row exists. A conflict in [`@Unique`](#unique-constraints) columns throws `UniqueConstraintException`. To keep one row per player, use the player's UUID as the ID.

On MySQL, the ID column's collation compares IDs. By default it ignores letter case and accents, so `steve` and `Steve` are the same ID. The returned row keeps the ID that was stored, which can differ from the one you passed.

Inside a transaction, a lost connection throws instead of returning `UNKNOWN`, so that the transaction rolls back. `CREATED` becomes final when the transaction commits.

On MySQL, a transaction that gets `EXISTED` locks that row until it ends. If two transactions do this and then both write the row, one of them fails with a deadlock and throws `DataAccessException`. Let the exception leave the transaction, and then run the whole transaction again.

A `DataOperator` implementation outside the framework that does not implement this method throws `UnsupportedOperationException`.

Modules that use `@Unique`, or call `insertIfAbsent`, `modify`, `deleteById` or `updateCounted(column, value, id)`, must declare an `api-version` of at least `71000`. Connected external plugins need UltiTools 7.10.0 or later on the server.

### Query

Using `WhereCondition`:

```java
List<UserData> list = dataOperator.getAll(
    WhereCondition.builder()
        .column("player_name")
        .value("test")
        .build()
);
```

Or get a single entity by ID:

```java
UserData entity = dataOperator.getById("some-id");
```

As of v7.3.0, `DataOperator.findById(id)` returns `Optional.ofNullable(getById(id))`: the same record when found, or `Optional.empty()` when no record matches. Lookup errors still propagate. Both modules and external plugins connected through `UltiToolsAPI.connect(this)` can use it on their own data operators.

For `findById` and the `WhereCondition` factory methods, module authors must declare `api-version` of at least `730` in the module descriptor. Connected external plugins need UltiTools 7.3.0 or later installed on the server; keep the Paper API version in their own descriptor.

Get all entities:

```java
List<UserData> all = dataOperator.getAll();
```

Pagination:

```java
List<UserData> page = dataOperator.page(1, 10); // page 1, 10 per page
```

::: warning Unfiltered JSON pagination
JSON returns an empty list from `page(int, int)`, whereas MySQL and SQLite query with `LIMIT ? OFFSET ?`. For portable pagination, supply a real condition or slice `getAll()`; do not pass `WhereCondition.empty()` to substitute for an unfiltered page, because SQL `page` rejects it.
:::

### Going Through a Whole Table {#table-batches}

`page` returns rows in no fixed order, so rows can be missed or repeated while the table changes. `getAll()` loads the whole table at once. As of v7.10.0, use `forEachBatch(size, action)` for jobs such as interest, leaderboards or deleting expired rows:

```java
accounts.forEachBatch(128, batch -> {
    for (Account account : batch) {
        if (account.isExpired()) {
            accounts.delById(account.getId());
        }
    }
    return true; // return false to stop early
});
```

Batches hold at most `size` rows and follow the order of the primary key. Everything runs on the calling thread, so call it from an asynchronous task. SQLite and MySQL hold no connection while your code runs. If you call `forEachBatch` inside a transaction, the transaction stays open until the whole table is done, so open a short transaction inside the action instead.

This is not a consistent snapshot. A row that exists for the whole call is visited exactly once. A row inserted or deleted meanwhile may or may not be visited. Another writer can change a row after its batch was read, so write back with `updateIf` or update single columns instead of saving the entity you were given.

On SQLite, `forEachBatch` throws `DataAccessException` before the first batch if the table holds a row without an id. Opening such a table logs a warning that counts those rows. A custom operator that does not override the method loads everything with `getAll()` first.

Both modules and external plugins connected through `UltiToolsAPI.connect(this)` can call it on their own data operators. Module authors must declare `api-version` of at least `71000`. Connected external plugins need UltiTools 7.10.0 or later installed on the server.

::: tip Query DSL
Use the [fluent Query DSL](./query-dsl) to chain conditions:

```java
UserData entity = dataOperator.query()
    .where("player_name").eq("test")
    .first();
```
:::

As of v7.7.2, a failed SQLite or MySQL query in `exist(conditions)`, `exist(entity)` or equality-only `Query.exists()` throws `DataAccessException` with the SQL cause. An entity with a null ID still returns `false` without a query. If an action depends on there being no row, defer it until a successful retry confirms absence.

### Update

Update a single field:

```java
dataOperator.update("player_name", "newName", entityId);
```

Update by entity object:

```java
try {
    entity.setPlayerName("newName");
    dataOperator.update(entity);
} catch (IllegalAccessException e) {
    // handle or rethrow
}
```

This overload declares `throws IllegalAccessException`, so the calling method must declare or catch it.

As of v7.7.2, `update(column, value, id)` accepts only non-key fields; on SQL backends use a mapped column. To change an ID, insert a new row using an unused ID, verify the insert, then delete the old row. Back up and reconcile any JSON file whose non-null ID does not match its filename before reopening the table.

As of v7.14.1, single-column updates and their counted form reject values they detect cannot be read back, such as an unknown enum name. They throw `DataAccessException` (`ULTI-3007`) without writing. Pass the field’s own type. SQL checks cannot predict all driver or database conversions. JSON updates honor `@SerializedName`.

As of v7.14.1, when reading from SQLite or MySQL, the framework loads the stored column value into a `@Column` field renamed with `@SerializedName`. You can keep existing `alternate` names. SQL reads no longer require the Java field name in `alternate`. Check code that relied on the field’s default value, as it now receives the stored value. As with unrenamed fields, SQL `NULL` sets a reference field to `null`. If a stored value cannot be converted to the field’s type, the entire read (including `getAll`) fails with `DataAccessException`.

For entity classes annotated with `@JsonAdapter`, the framework still passes Java field names to the adapter. If it delegates to Gson’s default adapter, you must still include the Java field name in `alternate` for each renamed field.

In v7.14.0 and earlier, if `alternate` omitted the Java field name, a read could return the field’s default value or another field’s value. The next full-row save could then overwrite the original value. Upgrading cannot recover overwritten values.

An unknown enum name reads as `null`. Saving the row with that field still null preserves the name. On SQL, use the same instance and database. A copy can overwrite the name. To clear it, call `update(column, null, id)` and read the row again. If a write rolls back or its condition fails, reread the entity before saving again. Also reread it before deleting and reinserting a JSON row after clearing the field. Reusing the old instance can lose the original name on SQL or restore it on JSON. When renaming an enum constant, annotate the constant with `@SerializedName(value = "NEW", alternate = "OLD")`.

This protection excludes nested values and custom `@JsonAdapter` mappings on the field, enum or entity. JSON skips the row in a `@Unique` check involving this null field. If duplicates result, a version recognizing the name cannot open the table until you correct them.

As of v7.7.2, SQLite and MySQL use the stored key for entity updates and existence checks on instances loaded or inserted in the same data source and table. Query deletes use the key captured before `onLoad()`. Use a fresh instance to copy a loaded row under a different key; reinserting the loaded instance under another key is refused. Insertion uses `getId()`, and rollback restores any previous binding. Unbound instances use `getId()`; explicit ID arguments select that ID. Repair legacy rows with missing stored keys before updating or deleting them.

Entities returned by reads are detached from storage, and later changes to the object passed to `insert` do not change stored data. Write field changes back explicitly.

`update(entity)` and `updateAll` write every mapped column. A stale entity can overwrite another writer’s changes. Use [`modify`](#modify) to edit the latest row or `update(column, value, id)` to change one column.

`update(T)`, `update(column, value, id)`, `delById`, and `updateAll` reject a null ID with `DataAccessException`. `updateAll` checks all input entities before writing.

Updating an ID that does not exist does not insert a new record. SQL logs `Update of table '<table>' matched no row with id '<id>'; nothing was written.`; JSON uses `entry` instead of `row`. Use `updateCounted(entity)` for the update count:

```java
if (dataOperator.updateCounted(entity) == 0) {
    // The row was deleted by another writer: nothing was written.
}
```

A `DataOperator` implementation outside the framework that does not override `updateCounted` is counted by whether a row with the id exists before its `update`.

`updateCounted(entity)` writes every mapped column, so it can put back an old value of a column that another writer has just changed. As of v7.10.0, `updateCounted(column, value, id)` writes one column and returns the count. A row that already holds the value counts as written.

```java
int changed = friends.updateCounted("favorite", true, friendId);
```

As of v7.7.2, if startup reports that a legacy SQLite row without a usable stored key has a derived ID already held by another row, back up the database before cleanup. Verify on the backup that a direct condition matches only the intended row. Use that condition with `del(WhereCondition...)`, not a deletion addressed by the conflicting derived ID.

### Modify a Row Safely {#modify}

As of v7.10.0, `modify(id, change)` reads a row, lets your function edit it, and writes it only if no other writer changed the row in between. If one did, it reads the row again and runs your function again. Module authors and external plugin developers call it on the same `DataOperator`.

```java
ModifyResult result = accounts.modify(accountId, account -> {
    if (account.getBalanceCents() < priceCents) {
        return false; // nothing to write
    }
    account.setBalanceCents(account.getBalanceCents() - priceCents);
    return true;
});
if (result == ModifyResult.WRITTEN) {
    // the money is taken: give the item here
}
```

Unlike [`updateIf`](#conditional-update), there are no conditions to list. Every column mapped with `@Column` is compared with the value that was read, and text is compared by its exact characters. On SQLite and MySQL the comparison and the write are one statement, so this also holds between servers that share a MySQL database.

:::warning The function can run more than once
Only read and edit the row inside the function. Send messages, give items and write other rows after `modify` returns.
:::

| Result | Meaning |
|--------|---------|
| `WRITTEN` | The changed row was written. |
| `UNCHANGED` | Your function returned `false`. Nothing was written. |
| `MISSING` | No row has this ID. Nothing was written. |
| `CONTENDED` | Other writers kept changing the row. Nothing was written. Tell the player to try again. |

- **Attempts.** Outside a transaction, `modify` makes up to 10 attempts without waiting in between. Inside a transaction it makes one, because a second read there can return the same old values. On SQLite, `CONTENDED` in a transaction can also mean that another connection has written a different row since the transaction's first read, or is writing one now. Later writes in that transaction can then fail too. [`writeTransaction(...)`](../advanced/transactions#reading-before-writing) prevents this, because it holds the write lock from the start.
- **MySQL `FLOAT` columns.** A `FLOAT` value does not reliably equal the value read from it, so `modify` throws `DataAccessException` before it runs your function if the entity maps a `FLOAT` column. Use `DOUBLE` or `DECIMAL`.
- **Other values that cannot be compared.** If a stored value does not equal what was read from it, `modify` throws `DataAccessException` and names the column instead of retrying. Nothing was written.
- **Hooks.** `onLoad()` runs after each read and `onUpdate()` before each write.
- A `DataOperator` implementation outside the framework that does not implement it throws `UnsupportedOperationException`.

#### Inside a transaction {#modify-in-transaction}

`CONTENDED` is a result, not an exception. If the transaction then returns normally, everything it wrote before is committed. To start over, throw an exception so that the transaction rolls back, and then run all of it again:

```java
for (int attempt = 0; attempt < 3; attempt++) {
    try {
        accounts.transaction(() -> {
            requireWritten(accounts.modify(buyerId, account -> {
                account.setBalanceCents(account.getBalanceCents() - priceCents);
                return true;
            }));
            requireWritten(accounts.modify(sellerId, account -> {
                account.setBalanceCents(account.getBalanceCents() + priceCents);
                return true;
            }));
        });
        return true;
    } catch (StartOverException again) {
        // nothing was stored, so running all of it again is safe
    }
}
return false;

private static void requireWritten(ModifyResult result) {
    if (result != ModifyResult.WRITTEN) {
        throw new StartOverException(); // your own unchecked exception: rolls back the first change too
    }
}
```

### Conditional Update

`updateIf(entity, expected...)` writes only if the stored record matches every expected condition and reports whether it wrote. It writes back the whole mapped entity, not just the fields in the conditions. The example assumes the account maps only `balance_cents` besides its ID; if it maps other mutable columns, check their previous values too to avoid overwriting concurrent changes from a stale snapshot.

```java
Account read = dataOperator.getById(accountId);
long seen = read.getBalanceCents();
read.setBalanceCents(seen + amountCents);
boolean written = dataOperator.updateIf(read,
    WhereCondition.builder().column("balance_cents").value(seen).build());
if (!written) {
    // Another writer changed the row first: read it again and decide again.
}
```

On MySQL and SQLite the check and the write are one `UPDATE ... WHERE id = ? AND <conditions>` statement. The atomic check also holds across servers sharing a MySQL database; do not share a live SQLite file. On the JSON backend the check and the write run together under the table lock; a JSON store belongs to one server. The conditions mean what they mean in `getAll(WhereCondition...)`.

`updateIf` returns `false`, and writes nothing, when no row with the entity's id matches every condition. It throws `DataAccessException` when the id is `null`, when a condition is `null`, when a condition names a column the entity does not map with `@Column`, or when a condition's value is `null` under a comparison other than the default `EQUAL`, on every backend. A `null` expected value under the default comparison means `IS NULL` (JSON: the field is absent or JSON null), so a compare-and-set against a column that was still unset when you read it misses when another writer has filled it in the meantime; this meaning belongs to `updateIf` alone ([#640](https://github.com/UltiKits/UltiTools-Reborn/issues/640)). A `DataOperator` implementation outside the framework that does not implement it throws `UnsupportedOperationException`.

Numeric `EQUAL` on a default MySQL text column and on JSON can match neighbouring integers beyond ±9,007,199,254,740,992 (2^53). An `updateIf` precondition can therefore match a value different from the one read. Do not use such numbers as exact compare-and-set (CAS) tokens. On MySQL declare `type = "BIGINT"` for exact integral equality; on JSON the condition-evaluation map has already converted numbers to `double`, so declaring a numeric column type does not restore exact matching.

### Numbers That Cannot Be Stored {#non-finite-numbers}

As of v7.14.1, a conversion failure in SQLite or MySQL, including an out-of-range value in a directly mapped `byte` or `short` field, fails the entire read with `DataAccessException` (`ULTI-3007`). It names the table, row and, when known, field. Check the cause and repair the value in the database or with `update(column, value, id)`, which does not read the row. If you need to delete the row, use `del` with a condition on `id`. `deleteById` reads the row and fails.

As of v7.10.1, every write refuses NaN and infinities on SQLite, MySQL and JSON. It throws `DataAccessException` with `DATA_ENTITY_INVALID` (`ULTI-3007`) before anything is stored, and the message names the table, the row and the field. If one entity of an `insertAll` or `updateAll` has such a number, no row is written. Check a computed number with `Double.isFinite` first.

The rule also covers finite numbers that the field would read back as an infinity: `1e39` in a `float` field, or `new BigDecimal("1e400")` in a `Map<String, Object>` or `List<Object>`. Fields of the type `BigDecimal`, `BigInteger`, `Number` or `JsonElement` keep such a number.

A row that already holds an infinity, for example from an earlier version, throws the same error when it is read. Replace the value with `update(column, value, id)`. If two fields of a JSON row hold one, write a complete entity with `update(entity)`.

### Delete

Delete by ID:

```java
dataOperator.delById(entityId);
```

As of v7.10.0, `deleteById(id)` also reports whether this call removed a row. When several callers delete the same row, only one gets `true`:

```java
if (!homes.deleteById(homeId)) {
    // No row had this ID, or another caller removed it first.
}
```

Delete by condition:

```java
dataOperator.del(
    WhereCondition.builder()
        .column("player_name")
        .value("test")
        .build()
);
```

### WhereCondition

`WhereCondition` is used to specify the query condition.

```java
WhereCondition.builder().column("somecol").value(someval).build();
```

`column` is the mapped column name and `value` is the value to compare. `comparison` defaults to `Comparison.EQUAL`. Multiple conditions are combined with AND.

As of v7.3.0, modules and connected external plugins can use these factories in place of the builder. They use the same comparison and validation rules:

| Factory | Comparison |
| --- | --- |
| `WhereCondition.eq(column, value)` | `EQUAL` |
| `WhereCondition.gt(column, value)` | `GREATER` |
| `WhereCondition.lt(column, value)` | `LESS` |
| `WhereCondition.contains(column, value)` | `INCLUDE` |
| `WhereCondition.startsWith(column, value)` | `STARTSWITH` |
| `WhereCondition.endsWith(column, value)` | `ENDSWITH` |

For `gt` and `lt` on a numeric field, pass a number of the field's type, not numeric-looking text. For example, in a default MySQL text column, `"10"` is compared as text and sorts before `"2"`. The three text factories match literally, not as `getLike` patterns.

#### Numbers and Enums on String Fields {#string-operands}

These rules cover non-key text columns. ID operands use `toString()`. Columns declared as `JSON` keep their earlier bindings.

As of v7.8.0, MySQL, SQLite and JSON use `Number.toString()` for finite numbers passed to `update(column, value, id)` or `WhereCondition` on a text column mapped to a Java `String`. This applies to modules and connected external plugins. The integer `7` becomes `"7"`, `7.0` becomes `"7.0"` and both signs of floating-point zero become `"0.0"`. `BigDecimal.toString()` preserves scale, including the two decimal places in `"7.00"` and the negative scale in `"1E+7"`. Pass `"007"` directly to preserve leading zeros.

**Check existing MySQL and SQLite data before upgrading.** If an earlier version wrote a number directly into a text column mapped to `String` with a call such as `update("label", number, id)`, repeating that number in `eq` or `del` can miss the row and `updateIf` can return `false`. Check `double` and `float` values with an absolute value at least `1e7` or strictly between `0` and `1e-3`. For example, both stores wrote `0.0005` as `"0.0005"`. The operand is now `"5.0E-4"`. For the `1e-5` and `1e15` examples below, MySQL previously wrote `"0.00001"` and `"1e15"`, respectively. After upgrading, find rows by their old text, for example with `getAll(WhereCondition.eq("label", "12345678"))` on MySQL. Verify each row and rewrite it by ID with `update("label", 12345678.0, row.getId())`.

| Argument | Earlier MySQL text | Earlier SQLite text | As of v7.8.0 |
| --- | --- | --- | --- |
| `12345678.0` | `"12345678"` | `"12345678.0"` | `"1.2345678E7"` |
| `new BigDecimal("1E+7")` | `"10000000"` | `"1E+7"` | `"1E+7"` |

SQLite previously widened `float` to `double`, kept only 15 significant digits and used its own scientific notation. The table shows how new writes change. Existing rows keep their spelling. Pass the old text directly to find them, for example `WhereCondition.eq("label", "0.100000001490116")`.

| Argument | Earlier SQLite text | All three backends as of v7.8.0 |
| --- | --- | --- |
| `0.1f` | `"0.100000001490116"` | `"0.1"` |
| `0.1 + 0.2` | `"0.3"` | `"0.30000000000000004"` |
| `1e-5` | `"1.0e-05"` | `"1.0E-5"` |
| `1e15` | `"1.0e+15"` | `"1.0E15"` |

With labels `7`, `007`, `7.0`, `10`, `9`, `1`, `true` and `abc`, `del(WhereCondition.lt("label", 10))` now removes only `007` and `1`. Previously, MySQL in strict mode failed to convert the nonnumeric text and deleted nothing. Check the same condition with `getAll` before using `del` or `updateIf`. For numeric comparisons, use a numeric Java field and corresponding numeric column, and convert any existing data separately.

Enum arguments use the Gson name, including any name specified by `@SerializedName`. If `Mode.OPEN.toString()` returns `"Mode OPEN"` and Gson writes `"OPEN"`, existing SQLite text stays `"Mode OPEN"` after the upgrade. Find those rows with `WhereCondition.eq("label", "Mode OPEN")`, verify them and call `update("label", Mode.OPEN, row.getId())` on each one to rewrite it. MySQL still uses the column collation for case and accents.

#### Comparisons

`EQUAL` tests equality, and `GREATER` and `LESS` are strict comparisons.

- `INCLUDE`, `STARTSWITH` and `ENDSWITH` match the value literally as text on every backend: `%`, `_`, `!` and `\` are ordinary characters, not wildcards or escapes. For `Query#like`, see the [Query DSL](./query-dsl).
- [`getLike`](#getlike) is a separate method with different pattern and validation rules.
- For the three literal `WhereCondition` comparisons, letter case and accents follow the backend: SQLite ignores the case of ASCII letters only; MySQL compares using each column’s collation. Both `utf8mb4_unicode_520_ci` (new tables since 7.7.2) and the older `utf8mb3_general_ci` ignore case and accents (`é` matches `e`); JSON compares exactly.
- `GREATER` and `LESS` on a `byte`, `short`, `int`, `long`, `float` or `double` field (or its wrapper) compare numbers of the field's type on SQLite and JSON. Pass the value as a number of that type (`10`, not `"10"`): on MySQL a string value compares as text, so `"10"` sorts below `"2"`. On SQLite the typed comparison holds also in a column left on the default `VARCHAR(255)` type, with 64-bit integer precision, and a stored value compares the way it reads back: a `float` `0.1f` is neither greater nor less than `0.1f`. That read-back comparison applies to a value that is a finite number; a number beyond `double` range and any text are compared as bound. An infinite or NaN value is refused (see "Null and non-finite condition values" below).
- On MySQL a numeric field left in a default text column compares in double precision, exact up to ±9,007,199,254,740,992 (2^53) and approximate beyond. Declare a numeric column `type` such as `BIGINT` where exact results matter. On JSON the values are compared as `double`, also approximate beyond 2^53.
- Known limitations: on SQLite a `double` in a default column is stored with 15 significant digits, so `1/3.0` reads back and compares as `0.333333333333333`; declare `type = "DOUBLE"` to keep every digit. Non-numeric text written by hand into a numeric field's column compares on SQLite as its leading number (`'abc'` as 0, `'12abc'` as 12), while JSON compares it as text. On SQLite a number that agrees with a stored `float` to 15 significant digits but differs after them (for example a whole number of 10^15 or more such as `(1L << 53) + 1`, or a decimal with 16 or more significant digits) compares as equal to it, in a default and in a `REAL` column; pass a `float` value for a `float` field.

#### Null and non-finite condition values

`getAll`, `exist`, `page`, `del` and `updateIf` refuse a condition whose value is `null` (under any comparison) or an infinite or NaN `Double` or `Float` on SQLite, MySQL and JSON alike: they throw `DataAccessException` with `DATA_ENTITY_INVALID` (`ULTI-3007`) before anything is read, deleted or written. The one exception is `updateIf` with a `null` value under `EQUAL`, which means `IS NULL`. `del(WhereCondition.empty())` is refused the same way on every backend ([#815](https://github.com/UltiKits/UltiTools-Reborn/issues/815), [#696](https://github.com/UltiKits/UltiTools-Reborn/issues/696)). Check a value with a null check or `Double.isFinite` before building the condition.

#### getLike {#getlike}

`getLike(column, value, likeType)` uses `DataOperator.LikeType.START` for a prefix, `END` for a suffix, and `CONTAINS` for a substring. The built-in backends interpret the same arguments differently:

| Backend | Pattern and matching |
|---|---|
| MySQL | SQL `LIKE` uses `value%`, `%value`, or `%value%`, respectively. `%` in `value` matches zero or more characters and `_` matches one. The framework supplies no `ESCAPE` clause and does not escape the value; MySQL applies its own escape rules (including its default backslash escape) and collation. |
| SQLite | The same SQL patterns and wildcards apply. Without an `ESCAPE` clause, backslash is literal. With SQLite's default `LIKE` behavior, ASCII letters match regardless of case; non-ASCII letters are case-sensitive. |
| JSON | Uses Java's `startsWith`, `endsWith`, or `contains`, respectively. Matching is case-sensitive; `%`, `_`, and backslash are literal. The operator resolves a mapped column name or reads the supplied Java field path (dot-separated for nested fields), converts a non-null value to text with `toString()`, and skips missing or null values. Numeric fields are matched as text. For example, JSON matches the integer `15` as `15.0`, so a suffix of `5` does not match; it does match in SQL when the value is represented as `15`. |

On MySQL and SQLite, the pattern is bound as a JDBC parameter, but the `column` argument goes into the SQL as supplied, without the `WhereCondition` check against the entity's `@Column` mappings. Pass only a column name fixed by your code or selected from a fixed allowlist; never pass user input as `column`. An unknown name that the database rejects causes `DataAccessException` with `DATA_OPERATION_FAILED` (`ULTI-3008`) and `getMessage()` equal to `Failed to query with LIKE`. A null `column` is not rejected: it becomes the SQL `NULL` operand, which matches no rows. JSON does not check the column against the mappings either: a missing path, or a `null` or empty path, gives no matches.

Do not pass `null` for `value` or `likeType`. SQL converts a null `value` to the text `null` when building its pattern (for example, `%null%` for `CONTAINS`); it does not search for SQL `NULL`. A null `likeType` throws `NullPointerException` before executing SQL. On JSON, a null `value` or `likeType` throws `NullPointerException` only when a row has a non-null value at the requested path; otherwise the method returns an empty list. An empty string is not rejected: it becomes a match-all pattern for non-null values on SQL and matches any non-null resolved value on JSON.

For literal prefix, suffix, or substring matching across backends, use `WhereCondition` with `STARTSWITH`, `ENDSWITH`, or `INCLUDE` instead; case and accent handling still depends on the backend. See the [shared SQL implementation](https://github.com/UltiKits/UltiTools-Reborn/blob/v7.2.0/src/main/java/com/ultikits/ultitools/interfaces/impl/data/AbstractRelationalDataOperator.java#L635-L655) and the [JSON implementation](https://github.com/UltiKits/UltiTools-Reborn/blob/v7.2.0/src/main/java/com/ultikits/ultitools/interfaces/impl/data/json/SimpleJsonDataOperator.java#L1320-L1325).

### Transactions

For operations that need to succeed or fail together, see the [Transactions](/guide/advanced/transactions) guide.

::: tip MySQL and SQLite run this block in one JDBC transaction
MySQL and SQLite run the callback in one JDBC transaction.
JSON stages the callback’s writes and commits them as one transaction.
:::

```java
dataOperator.transaction(() -> {
    dataOperator.insert(entity1);
    dataOperator.insert(entity2);
    // Both inserted or none
});
```

On the JSON backend, a transaction begun by `transaction(...)` locks each table at its first read or write, so a read-modify-write inside it cannot lose an update; a read inside it can wait, at most 5 seconds, for another transaction that holds the table. In a `@Transactional` method at the default isolation, read-modify-write uses `updateIf` or `isolation = REPEATABLE_READ` instead; see [JSON Transaction Behavior](/guide/advanced/transactions#json-transaction-behavior).

A transaction whose own failure path fails never ends in an implicit commit ([#634](https://github.com/UltiKits/UltiTools-Reborn/issues/634)): when its rollback or its commit fails, the connection is discarded (a HikariCP pool evicts it) instead of being switched back to auto-commit, which would commit it, and the framework never retries the commit. What is stored afterwards depends on where the failure happened:

- When the action fails and the rollback succeeds, nothing is stored.
- When a SQLite or MySQL rollback fails, including the real rollback an outer commit performs for a rollback-only transaction, the framework issues no commit.
- When the commit throws `UnexpectedRollbackException` because the transaction was marked rollback-only, the transaction was rolled back and none of its writes is stored, on every backend.
- When a SQLite or MySQL commit itself fails (`TRANSACTION_FAILED`, thrown as `CommitOutcomeUnknownException` as of v7.10.0), the outcome is unknown: the database may have applied the commit before its acknowledgement was lost, for example on a dropped MySQL connection, and discarding the connection cannot undo that. Code that must not apply a write twice, such as a payment or a reward, re-reads the data or uses `updateIf` before trying again. See [When a Commit Fails](/guide/advanced/transactions#commit-outcome-unknown).
- On JSON, a commit that fails commits nothing.

The caller gets the original exception, or `UnexpectedRollbackException` for a rollback-only transaction. An `Error` thrown inside `transaction(...)` rolls the transaction back (the JSON engine discards the staged writes) and is rethrown as the same instance.

## Several Servers on One Database {#several-servers}

Several servers can use the same MySQL database. A SQLite file or a JSON data folder belongs to one server.

### Server ID

`CommonUtils.getUltiToolsUUID()` in `com.ultikits.ultitools.utils` returns an ID you can store to record which server wrote a row. It is a string of 32 hexadecimal digits without hyphens.

- UltiTools creates it on the first start, or on the first call if that comes earlier, and keeps it across restarts and updates. It is the `uuid` field of `.ultikits/credentials.json` in the server root. That file also holds the UltiCloud credential, so do not copy or log its content.
- The method throws `IOException` if the file cannot be read or written, or exists but is not a valid JSON document. It never replaces a damaged file with a new ID. Without an ID, do not start the work that depends on it.
- Every call reads the file. Call it once at startup and keep the value.
- It is not the server ID that `/ulticloud status` shows. UltiCloud assigns that one when the server is linked. An unlinked server has only the ID described here.

#### Copied server folders

If you copy a whole server folder, both servers have the same ID, and each treats the rows of the other as its own. The class below finds this without comparing clocks. Every start writes a random value to the row of its server ID. If the value changes while the server runs, another server with the same ID has started:

<<< @/../examples/src/main/java/com/ultikits/docs/shared/ServerMark.java

<<< @/../examples/src/main/java/com/ultikits/docs/shared/DuplicateServerCheck.java

Only the server that started first sees the change. When `replaced()` returns `true`, stop the work that depends on the ID and log an error that names the ID.

To repair it, stop the copy, delete the `.ultikits` folder in the copy only, and start it again. It gets a new ID and is no longer linked to UltiCloud. Run `/ulticloud login` there if you want to link it. Pending `/upm` installs, updates and removals of the copy are lost with the folder, so request them again. Rows the copy already wrote keep the old ID and cannot be told apart from those of the original.

### Work That Only One Server May Do

Let the database decide which server gets a row, and do the work only if this server got it. Reading the row and then writing it is not enough: two servers can both read "free" before either writes. [`updateIf`](#conditional-update) checks and writes in one statement:

<<< @/../examples/src/main/java/com/ultikits/docs/shared/PendingReward.java

<<< @/../examples/src/main/java/com/ultikits/docs/shared/RewardClaims.java

A module passes `getDataOperator(PendingReward.class)`, an external plugin passes `UltiToolsAPI.getDataOperator(this, PendingReward.class)`. If several servers can create the same row, give it a fixed ID. The second `insert` then fails instead of adding a second row.

#### Crash during the work

If the server stops between the claim and `delivered = true`, the row stays claimed and no other server takes it. Nobody can tell from the row whether the delivery ran. Choose for each kind of work:

- Must not happen twice, such as giving an item: leave the row and let a person check it. `unfinished()` lists the rows of this server.
- May happen twice, such as sending a notice: repeat the rows of `unfinished()` at startup, before claiming new ones. A copied server repeats rows that the original is still working on. `replaced()` cannot prevent this, because the server that starts last always gets `false`. Use this only for work that can really run twice, also at the same time.
- Changes only the same database: put the claim and the change into one [transaction](#transactions). A crash then undoes both, and any server can take the row again.

A server that is removed for good leaves its claimed rows behind. Release them by hand.

#### No time limits on claims

UltiTools has no lease, which is a claim that expires after some time. The example has none either, because an expired claim does not prove that its holder has stopped:

- The clocks of two servers can differ, so one server may consider a claim expired while the other still relies on it.
- A server can pause, for example during a long tick or a virtual machine snapshot, and continue its work after the claim has expired and another server has taken the row.

In both cases the work runs twice. If you build a lease yourself, use it only for work that may be repeated.

## JSON Storage Trade-offs

As of v7.7.2, JSON loads only regular files with the exact `.json` suffix. Keep backups under a different suffix, and use real directories and regular files rather than symbolic links for tables, rows and journals. A missing table directory is allowed; if an existing directory cannot be listed, restore access before reopening. Only recorded deletes remove row files, including when you call `gc()`. If a write would replace an unreadable row, stop the server, repair or move that file, then restart and retry.

- On Windows and macOS, durability covers a server-process crash, not loss of the last whole commits after power loss or an OS crash. Choose storage and backups for the guarantee you need; do not infer a cross-platform power-loss guarantee from Linux behavior.
- A changed commit forces its journal synchronously on the committing thread, often the server main thread. Disk contention, including world saves, can therefore add tick latency; account for this when choosing JSON for frequent transactions.
- Windows move retries do not extend to deletion: a held file fails that flush and the next flush tries again. Check failures and remove the external lock rather than assuming the 150 ms move retry covers every file operation.
- Directly constructing an operator gives it a separate identity and a sibling `<table folder>.ultitools-journal`; a common parent folder does not group separately constructed operators into one transaction. Use framework-managed operators for one plugin's coordinated tables.
- Same-thread `REQUIRES_NEW` and `NOT_SUPPORTED` work does not wait for its suspended caller's thread-owned table locks. If both write the same key, the outer commit can replace the inner value; do not treat suspension as independent locking of that key.
- JDBC and JSON timeouts differ: an exhausted JDBC budget still permits a statement with a one-second query timeout; JSON rejects a post-deadline operation and marks rollback-only. A waiting JSON read also uses the `JSON write failed ...` lock-error prefix. Handle the failure and rollback state, not the word “write” as proof that the call was a write. See [Timeout Configuration](/guide/advanced/transactions#timeout-configuration).
- JSON keeps raw `<id>.json` names, with no versioned portable encoding or automatic migration. Windows-forbidden characters can be valid on Linux. Check existing IDs before moving data; do not delete entries to get around the restriction.
- Case-only ids collide on case-insensitive filesystems. The device-name check does not universally forbid `COM0` or `LPT0`, and support by every Windows tool/provider is not promised. Prefer UUID ids; do not assume character checks alone make arbitrary names portable.

### Unreadable Rows (experimental) {#unreadable-rows}

If a JSON row file cannot be read, UltiTools logs its path and skips it. `getById` then returns `null` and queries omit the row, exactly as if it did not exist. As of v7.9.0, `DataOperator.unreadableIds()` returns the ids of these rows as an immutable set.

As of v7.14.1, a JSON row is unreadable if a number falls outside the range of a `byte`, `short`, `int` or `long` field, even inside collections and nested objects. The framework truncates fractions toward zero before checking the range. Keep the file. Updates write nothing and inserting the same ID throws `DataAccessException`. Stop the server and correct the number or restore the version that wrote it. Check stored ranges before narrowing a field.

If a lookup returns `null`, check `unreadableIds()` before creating a row with that ID.

```java
// id is a String
Account account = accounts.getById(id);
if (account == null) {
    if (accounts.unreadableIds().contains(id)) {
        throw new IllegalStateException("Account " + id + " exists but could not be read");
    }
    accounts.insert(new Account(id, startingBalance));
}
```

This check works when you look rows up by id. The set holds string ids, so if your id is another type, such as a `UUID`, compare with `id.toString()`; `contains(uuid)` compiles but is always `false`. If you look them up by another column, such as a player UUID stored in its own field, the ids do not tell you which player a file belongs to. In that case, do not create a row while `unreadableIds()` is not empty.

UltiTools reads a table once, when its operator is first obtained. An id stays in the set until the server owner stops the server, repairs or moves the file, and restarts. As of v7.12.1, it also leaves the set when [another entity class of the same table](#json-shared-tables) repairs or deletes the row. Until then, inserting under that id throws `DataAccessException`, and deleting it leaves the file in place. SQLite, MySQL and custom operators that do not override the method always return an empty set, which does not mean that every row was readable.

Both modules and external plugins connected through `UltiToolsAPI.connect(this)` can call it on their own data operators. Module authors must declare `api-version` of at least `790`. Connected external plugins need UltiTools 7.9.0 or later installed on the server.

### Several Entity Classes on One Table {#json-shared-tables}

Map each `@Table` value to one entity class. Two classes use one table when a copy of a module [replaces the running one](/guide/advanced/player-cache#player-data-replacement), because each copy has its own class. As of v7.12.1, a JSON table of a module or connected external plugin has one set of rows, however many entity classes use it. In earlier versions each class has its own rows.

- A save of a whole row writes the fields of the saving class. Fields that only the other class has stay as they are. If both classes store the same field, the value stored last counts.
- `update(column, value, id)` changes only that field. With a deeper path such as `settings.color`, the whole top-level field `settings` is replaced with what the saving class sees. Members inside it that only the other class knows are lost.
- A row that is deleted and inserted again starts without the fields of the other class.
- After a restart only one class uses the table. Its first save of a row drops the fields that it does not have.

JSON stores a field under its Java name, not under its column name. If a new version renames the Java field and keeps the column, the two classes do not share the value. Give the new field both names:

```java
@Column("trades")
@SerializedName(value = "tradeCount", alternate = "trades")
private int tradeCount;
```

The new class then reads the value stored last by either class. The old class reads the last value stored under its own field name. If the new version keeps the Java name and changes the column, both classes still share one value.

The [compatibility notes](https://github.com/UltiKits/UltiTools-Reborn/blob/v7.12.1/COMPATIBILITY.md#data-and-storage-7121) list the remaining limits of a table that two classes use.

## Operating JSON Storage

Each plugin’s JSON tables have a hidden `.ultitools-journal` folder beside them. Committed transactions are written there and forced to disk before `commit` returns; recovery replays them into the table files. For a module it is `plugins/UltiTools/data/<module name>/.ultitools-journal`; for an external plugin it is `data/.ultitools-journal` inside the plugin’s data folder. See [JSON Transaction Behavior](../advanced/transactions#json-transaction-behavior).

As of v7.0.0, periodic JSON flushes use the asynchronous scheduler and wall-clock time. `datasource.flushRate` is in seconds: a positive value sets the period, a missing value or `0` uses `10` seconds, and a negative value disables periodic flushing. In that case, UltiTools logs one startup warning with the configured value and tells you how to restore periodic flushing: set a positive interval in `config.yml` and restart the server. Normal shutdown still attempts a final checkpoint. Restart after changing this value.

- Run one server process per data folder. Two servers must never use the same `plugins` data folder at the same time.
- As of v7.14.0, the framework [saves copies of the data by itself](#data-snapshots). The next three points apply to backups that you make yourself.
- Back up with the server stopped, or with a file system snapshot that captures the whole data folder at one instant (for example with ZFS, Btrfs or LVM). Do not copy the files one after another while the server runs, even with the journal included: the backup can then hold half of a transaction, and start-up does not report it.
- Keep the `.ultitools-journal` folder with the table folders in every backup. A copy such as `cp dir/*` skips folders whose name starts with a dot.
- To restore, stop the server and replace the whole folder with the plugin's JSON data by the one from the backup, including `.ultitools-journal`. It is `plugins/UltiTools/data/<module name>` for a module and `<plugin data folder>/data` for an external plugin. Do not copy the backup over the present files: a journal that stays behind is replayed at the next start and puts newer changes into the restored data.
- Never delete `.ultitools-journal`, not even after a crash: it holds commits that are not yet in the table files.
- After a crash, start the server once before you edit any JSON data file by hand: the start replays the journal and would overwrite the edit.
- A damaged newest journal record after a power cut usually means the disk or its controller did not honour flush requests. The plugin's JSON data stays closed until you move the named file out of the journal folder and restart the server. A module that obtains its data operators while it loads is refused at that start. Only a plugin that first requests its data after it has loaded recovers at its next request, without a restart. As of v7.10.0, a module or plugin with an `@Unique` entity opens its data while it loads or connects, so it is refused at that start.
- One entity file that keeps failing to move (for example, a file another program keeps locked) stops every flush of that plugin from emptying the journal: records accumulate, start-up recovery takes longer, and each failed flush is reported in the server log.
- On Windows, a journal file move that another program (an antivirus scanner, an indexer, a backup tool) briefly holds is retried for at most 150 ms before the commit fails.
- A JSON data folder whose ids contain `<`, `>`, `:`, `"`, `|`, `?` or `*` cannot be copied from Linux to Windows: Windows cannot create those files. Data whose ids differ only in letter case cannot be moved to Windows or to a default macOS volume either: the files collide. If a journal record holding such an id reaches a Windows server, start-up keeps that plugin's JSON data closed and names the record: apply it on the Linux server that wrote it, or move it out of the journal folder and lose its changes.
- New ids are checked when they are created, and existing files are never renamed; see [JSON Entity Ids](/guide/advanced/transactions#json-entity-ids). A standard UUID string is a portable id; lowercase letters, digits, `-` and `_` are safe only if the id is not a Windows device name (`con`, `nul`, `aux`, `prn`, `com1`–`com9`, `lpt1`–`lpt9`). Do not key entities by player names (`Con` and `Nul` are valid names). An existing id the rules refuse keeps working for reads, `update` and delete, but deleting it and inserting it again is refused: replace it with `update`.

## Data Snapshots {#data-snapshots}

As of v7.14.0, UltiTools saves checked copies of the data it stores, so that a server owner can go back after a damaged file or a bad update. It works for modules and connected external plugins alike, and you call nothing.

| Kind | When it is saved | How many are kept |
| --- | --- | --- |
| Daily | While the server runs, if the last one is at least 24 hours old. The first check comes 5 minutes after startup | 3 |
| Before a change of version | Before the framework opens the data of a module, a plugin or itself whose version changed | 2 for each module or plugin |

The copies are in `plugins/UltiTools/snapshots/`, in one folder each. A `-daily` folder contains all data that was opened since the server started. An `-upgrade` folder contains only the data of one module or plugin; after a change of the framework version, each of them gets its own. To restore several modules together, use one `-daily` folder, or the `-upgrade` folders of the same start if each of these modules has one. A folder also contains `snapshot.json` with the time, the versions and the number of rows of each table, and `RESTORE.txt` with the steps to restore it. If a data file is damaged, empty or missing later, the last good copy of it is kept longer than the numbers above. After a change of `datasource.type`, the last good copy of the data in the old storage stays until the server owner deletes it.

### Limits {#data-snapshots-limits}

- Only data that UltiTools stores is saved: SQLite and JSON data reached through `DataOperator` and the framework's own services. Files that your module or plugin writes itself are not included. Neither are worlds, inventories and other plugins. With JSON storage, folders with `.json` files that a plugin keeps beside its tables are copied too.
- MySQL data is not saved. After a change of version, the log gives a `mysqldump` command for the next update.
- The snapshots use about 5 times the size of the data, and 6 times while one is being saved. Good copies that are kept longer and folders that were renamed come on top of that. Nothing is saved if the data is larger than 1 GB (for a daily snapshot all data together, before a change of version that of the one module or plugin), or if the free disk space is less than twice the data.
- Restoring is done by hand, with the server stopped, by following `RESTORE.txt`. `UltiTools.db` contains the framework's own data, such as [owed items](./items#owed-items) and [player toggles](../advanced/player-toggles). Restoring it takes all of that back together.
- Snapshots are on the same disk as the data. They do not replace a full backup of the server, kept elsewhere.
- The panel's file manager cannot open `plugins/UltiTools/snapshots`, and no setting allows it. Copy a snapshot from the server itself.
- If the framework goes back to 7.13.1 and then to 7.14.0 again, and the version of a module or plugin stays the same, no further copy is saved before its data is opened. The daily snapshot is still saved.

Server owners turn snapshots off with `snapshots.enabled: false` in the framework's `config.yml` and `/ul reload`. This also turns off the log line with the `mysqldump` command. Existing snapshots stay. To keep one for good, rename its folder.

### Notes for Developers {#data-snapshots-developers}

- Give each release its own version. A changed JAR with the same version, such as a `-SNAPSHOT` build, is not recognized as an update, and neither is a module or plugin that is replaced while the server runs. No copy is saved before a change of version either if a module opens its data for the first time while the server stops.
- The daily snapshot covers data that was opened since the server started. Data that is used for the first time later in the day is in the next one.
- Opening the data waits for the copy when the version changed. The first start after an update can take longer with large data. With JSON storage, a call of `flush()` also waits while the data of your module or plugin is copied.
- Do not open the SQLite file that the framework manages with a connection of your own. A file that does not use write-ahead logging is left out of the daily snapshot.
- Snapshots are saved on a real server only, not in the [in-process tests](../advanced/testing) of the test kit.

## Stored Items

As of v7.0.0, `ItemStackUtils` writes Base64-encoded Paper item bytes. It still reads legacy Bukkit object streams and accepts line-wrapped Base64. The five public methods remain available: `serializeItems`, `deserializeItems`, `serializeItem`, `deserializeItem`, and `isValidSerialized`. The array reader preserves empty slots as `null`; the single-item reader can return `null` for either an empty slot or a failed read. Read only trusted server data. A conversion failure logs `Failed to serialize ItemStack array` or `Failed to deserialize ItemStack array` at `SEVERE` and returns `null`. As of v7.10.0, use the [`OrThrow` variants](./items#or-throw) to tell damaged data from nothing stored before you replace an inventory.
