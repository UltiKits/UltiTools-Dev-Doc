# Declarative Transactions

Put `@Transactional` on a method, and the whole method runs in one [transaction](./transactions). It commits when the method returns normally and undoes the writes when the method throws a runtime exception. Modules and external plugins can both use it. The [container](./ioc-container) must create the object that the method belongs to.

## Basic Usage {#basic-usage}

<<< @/../examples/src/main/java/com/ultikits/docs/transactions/FriendService.java#service

Inject `FriendService` into a command or listener and call `befriend`. The annotation also works when methods of the same class call each other.

In an external plugin, change the type of the `plugin` field to `JavaPlugin` and get the operator with `UltiToolsAPI.getDataOperator(plugin, Friend.class)`. Everything else is the same.

::: warning Do not use this annotation to read a balance and write it back
`@Transactional` has no setting that locks first. To take or transfer money, use [`writeTransaction` with `modify`](./transactions#reading-before-writing) as the outermost call. `@Transactional` methods called inside it join it.
:::

## When It Has No Effect {#not-applied}

| Case | Result | What to do |
|---|---|---|
| You created the object with `new` | No transaction, and nothing tells you | Add `@Service`, and let the container create and inject it |
| The method is `private`, `static`, or `final` | No transaction, with a warning at start-up | Make it an ordinary `public` method |
| The annotation is only on the interface method | No transaction, with a warning at start-up | Put it on the method of the implementation |
| The class is `final` or `sealed` | The container fails to create the object | Remove the modifier, or use `transaction(...)` |

The annotation can also go on a class. It then applies to every method that can be intercepted, getters included, so reading a field starts a transaction each time. Usually it is better to put it only on the methods that need it. An annotation on a method takes priority over the one on the class, and the two are not combined.

## Exceptions That Undo the Writes {#rollback-rules}

| The method throws | Default |
|---|---|
| `RuntimeException`, `Error` | Undone |
| A checked exception such as `IOException` | **Committed**. The caller still gets the exception |
| [`Refusal`](./exception-handling#refusals) <Badge type="info" text="7.13+" /> | Undone |

If the method can throw a checked exception, name it in `rollbackFor` so that it undoes the writes too:

<<< @/../examples/src/main/java/com/ultikits/docs/transactions/FriendService.java#rollback-for

- The opposite is `noRollbackFor`. The exceptions it lists undo nothing. For example, to keep what was written before you refused a player, use `noRollbackFor = Refusal.class`.
- If both attributes match, the closer type wins. If they are equally close, the writes are undone.
- If the method also has `@ExceptionCatch` and that turns the exception into a normal return value, the transaction commits.

## Calls Inside a Transaction {#propagation}

When one `@Transactional` method calls another, the second joins the same transaction by default. If the inner method fails, the whole transaction can only be undone, even if the outer method catches the exception. When the outer method returns, it throws `UnexpectedRollbackException`.

![Left: both methods are in one transaction. The inner one fails, the outer one catches the exception, and in the end all writes are undone. Right: the inner method uses REQUIRES_NEW and has its own transaction. When the outer one fails, what the inner one committed stays.](./nested-transactions.svg)

To keep some writes independent of the outer method, give them their own transaction with `REQUIRES_NEW`. For example, to leave a record whether or not the action succeeds:

<<< @/../examples/src/main/java/com/ultikits/docs/transactions/AuditService.java#requires-new

::: warning On SQLite, call it before the outer method writes anything
After the outer method has written, the whole database file is locked, and the inner write fails at once. Record first and write afterwards, or record after the outer transaction has ended.
:::

All values of `propagation`:

| Value | Inside a transaction | Without a transaction |
|---|---|---|
| `REQUIRED` (default) | Joins it | Starts a new one |
| `REQUIRES_NEW` | Pauses it and starts a new one | Starts a new one |
| `SUPPORTS` | Joins it | Runs without one |
| `NOT_SUPPORTED` | Pauses it and runs without one | Runs without one |
| `MANDATORY` | Joins it | Throws `IllegalStateException` |
| `NEVER` | Throws `IllegalStateException` | Runs without one |

- On SQLite, writes in `NOT_SUPPORTED` have the same limit as `REQUIRES_NEW`.
- On JSON, the locks of the outer transaction do not block `REQUIRES_NEW`. If both write the same row, the outer one commits later and overwrites the inner one.
- A paused transaction keeps its database connection. One SQLite file has at most 10 connections at a time.

## Other Attributes {#attributes}

These settings count only on the method that starts the transaction. A method that joins one ignores them.

| Attribute | Default | Effect |
|---|---|---|
| `isolation` | The default of the database | Passed on to SQLite or MySQL. On JSON, `REPEATABLE_READ` and `SERIALIZABLE` lock a table at the first read. The other levels do not lock when reading |
| `readOnly` | `false` | MySQL and JSON refuse writes. **SQLite ignores it**, and writes are stored |
| `timeout` | No limit | How many seconds the transaction may take |

`timeout` limits only database work. It does not interrupt your code:

- SQLite and MySQL: each statement gets the remaining time as its timeout, at least 1 second. Running out of time does not undo the transaction by itself.
- JSON: after the time is up, the next read or write throws an exception, and the transaction can only be undone.
