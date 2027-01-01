# 调度器

`Scheduler` 让你从命令、监听器或服务里安排一项工作：稍后执行、重复执行，或换到正确的线程上执行。每个模块和每个已连接的外部插件都有自己的一个，卸载时框架会取消它里面的任务。

要一直按固定间隔执行时，用[定时方法](../scheduled-tasks)更简单。

通过构造函数[注入](../ioc-container)它，不要自己创建。本页标了 7.10+ 的功能，模块要声明 `api-version: 71000` 或更高。

## 选择在哪里执行 {#contexts}

![选择调度器的方法。要读写文件、网络或数据库时，如果必须按顺序做完，用 serial，否则用 async。要改游戏里的东西时，跟着某个玩家或实体用 entity，改某个位置的方块用 region，其他用 global。](./choose-context.svg)

| 方法 | 在哪里执行 | 时间怎样计算 |
|---|---|---|
| `global()` | 服务器线程 | tick |
| `region(位置)` | 服务器线程。位置没有世界时抛出 `IllegalArgumentException` | tick |
| `entity(实体)` | 服务器线程。实体离开后不再执行 | tick |
| `async()` | 后台线程，先后顺序不定 | 实际时间 |
| `serial("名称")` <Badge type="info" text="7.10+" /> | 每个名称一个后台线程，按提交的顺序执行 | 实际时间 |

框架不支持 Folia。

## 提交任务 {#submit}

五秒以后给玩家发一条消息：

<<< @/../examples/src/main/java/com/ultikits/docs/timing/Arena.java#later

| 方法 | 作用 |
|---|---|
| `run(任务)` | 尽快执行一次。不会当场执行，在服务器线程上最早是下一个 tick |
| `runLater(等待时间, 任务)` | 等一会儿再执行一次 |
| `runRepeating(等待时间, 间隔, 任务)` | 重复执行。任务收到一个 `TaskHandle`，调用它的 `cancel()` 就停止 |
| `supply(任务)` | 执行一次，返回 `CompletableFuture`，里面是任务的结果 |

- 时间用 `Duration`，也可以用 `Ticks.of(10)`。按 tick 计算时向上取整，51 毫秒算两个 tick。负的等待时间会抛出异常。
- 重复任务按固定的频率执行，不是做完以后再等一个间隔。某一次耗时太长时，下一次会来得更快。
- 后台任务到时间后，也可能要等线程空出来才开始。

### 切回服务器线程 {#return}

先在后台读取数据，再回到玩家所在的线程：

<<< @/../examples/src/main/java/com/ultikits/docs/timing/Arena.java#load

`scheduler.entity(player)` 可以直接当作 `Executor` 传给 `CompletableFuture`。

### 任务抛出异常 {#failures}

- `run` 和 `runLater` 的任务抛出异常时，日志里有一条警告。
- 重复任务抛出异常时也有日志，下一次照常执行。
- `supply` 的异常只在返回的 future 里，不写日志。不检查它，错误就没有人知道。

## 玩家离开或死亡 {#entity}

