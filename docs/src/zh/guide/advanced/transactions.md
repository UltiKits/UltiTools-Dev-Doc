# 事务

把几次写入放进一个事务，它们就会一起保存，或者一起撤销。转账、购买、发货记录都需要它，否则服务器中途崩溃时，可能扣了钱却没有记录。

SQLite、MySQL 和 JSON 都支持事务，模块和外部插件的用法相同。本页的例子直接使用[操作器](../essentials/data-storage)。想用注解，见[声明式事务](./declarative-transactions)。

## 基本用法 {#基本用法}

好友关系存成两行，每人一行。两行要么都有，要么都没有：

<<< @/../examples/src/main/java/com/ultikits/docs/transactions/FriendList.java#befriend

- 代码正常结束就提交。抛出任何异常，里面的写入全部撤销，异常再传给调用者。
- 你自己捕获的异常不会撤销事务。要撤销，就让异常离开 `transaction(...)`。
- 同一个模块或插件的所有表都在同一个事务里，用哪个操作器开启都一样。
- 只包括当前线程上的读写。你交给别的线程的工作、别的插件的数据，都不在里面。
- 发出的消息、给出的物品不会撤销，请等事务结束后再做。
- 在事务里再调用 `transaction(...)`，会加入外面的事务，由最外层提交。

事务里的代码可以返回一个值。这种写法声明了 `throws Exception`，下一节就是例子。

## 先读后写 <Badge type="info" text="7.10+" /> {#先读后写}

