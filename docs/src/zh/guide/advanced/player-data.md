# 玩家数据 <Badge type="info" text="7.10+" />

你想为每名玩家存一行数据，例如称号和点数，并且随时能读到，包括在每 tick 运行的代码里。`PlayerDataService` 会在玩家进服时从数据库读出这一行，放在内存里，玩家退出时丢掉。

模块和外部插件的用法相同。玩家自己开关的选项，用[玩家开关](./player-toggles)更省事。一名玩家有好几行，或者数据不用存进数据库，见[玩家缓存](./player-cache)。

## 基本用法 {#basic-usage}

实体类和[数据存储](../essentials/data-storage)里的一样，行的 ID 是玩家的 UUID：

<<< @/../examples/src/main/java/com/ultikits/docs/playerdata/PlayerProfile.java

注入 `PlayerDataService`，在构造方法里调用 `of`。这样从第一名玩家进服起就会读取：

<<< @/../examples/src/main/java/com/ultikits/docs/playerdata/TitleService.java#basic

- `get` 只读内存，可以随时调用。
- `change` 把修改写进数据库，再更新内存里的那一份。玩家还没有行时，你的函数会收到一个新的对象。函数返回 `false` 表示不保存。
- `change` 也能改离线玩家的数据。

::: warning ID 必须是玩家的 UUID
也就是 `player.getUniqueId().toString()`。表里用了别的 ID，不会报错，但每名玩家看起来都没有数据。
:::

## 还没有读到的时候 {#not-loaded}

`get` 有三种结果。「还没读到」和「没有数据」是两回事，先看 `isLoaded()`：

| `isLoaded()` | `row()` | 含义 |
|---|---|---|
| `false` | 空 | 玩家不在线、还在读取，或者读取失败 |
| `true` | 空 | 读完了，这名玩家没有数据 |
| `true` | 有 | 数据库里的那一行。不要直接改它，用 `change` |

读取失败会自动重试，成功之前一直是「还没读到」。

### 进服时使用 {#on-join}

读取从玩家进服时才开始。在你的 `PlayerJoinEvent` 监听器里，`get` 多半还是「还没读到」：

![时间线：玩家进服时开始读取。你的进服监听器运行时，get 多半还没读到。读完以后 get 和 change 都能用。退出事件的 MONITOR 优先级丢掉内存里的数据。](./player-row-life.svg)

进服就要用时，调用 `load` 等它读完，再回到玩家所在的线程：

<<< @/../examples/src/main/java/com/ultikits/docs/playerdata/JoinTitle.java#join

退出监听器要用这一行，优先级必须低于 `MONITOR`。

## 修改数据 {#player-data-change}

`change` 从数据库里最新的那一行开始改，不会用内存里的旧数据盖掉别人的修改。点数够不够这类判断，要写在传给 `change` 的函数里，不要用 `get` 的结果来判断。

- 函数里只读写这一行。它不在服务器线程上运行，还可能运行好几次。发消息、给物品，等结果是 `WRITTEN` 以后再做。
- 同一名玩家的修改按调用的顺序执行。在函数里等待同一名玩家的另一次修改，会一直卡住。
- 不要在服务器线程上等待结果。SQLite 文件被别的程序占用时，可能要等约 30 秒。
- 结果是 `CONTENDED` 时，一直有人同时在改，没有保存。
- 修改失败时，可能已经保存了。不要自动退款，见[结果不明](#player-data-unload-timeout)。
- 这两种情况，UltiTools 都会记一条警告，不会自动重试。
- 它不会加入你已经打开的[事务](./transactions)，那个事务撤销时，它不会一起撤销。

::: warning JSON 的修改不会马上写进文件
使用 `json` 存储时，修改先在内存里，默认最长 10 秒后写进文件。这段时间里服务器崩溃，修改会丢失。SQLite 和 MySQL 没有这个问题。
:::

## 扣了东西再给物品 {#purchase}

玩家花点数买东西，扣除成功以后，玩家可能已经退出。这时要把点数还给他。用 [`runOrElse`](./scheduling/scheduler#run-or-else) 给物品，它保证两个函数里恰好运行一个：

<<< @/../examples/src/main/java/com/ultikits/docs/playerdata/PointShop.java#buy

![流程图：先扣点数。没有扣成就告诉玩家。扣成后用 runOrElse 给物品，玩家还在就给物品，玩家已退出或模块已卸载就用 change 退还。修改失败时不知道扣没扣，只记录，不退还。](./player-purchase.svg)

- 退还时不要等待 `change` 的结果，例如调用 `join()`。它可能就在上一次修改的线程上，会一直等到卸载超时，退款也跟着丢掉。
- 扣除之后的步骤不要用 `thenRunAsync` 这类带 `Async` 的方法。模块卸载时它可能不运行，也没有任何提示。
- 退还也可能失败或没有保存，所以例子里同样记下玩家和点数。
- 不想退款，而是等玩家下次进服再给，用[欠玩家的物品](../essentials/items#owed-items)。

服务器在扣除之后、给物品之前崩溃，两个函数都不会运行。

## 卸载与停服 {#player-data-unload}

修改在调用 `change` 时就开始保存，停服时不用再保存一遍。

- 卸载模块、断开插件或停服时，UltiTools 最多等 10 秒，让已经调用的修改完成。上面例子里的退还也包括在内。
- 10 秒到了还没开始的修改会丢掉，并记在日志里。
- `@PreDestroy` 和 `unregisterSelf()` 在这之后才运行。在里面调用 `load` 或 `change`，会抛出 `RejectedExecutionException`。

### 结果不明 {#player-data-unload-timeout}

有两种失败，不知道到底保存了没有：

- 保存途中数据库断开连接，得到 `DataAccessException`。
- 卸载或停服时 10 秒到了，修改还在保存，得到 `TimeoutException`。处理它的代码可能在 `@PreDestroy` 之后才运行。

::: danger 修改失败时不要自动退款
扣除可能根本没有保存，退款就等于白送。记下玩家和金额，让管理员检查那一行。
:::

## 多台服务器 {#player-data-servers}

几台服务器共用一个 MySQL 数据库时，内存里的那一份看不到别的服务器刚做的修改，也看不到你用操作器做的修改。显示可以用它，要准确的判断写在 `change` 里。想马上看到最新的数据，调用 `load`，它会重新读取并更新内存。

更多注意事项见[多台服务器共用数据库](../essentials/data/shared-database)。

## 限制 {#limitations}

- 在卸载之前打开数据，例如在构造方法里。卸载开始以后，第一次对某个实体调用 `of` 会被拒绝。
- 退还时用 `change`，不要用操作器的 `modify`。`change` 会排在这名玩家之前的修改后面，`modify` 不会，结果可能被盖掉。
- 实体的 `onUpdate` 和 `onCreate` 里不要等待别的修改或服务器线程。在 SQLite 上，你的其他玩家数据都要跟着等，最长 30 秒。
- 卸载开始后，[串行队列](./scheduling/scheduler#serial)不再接受新任务。要在修改完成以后做的工作，写在同一个队列任务里。
