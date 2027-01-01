# When the Database Fails

If reading or writing data fails, a `DataAccessException` is thrown. It and its subclasses are `RuntimeException`s, so `throws` is not needed.

## Handling by Type {#types}

| Exception or error code | Meaning | What to do |
|---|---|---|
| `UniqueConstraintException` <Badge type="info" text="7.10+" /> | A [duplicate value](./unique-and-indexes#unique). Nothing was written | Tell the player that it already exists |
| `CommitOutcomeUnknownException` <Badge type="info" text="7.10+" /> | An error during the commit, mostly a broken connection, and [nobody knows whether it was stored](../../advanced/transactions#commit-outcome-unknown) | Do not simply repeat it or give money back |
| `UnexpectedRollbackException`, `ULTI-3009` | An inner transaction failed, and the whole transaction was undone | Let the inner exception through, see [transactions inside transactions](../../advanced/declarative-transactions#propagation) |
| `ULTI-3010` | The entity does not belong to your module or plugin, or an external plugin is [not connected yet](../data-storage#entity-registration) | Correct the code |
| `ULTI-3006` | A transaction could not begin, run, commit or be undone | Look at its cause |

Get the error code with `getErrorCode()`, and do not read it from the message.

::: danger ULTI-3006 alone does not tell you whether data was stored
A failed commit has this code too. Catch `CommitOutcomeUnknownException` first, and then the others.
:::

`UnexpectedRollbackException` is not a subclass of `DataAccessException`, so catch it separately. Neither of them is an `SQLException`.

## Finding the Cause in the Database <Badge type="info" text="7.10.1+" /> {#sql-cause}

Follow `getCause()` to the first `SQLException`, and check its `getErrorCode()`. This is the error code of the database and not the framework code from the section above.

- The numbers differ between databases. A duplicate value is 1062 on MySQL. On SQLite, breaking any constraint is 19.
- On MySQL, you can also check `getSQLState()`. On SQLite it is `null`.
- What you find is mostly a plain `SQLException`. A more specific type, such as `SQLIntegrityConstraintViolationException`, is in its `getNextException()`. For batch writes it is in the `getCause()` of the `BatchUpdateException`.

The exception, the log and error reports contain only the SQL statement with `?`, not the values you wrote. If you need to know the value when you look for a problem, log it yourself where you write it.
