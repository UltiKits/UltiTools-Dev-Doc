# 声明式事务

在方法上写 `@Transactional`，整个方法就在一个[事务](./transactions)里运行：正常返回时提交，抛出运行时异常时撤销。模块和外部插件都能用，方法所在的对象要由[容器](./ioc-container)创建。

## 基本用法 {#basic-usage}

<<< @/../examples/src/main/java/com/ultikits/docs/transactions/FriendService.java#service

在命令或监听器里注入 `FriendService`，直接调用 `befriend` 就行。同一个类里的方法互相调用，注解同样有效。

外部插件把 `plugin` 字段的类型换成 `JavaPlugin`，用 `UltiToolsAPI.getDataOperator(plugin, Friend.class)` 取得操作器，其余相同。

::: warning 读出余额再写回，请不要用这个注解
`@Transactional` 没有先加锁的设置。扣钱、转账请用 [`writeTransaction` 加 `modify`](./transactions#先读后写)，并放在最外层。从里面调用的 `@Transactional` 方法会加入它。
:::

## 不生效的情况 {#not-applied}

| 情况 | 结果 | 改法 |
|---|---|---|
| 对象是你自己 `new` 的 | 没有事务，也没有提示 | 加 `@Service`，让容器创建并注入 |
| 方法是 `private`、`static` 或 `final` | 没有事务，启动时有警告 | 改成普通的 `public` 方法 |
| 注解只写在接口的方法上 | 没有事务，启动时有警告 | 写到实现类的方法上 |
| 类是 `final` 或 `sealed` | 容器创建对象时失败 | 去掉这个修饰，或者用 `transaction(...)` |

注解也可以写在类上，对类里所有能拦截的方法有效，包括 getter。这样每次读一个字段都会开启一次事务，所以一般只写在需要的方法上。方法上的注解优先于类上的，两处的设置不会合并。

## 哪些异常会撤销 {#rollback-rules}

| 方法抛出 | 默认 |
|---|---|
| `RuntimeException`、`Error` | 撤销 |
| 受检异常，例如 `IOException` | **提交**，异常照样传给调用者 |
| [`Refusal`](./exception-handling#refusals) <Badge type="info" text="7.13+" /> | 撤销 |

方法可能抛出受检异常时，用 `rollbackFor` 指定它也要撤销：

<<< @/../examples/src/main/java/com/ultikits/docs/transactions/FriendService.java#rollback-for

- 反过来，`noRollbackFor` 列出的异常不会撤销。例如拒绝玩家之前已经写好的内容要留下，就写 `noRollbackFor = Refusal.class`。
- 两个属性都匹配时，类型更接近的那个有效。一样接近时撤销。
- 方法同时写了 `@ExceptionCatch`，异常被它换成了正常返回值，事务就会提交。

## 事务里再调用事务 {#propagation}

`@Transactional` 方法调用另一个 `@Transactional` 方法时，默认加入同一个事务。里面的方法失败后，外面的方法即使捕获了异常，整个事务也只能撤销。外面的方法返回时会抛出 `UnexpectedRollbackException`。

![左边：两个方法在同一个事务里，里面的方法失败，外面捕获了异常，最后所有写入都撤销。右边：里面的方法用 REQUIRES_NEW，有自己的事务，外面失败时，里面已经提交的写入仍然保留。](./nested-transactions.svg)

要让一部分写入不受外面的影响，用 `REQUIRES_NEW` 给它单独的事务。例如不管操作成不成功，都要留下记录：

<<< @/../examples/src/main/java/com/ultikits/docs/transactions/AuditService.java#requires-new

::: warning 在 SQLite 上，要在外面的方法写入之前调用它
外面写过以后，整个数据库文件已经锁住，里面的写入会马上失败。可以先记录再写入，或者等外面的事务结束后再记录。
:::

`propagation` 的全部取值：

| 取值 | 外面已有事务 | 外面没有事务 |
|---|---|---|
| `REQUIRED`（默认） | 加入 | 开启新的 |
| `REQUIRES_NEW` | 暂停外面的，开启新的 | 开启新的 |
| `SUPPORTS` | 加入 | 不用事务 |
| `NOT_SUPPORTED` | 暂停外面的，不用事务 | 不用事务 |
| `MANDATORY` | 加入 | 抛出 `IllegalStateException` |
| `NEVER` | 抛出 `IllegalStateException` | 不用事务 |

- 在 SQLite 上，`NOT_SUPPORTED` 里的写入和 `REQUIRES_NEW` 有同样的限制。
- 在 JSON 上，`REQUIRES_NEW` 不会被外面的锁挡住。里外都写了同一行时，外面后提交，会盖掉里面写的。
- 暂停外面的事务时，它仍然占着一个数据库连接。一个 SQLite 文件最多同时用 10 个连接。

## 其他属性 {#attributes}

只有开启事务的那个方法，它的这些设置才有效。加入别人的事务时会忽略。

| 属性 | 默认 | 作用 |
|---|---|---|
| `isolation` | 数据库的默认级别 | 原样交给 SQLite 或 MySQL。在 JSON 上，`REPEATABLE_READ` 和 `SERIALIZABLE` 会在第一次读取时锁住那张表，其他级别读取时不加锁 |
| `readOnly` | `false` | MySQL 和 JSON 拒绝写入。**SQLite 上不起作用**，写入照样保存 |
| `timeout` | 没有限制 | 事务最多用多少秒 |

`timeout` 只限制数据库操作，不会打断你的代码：

- SQLite 和 MySQL：每条语句把剩下的时间作为超时，最少 1 秒。时间用完不会自动撤销。
- JSON：时间用完后，下一次读写会抛出异常，事务只能撤销。
