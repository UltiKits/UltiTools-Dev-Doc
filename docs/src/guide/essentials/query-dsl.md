# Conditions and Queries

There are two ways to write conditions. `query()` adds them step by step, and can also sort and page. `WhereCondition` goes directly into methods such as `getAll`, `exist`, and `del`, and is compared entirely in the database.

The examples on this page use this entity. `homes` is its `DataOperator<PlayerHome>`:

<<< @/../examples/src/main/java/com/ultikits/docs/storage/PlayerHome.java

## Basic Usage {#basic-usage}

<a id="complete-example"></a>

This finds one home of a player:

<<< @/../examples/src/main/java/com/ultikits/docs/storage/PlayerHomes.java#find

`where` and `and` take the column name from `@Column`, not the Java field name. A wrong column name, or a missing comparison such as `where("name").list()`, throws a `DataAccessException` at once.

Call `query()` again for every query. A query object keeps the conditions you have added before.

## Where a Query Runs {#where-it-runs}

`query()` gives only `eq` to the database. Other conditions, sorting, and paging happen in memory.

![How a query runs. The database filters only by eq, which leaves 300 of 50,000 rows, and all 300 are read into memory. The other conditions, sorting, and paging run in memory, and 10 rows come back.](./data/query-steps.svg)

So `limit(10)` does not mean that only 10 rows are read. Without an `eq` condition, the whole table is read. JSON has no database, and all its rows are in memory anyway. For a large table:

