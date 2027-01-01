# 数据库出错时

读写数据失败时抛出 `DataAccessException`。它和它的子类都是 `RuntimeException`，不用写 `throws`。

## 按类型处理 {#types}

| 异常或错误码 | 意思 | 怎么做 |
|---|---|---|
| `UniqueConstraintException` <Badge type="info" text="7.10+" /> | 有[重复的值](./unique-and-indexes#unique)，没有写入 | 告诉玩家已经有了 |
| `CommitOutcomeUnknownException` <Badge type="info" text="7.10+" /> | 提交时出错，多半是连接断开，[不知道有没有保存](../../advanced/transactions#commit-outcome-unknown) | 不要直接重做，也不要直接退款 |
| `UnexpectedRollbackException`，`ULTI-3009` | 里面一层的事务失败过，整个事务已经撤销 | 让里面的异常传出来，见[事务里再调用事务](../../advanced/declarative-transactions#propagation) |
| `ULTI-3010` | 这个实体不属于你的模块或插件，或外部插件[还没有连接好](../data-storage#entity-registration) | 修正代码 |
| `ULTI-3006` | 事务无法开始、运行、提交或撤销 | 看它的原因 |

错误码用 `getErrorCode()` 取得，不要解析消息的文字。

::: danger 只看 ULTI-3006，不知道有没有保存
提交失败时也是这个错误码。先捕获 `CommitOutcomeUnknownException`，再处理其他异常。
:::

`UnexpectedRollbackException` 不是 `DataAccessException` 的子类，要单独捕获。两者都不是 `SQLException`。

## 找出数据库的原因 <Badge type="info" text="7.10.1+" /> {#sql-cause}

沿着 `getCause()` 找到第一个 `SQLException`，检查它的 `getErrorCode()`。这是数据库的错误码，和上一节框架的错误码不同。

- 每种数据库的数字不同。重复的值在 MySQL 上是 1062。在 SQLite 上，违反任何约束都是 19。
- MySQL 还可以检查 `getSQLState()`。SQLite 上它是 `null`。
- 找到的多半只是普通的 `SQLException`。更具体的类型，例如 `SQLIntegrityConstraintViolationException`，在它的 `getNextException()` 里。批量写入时在 `BatchUpdateException` 的 `getCause()` 里。

异常、日志和错误报告里只有带 `?` 的 SQL 语句，没有你写入的值。排查时需要知道是哪个值，就在写入的地方自己记录。
