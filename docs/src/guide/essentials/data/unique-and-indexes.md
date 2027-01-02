---
description: "Keep a combination of columns from repeating with @Unique, and make queries by a column faster with @Index. Both annotations go on the entity class."
---

# Unique Rows and Indexes

`@Unique` makes sure that a combination of columns does not repeat. `@Index` makes queries by a column faster. Both annotations go on the entity class:

<<< @/../examples/src/main/java/com/ultikits/docs/storage/PlayerHome.java

Here a player cannot have two homes with the same name, and looking up homes by world is faster. The annotations take column names. Both are still experimental and may change.

## Unique Constraint <Badge type="info" text="7.10+" /> {#unique}

If an insert or update would create a duplicate, nothing is written and it throws `UniqueConstraintException`:

<<< @/../examples/src/main/java/com/ultikits/docs/storage/PlayerHomes.java#add

You do not need to check first. The rule also holds when several servers share one MySQL database. JSON compares every write with all rows, so writes to a large table become slower.

For several rules, repeat the annotation. `e.columns()` tells you which columns broke the rule. On SQLite and MySQL, a repeated ID also throws this exception, and then it returns `[id]`.

### Existing Duplicates {#existing-rows}

If you add `@Unique` to an entity that you have already released, the table of a server owner may already have duplicates. UltiTools then does not open the table and changes no row. Your module is not loaded. In an external plugin, `UltiToolsAPI.connect(this)` throws an exception.

The log lists the repeated values and the IDs of the rows, up to 20 rows. Tell server owners in your release notes to stop the server, back up, delete or change the extra rows, and start again.

A table with `@Unique` is opened as soon as the module loads or the plugin connects. If the database cannot be reached or the index cannot be created, the module is not loaded either.

### Which Values Are the Same {#same-values}

| The values of two rows | SQLite, JSON | MySQL |
|---|---|---|
| One of the columns is `null` | Not a duplicate | Not a duplicate |
| `Bob` and `BOB` | Different | The same by default |
| `Bob` and `Bob` with a space at the end | Different | The same by default |

To get the same result on all three, store UUIDs, or turn names into lower case and remove spaces before you store them. Give `double` columns `type = "DOUBLE"`. Otherwise SQLite may treat two very close numbers as the same.

### Limits {#unique-limits}

- A MySQL index has at most 3,072 bytes. A default `VARCHAR(255)` column takes up to 1,020 bytes, so three columns fit at most. For more columns, use a shorter type such as the `VARCHAR(36)` above.
- On MySQL you cannot use `TEXT`, `BLOB`, and `JSON` columns.
- The annotation counts only for the class it is on. Subclasses do not inherit it.
- If you remove the annotation, the rule stays in the database. When you no longer need it, ask the server owner to drop that index.

## Index <Badge type="info" text="7.8+" /> {#index}

Without an index, a query by anything but the ID looks at the whole table. Add `@Index` to columns that you often use in `eq` conditions.

If one query uses two `eq` conditions, put both columns in the same annotation, for example `@Index({"world", "player_id"})`. That index also serves queries by `world` alone, but not by `player_id` alone.

- Every index takes space and makes writes slower. Add one only for queries that you really use often.
- JSON ignores `@Index`.
- To look up numbers on MySQL, the column needs a number `type`. Otherwise the index cannot be used, and the log has a warning.
- In [`query()`](../query-dsl#where-it-runs), conditions other than `eq` and sorting run in memory and use no index.

The index is created when the table is first opened, and the calling thread waits for it. That can take a few seconds for a large table, so get the operator at start-up, not when a player runs a command.

### Other Rules for Indexes {#index-rules}

- If an index cannot be created, there is only a warning, and the table still works. This is different from `@Unique`.
- If the table already has the same index, created by hand, write its name in `name`. Otherwise a second one is created. A name has at most 64 characters, only English letters, digits, and underscores, and does not start with a digit. On SQLite, it must be unique in the whole database.
- If an index with this name exists but has other columns, UltiTools logs a warning and keeps the existing one.
- Subclasses do not inherit `@Index`. If you remove the annotation, the index stays in the database.
