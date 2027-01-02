---
description: "Insert, find, update and delete rows with a DataOperator, and change a value safely in a transaction. With an account balance as the example."
---

# Reading and Writing Rows

The examples on this page use `Account` from [Entities and Columns](./entities): one row per player, with the player's UUID as the ID and the balance in cents. `accounts` is its `DataOperator<Account>`.

## Choosing a Method {#choosing-a-method}

| What you want | Method |
|---|---|
| Add a row | [`insert`](#insert) |
| Add a row only if it does not exist | [`insertIfAbsent`](#insert-if-absent) |
| Read one row by ID | [`getById`, `findById`](#read) |
| Read rows by condition | [`getAll(conditions)`, `query()`](../query-dsl) |
| Go through a whole table | [`forEachBatch`](#table-batches) |
| Change one column to a value that does not depend on the old one, such as a name | [`update(column, value, id)`](#update) |
| Calculate the new value from the old one, such as adding money, taking money, or counting | [`modify`](#modify) |
| Write only while a column still has a certain value, such as claiming | [`updateIf`](#conditional-update) |
| Change several rows together, such as a transfer | [`writeTransaction` with `modify`](#modify-in-transaction) |
| Delete | [`delById`, `deleteById`, `del`](#delete) |

::: warning Do not read a row, calculate a new value, and write it back with update
Other code can change the row between the read and the write, and your write then overwrites that change. For balances and amounts, use [`modify`](#modify).
:::

## When a Write Is Saved {#when-saved}

On SQLite and MySQL, a write is committed when the method returns normally.

On JSON, a write outside a transaction stays in memory first. By default it reaches the file within 10 seconds. If the server crashes before that, the change is lost. Put writes that must not be lost, such as payments and delivery records, in `transaction(...)`. When it returns, they are on disk. For a diagram and details, see [JSON storage](./backends#json).

Every method reads and writes on the thread that calls it. Many reads or writes on the main thread make the server lag, so do them in an [async task](../../advanced/scheduled-tasks). To write many rows, use `insertAll` or one [transaction](../../advanced/transactions), which commits only once.

## Insert {#insert}

```java
Account account = new Account();
account.setId(playerId.toString());
account.setPlayerName("Steve");
accounts.insert(account);
```

`insert` only adds rows and never overwrites one. If the ID already exists, SQLite and MySQL throw a `DataAccessException` and keep the old row. JSON returns normally and also keeps the old row, but your values are not stored and nothing tells you. If you are not sure whether the row exists, use `insertIfAbsent` below.

### Choosing the ID {#business-key-id}

Checking whether a row exists and then inserting it does not prevent duplicates: two threads can both find nothing and insert one row each. Let the ID itself say whose row it is, and the database refuses a second one:

| One row for each | ID |
|---|---|
| Player | `playerId.toString()` |
| Pair of players, such as friends | `playerId + "_" + friendId` |
| Home of a player | `playerId + "_" + homeName.toLowerCase(Locale.ROOT)` |

- Join the parts with `_`. Do not use `:` or `/`. JSON uses the ID as a file name, and some systems do not allow these characters.
- Turn names into lower case first. MySQL treats `Base` and `base` as the same ID by default, and SQLite does not.
- Use only English letters, digits, `-`, and `_`. For all rules, see [IDs on JSON](./backends#json-ids).
- Do not use anything that can change, such as a player name. An ID cannot be changed later.

You can also keep random IDs and use [`@Unique`](./unique-and-indexes#unique) to say which columns must not repeat.

### Inserting If Absent <Badge type="info" text="7.10+" /> {#insert-if-absent}

`insertIfAbsent` inserts the row if the ID does not exist, and returns the existing row if it does. Even if several threads or servers call it at the same time, only one row is inserted.

<<< @/../examples/src/main/java/com/ultikits/docs/storage/AccountService.java#open

To find out whether the row is new, for example to give starting money only to new players, look at `outcome()`:

| `outcome()` | Meaning | `row()` |
|---|---|---|
| `CREATED` | This call inserted the row | The entity you passed in |
| `EXISTED` | It was already there, and nothing was written | The stored row |
| `UNKNOWN` | The MySQL connection broke, and nobody knows whether it was written | Throws `DataAccessException` |

After `UNKNOWN`, read the row again before you decide what to do. Even if you find it, that does not prove that this call inserted it.

- Only the ID counts. If another column breaks a `@Unique` rule, it throws `UniqueConstraintException`.
- In a transaction, a broken connection throws an exception and never returns `UNKNOWN`. `CREATED` is final only after the transaction has committed.
- In MySQL transactions, if two sides both get `EXISTED` and then both change the row, one of them throws an exception because of a deadlock. Let it leave the transaction, and do the whole transaction again.

## Read {#read}

```java
String id = playerId.toString();
Account account = accounts.getById(id);              // null if there is none
Optional<Account> found = accounts.findById(id);     // empty if there is none
List<Account> named = accounts.getAll(
        WhereCondition.eq("player_name", "Steve"));
```

For more conditions, sorting, and paging, see [Conditions and Queries](../query-dsl).

- If a read fails, it throws an exception. It does not return an empty result. Do not catch the exception and treat it as "no such row".
- What you read is a copy. A changed field is stored only when you write it back.
- `page(page, size)` has no fixed order, so pages can miss or repeat rows. To page in order, use [the paging of queries](../query-dsl#pagination).

::: warning If you build conditions at run time, check that there is at least one
Without conditions, the storages give different results. `getAll(emptyArray)` returns all rows on SQLite and MySQL, and an empty list on JSON. `exist()` and `page(page, size)` differ in the same way.
:::

`getById` also returns `null` if a JSON file is damaged. Before you take "no such row" as a reason to create a new account, rule that out <Badge type="info" text="7.9+" />:

<<< @/../examples/src/main/java/com/ultikits/docs/storage/AccountService.java#find

See [Unreadable Rows](./backends#unreadable-rows).

### Going Through a Whole Table <Badge type="info" text="7.10+" /> {#table-batches}

`getAll()` reads the whole table into memory. For a large table, use `forEachBatch`, which reads one batch at a time. This adds interest to every account:

<<< @/../examples/src/main/java/com/ultikits/docs/storage/AccountService.java#interest

- Other code can still change the rows of a batch after it was read. Write with `modify`. Do not save the old objects with `updateAll`, because that overwrites deposits and payments made in the meantime.
- Rows inserted or deleted after the start may or may not be included. Every other row is handled exactly once.
- If the server stops halfway, the earlier rows are changed and the later ones are not. For work such as interest, record how far you got, or store in each row when it last got interest, so that a second run does not add too much.
- Call it in an async task, and do not put it in a transaction. That transaction would stay open until the whole table is done.
- If it throws "has a row without an id", the table has [old rows without an ID](./upgrades#rows-without-id).

## Update {#update}

To change one column, pass its name, the new value, and the ID:

<<< @/../examples/src/main/java/com/ultikits/docs/storage/AccountService.java#rename

The other columns are not touched, so prefer this when the new value does not depend on the old one. The value must have the type of the field. A value that could not be read back is refused. An ID cannot be updated.

`update(entity)` and `updateAll(entities)` write every column, including the ones you did not change. If you read the object some time ago, what others have changed since is overwritten. Use them only if no other code changes the row. `update(entity)` also makes you handle the checked exception `IllegalAccessException`.

If the ID does not exist, an update creates no row and only logs a message. To know whether it changed something, use `updateCounted`, which returns the number of changed rows:

```java
if (accounts.updateCounted("player_name", "Steve", id) == 0) {
    // There is no such row.
}
```

`updateCounted` for one column exists since 7.10.

### Changing a Row Safely <Badge type="info" text="7.10+" /> {#modify}

Use `modify` when the new value depends on the old one. It reads the newest row and lets your function change it. If it finds before writing that someone else has changed the row, it reads the row again and runs your function again.

![Two payments change a row with a balance of 100 at the same time. With getById and update, the later write of 70 overwrites the earlier 60, and only one payment counts. With modify, the later one notices that the balance changed, reads 60 again, and writes 30.](./lost-update.svg)

<<< @/../examples/src/main/java/com/ultikits/docs/storage/AccountService.java#pay

Return `true` from the function to write, or `false` to write nothing. Hand out the item after you get `WRITTEN`.

| Result | Meaning | What to do for a payment |
|---|---|---|
| `WRITTEN` | The row was written | Hand out the item |
| `UNCHANGED` | Your function returned `false` | Say that there is not enough money |
| `MISSING` | No row has this ID | Open an account first |
| `CONTENDED` | Others kept changing the row, and nothing was written | Ask the player to try again |

::: warning Your function can run several times
Only read and change this row in it. Send messages, give items, and write other rows after `modify` has returned.
:::

::: danger An exception does not mean that no money was taken
If the MySQL connection breaks during the write, `modify` throws a `DataAccessException`, but the row may have been written. Read it again and check before you refund or retry.
:::

- On JSON, `WRITTEN` only means that memory was changed. After a crash, the money is back and the player may still have the item. To save it at once, put the `modify` in a [transaction](#when-saved).
- `modify` tries up to 10 times outside a transaction, and once inside one.
- It compares every column of the row, so you list no conditions. It also works when several servers share one MySQL database.
- If the MySQL table has a `FLOAT` column, it throws an exception right away. Use `DOUBLE`.

### Changing Several Rows Together {#modify-in-transaction}

A transfer changes two rows, and if one fails, neither may change. Put both `modify` calls in one `writeTransaction` <Badge type="info" text="7.10+" />:

<<< @/../examples/src/main/java/com/ultikits/docs/storage/TransferService.java#transfer

- Look at the result of every `modify`. `UNCHANGED` and `CONTENDED` are return values, not exceptions. If you ignore them, the earlier change is committed anyway.
- To undo the whole transaction, throw an exception. Repeat it only if the other side is busy. Repeating does not help when there is not enough money.
- If the connection breaks during the commit, nobody knows whether it was stored. See [When a Commit Fails](../../advanced/transactions#commit-outcome-unknown).

For everything else about transactions, see [Transactions](../../advanced/transactions).

### Conditional Update {#conditional-update}

`updateIf` writes only if the stored row still meets a condition, and returns whether it wrote. It fits things that may succeed only once, such as claiming a gift code:

<<< @/../examples/src/main/java/com/ultikits/docs/storage/GiftCodes.java#claim

In `updateIf`, a condition with the value `null` means "this column is still empty". Other queries do not accept `null`.

::: danger Write at least one condition
Without conditions, or with only `WhereCondition.empty()`, `updateIf` overwrites the whole row. It checks nothing and reports no error.
:::

- If the condition holds, it writes every column. If your object is old, columns that are not in a condition can go back to old values. If you have such columns, use `modify`.
- Do not use integers above 2^53 (about 9,007 trillion) in a condition. The default text column of MySQL and JSON treat neighbouring large integers as equal. On MySQL, a `BIGINT` column does not have this problem.

## Delete {#delete}

```java
accounts.delById(id);
boolean deleted = accounts.deleteById(id); // 7.10+
accounts.del(WhereCondition.eq("player_name", "Steve"));
```

`deleteById` returns whether it deleted a row. If several places call it for the same row at once, only one of them gets `true`. Use that value when a reward depends on the deletion.

`del` without a condition throws an exception and does not empty the table. It also does not run `onDelete()` of the entity. To delete by more complex conditions, see [Deleting What a Query Finds](../query-dsl#delete-matches).

## Numbers That Cannot Be Stored {#non-finite-numbers}

`NaN` and infinity cannot be written. They throw a `DataAccessException`, and the other entities of the same call are not written either. Check the result of a division with `Double.isFinite` first. The same goes for a number that would be read back as infinity, such as `1e39` in a `float` field.

If a table already has such a value, or a number that does not fit the field, every query that reads the row fails. The error names the table, the row, and the field. Do not read the row first when you repair it:

- Write a correct value with `update(column, value, id)`.
- To delete the row, use `del(WhereCondition.eq("id", id))`. `deleteById` reads first, so it fails too.

On JSON, a number that does not fit does not make the query fail. The row is skipped. See [Unreadable Rows](./backends#unreadable-rows).
