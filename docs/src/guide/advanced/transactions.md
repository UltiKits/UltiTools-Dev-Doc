# Transactions

Put several writes in a transaction, and they are all stored or all undone. Transfers, purchases, and delivery records need one. Without it, a crash in the middle can take the money and leave no record.

SQLite, MySQL, and JSON all support transactions, and modules and external plugins use them the same way. The examples on this page call the [data operator](../essentials/data-storage) directly. To use an annotation instead, see [Declarative Transactions](./declarative-transactions).

## Basic Usage {#basic-usage}

A friendship is stored as two rows, one for each player. Either both rows exist or neither does:

<<< @/../examples/src/main/java/com/ultikits/docs/transactions/FriendList.java#befriend

- The transaction commits when your code ends normally. If it throws anything, all its writes are undone and the caller gets the exception.
- An exception that you catch yourself undoes nothing. To undo the writes, let it leave `transaction(...)`.
- All tables of your module or plugin are in the same transaction, no matter which operator starts it.
- Only reads and writes on the current thread are in it. Work that you hand to another thread, and the data of other plugins, are not.
- Messages already sent and items already given are not taken back. Do that after the transaction ends.
- A `transaction(...)` call inside a transaction joins it. The outermost call commits.

The code in a transaction can return a value. That form declares `throws Exception`. The next section shows one.

## Reading Before Writing <Badge type="info" text="7.10+" /> {#reading-before-writing}

