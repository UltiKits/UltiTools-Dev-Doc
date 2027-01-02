# Changing Tables

When a new version changes an entity class, the tables of server owners are still the old ones. This page shows what UltiTools does by itself and what you have to do.

| Change | Done for you | What you do |
|---|---|---|
| [Adding a column](#add-column) | The column is added, but old rows have no value in it | Decide the value for old rows |
| [Widening a column](#widen-column) | No. The log only shows the statement | Tell server owners in your release notes |
| [Changing the type of a column](#change-type) | No | Add a new column and move the data |
| [Renaming a field or an enum constant](#rename) | No | Write down the old name |
| [Changing how IDs are built](#moving-to-chosen-ids) | No | Move the data |
| [Rows without an ID in a very old SQLite table](#rows-without-id) | Mostly | Read the start-up log and handle the rows that are left |
| Removing a field | SQLite and MySQL keep the old column. JSON drops the old value the next time it saves the row | Make sure that the old values are really not needed |

A new table name means a new, empty table. On SQLite and MySQL, a new column name means a new column. Old data does not follow in either case.

## Adding a Column {#add-column}

Add a field with `@Column` to the entity, and UltiTools adds the column when it opens the old table. It never renames, converts, or deletes existing columns.

Old rows have no value in the new column. You read:

| Field | SQLite, MySQL | JSON |
|---|---|---|
| `int`, `long`, `boolean`, and so on | The initial value of the field, or `0` or `false` without one | The same |
| `String`, `Integer`, and so on | `null`, with or without an initial value | The initial value of the field, or `null` without one |

To give old rows a fixed value, write a default in the column type, for example `@Column(value = "level", type = "INT DEFAULT 1")`. Give the field the same initial value, and JSON gives the same result. The initial value works only if the entity class has a constructor without parameters.

::: danger A new column cannot be NOT NULL unless it also has a DEFAULT
Old rows have no value for it. The column cannot be added, the table does not open, and your module does not work.
:::

The database account needs permission to alter tables. Without it, the server owner has to add the column by hand.

## Widening a Column {#widen-column}

Take changing `TEXT` to `LONGTEXT`. UltiTools does not do this by itself, because it can lock a large table for a long time and cannot be undone. On MySQL, it logs an `ALTER TABLE` statement when it opens the table.

Explain this in your release notes. The server owner has to stop the server, back up, and run the statement from the log. Before that, run `SHOW CREATE TABLE` and check whether the column has its own character set or default, and add it to the statement if it does.

SQLite does not check lengths, so there is nothing to do.

## Changing the Type of a Column {#change-type}

UltiTools does not change the type of an existing column, and changing only the annotation has no effect. Add a new column and move the old values. This replaces `balance` in whole units with `balance_cents`. It works on SQLite and MySQL:

```sql
ALTER TABLE user_data ADD COLUMN balance_cents BIGINT;
UPDATE user_data SET balance_cents = ROUND(balance * 100)
  WHERE balance_cents IS NULL;
```

1. Stop the server and back up.
2. Run it on a copy and check the balance of a few players.
3. Run it on the real database, and only then install the new version.

Keep this order. If the new version runs first, balances start from `0`. Moving the values later then cannot tell which ones are right.

- If the old column is a MySQL `FLOAT`, digits that are already lost cannot be restored. Check against other records.
- JSON has no SQL. Let the entity keep both the old and the new field, convert every row in code, and remove the old field in the next version. If you remove it too early, the old value is gone for good at the first save.

## Renaming a Field or an Enum Constant {#rename}

SQLite and MySQL store by column name, so renaming only the Java field changes nothing. JSON stores by Java field name, so write down the old name:

<<< @/../examples/src/main/java/com/ultikits/docs/storage/Shop.java#renamed

For a renamed enum constant, write down the old name on all three storages.

If a stored enum name is unknown, the field is read as `null`. If you save the object that you read, the original name is kept. If you copy it into a new object and save that, the original name is lost. To really clear it, call `update(column, null, id)`.

If the field, the enum, or the entity has `@JsonAdapter`, unknown enum names are not kept. Back up before you upgrade.

## Changing How IDs Are Built {#moving-to-chosen-ids}

If you used random IDs and now want player UUIDs as IDs, old rows do not change by themselves. Looking up the new ID does not find them, and players seem to have lost their data.

1. Stop all servers that write to this table, and back up.
2. On a server without players, read all rows with the old entity. If a player has several rows, decide which one to keep.
3. Create a new object, set the new ID, copy the other fields, and insert it. Do not change the ID of an object that you read and insert that. SQLite and MySQL refuse it.
4. Check the new rows, delete the old ones, and install the new version.

If you only want to prevent duplicates, you can keep the IDs and use [`@Unique`](./unique-and-indexes#unique).

## Upgrade Steps {#upgrade-steps}

As of v7.17.0, you can put the code that moves the data into your new version, and UltiTools runs it once at start-up. It works on SQLite, MySQL, and JSON, and server owners run no SQL. The API is still experimental.

First keep the old entity class with only the columns that the conversion needs, and mark it with `@DataSteps.Previous`:

```java
@DataSteps.Previous
@Table("my_module_accounts")
public class OldAccount extends BaseDataEntity<String> {
    @Column(value = "balance", type = "DOUBLE")
    private double balance;
    // get and set methods
}
```

Then let the main class of the module implement `DataSteps`. In an external plugin, write the same on the `JavaPlugin` that calls `UltiToolsAPI.connect(this)`:

```java
@UltiToolsModule
public class ShopModule extends UltiToolsPlugin implements DataSteps {
    @Override
    public void declare(Steps steps) {
        steps.convert("balance-to-cents", OldAccount.class, Account.class,
                (old, account) -> {
                    long cents = Math.round(old.getBalance() * 100);
                    account.setBalanceCents(cents);
                    return true; // false leaves this row as it is.
                });
    }
}
```

UltiTools calls your function once for every row. The second argument is the same row, read as the new entity. You only set the new columns.

- Steps run before the tables are opened. The rest of your code only sees converted data.
- Each step is one transaction. After an error or a crash, the whole step is undone and the module is not loaded. Fix the cause and restart, and it goes on from this step.
- Each step succeeds only once, and UltiTools remembers its name. A new installation has no old table, so the step is recorded as done.
- Keep released steps, their names, and the old entity classes forever, and only add new steps at the end. A server may upgrade directly from a very old version.
- Change only this row in the function. Do not read or write other tables, and do not send messages. Those cannot be undone. The ID cannot change either.

### Rules for Steps {#upgrade-step-rules}

| Case | What to write |
|---|---|
| Changing the type of a column | Use a new column name, not the old one |
| Converting the same table a second time | Mark the target class of the previous step with `@DataSteps.Previous` too, and use it as the source of the next one |
| A column that only some versions in between have | In the old entity, use a type that can be empty, such as `Integer`, and mark it with `@DataSteps.OptionalColumn`. Without the column, you read `null`. Without the mark, a missing column stops loading |
| The new entity gets `@Unique` | The target class of a step cannot have `@Unique`. Put it on a subclass with the same table name, and use the subclass everywhere else |
| The table has rows, but perhaps none needs a change | Add `.mayChangeNothing()` after `convert(...)`. Otherwise it counts as a failure |

These rules apply to every step:

- JSON stores a value under the Java field name or `@SerializedName`, not under the `@Column` name. Keep the same stored name in all old classes and in the current class, and do not use it for another column.
- If a target class does use another stored name, copy the value in the function. As of v7.18.0, this also works on JSON for rows that hold the initial value of the new field, such as 0. If a row holds another value and the new field keeps its initial one, the step stops and changes nothing. Values are compared as JSON, so the order of a set or an array counts.
- As of v7.19.0, a JSON field may return to an earlier name, for example `balance`, then `money`, then `balance` again, and two fields may exchange their names. Copy each of these values in the function, because an old value under the same name no longer counts. If the source class does not have the column, add it there with its stored name. If a value that differs is not copied, the step stops, changes no row and names the column and both JSON names. Before, the old value could come back without an error.
- To keep the old stored name with `@SerializedName`, do it before you release the step. Servers that completed a released step have the value under the new name, and a class that reads the old name would get the initial value without an error. Correct the function instead. It runs only on servers that have not completed the step.
- A step adds the missing fields of the target class to every row, even if you return `false` for it. In such a row, they hold the initial value of the Java field on JSON, and are empty on SQLite and MySQL. If the column type has a `DEFAULT`, they hold that default there.
- After you release a step, do not change `name` in `plugin.yml`, and do not turn a module into an external plugin or back. SQLite and JSON keep data by name, so the old data is not found under a new one. MySQL refuses to run the same step on the same table again under another name, and the module or plugin does not load.

Tell server owners this before you release:

- On SQLite and JSON, [a copy](../../server/data-storage#step-backups) is saved automatically before the conversion. On MySQL it is not, so they have to back up first.
- If several servers share MySQL, stop all of them, and then start one to do the upgrade. The tables must use InnoDB.
- An update with steps to run needs a restart. The module cannot be replaced while the server runs.
- If JSON has a row that cannot be read, the upgrade stops. Repair that file first.
- If an SQLite table has [old rows without an ID](#rows-without-id), the upgrade stops too, because the steps check the table before the IDs are added. Start once with the old version of the module, deal with the rows that are left, and then update.
- After the upgrade, going back to the old JAR alone does not work. Restore the data from before the upgrade too, from the newest copy that matches the old version. Tell them [how many steps](../../server/data-storage#step-backups) the old version declares. UltiTools 7.16 and earlier do not check this.

## Old Rows Without an ID {#rows-without-id}

On SQLite, UltiTools 6.2.0 stored a row without an ID when you inserted an object that had none. Today such rows get an ID at start-up. Rows that cannot get one stay as they are, and every start logs a warning:

```text
3 row(s) of table 'wallets' still have no id and were left as they are: ...
```

This mostly happens when the entity overrides `getId()` and derives the ID from another column. For example, the ID is the UUID of the player, and that player already has another row. When you load the row without an ID, its `getId()` returns the ID of that other row.

::: danger Do not change or delete by its getId()
`delById(id)`, `update(column, value, id)`, `modify(id, ...)` and `update` with a new object all change the row that really has this ID, and there is no error.
:::

If you pass the loaded object to `update`, `updateIf` or `updateAll`, or delete it with a query, you get a `DataAccessException` and nothing changes. While the table has such a row, `forEachBatch` throws an exception and cannot go through the table at all.

What to do:

1. Stop the server and back up the database file.
2. Open it with an SQLite tool, list these rows, and compare each with the other row of the same player:

   ```sql
   SELECT rowid, * FROM wallets WHERE id IS NULL;
   ```

3. Decide which data to keep. Delete a surplus row by its `rowid`, and keep `id IS NULL` in the condition so that you cannot delete a wrong row:

   ```sql
   DELETE FROM wallets WHERE rowid = 4 AND id IS NULL;
   ```

4. To merge two rows, first change the row that has the ID, then delete the one without.
5. Start the server and check that the warning is gone.

You can also delete the row in code with `del(WhereCondition...)`. The conditions must match only that row. Try them on the backup first and make sure that they find exactly one.

MySQL does not accept rows without an ID, so it does not have this problem.

## Upgrading the audit_log Table of an Old Example {#audit-log-table}

Two example entities in earlier documentation used the same table name, `audit_log`. Now `AuditEntry`, with the columns `action` and `details`, uses `audit_entry`. If you copied it and want the new name, stop the server, back up, and look at the columns of the old table:

| Columns in the old table | What to do |
|---|---|
| Only `action` and `details` | `ALTER TABLE audit_log RENAME TO audit_entry` |
| Only `message` and `timestamp` | Nothing. The table belongs to the other example |
| Both pairs | Copy the rows of `AuditEntry` to a new table `audit_entry`, check them, then delete them from the old table by ID |

On JSON, move the files of `AuditEntry` from `audit_log/` to `audit_entry/` beside it.

## One Entity Class per Table {#shared-tables}

Do not let two entity classes write to the same `@Table` name. One case cannot be avoided: when [your module is replaced while the server runs](#replacing-running-module), the old and the new code use the table at the same time. On JSON:

- Saving a row writes only the fields that the class has. Fields that only the other class has stay as they are. For fields that both have, the later write counts.
- A row that is deleted and inserted again does not get the fields of the other class back.
- After a restart, only the new entity class is left. When it first saves a row, it removes the fields that it does not have.

For other limits, see the [compatibility notes](https://github.com/UltiKits/UltiTools-Reborn/blob/main/COMPATIBILITY.md).

### Replacing a Running Module {#replacing-running-module}

`PluginManager#register` can put a new version of a module in place while the server runs. The old version saves its last data after the new one has started, so it can overwrite values that the new version stored in the same fields.

::: danger Do not convert data while you replace a running module
Converted values can change back to the old ones, or miss what the old version saved last. Install an update that converts data while the server is stopped.
:::

- On JSON, if one side has an open transaction, the other waits up to 5 seconds for each read or write of the same table. After that it throws `DataAccessException`, and the data is not stored. Do not keep a transaction open for long while the new version starts.
- If the new version fails to start, the data it has already stored stays, and the old version sees it at once.

Updates installed with `/upm` take effect at a restart, and an external plugin has to end its old connection first, so neither has this problem.

## Checks Before a Release {#before-release}

- Use a new version number. UltiTools saves a copy before it opens the data only if the version number has changed. `-SNAPSHOT` builds that keep their version number do not get this copy, and neither does a module that is replaced while the server runs.
- Start once on SQLite and once on JSON with real data from an older version, and look for warnings in the log. If you have MySQL users, test MySQL too.
- If you added `@Unique`, widened a column, or changed a type, write in your release notes what server owners have to do, and remind them to back up first.
- Do not open an SQLite file that UltiTools manages with a connection of your own.