写入的内容取决于先读到的数据时，例如余额够才能买，用 `writeTransaction`，并用 [`modify`](../essentials/data/operations#modify) 修改那一行：

<<< @/../examples/src/main/java/com/ultikits/docs/transactions/PurchaseService.java#buy

这里没有得到 `WRITTEN` 时，事务里还什么都没写，直接返回就行。如果前面已经写过别的行，要抛出异常，否则那些写入照样会提交。[转账的例子](../essentials/data/operations#modify-in-transaction)就是这样做的。

::: danger 不要在事务里读出余额、算好，再用 update 写回
事务保证一起保存，不保证没有别人同时修改。在 MySQL 上，两次扣款可能读到同一个余额，后提交的会盖掉先提交的。
:::

`writeTransaction` 和普通的 `transaction` 有什么不同，要看存储：

| 存储 | `writeTransaction` 做什么 | 你读过的数据会不会被别人改 |
|---|---|---|
| SQLite | 开始前先锁住整个数据库文件 | 不会 |
| JSON | 第一次读或写一张表时锁住这张表，`transaction` 也一样 | 不会 |
| MySQL | 不加锁，和 `transaction` 一样 | 会，所以还要用 `modify` 或 `updateIf` |

- `modify` 返回 `CONTENDED`，或 `updateIf` 返回 `false`，说明有人抢先改了。结束这个事务，再从头做一遍。在同一个事务里重新读，可能还是旧值。
- 在 SQLite 上，普通的 `transaction` 读过数据以后，只要别人写过，它的第一次写入就会马上失败。
- SQLite 正被别人写入时，`writeTransaction` 最多等 3 秒，再不行就抛出 `DataAccessException`（`ULTI-3006`），你的代码不会运行。所以不要在主线程上调用它。
- `writeTransaction` 要放在最外层。在 `transaction` 或 `@Transactional` 方法里调用它，会抛出 `IllegalStateException`。反过来可以。

## 批量写入 {#批量操作}

一次插入很多行，用 `insertAll`。它自己就是一个事务，任何一行失败，整批都不保存。提交时出错则[不一定](#commit-outcome-unknown)：

<<< @/../examples/src/main/java/com/ultikits/docs/transactions/FriendList.java#import

在 JSON 上，已经存在的 ID 不算失败。那一行保持原样，其他行照常保存，也没有提示。

`updateAll` 也是整批成功或整批不写，但它写回每一行的所有列。读出来以后别人做的修改会被盖掉。给所有账户加利息这类工作，请[分批处理并用 `modify`](../essentials/data/operations#table-batches)。

`query()...delete()` 不是一个事务，它每 100 行提交一次。中途失败时，前面的行已经删掉了。

## 提交失败时 <Badge type="info" text="7.10+" /> {#commit-outcome-unknown}

提交时 MySQL 的连接可能断开，这时谁也不知道数据库有没有保存。框架抛出 `CommitOutcomeUnknownException`，意思是「不知道结果」，不是「没有保存」。SQLite 提交出错时也会抛出它。这时直接重做，可能发两次钱；直接退款，也可能多退。

让操作可以安全地重做：开始之前先定一个 ID，在同一个事务里写一行用这个 ID 的记录。重做时发现记录已经在，就什么也不做。

<<< @/../examples/src/main/java/com/ultikits/docs/transactions/DepositService.java#deposit

ID 要能代表这一次存款，例如投票网站给的编号，或者事先存好的 UUID。第二次也可能失败，例如数据库一直连不上。把 ID 留着，以后用同一个再试。

别的异常也不都表示「没有保存」：

| 情况 | 结果 |
|---|---|
| 事务里，提交之前抛出异常 | 没有保存 |
| 提交时抛出 `UnexpectedRollbackException` | 没有保存 |
| 提交时抛出 `CommitOutcomeUnknownException` | 不知道 |
| 事务外的单次写入，连接断开 | 不知道，抛出的是普通的 `DataAccessException` |
| JSON 的事务提交失败 | 没有保存 |

## 锁和等待 {#json-事务行为}

事务要短。在它结束之前，别人可能一直在等：

| 存储 | 事务写过之后，谁要等 | 等多久 |
|---|---|---|
| SQLite | 同一个数据库文件的所有写入 | 3 秒，然后抛出异常 |
| JSON | 同一张表的所有写入，以及别的事务的读取 | 5 秒，然后抛出异常 |
| MySQL | 修改同一行的写入 | 由数据库的设置决定 |

- 普通的读取不用等，读到的是已经提交的数据。你自己的事务能读到自己还没提交的写入。
- 不要在事务里等网络、等玩家，或者等另一个线程。
- 两个事务互相等对方时，JSON 和 MySQL 会让其中一个马上失败。框架不会替你重试，请把整个事务重做一遍。
- 提交时在当前线程上写磁盘。主线程上只做很小的事务。

用 JSON 时，事务还有一个好处：`transaction(...)` 返回时，数据已经写进磁盘。事务外的写入[最多要等 10 秒](../essentials/data/backends#json)，这期间崩溃就丢了。

## 用操作器还是用注解 {#编程式-vs-声明式}

| | `transaction(...)`、`writeTransaction(...)` | [`@Transactional`](./declarative-transactions) |
|---|---|---|
| 在哪里能用 | 任何地方 | 容器创建的对象的方法上 |
| 抛出受检异常，例如 `IOException` | 撤销 | 默认提交，要用 `rollbackFor` 指定 |
| 先读后写 | 用 `writeTransaction` | 没有对应的设置 |
| JSON 上读取时锁表 | 是 | 默认不锁 |

拿不准时用操作器。

## 旧链接去哪了 {#moved}

本页原来的一部分内容搬到了别的页。打开旧链接会自动转到新位置。没有转过去时，在这里查找。

| 现在的页面 | 原来的标题 |
|---|---|
| 本页 | [无返回值事务](#基本用法){#无返回值事务 .moved-anchor}、[带返回值事务](#先读后写){#带返回值事务 .moved-anchor}、[insertAll](#批量操作){#insertall .moved-anchor}、[updateAll](#批量操作){#updateall .moved-anchor}、[工作原理](#json-事务行为){#工作原理 .moved-anchor}、[完整示例](#先读后写){#完整示例 .moved-anchor}、[使用编程式事务](#编程式-vs-声明式){#使用编程式事务-dataoperator-transaction-当 .moved-anchor}、[使用声明式事务](#编程式-vs-声明式){#使用声明式事务-transactional-当 .moved-anchor} |
| 声明式事务 | [声明式事务](./declarative-transactions){#声明式事务 .moved-anchor}、[前置条件](./declarative-transactions#not-applied){#前置条件 .moved-anchor}、[基本用法](./declarative-transactions#basic-usage){#基本用法-1 .moved-anchor}、[注解属性](./declarative-transactions#attributes){#注解属性 .moved-anchor}、[传播行为](./declarative-transactions#propagation){#传播行为 .moved-anchor}、[隔离级别](./declarative-transactions#attributes){#隔离级别 .moved-anchor}、[自定义回滚规则](./declarative-transactions#rollback-rules){#自定义回滚规则 .moved-anchor}、[只读事务](./declarative-transactions#attributes){#只读事务 .moved-anchor}、[超时配置](./declarative-transactions#attributes){#超时配置 .moved-anchor}、[重要限制](./declarative-transactions#not-applied){#重要限制 .moved-anchor} |
| 存储后端的差异 | [JSON 实体 id](../essentials/data/backends#json-ids){#json-实体-id .moved-anchor} |
