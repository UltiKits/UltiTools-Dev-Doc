# Query DSL

This page describes the query API as of v7.0.0. See the [7.0.0 release notes](../release-notes/7.0.0) for an overview.

`DataOperator#query()` creates a fluent query builder.

## Basic Usage

In a module, get the operator with `plugin.getDataOperator(HomeEntity.class)`. The entity must be registered to that module’s data scope. In a standalone Paper plugin, use `UltiToolsAPI.getDataOperator(this, HomeEntity.class)` after a successful `UltiToolsAPI.connect(this)`. See [Entity Registration](./data-storage#entity-registration) for entity discovery, additional registration, and ownership errors.

```java
DataOperator<HomeEntity> dataOperator = plugin.getDataOperator(HomeEntity.class);

// Find all homes belonging to a player
List<HomeEntity> homes = dataOperator.query()
    .where("player_id").eq(playerUuid)
    .list();
```

Use each fragment with an operator for its entity type. The `HomeEntity` in the [complete example](#complete-example) maps `player_id` and `name`; the fragments using `world` assume you added that mapping. `playerOperator` is a `DataOperator<PlayerEntity>` whose entity maps `balance` and `level`. Use the `@Column` name rather than the Java field name. As of v7.7.2, MySQL, SQLite and JSON reject unknown columns immediately in `where` or `and` with `DataAccessException` (`ULTI-3007`). Reads and deletes also reject incomplete chains such as `where("name").list()`. Give each comparison its own column and a non-null operand.

## Conditions

### where / and

Use `where(column)` for the first condition and `and(column)` for subsequent ones. Both select the column for the next comparison; the comparison adds the condition. All conditions must match, and `where` does not clear earlier conditions.

```java
// Find a specific home by player and name
HomeEntity home = dataOperator.query()
    .where("player_id").eq(playerUuid)
    .and("name").eq("base")
    .first();
```

### Comparison Operators

After calling `where()` or `and()`, chain one of these operators:

| Operator | Description | Example |
|----------|-------------|---------|
| `eq(value)` | Backend `WhereCondition` with `EQUAL` | `.where("name").eq("base")` |
| `ne(value)` | Non-null field value whose Java `equals` returns `false` | `.where("name").ne("base")` |
| `gt(value)` | Greater than | `.where("level").gt(10)` |
| `lt(value)` | Less than | `.where("balance").lt(1000.0)` |
| `gte(value)` | Greater than or equal to | `.where("level").gte(5)` |
| `lte(value)` | Less than or equal to | `.where("balance").lte(500.0)` |
| `like(pattern)` | Matches the entire string representation of a non-null value (see below) | `.where("name").like("%base%")` |
| `in(collection)` | Non-null field value matching an element of the collection (see below) | `.where("world").in(worlds)` |

Match the field’s Java type. Here `playerUuid` is a `String` from `uuid.toString()`. While `eq` delegates to the backend, `ne` and `in` compare in memory. Against a string field, `ne(uuid)` with a `UUID` keeps every non-null value and `in(List.of(uuid))` matches none.

```java
// Find players with balance between 100 and 1000
List<PlayerEntity> players = playerOperator.query()
    .where("balance").gte(100.0)
    .and("balance").lte(1000.0)
    .list();

// Find homes in specific worlds
List<String> worlds = Arrays.asList("world", "world_nether");
List<HomeEntity> homes = dataOperator.query()
    .where("world").in(worlds)
    .list();
```

As of v7.7.2, `like` matches the entire non-null value for reads and deletes. `%` matches zero or more characters and `_` matches exactly one, including line breaks. All other characters, including backslashes, are literal. JSON, SQLite and MySQL ignore case only for ASCII letters, regardless of database collation.

As of v7.7.2, JSON text equality keeps `"007"` distinct from `"7"`. Use a numeric field for numeric equality. Every condition must match the same stored row, regardless of entity equality or condition order. `id` refers to the same key as `getById`, including for entities with a derived ID. Keep derived IDs stable across serialization and lifecycle callbacks.

As of v7.8.0, `eq`, `ne`, `in` and range filters on Java `String` fields use [`Number.toString()`](./data-storage#string-operands) for finite numbers (both signs of floating-point zero become `"0.0"`) and Gson names for enums. For example, `where("label").in(List.of(7, Mode.OPEN))` matches `"7"` and `"OPEN"` if Gson writes `Mode.OPEN` as `"OPEN"`. It excludes `"007"`. MySQL applies the column collation to `eq`, while in-memory filters compare case sensitively. Check the result with `list()` before calling `delete()`.

A `null` field never satisfies a range filter. In range filters on numeric fields, standard finite numbers are compared at their exact values (the actual binary value for floating point), rather than all being converted to `double`. The built-in backends reject `eq(null)` and `eq` with a NaN or infinite condition value. `eq(null)` does not mean `IS NULL`.

## Ordering

Use `orderBy(column)` for ascending order or `orderByDesc(column)` for descending order. Only the last ordering call takes effect. Sorting puts `null` first in ascending order and last in descending order.

```java
// Get players sorted by balance, highest first
List<PlayerEntity> richest = playerOperator.query()
    .orderByDesc("balance")
    .list();

// Sort by level ascending
List<PlayerEntity> sorted = playerOperator.query()
    .orderBy("level")
    .list();
```

## Pagination

After sorting, `offset(start)` skips rows (default `0`), then `limit(count)` caps what remains (unlimited by default). A negative offset skips nothing, a negative limit is unlimited, and `limit(0)` returns no rows.

```java
// Get page 2 with 10 items per page
int pageSize = 10;
int page = 2;
List<PlayerEntity> pageResults = playerOperator.query()
    .orderBy("id")
    .limit(pageSize)
    .offset((page - 1) * pageSize)
    .list();
```

The built-in backends use the default query implementation. `list()` passes `eq` conditions to `getAll(...)` as `WhereCondition` objects, or calls unfiltered `getAll()` if there are none. MySQL and SQLite apply those equality conditions in SQL; the JSON backend matches them itself. The DSL applies other filters, sorting, and slicing in memory after reading the candidates. Even a single page loads all candidates first. For large tables on MySQL or SQLite, consider `DataOperator.page(...)` in [Data Storage](./data-storage); do not assume unfiltered JSON pagination behaves like SQL.

## Terminal Operations

Every query chain must end with a terminal operation:

| Method | Return Type | Description |
|--------|-------------|-------------|
| `list()` | `List<T>` | Returns the filtered, sorted, and sliced results |
| `first()` | `T` | Narrows the builder’s limit to at most one row, then calls `list()`; returns `null` if empty |
| `exists()` | `boolean` | Tests `getAll()` for emptiness with no filters, or calls `exist(...)` with only `eq` filters. Both paths ignore pagination. Other filters use `first()` |
| `count()` | `long` | Returns the size of `list()`, including pagination; does not issue SQL `COUNT` |
| `delete()` | `int` | Deletes the rows selected by `list()` individually by ID; built-in backends return the actual number removed |

```java
// Check if a player has any homes
boolean hasHomes = dataOperator.query()
    .where("player_id").eq(playerUuid)
    .exists();

// Count homes for a player
long homeCount = dataOperator.query()
    .where("player_id").eq(playerUuid)
    .count();

// Delete all homes in a specific world
int deleted = dataOperator.transaction(() -> dataOperator.query()
        .where("world").eq("old_world")
        .delete());
```

Always wrap `Query.delete()` in a transaction. In 7.7.4, SQLite and MySQL otherwise commit each row separately, so an error can leave a partial deletion. The value-returning `transaction` overload declares `throws Exception`.

The builder is stateful; call `query()` again for an independent query. `delete()` checks all selected IDs first and throws `DataAccessException` (`ULTI-3007`) before deleting anything if any ID is `null`. The exception message is `Query#delete() matched a <entity class> row with a null id, which no delete can address; nothing was deleted.`

As of v7.7.2, `delete()` refuses an absent or incomplete filter before deleting anything. Give each comparison its own `where(column)` or `and(column)` with a mapped column and a non-null operand. An order, limit or offset isn't a filter. Skip the delete when an optional filter is absent. Unfiltered `list()` still returns all rows. To clear a table intentionally, read the rows once with `getAll()`, stop if any ID is null, then call `delById` for each checked ID. Use one `DataOperator.transaction(...)` for the read, checks and deletes when you need atomicity on the built-in backends.

Built-in backends call `onDelete()` on an entity found by ID; a row already removed by another writer is not counted. Deletion does not recheck the original filters at write time or start a transaction for the batch. With a third-party operator using the default fallback, the count is estimated by checking existence before and after deletion.

When the DSL reads through `getAll(...)`, the built-in backends call `onLoad()` for every candidate before in-memory processing, even if it does not appear in the final result. The `exists()` path for equality-only filters skips that read.

## Complete Example

This module service uses the DSL to find, list, check, and delete homes. Package the `@Table`-annotated `HomeEntity` in the owning module’s JAR.

Before compiling the `HomeServiceImpl` example, [configure Lombok](../quick-start#lombok).

<<< @/../examples/src/main/java/com/ultikits/docs/query/HomeEntity.java

<<< @/../examples/src/main/java/com/ultikits/docs/query/HomeServiceImpl.java

::: tip Direct conditions
You can also pass `WhereCondition` directly to `DataOperator`. Backend comparisons do not necessarily behave like the DSL’s in-memory comparisons.
:::