- 实体被移除或玩家退出后，`entity` 上的任务结束，不再执行，也没有日志。需要补救时用 [`runOrElse`](#run-or-else)。
- 玩家停在死亡界面时，一次性任务到时间就直接结束。重复任务跳过这几次，重生后继续。
- 死亡动画还在播放时，任务仍会执行。不想对死亡的玩家执行时，在任务里检查 `player.isDead()`。

### 等玩家重生 <Badge type="info" text="7.10+" /> {#when-unavailable}

传入 `WhenUnavailable.DEFER`，一次性任务就会等到玩家重生后再执行。玩家退出时它仍然结束。

### 每名玩家只等一个任务 <Badge type="info" text="7.10+" /> {#pending-tasks}

`PendingTasks` 替你记住谁已经有任务在等。每种用途创建一个，例如在构造函数里写 `greetings = new PendingTasks(scheduler)`：

<<< @/../examples/src/main/java/com/ultikits/docs/timing/Arena.java#greet

玩家已经有一个在等时，不会再加一个。`isPending(player)` 可以查询。任务开始执行、被取消或玩家退出后，就可以再加。

## 没有执行就补救 <Badge type="info" text="7.10+" /> {#run-or-else}

玩家已经付了钱，但在交付之前退出。用 `runOrElse`，两段代码恰好执行一段：

<<< @/../examples/src/main/java/com/ultikits/docs/timing/Arena.java#deliver

| `reason` | 什么时候 |
|---|---|
| `ENTITY_UNAVAILABLE` | 实体已经离开，或玩家停在死亡界面 |
| `OWNER_UNLOADED` | 模块已经卸载，或插件已经断开 |
| `CANCELLED` | 开始之前被取消 |
| `SUBMISSION_FAILED` | 服务器没有接受任务，日志里有原因 |

- 第一段开始以后抛出异常，也算执行过，不会再执行第二段。背包满了也一样，所以例子把放不下的物品掉在玩家脚下。
- 第二段可能在任何线程上执行，也可能在 `runOrElse` 返回之前执行。不要在里面等待，也不要访问世界。
- 卸载时调度器不接受新任务，所以第二段要直接做完。给存在数据库里的玩家数据退款时，调用 [`PlayerData#change`](../player-data#player-data-unload) <Badge type="info" text="7.11+" />，不要等它的结果。
- 服务器崩溃时，两段都不执行。
- 以后可能增加新的原因，`switch` 里要写 `default`。

## 按顺序写入 <Badge type="info" text="7.10+" /> {#serial}

`async()` 的任务先后不定，卸载时还没开始的会被取消。保存文件这类工作用 `serial`：

<<< @/../examples/src/main/java/com/ultikits/docs/timing/Arena.java#serial

- 名称相同就是同一个队列，一次只执行一个任务。名称用固定的几个。
- 一个任务抛出异常，不影响后面的任务。
- 队列没有长度上限。
- 不要在任务里等待同一个队列的另一个任务，它永远不会开始。

## 辅助类 <Badge type="info" text="7.10+" /> {#helpers}

它们在模块卸载或插件断开时自己结束，不受重载影响。

### 分批处理 {#batch}

一次处理几千个对象会让服务器卡住。`BatchRun` 每个 tick 只处理几个，下面是 50 个：

<<< @/../examples/src/main/java/com/ultikits/docs/timing/Arena.java#batch

- 传入 ID，不要传入实体。处理到它时情况可能变了，要重新查找并再检查一遍。
- 某一项失败不影响其他项。只有第一次失败写日志，`failed()` 是失败的总数。

### 倒计时 {#countdown}

`Countdown` 每隔一段时间执行一次，执行前按你选的剩余时间提醒：

<<< @/../examples/src/main/java/com/ultikits/docs/timing/Arena.java#countdown

- 所有时间都要是整秒。不短于间隔的提醒会被跳过。
- `remaining()` 是剩下的时间，`restart()` 重新数一个完整的间隔，`cancel()` 结束它。
- 服主改了间隔时，取消旧的，再开始一个新的。

### 失败后重试 {#retry}

`RetryingTask` 在后台执行，失败后再试，每次多等一倍的时间，直到上限：

```java
RetryingTask.untilSuccess(scheduler, "Shop sync",
        Duration.ofSeconds(5), Duration.ofMinutes(5), this::syncShop);
```

`untilSuccess` 成功一次就结束。`repeating` 成功以后还会按间隔继续执行。连续失败时，只有第一次写完整的错误，以后每次写一行。

::: warning 只重试可以重做的工作
失败的那一次可能已经做了一部分，下一次从头开始。付款这类只能做一次的工作，要先检查是否已经做过。
:::

## 取消任务 {#cancel}

`run`、`runLater` 和 `runRepeating` 返回 `TaskHandle`：

- `cancel()` 阻止还没开始的执行，不中断正在运行的那一次。一次性任务已经开始时返回 `false`。
- `completion()` 在任务以后都不会再执行时完成。任务失败、被取消或实体已经离开时，它带着异常完成。
- `state()` 是现在的状态。

取消 `supply` 返回的 future 时，还没开始的任务不再执行；已经开始的会做完，结果丢弃。

## 卸载时 {#unload}

![卸载的顺序。先等 serial 队列里的任务做完，它和异步命令一共最多等十秒。然后取消其他任务，调用 onUnregister，再调用 @PreDestroy。队列关闭以后提交的任务会被拒绝。](./unload-order.svg)

- 十秒用完时，还没开始的任务会丢失，日志写明队列的名称和丢掉几个。停服时，全部模块共用这十秒。
- 重复的任务和等待时间还没到的任务直接取消，`serial` 上的也一样。
- 等待期间服务器线程不做别的事。队列里的任务不能等待 `global()`、`region` 或 `entity` 上的工作，否则会一直等到时间用完。
- 卸载以后再提交任务，会抛出 `RejectedExecutionException`。`runOrElse` 不抛，它执行第二段。
- 直接交给 Bukkit 的任务，框架不会取消。
- 模块加载失败时，已经提交的任务同样会取消。

::: danger 最后一次保存不要提交给调度器
`onUnregister()`、`@PreDestroy` 和外部插件的 `onDisable()` 运行时，调度器已经关闭。请在这些方法里直接保存。
:::

## 服务器没人时 {#paused}

Paper 可以在没人时暂停服务器。暂停期间，`global()`、`region` 和 `entity` 上的任务要等有人进服才执行，同步的定时方法和从配置读取时间的定时方法也一样。`async()` 和 `serial` 不受影响。面板或控制台的命令这时仍会运行，但它们提交到 `global()` 的工作要等。