- Write at least one `eq` condition to narrow it down, and [add an index](./data/unique-and-indexes#index) to that column.
- For greater than, less than, and contains, you can use [`WhereCondition`](#where-condition), which runs in the database.
- To go through the whole table, use [`forEachBatch`](./data/operations#table-batches).
- Calculate results such as a leaderboard regularly in an async task, and keep them in a cache.

## Conditions {#conditions}

<a id="where-and"></a><a id="comparison-operators"></a>

The first condition uses `where`, and the next ones use `and`. All of them must hold. There is no "or".

| Call | Meaning | Where it is compared |
|---|---|---|
| `eq(value)` | Equal to | Database |
| `ne(value)` | Not equal to | Memory |
| `gt(value)`, `gte(value)` | Greater than, greater than or equal to | Memory |
| `lt(value)`, `lte(value)` | Less than, less than or equal to | Memory |
| `in(collection)` | Equal to one of the values | Memory |
| `like(pattern)` | The whole value matches the pattern. `%` is any number of characters, and `_` is one character | Memory |

The value must have the type of the field, for example an integer for an `int` field. If a player UUID is stored as a `String`, you can pass the `UUID` or its text.

## Empty Values {#null-values}

A row whose column is `null` meets none of the conditions above, not even `ne`.

The value of a condition cannot be `null`, `NaN`, or infinity. These throw an exception. To find rows that have no value yet, call `list()` and filter in Java. Only [`updateIf`](./data/operations#conditional-update) accepts `null` for an empty column.

## Ordering {#ordering}

`orderBy(column)` sorts from small to large, and `orderByDesc(column)` from large to small. Empty values are the smallest.

- You can sort by one column only. If you call it several times, the last one counts.
- A wrong column name here gives no error while the result has fewer than two rows, and throws an exception once it has more. Test with at least two rows.

## Pagination {#pagination}

`offset` is how many rows to skip, and `limit` is how many to return at most:

<<< @/../examples/src/main/java/com/ultikits/docs/storage/PlayerHomes.java#page

Always sort when you page. Otherwise the order can change between calls, and pages miss or repeat rows. The same can happen among rows with equal values in the sorted column.

## Terminal Operations {#terminal-operations}

A query runs only when you call one of these at the end:

| Method | Returns |
|---|---|
| `list()` | All results |
| `first()` | The first row, or `null` if there is none |
| `exists()` | Whether there is a result |
| `count()` | The number of rows |
| `delete()` | Deletes the rows it finds and returns how many it deleted |

- Without sorting, it is not defined which row `first()` returns.
- With only `eq` conditions and no sorting, `first()` reads one row on SQLite and MySQL, and `count()` only lets the database count. It does not run `onLoad()`.
- With only `eq` conditions or none, `exists()` ignores `offset` and `limit`. With any other condition, it applies them.

### Deleting What a Query Finds {#delete-matches}

<<< @/../examples/src/main/java/com/ultikits/docs/storage/PlayerHomes.java#delete

- SQLite and MySQL commit after every 100 deleted rows. If it fails halfway, the rows deleted before do not come back. To delete all or nothing, put it in a transaction as above.
- It finds the rows first and then deletes them by ID, without checking the conditions again. A row that changed after it was found is deleted too.
- Without a condition it throws an exception. To empty a table, read all rows with `getAll()` in a transaction and call `delById` for each.
- It runs `onDelete()` of the entity before it deletes each row.

When you write a delete condition for the first time, call `list()` with the same conditions and check that it finds the rows you want to delete.

## WhereCondition {#where-condition}

`WhereCondition` is compared in the database. This searches the homes of one world by name:

<<< @/../examples/src/main/java/com/ultikits/docs/storage/PlayerHomes.java#search

| Call | Meaning |
|---|---|
| `WhereCondition.eq(column, value)` | Equal to |
| `WhereCondition.gt(column, value)` | Greater than |
| `WhereCondition.lt(column, value)` | Less than |
| `WhereCondition.contains(column, text)` | Contains the text |
| `WhereCondition.startsWith(column, text)` | Starts with the text |
| `WhereCondition.endsWith(column, text)` | Ends with the text |

If you pass several conditions, all of them must hold. The last three treat `%` and `_` as ordinary characters, so you can pass text that a player typed.

`WhereCondition` cannot sort. If you build conditions at run time, check that there is at least one. See the note under [Read](./data/operations#read).

## Comparing Text and Numbers {#comparison}

The same condition can give different results on different storages:

| Call | SQLite | MySQL | JSON |
|---|---|---|---|
| Both kinds of `eq` on text | Case matters | By default, case and accents do not matter | Case matters |
| `contains`, `startsWith`, `endsWith` | The case of English letters does not matter | By default, case and accents do not matter | Case matters |
| `ne` and `in` of `query()` | Case matters | Case matters | Case matters |
| `like` of `query()` | The case of English letters does not matter | The case of English letters does not matter | The case of English letters does not matter |

To get the same result everywhere, turn the text into lower case before you store it, and pass lower case when you query. If you need to show the original spelling, store it in another column.

For numbers:

- Use a number type for the field and pass a number in the condition, not text such as `"10"`. On MySQL, the text `"10"` sorts before `"2"`.
- Give the column a number `type` such as `BIGINT`. Otherwise MySQL compares it as a decimal, and integers above 2^53 are no longer exact. `WhereCondition` on JSON always works that way.
- For a `float` field on SQLite, pass a `float` in the condition too.

### Numbers and Enums in Text Columns {#string-operands}

If the field is a `String` and the condition has a number, UltiTools first turns the number into text with `toString()`. `7` finds `"7"`, `7.0` finds `"7.0"`, and neither finds `"007"`. Very large and very small decimals become text such as `"1.0E15"`. It is best to pass text directly.

If the condition has an enum, its stored name is compared. That is the name of the constant, or the name in `@SerializedName`.

Rows written before 7.8.0 may use another form. See the [7.8.0 release notes](../release-notes/7.8.0).

## getLike {#getlike}

`getLike(column, value, LikeType)` is an older method. In new code, use `contains`, `startsWith`, and `endsWith`.

::: danger The column name of getLike goes directly into the SQL
It must be text that is fixed in your code. If you use player input or a command argument as the column name, others can rewrite your SQL.
:::

On SQLite and MySQL, `%` and `_` in the value are wildcards, and `%` finds every row that is not empty. On JSON they are ordinary characters, case matters, and integers are compared as text such as `15.0`. Neither the value nor the `LikeType` can be `null`.