Sometimes what you write depends on what you read first, for example when a purchase needs enough money. Use `writeTransaction`, and change the row with [`modify`](../essentials/data/operations#modify):

<<< @/../examples/src/main/java/com/ultikits/docs/transactions/PurchaseService.java#buy

If the result here is not `WRITTEN`, the transaction has written nothing yet, so it can simply return. If it has already written other rows, throw an exception. Otherwise those writes are committed. The [transfer example](../essentials/data/operations#modify-in-transaction) does this.

::: danger Do not read a balance, calculate, and write it back with update
A transaction stores its writes together. It does not stop others from changing the same row. On MySQL, two payments can read the same balance, and the later commit overwrites the earlier one.
:::

How `writeTransaction` differs from a plain `transaction` depends on the storage:

| Storage | What `writeTransaction` does | Can others change what you have read |
|---|---|---|
| SQLite | Locks the whole database file before it starts | No |
| JSON | Locks a table at its first read or write, and so does `transaction` | No |
| MySQL | Locks nothing, the same as `transaction` | Yes, so you also need `modify` or `updateIf` |

- `CONTENDED` from `modify`, or `false` from `updateIf`, means that someone else changed the row first. End this transaction and do all of it again. Reading again in the same transaction can return the old value.
- On SQLite, a plain `transaction` that has read something fails at its first write, without waiting, if anyone has written in between.
- If SQLite is being written to, `writeTransaction` waits up to 3 seconds. Then it throws a `DataAccessException` (`ULTI-3006`) and your code does not run. Do not call it on the main thread.
- `writeTransaction` must be the outermost call. Inside a `transaction` or a `@Transactional` method it throws an `IllegalStateException`. The other way around works.

## Batches {#batch-operations}

Use `insertAll` to insert many rows. It is a transaction of its own: if one row fails, none is stored. An error during the commit [leaves that open](#commit-outcome-unknown).

<<< @/../examples/src/main/java/com/ultikits/docs/transactions/FriendList.java#import

On JSON, an ID that already exists is not a failure. That row stays as it was, the other rows are stored, and nothing tells you.

`updateAll` also writes all rows or none, but it writes every column of each row. Changes that others made after you read the rows are overwritten. For work such as adding interest to every account, [go through the table in batches and use `modify`](../essentials/data/operations#table-batches).

`query()...delete()` is not one transaction. It commits every 100 rows. If it fails halfway, the earlier rows are already deleted.

## When a Commit Fails <Badge type="info" text="7.10+" /> {#commit-outcome-unknown}

The MySQL connection can break during the commit. Then nobody knows whether the database stored the writes. The framework throws `CommitOutcomeUnknownException`, which means "unknown", not "not stored". It is also thrown when a commit on SQLite fails. If you simply do the work again, the player may be paid twice. If you refund right away, you may refund too much.

Make the work safe to repeat. Choose an ID before you start, and store a row with that ID in the same transaction. A second attempt finds the row and does nothing.

<<< @/../examples/src/main/java/com/ultikits/docs/transactions/DepositService.java#deposit

The ID must stand for this one deposit, for example the number that a vote site sends, or a UUID that you stored beforehand. The second attempt can fail too, for example while the database stays offline. Keep the ID and try again later with the same one.

Other exceptions do not always mean "not stored" either:

| Case | Result |
|---|---|
| An exception in the transaction, before the commit | Not stored |
| The commit throws `UnexpectedRollbackException` | Not stored |
| The commit throws `CommitOutcomeUnknownException` | Unknown |
| The connection breaks during a single write outside a transaction | Unknown. The exception is an ordinary `DataAccessException` |
| The commit of a JSON transaction fails | Not stored |

## Locks and Waiting {#json-transaction-behavior}

Keep transactions short. Others may be waiting until yours ends:

| Storage | Who waits after a transaction has written | How long |
|---|---|---|
| SQLite | Every write to the same database file | 3 seconds, then an exception |
| JSON | Every write to the same table, and reads of other transactions | 5 seconds, then an exception |
| MySQL | Writes that change the same row | The database settings decide |

- Ordinary reads do not wait. They return committed data. Your own transaction also sees what it has written but not committed.
- Do not wait for the network, a player, or another thread inside a transaction.
- When two transactions wait for each other, JSON and MySQL make one of them fail at once. The framework does not retry. Do the whole transaction again.
- The commit writes to disk on the current thread. On the main thread, use only very small transactions.

On JSON, a transaction has one more benefit: when `transaction(...)` returns, the data is on disk. Writes outside a transaction [can take up to 10 seconds](../essentials/data/backends#json), and a crash in that time loses them.

## Operator or Annotation {#programmatic-vs-declarative}

| | `transaction(...)`, `writeTransaction(...)` | [`@Transactional`](./declarative-transactions) |
|---|---|---|
| Where it works | Anywhere | On methods of objects that the container creates |
| A checked exception such as `IOException` | Undoes the writes | Commits, unless `rollbackFor` names it |
| Reading before writing | Use `writeTransaction` | No matching setting |
| Locks tables when reading on JSON | Yes | Not by default |

If you are not sure, use the operator.

## Where Old Links Went {#moved}

Some of this page moved to other pages. Old links take you to the new place by themselves. If one does not, look it up here.

| Now on | Old heading |
|---|---|
| This page | [Void Transaction](#basic-usage){#void-transaction .moved-anchor}, [Transaction with Return Value](#reading-before-writing){#transaction-with-return-value .moved-anchor}, [insertAll](#batch-operations){#insertall .moved-anchor}, [updateAll](#batch-operations){#updateall .moved-anchor}, [How It Works](#json-transaction-behavior){#how-it-works .moved-anchor}, [Complete Example](#reading-before-writing){#complete-example .moved-anchor}, [Use Programmatic Transactions](#programmatic-vs-declarative){#use-programmatic-transactions-dataoperator-transaction-when .moved-anchor}, [Use Declarative Transactions](#programmatic-vs-declarative){#use-declarative-transactions-transactional-when .moved-anchor} |
| Declarative Transactions | [Declarative Transactions](./declarative-transactions){#declarative-transactions .moved-anchor}, [Prerequisites](./declarative-transactions#not-applied){#prerequisites .moved-anchor}, [Basic Usage](./declarative-transactions#basic-usage){#basic-usage-1 .moved-anchor}, [Annotation Attributes](./declarative-transactions#attributes){#annotation-attributes .moved-anchor}, [Propagation Modes](./declarative-transactions#propagation){#propagation-modes .moved-anchor}, [Isolation Levels](./declarative-transactions#attributes){#isolation-levels .moved-anchor}, [Custom Rollback Rules](./declarative-transactions#rollback-rules){#custom-rollback-rules .moved-anchor}, [Read-Only Transactions](./declarative-transactions#attributes){#read-only-transactions .moved-anchor}, [Timeout Configuration](./declarative-transactions#attributes){#timeout-configuration .moved-anchor}, [Important Limitations](./declarative-transactions#not-applied){#important-limitations .moved-anchor} |
| Storage Backend Differences | [JSON entity IDs](../essentials/data/backends#json-ids){#json-entity-ids .moved-anchor} |
