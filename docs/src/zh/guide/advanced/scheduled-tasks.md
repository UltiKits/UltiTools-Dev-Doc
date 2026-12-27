# 定时任务

本页介绍自 v7.0.0 起的调度行为。6.x 示例见 [v6.5.0 归档指南](/zh/v6.5.0/guide/advanced/scheduled-tasks.html)。

用 `@Scheduled` 声明托管 Bean 的定时任务。需要直接提交任务时，注入 `com.ultikits.ultitools.scheduling.Scheduler`。

本页面向模块和插件的代码。服主在面板中设置的任务（例如每天重启）见[服务器定时任务](./server-schedule)。

## 基本用法

在任意受容器管理的 Bean（如 `@Service`）中，给 `void`、无参方法添加 `@Scheduled`（自 v7.10.0 起，也可以接收一个[停止信号](#stop-signal)）：

<<< @/../examples/src/main/java/com/ultikits/docs/scheduled/AutoSaveService.java

::: tip Tick 换算
服务器以每秒 20 tick 运行时，20 个服务器 tick 等于一秒；服务器卡顿时所需时间会增加。使用字面量的异步任务则按每个配置 tick 固定换算为 50 毫秒。
:::

## 注解属性

| 属性 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| `delay` | `long` | `0` | 首次执行前的延迟 tick 数；自 v7.0.0 起，负数延迟字面量会导致模块加载被拒绝 |
| `period` | `long` | `-1` | 重复间隔 tick 数；非正数表示只执行一次 |
| `async` | `boolean` | `false` | 在异步工作线程而非主线程上运行方法体 |
| `overlap` | `Overlap` | `Overlap.ALLOW` | 自 v7.10.0 起，`Overlap.SKIP` 会在上一次执行未结束时丢弃到期的执行，见[重叠执行](#overlapping-runs) |

`period` 和 `delay` 也可以通过 `config`、`periodKey`、`delayKey` 从配置项读取，见[绑定到配置项的时间](#绑定到配置项的时间)。

## 继承的方法

框架在 Bean 类及其父类上查找注解。每个继承了父类方法的托管 Bean 都会调度该方法。对于重写的方法，只看最具体的声明；若该声明未标注 `@Scheduled`，则不调度。配置绑定的方法也遵循同样的规则。

自 v7.3.0 起，框架检查同一个 Bean 的配置绑定时采用与任务注册相同的顺序：先按方法名称排序，再按参数类型名称排序。

## 一次性延迟任务

只设置 `delay`（`period` 保持默认 `-1`）即可在延迟后执行一次：

<<< @/../examples/src/main/java/com/ultikits/docs/scheduled/WelcomeService.java

## 重复任务

设置 `period` 为正数即可创建重复任务：

<<< @/../examples/src/main/java/com/ultikits/docs/scheduled/ScoreboardService.java

## 异步任务

不访问非线程安全 Bukkit 状态的工作（如 I/O 或计算）可以设置 `async = true`。使用字面量时，延迟和周期都按实际时间计（每个配置 tick 为 50 毫秒）；下面的方法未设置首次延迟，之后按 30 分钟的周期调度，不取决于服务器 tick 速率。[配置绑定的异步执行](#配置绑定的异步执行)不同，触发器按服务器 tick 计时。

<<< @/../examples/src/main/java/com/ultikits/docs/scheduled/InterestService.java

批量读取账户后、写入利息前，购买操作可能改变余额。任务通过批量读取取得账户 ID，再逐个读取当前余额，并用[条件更新](/zh/guide/essentials/data-storage#条件更新)仅在余额仍匹配时写入。任务跳过已删除的账户，每个账户最多尝试三次，三次写入都冲突时记录警告。如果你给实体增加了其他可变字段，也要把这些字段的旧值加入条件，因为更新会写回整个实体。

如果你使用过以 `balance` 存储余额的旧版示例，请先[填充 `account_data` 的 `balance_cents`](/zh/guide/essentials/data-storage#mysql-balance) 再切换。否则，任务在 MySQL 和 SQLite 上会跳过旧账户，在 JSON 上会把它们的余额保存为 `0`。

需要用结果访问 Bukkit 时，把这部分提交到对应的[调度上下文](#调度器-api)，例如对单个玩家用 `scheduler.entity(player).run(...)`。

## 重叠执行 {#overlapping-runs}

耗时的异步方法在下一次执行到期时可能仍在运行。默认情况下，配置绑定的任务照常开始下一次执行；使用周期字面量的任务则在上一次结束后立即开始下一次。

自 v7.10.0 起，设置 `overlap = Overlap.SKIP` 可以丢弃这次到期的执行。它不会排队，下一次尝试在一个周期之后。已交给工作线程但尚未开始的执行也算未结束。同步任务和一次性任务不会重叠，此设置对它们没有影响。

## 停止信号 {#stop-signal}

框架不会中断正在运行的方法。自 v7.10.0 起，定时方法可以接收一个 `com.ultikits.ultitools.scheduling.StopSignal` 参数，并在每处理完一部分工作后检查它：

```java
@Scheduled(config = BackupConfig.class, enabledKey = "backup.enabled",
        periodKey = "backup.minutes", unit = TimeUnit.MINUTES,
        async = true, overlap = Overlap.SKIP)
public void backUp(StopSignal stop) {
    for (Path file : pendingFiles()) {
        if (stop.isCancelled()) {
            return;
        }
        copy(file);
    }
}
```

模块卸载、外部插件断开、服务器停止，或重载关闭了任务的[开关设置](#on-off-setting)后，`isCancelled()` 返回 `true`。卸载时，它在 `@PreDestroy` 方法运行前改变。框架不会等待方法返回。在单元测试中，可以用 `() -> false` 直接调用该方法。

## 绑定到配置项的时间 {#绑定到配置项的时间}

模块可以让服主通过模块配置调整任务的执行时间。

用 `periodKey`、`delayKey` 或两者指定 `@ConfigEntry` 路径，取代对应的字面量。用 `config` 指定配置实体类。读取到的值以秒为单位，乘以 20 换算为 tick。默认值只写在配置字段上：

编译 `BoundScheduleConfig` 示例前，请先[配置 Lombok](../quick-start#lombok)。

<<< @/../examples/src/main/java/com/ultikits/docs/scheduled/BoundScheduleConfig.java

<<< @/../examples/src/main/java/com/ultikits/docs/scheduled/BoundScheduleService.java

针对 7.0，可以把下面两个类放到模块的同一个扫描包中，各自保存为同名 `.java` 文件。自动注册开启时由框架扫描配置类；关闭时在 `getAllConfigs()` 中只返回一个该类的实例。不要另建一个配置对象给任务读取。

```java
package com.example.mymodule.scheduling;

import com.ultikits.ultitools.abstracts.AbstractConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntry;

@ConfigEntity("config/economy.yml")
public class BoundScheduleConfig extends AbstractConfigEntity {
    @ConfigEntry(path = "interest.interval", comment = "Seconds between interest payouts")
    private int interestInterval = 1800;

    public BoundScheduleConfig(String configFilePath) {
        super(configFilePath);
    }
}
```

```java
package com.example.mymodule.scheduling;

import com.ultikits.ultitools.annotations.Scheduled;
import com.ultikits.ultitools.annotations.Service;

@Service
public class BoundScheduleService {
    @Scheduled(config = BoundScheduleConfig.class, periodKey = "interest.interval", delayKey = "interest.interval")
    public void distributeInterest() {
        // Add the payout logic here.
    }
}
```

`delayKey` 可以与 `periodKey` 指向同一个键，这样首次执行会先等待一个完整的间隔。像发放利息这类不应在加载时立即执行的任务，通常就需要这样写。键按 `@ConfigEntry(path = ...)` 声明的路径匹配；`path` 为空时按字段名匹配。

自 v7.13.0 起，键也可以指向整秒的 [`Duration`](../essentials/config-file#durations) 设置，由服主写成 `30s` 或 `1h30m`。模块和已连接的外部插件都适用。时长自带单位，因此 `unit` 对它不起作用。下文的取值范围仍然适用，`1500ms` 会被拒绝，不会取整。

| 属性 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| `config` | `Class<? extends AbstractConfigEntity>` | `AbstractConfigEntity.class`（未绑定） | `periodKey` 与 `delayKey` 所指键所在的配置实体类 |
| `periodKey` | `String` | `""`（未绑定） | 其值（秒）作为重复间隔的键，取代 `period` |
| `delayKey` | `String` | `""`（未绑定） | 其值（秒）作为首次延迟的键，取代 `delay` |
| `unit` | `TimeUnit` | `SECONDS` | 自 v7.10.0 起，两个键的单位：`SECONDS`、`MINUTES`、`HOURS` 或 `DAYS`。不用于 `Duration`。字面量 `period` 和 `delay` 仍以 tick 为单位 |
| `enabledKey` | `String` | `""`（始终开启） | 自 v7.10.0 起，用于开关任务的布尔配置键，见[开关设置](#on-off-setting) |

### 加载时检查

框架在模块加载时检查绑定；自 v7.2.0 起，也在[外部插件连接](./external-plugin-api#config-bound-timing)时检查。以下是会拒绝加载或连接的情况：

- 未指定 `config` 或没有设置任何键，或者同一设置同时指定了键和非默认字面量；
- 该配置类没有为所属模块或外部插件恰好注册一次。指向目录的 `@ConfigEntity` 不能用于绑定；
- 键没有匹配到任何 `@ConfigEntry` 路径；
- 被绑定字段的类型不是 `int`、`long`、`Integer`、`Long`，也不是自 v7.13.0 起支持的 `Duration`；
- 绑定的时间全部是 `Duration`，却把 `unit` 设为 `SECONDS` 以外的值。请删除 `unit`；
- 值为 `null`、小于 1 秒、不是整秒的 `Duration`，或大于 107,374,182 秒（`Integer.MAX_VALUE / 20`）。`0` 不表示关闭；
- 仅绑定一项时，另一项的延迟字面量为负数，或延迟、周期的字面量超过 2,147,483,640 tick（107,374,182 × 20）。

### 重载行为

有效的改动在 `/ul reload` 时生效。下一次触发从上次触发加上新周期计算；首次触发前，则从原来的调度 tick 加上新延迟计算。如已到期，就在下一 tick 触发。未变的时间设置不受重载影响；已经触发的一次性任务不会重启。

值被拒绝时，框架保留运行中的设置，记录 WARNING，并在部分重载报告中写明键、被拒绝的值和保留的时间设置。框架自己的绑定原因会本地化。如果绑定更新中途失败，报告会说明此前已应用的更新继续生效，其余更新未完成。面板修改在下一次重载生效；绑定值超出范围时，面板在写入前拒绝。

### 开关设置 {#on-off-setting}

自 v7.10.0 起，`enabledKey` 指定一个 `@ConfigEntry` 路径，其字段必须是基本类型 `boolean`。它可以单独使用，也可以与时间键一起使用。框架在加载或连接时读取它，并在每次重载时重新读取。

- 关闭任务会取消触发器和排队的方法体。正在运行的方法体会执行完，其[停止信号](#stop-signal)会被置位。
- 开启任务时，延迟从重载时开始计算，但距离上次执行不会少于一个周期。一次性任务每次加载最多执行一次。
- 即使周期是字面量，该任务也与其他配置绑定的任务一样按服务器 tick 计时。

需要用同一个键开关命令或监听器时，使用 [`@EnabledBy`](./conditional-registration#enabled-by)。

### 绑定的限制

- 避免给绑定字段加 `@Range`。自定义范围可能让配置重载失败，导致任务绑定来不及处理该值并保留运行中的设置。

### 配置绑定的异步执行

绑定方法可以设置 `async = true`。`global()` 触发器先记录服务器 tick，再把方法体提交到 `async()`，按实际时间延迟 50 毫秒。这不是等待下一次服务器 tick。周期与重载相位按触发器的 tick 计算，不按工作线程的开始或完成时间计算。

重载不会影响已派发的方法体。不同触发派发的耗时方法体可能重叠，除非方法设置了 [`overlap = Overlap.SKIP`](#overlapping-runs)。卸载会取消尚未触发的任务和排队的方法体，已经运行的方法体可以完成。

### 必需的 `api-version`

无论是否使用绑定，7.0 的模块描述文件都必须声明整数 `api-version`，不低于 `700` 且不高于运行中的框架 API 级别。

使用 `enabledKey` 或 `unit` 的模块至少要声明 `71000`，否则框架拒绝加载。更早的版本会忽略这两个属性，导致设置为关闭的任务仍然运行。更早的版本同样忽略 `overlap`，但没有这项检查；使用了 `StopSignal` 的类则无法在这些版本上加载。

::: tip 绑定命令冷却
`@CmdCD` 也支持同样的绑定方式，见[命令冷却](/zh/guide/essentials/cmd-executor#配置项绑定的冷却时间)。
:::

## 调度器 API {#调度器-api}

每个模块实例拥有一个 `Scheduler`。自 v7.2.0 起，每次外部插件连接也拥有自己的 `Scheduler`。可将它注入托管 Bean：

```java
@Service
public class RewardService {
    @Autowired
    private Scheduler scheduler;

    public void rewardLater(Player player) {
        scheduler.entity(player).runLater(Duration.ofSeconds(5), () -> player.sendMessage("Thanks for playing!"));
    }
}
```

`Scheduler` 按线程归属提供不同的 `TaskContext`，请选择与任务所访问数据相符的一个：

| 方法 | 运行位置 | 用途 |
|------|----------|------|
| `global()` | 主线程，按 tick 计时 | 世界时间、天气、服务器状态 |
| `region(Location)` / `region(World, chunkX, chunkZ)` | 主线程，按 tick 计时 | 方块与区块；`region(Location)` 在位置没有世界时抛出 `IllegalArgumentException` |
| `entity(Entity)` | 主线程，按 tick 计时 | 跟随某个实体或玩家的工作 |
| `async()` | 异步线程池，按实际时间计时 | I/O、网络、计算；不要做 Bukkit API 相关工作 |
| `serial(String)`，自 v7.10.0 起 | 每个队列一个后台线程，按实际时间计时 | 必须保持顺序、并在卸载前完成的写入；见[有序后台任务](#有序后台任务) |

在 Paper 上，三种 tick 上下文都运行在主线程；该契约不声明支持 Folia。

### 提交任务

`TaskContext` 提供下列方法，它同时也是 `java.util.concurrent.Executor`：

| 方法 | 行为 |
|------|------|
| `run(Runnable)` | 执行一次，绝不内联；tick 上下文中在下一个 tick 执行 |
| `runLater(Duration, Runnable)` | 延迟后执行一次；延迟为零等同于 `run`；负延迟抛出 `IllegalArgumentException` |
| `runRepeating(Duration, Duration, Consumer<? super TaskHandle>)` | 初始延迟后按周期重复，直到被取消、退役或卸载。回调会收到自己的句柄，可以自行取消 |
| `supply(Supplier<? extends T>)` | 执行一次，并用结果或抛出的异常完成返回的 `CompletableFuture` |
| `isCurrentThread()` | 调用线程当前是否拥有该上下文。异步上下文始终返回 `false`；串行上下文在自己的任务中返回 `true` |

tick 上下文使用 `Ticks.ceil(Duration)` 将时长向上取整为整数 tick，例如 51 毫秒向上取整为两个 tick。一个 tick 名义上是 50 毫秒，服务器卡顿时，按 tick 计算的延迟可能变长。tick 上下文的周期至少为一个 tick，异步上下文的周期必须为正。`Ticks.of(long)` 按每 tick 50 毫秒将 tick 数转换为 `Duration`。

自 v7.3.0 起，模块和通过 `UltiToolsAPI.connect(this)` 连接的外部插件都可以使用下列 `TaskContext` 重载：

| 方法 | 等效调用 |
|------|----------|
| `runLater(long ticks, Runnable task)` | `runLater(Ticks.of(ticks), task)` |
| `runRepeating(Duration period, Consumer<? super TaskHandle> task)` | `runRepeating(Duration.ZERO, period, task)` |
| `runRepeating(long delayTicks, long periodTicks, Consumer<? super TaskHandle> task)` | `runRepeating(Ticks.of(delayTicks), Ticks.of(periodTicks), task)` |

tick 数不能为负，按 tick 传入的周期至少为一个 tick。在 tick 上下文中，初始延迟为零时在下一个 tick 开始。在 `async()` 上下文中，tick 数固定按每 tick 50 毫秒的实际时间换算，不随服务器 tick 速率变化；换算结果只设定延迟，不保证任务最迟何时开始。

自 v7.3.0 起，`Ticks.seconds(long)` 和 `Ticks.minutes(long)` 按非负的秒数或分钟数返回 `Duration`。例如，`Ticks.seconds(5)` 返回五秒，而不是五个 tick。

使用这些 `TaskContext` 重载和 `Ticks` 辅助方法时，模块作者须在模块描述文件中声明至少为 `730` 的 `api-version`；外部插件要求服务器安装 UltiTools 7.3.0 或更高版本，插件描述文件仍填写 Paper API 版本。

重复任务的某次执行抛出错误时，会连同所有者名称记录日志，不会中断重复。一次性任务抛出错误则以 `FAILED` 结束。无法提交下一次执行也可能结束重复任务，这不同于当前任务体抛出错误。

自 v7.0.0 起，通过 `run`、`runLater` 或 `execute` 提交的一次性任务抛出异常时，还会恰好记录一条 WARNING（`[UltiTools-API] Error executing scheduled task of <owner>`），附带原始异常及其堆栈；其 `completion()` 仍以该异常失败。`supply` 失败只交给返回的 future，不记录日志；只有 future 在任务开始后被取消、异常已无法被观察时，才记录一次。

v7.3.0 明确了任务体抛出 `Error` 时也按上述规则处理，不会向投递任务的回调外抛出。在提交首次执行时抛出的 `Error` 则交给提交方。

### 有序后台任务 {#有序后台任务}

`async()` 上的任务完成顺序不定，卸载时还会取消尚未开始的任务。自 v7.10.0 起，`scheduler.serial(name)` 为不能这样处理的工作（例如保存文件）提供上下文：

```java
@Service
public class BackupService {
    @Autowired
    private Scheduler scheduler;

    public void save(Player player, Backup backup) {
        scheduler.serial("backup-writes")
                .supply(() -> write(backup))
                .thenAcceptAsync(file -> player.sendMessage("Saved " + file), scheduler.global());
    }
}
```

- 名称相同就是同一个队列。不同名称、不同模块或插件的队列互相独立，可以同时运行。请使用固定的几个名称。
- 队列在主线程之外按提交顺序执行，每次只执行一个任务。某个任务抛出异常，不影响后面的任务。
- 延迟任务在延迟结束时排到队尾，重复任务的每次执行也是如此。
- 队列没有长度上限。不要在任务里等待同一队列的另一个任务，因为它无法开始。

模块卸载、外部插件断开或服务器停止时，队列拒绝新任务并抛出 `RejectedExecutionException`，[`runOrElse`](#run-or-else) 除外，它会调用 `otherwise`。框架等待队列中已有的任务完成，然后才调用 `onUnregister()` 和 `@PreDestroy`。卸载期间界面关闭时提交的写入仍会被接受。

::: warning 尽早提交最后的写入
`onUnregister()`、`@PreDestroy` 和外部插件的 `onDisable()` 都在队列关闭之后运行。请在这些回调中直接写入。
:::

这段等待与同一次卸载中的[异步命令](../essentials/cmd-executor)共用十秒。停服时所有模块共用一份，先于 UltiTools 停用的外部插件各有自己的一份。时间用完后，尚未开始的任务会被取消并丢失，框架也不再等待正在运行的任务。每个队列会记录一条 WARNING，写明队列名称和丢弃的任务数。重复任务和延迟尚未结束的任务会直接取消，不等待。

等待期间主线程不执行其他任务。因此，队列中的任务不能等待 `global()`、`region(...)` 或 `entity(...)` 上的工作；卸载期间提交到这些上下文的后续任务也不会运行。

模块作者须声明至少为 `71000` 的 `api-version` 才能使用 `serial`。外部插件要求服务器安装 UltiTools 7.10.0 或更高版本。

### 句柄与取消

`run`、`runLater` 和 `runRepeating` 返回 `TaskHandle`，提供 `state()`、`isRepeating()`、`cancel()` 与 `completion()`。状态有 `SCHEDULED`、`RUNNING`、`COMPLETED`、`FAILED`、`CANCELLED`、`RETIRED`。

- `cancel()` 阻止所有尚未开始的执行，不会中断正在进行的执行。只有把任务变为 `CANCELLED` 的那一次调用返回 `true`。
- 已处于 `RUNNING` 的一次性任务无法取消：`cancel()` 返回 `false`，任务以 `COMPLETED` 或 `FAILED` 结束。
- `completion()` 在一次性任务成功后正常完成；否则异常完成：`FAILED` 为抛出的异常，`CANCELLED`（包括模块卸载）为 `CancellationException`，`RETIRED` 为 `TaskRetiredException`。
- 在 `supply` 返回的 future 完成之前取消它总是成功：尚未开始的任务不再运行；已开始的任务会执行完，结果被丢弃。

### 等过死亡界面 {#when-unavailable}

自 v7.10.0 起，`runLater(Duration, WhenUnavailable, Runnable)` 可以指定一次性实体任务到期时玩家正停在死亡界面该怎么办：

```java
scheduler.entity(player).runLater(Ticks.of(10), WhenUnavailable.DEFER, () -> show(player));
```

| 策略 | 行为 |
|------|------|
| `WhenUnavailable.RETIRE` | 与不带策略的 `runLater` 相同：Paper 无法执行时，任务以 `RETIRED` 结束 |
| `WhenUnavailable.DEFER` | 实体死亡或暂时被移除期间，任务保持 `SCHEDULED`，重生后执行一次。死亡动画期间也不会执行 |

玩家退出服务器时，任务仍以 `RETIRED` 结束。取消任务或卸载所有者会结束等待。在 `global()`、`region(...)`、`async()` 和 `serial(...)` 上，该策略不起作用。

### 每个玩家只等一个任务 {#pending-tasks}

自 v7.10.0 起，`PendingTasks` 可以取代自己维护的「玩家 → 待执行任务」映射。每种用途创建一个实例：

```java
@Service
public class JoinGreeting {
    private final PendingTasks greetings;

    public JoinGreeting(Scheduler scheduler) {
        greetings = new PendingTasks(scheduler);
    }

    public void greetSoon(Player player) {
        greetings.runLaterIfAbsent(player, Ticks.of(10), WhenUnavailable.DEFER,
                () -> player.sendMessage("Welcome!"));
    }
}
```

该玩家已有任务在等待时，再次调用 `runLaterIfAbsent` 不会提交新任务，而是返回正在等待的任务的句柄。`isPending(player)` 返回是否有任务在等待。任务一开始执行就不再算等待，因此任务体内可以提交下一个任务。任务被取消、玩家退出、模块卸载或插件断开连接时，对应的记录也会清除。

### 执行，否则撤销 {#run-or-else}

自 v7.10.0 起，`runOrElse(task, otherwise)` 恰好调用两个回调中的一个，且只调用一次。如果任务不会执行时需要补救（例如退款），请使用它：

```java
scheduler.entity(player).runOrElse(
        () -> deliver(player, item),
        reason -> refund(player.getUniqueId()));
```

| 原因 | 何时出现 |
|------|----------|
| `CANCELLED` | 任务开始前调用了 `cancel()` |
| `OWNER_UNLOADED` | 调用之前或任务等待期间，模块已卸载或外部插件已断开连接 |
| `ENTITY_UNAVAILABLE` | 实体已被移除，或暂时不可用，例如玩家停在死亡界面 |
| `SUBMISSION_FAILED` | 服务器拒绝了任务。框架还会记录一条带异常的 WARNING |

与 `run` 不同，所有者卸载后调用 `runOrElse` 不会抛出 `RejectedExecutionException`。任务开始后抛出异常也算已经执行，因此不会调用 `otherwise`。在[串行队列](#有序后台任务)上，卸载等待队列期间，已被接受的任务仍会执行；只有等待先结束时才会调用 `otherwise`。

`otherwise` 在发现任务不会执行的那个线程上运行，可能早于 `runOrElse` 返回。不要在其中阻塞，也不要假定它在实体所属的线程上。原因为 `OWNER_UNLOADED` 时，调度器会拒绝新任务，请直接完成补救。要退还从已存储的行里扣除的内容，请在其中调用 [`PlayerData#change`](./player-cache#player-data-unload)，不要等待它的结果。自 v7.11.0 起可以这样做，除非卸载已经结束或时限已经用完。更早的版本会拒绝它，请改用卸载前取得的 `DataOperator` 调用 `modify`。它会等待存储，但仍请直接在 `otherwise` 中调用，不要转到其他线程。服务器崩溃时，两个回调都不会执行。后续版本可能增加新的原因，`switch` 请保留默认分支。

这三节的方法同时适用于模块和通过 `UltiToolsAPI.connect(this)` 连接的外部插件。模块作者须声明至少为 `71000` 的 `api-version`；外部插件要求服务器安装 UltiTools 7.10.0 或更高版本。

### 需要提前考虑的行为

::: warning 重复任务的固定频率
v7.3.0 明确了 `TaskContext.runRepeating` 的所有重载都使用固定频率而非固定延迟：调用当前任务体前就调度下一次执行。任务体结束后不保证等待完整的一个周期，异步执行推迟也可能缩短相邻两次开始之间的间隔。
:::

当前实现会串行执行同一重复任务，但契约不规定执行是否重叠。

::: warning 实体任务在实体被移除时结束
非玩家实体死亡、消失或被丢弃，或玩家断开连接时，绑定到实体的任务会退役（`RETIRED`）。自 v7.3.0 起，玩家死亡重生或实体切换维度时，重复任务保留原句柄。实体暂不可用时跳过该次执行，在下一个周期重试，不补跑。
:::

在 Paper 26.3 上，玩家死亡动画期间，Paper 尚未将实体标记为退役，所以重复任务仍可能执行。如果任务需要跳过死亡玩家，请在任务体内检查 `player.isDead()`。

Paper 因实体不可用而跳过一次性任务时，该任务以 `RETIRED` 结束，除非提交时使用了 [`WhenUnavailable.DEFER`](#when-unavailable)。对已被永久移除的实体，`run`、`runLater`、`runRepeating` 返回已处于 `RETIRED` 的句柄，`supply` 返回以 `TaskRetiredException` 失败的 future，`execute` 抛出 `RejectedExecutionException`。

异步延迟不是开始期限，实际何时开始由服务器的异步线程池决定。不要在其中调用非线程安全的 Bukkit API。

### 分批、倒计时与重试 {#scheduling-helpers}

自 v7.10.0 起，框架提供三个辅助类，省去为这类工作手写状态。模块和已连接的外部插件把注入的 `Scheduler` 或它的某个上下文传进去即可。模块卸载或插件断开时，三者都会结束；重载配置不影响它们。

**`BatchRun`** 每个 tick 只处理列表中的几项，避免长列表卡住服务器：

```java
BatchRun<UUID> removal = BatchRun.start(scheduler.global(), entityIds, 50, id -> {
    Entity entity = Bukkit.getEntity(id);
    if (entity != null && mayRemove(entity)) {
        entity.remove();
    }
});
removal.completion().thenRun(() -> announce(removal.processed()));
```

- 列表在开始时复制，等待期间条件可能改变。请传入 ID，在处理方法里重新查找对象，并把所有条件再检查一遍。例如，玩家可能在列表生成之后给实体命了名。
- `isRunning()` 回答「是否已有一次在进行」；`total()`、`processed()` 和 `failed()` 报告进度；`cancel()` 在处理下一项之前停止。
- 某一项失败不会影响其他项。只有第一次失败会连同堆栈写入日志，其余只计入 `failed()`。

**`Countdown`** 重复执行一个任务，并在每次执行前按你选定的剩余时间提醒：

```java
Countdown cleanup = Countdown.start(scheduler.global(), Duration.ofMinutes(10),
        List.of(Duration.ofSeconds(60), Duration.ofSeconds(30), Duration.ofSeconds(10)),
        left -> warn(left.toSeconds()), this::cleanUp);

cleanup.remaining(); // 距离下次执行的时间
cleanup.restart();   // 重新开始完整的间隔，例如手动执行之后
```

- 所有时间都是整秒。不短于间隔的提醒会被跳过，所以默认的提醒列表也能配合较短的间隔使用。
- 要应用配置中改过的间隔，先 `cancel()` 旧的倒计时，再启动一个新的。

**`RetryingTask`** 在 `scheduler.async()` 上执行后台工作，失败后重试，间隔逐次加长：

```java
RetryingTask.untilSuccess(scheduler, "Stake recovery",
        Duration.ofSeconds(5), Duration.ofMinutes(5), this::recoverStakes);
RetryingTask.repeating(scheduler, "Balance sync",
        Duration.ofMinutes(1), Duration.ofMinutes(30), this::syncBalances);
```

- `untilSuccess` 在第一次成功后结束。`repeating` 会一直执行，每次成功后等待给定的周期。两者在连续失败时，每多失败一次，间隔就加倍，直到上限。
- 连续失败中的第一次带堆栈写入日志，之后每次只写一行，恢复时再写一行。每行都包含任务名和所有者。

::: warning 只重试可以重复执行的工作
失败的那次可能已经做了一部分，下一次会从头开始。付款等只能执行一次的步骤不要重试，除非任务先检查哪些已经完成。
:::

模块作者使用这些辅助类时，须声明至少为 `71000` 的 `api-version`。外部插件需要服务器安装 UltiTools 7.10.0 或更高版本。

### 卸载与关服

卸载模块时，框架在 `onUnregister()` 或 `@PreDestroy` 前退役其调度器：排队及重复任务会被取消，正在运行的一次性任务可以完成。自 v7.10.0 起，框架会先在限定时间内完成[串行队列](#有序后台任务)已接受的任务。向已退役的调度器提交任务会抛出 `RejectedExecutionException`，[`runOrElse`](#run-or-else) 除外，它会调用 `otherwise`。请直接在 `onUnregister()` 和 `@PreDestroy` 中执行清理。加载失败也会退役该实例的调度器，包括在 Bean 构建、`@PostConstruct` 或 `registerSelf()` 中提交的工作。两种情况都不会取消其他模块实例的工作，也不会取消直接提交给 Bukkit 的任务。

自 v7.2.0 起，外部插件的 `@Scheduled` 方法与通过注入的 `Scheduler` 提交的任务共用该连接的调度器。断开时，框架在 `@PreDestroy` 之前取消两种来源的排队任务和重复任务；已经开始执行的任务体可以完成。自 v7.10.0 起，断开时也会像模块卸载一样，先完成[串行队列](#有序后台任务)已接受的任务。断开后向旧调度器提交任务会抛出 `RejectedExecutionException`，[`runOrElse`](#run-or-else) 除外。重连会获得新的调度器。断开时的清理顺序见[外部插件 API](./external-plugin-api)。

### 框架调度的工作 {#框架调度的工作}

自 v7.0.0 起，框架把自己的后台与主线程工作提交到一个框架自有的 `Scheduler`，其所有者名称为 `UltiTools`，上下文和规则与模块的调度器相同（[#963](https://github.com/UltiKits/UltiTools-Reborn/pull/963)）。模块代码无需改动，可以观察到的差异如下：

| 框架工作 | 上下文 |
|----------|--------|
| `TeleportService#delayTeleport` 的倒计时 | `entity(player)` |
| 取消延迟传送的移动检查 | `global()` |
| 更新检查、JSON 周期落盘（`datasource.flushRate`）、面板登出时吊销凭据 | `async()` |
| 玩家加入时下载 PlaceholderAPI 扩展、启动时的经济状态报告、遥测与统计数据的交接 | `global()` |
| 发布 `PanelMessageEvent`、需要服务器线程的面板请求、面板电源操作 | 自 v7.12.1 起通过 Bukkit 调度器在服务器线程上运行；更早的版本为 `global()` |

自 v7.12.1 起，[Paper 暂停空服期间](./panel-integration#paused-server)，最后一行的工作仍会运行。`global()` 中的任务要等服务器恢复运行。

自 v7.7.2 起，玩家加入时会共用每个缺失 PlaceholderAPI 扩展的一次下载。框架不改动已有的扩展 JAR。

自 v7.13.1 起，这些扩展的文件一下载完，UltiTools 就逐个注册，不再重载 PlaceholderAPI。它会重新读取 PlaceholderAPI 的 `config.yml`，并为新文件执行 `placeholderapi register <文件名>`。在更早的版本中，每组下载结束后执行一次 `papi reload`。这次重载还会移除其他插件在代码中注册、但没有覆盖 `persist()` 的扩展，并且会漏掉约一分钟之后才下载完的文件。

- 模块作者和外部插件开发者：在代码中注册的扩展仍要覆盖 `persist()` 并返回 `true`。服主自己执行 `/papi reload` 时，其他扩展仍会被移除，与以前相同。自 v7.14.0 起，用 [`@Placeholder`](./placeholders) 声明的占位符不需要扩展类，也不会被移除。
- 这些下载之后不再触发 PlaceholderAPI 的 `ExpansionsLoadedEvent`。需要等待某个扩展时，请监听 `ExpansionRegisterEvent`，PlaceholderAPI 会为每个扩展触发一次。
- 服主：自己放进 `expansions` 目录的扩展文件不会随这些下载一起加载。请执行 `/papi reload` 或重启服务器。

- **延迟传送。** 倒计时运行在玩家的实体上下文中。再次调用 `delayTeleport` 会替换同一玩家尚未结束的倒计时。自 v7.8.0 起，框架在倒计时开始时异步加载目标区块，到期后调用 Paper 的 `teleportAsync`。延迟大于 0 时，检测到移动或切换世界会取消倒计时。延迟为 0 时不检查移动。玩家下线、目标世界卸载或框架停用会取消尚未提交的请求。已提交给 Paper 的传送可能稍后才完成。只有 Paper 确认成功后，框架才提示成功并记录玩家实际传送前的位置。
- **失败。** 框架的一次性任务抛出异常时，记录[提交任务](#提交任务)中所述的 WARNING，所有者为 `UltiTools`。在框架调度器任务中产生的日志记录，归因为名为 `Scheduler` 的定时任务；来自 `BukkitRunnable` 的记录仍归因为 `BukkitRunnable`。
- **生命周期。** `/ul reload` 不会取消或重启框架的工作，框架的重复任务仍各自只运行一份。卸载模块不影响它们。UltiTools 被禁用时，在所有模块卸载之后取消框架的工作。UltiTools 正在禁用时到达的面板消息不再调度，只记录一条 `FINE` 日志后丢弃。
- **回调线程。** `PanelMessageEvent` 的处理器在主线程上运行，自 v7.12.1 起通过 Bukkit 调度器提交，不再使用框架的 `global()` 上下文。面板响应器仍在框架的工作线程上运行，见[面板集成](/zh/guide/advanced/panel-integration)。

::: warning 已知限制
`datasource.flushRate` 为正数时按实际时间设置 JSON 落盘周期（单位为秒）；缺省或 `0` 时使用 `10` 秒，负数禁用周期落盘，并在启动时记录一条警告。正常停服仍尝试最后一次检查点写入。
:::

自 v7.0.0 起，异步命令方法体（`@RunAsync`、`@AsyncCommand`）与命令超时监视器运行在框架调度器上；卸载时框架会等待仍在运行的方法体，详见[命令执行器](../essentials/cmd-executor)。框架的启动消息也由框架调度器通过 `global()` 提交。

### 传送结果与传送预热 {#传送结果与传送预热}

自 v7.10.0 起，`TeleportService` 可以告诉你传送是怎样结束的。只有结果为 `MOVED` 时才应扣费或开始冷却。

| 结果 | 含义 |
|------|------|
| `MOVED` | 服务器已移动玩家。 |
| `REFUSED` | 玩家没有被移动，例如其他插件取消了传送事件，或目标世界没有加载。 |
| `CANCELLED` | 预热在传送之前结束：玩家移动过远或切换了世界、你取消了预热、新的倒计时替换了它、你的倒计时文案出错，或 UltiTools 被停用。 |
| `PLAYER_LEFT` | 玩家在传送之前离开了服务器。 |

`teleportNow(player, target)` 立即传送并返回结果。`startWarmup(player, target, seconds)` 使用与 `delayTeleport` 相同的倒计时，返回一个 `TeleportWarmup`。它的 `result()` 只完成一次；`cancel()` 结束倒计时，例如在玩家受到伤害时调用。参数更多的重载还接受以方块为单位的移动容差和你自己的倒计时标题：

```java
public void warp(Player player, Location target) {
    TeleportWarmup warmup = teleports.startWarmup(player, target, 3, 0.5,
            left -> Title.title(Component.text("前往港口"), Component.text(left + " s")));
    warmup.result().thenAccept(result -> {
        if (result == TeleportResult.MOVED) {
            startCooldown(player);
        }
    });
}
```

- **容差。** 距离从预热开始时玩家所在的位置算起，包含高度。转动视角不算移动，切换世界总会取消。`0` 表示任何移动都会取消。
- **标题。** 每剩一整秒调用一次你的函数，它返回的标题替换框架的倒计时标题。传入 `null` 则使用框架的文案。成功和失败标题仍会显示。`cancel()` 不显示标题。
- **线程。** 请在服务器主线程调用 `startWarmup`。`result()` 上的后续操作通常也在主线程运行。如果在加载目标位置时玩家离开或 UltiTools 被停用，它们可能在其他线程运行。
- **世界卸载。** 如果服务器已在加载目标位置时目标世界被卸载，服务器可能丢弃这次传送，`result()` 就可能一直不完成。
- **卸载。** 框架不知道预热由谁启动。如果你的代码可能在服务器运行期间被卸载，请在卸载时取消尚未结束的预热。

模块通过[构造函数注入](./ioc-container)获得 `TeleportService`。已连接的外部插件调用 `UltiToolsAPI.getBeanRegistry(this).getBean(TeleportService.class)`。使用这些方法的模块至少要声明 `api-version: 71000`；外部插件则要求服务器安装 UltiTools 7.10.0 或更高版本。`teleport` 和 `delayTeleport` 的行为不变。

## 自动生命周期管理

对于模块，`registerSelf()` 成功后，UltiTools 调度符合条件的 Bean 方法。对于外部插件，UltiTools 在 `connect` 期间调度这些方法。模块卸载或外部插件断开时，所属调度器取消排队与重复任务，已经运行的方法可以完成。若被注解的方法抛出异常，框架会记录指明方法的 WARNING，自 v7.3.0 起也会标明所有者。重复任务仍会在之后触发。该警告来自注解处理逻辑，不适用上文直接使用 `Scheduler` 时的任务失败约定。

## 使用要求

- 被注解的方法必须是 `void` 且**无参数**，或自 v7.10.0 起只接收一个 `StopSignal`
- 方法必须在受容器管理的 Bean 中（如 `@Service`）
- 让框架自动发现的 Bean 应放在扫描范围内。默认扫描模块主类所在的包；下面的主类用 `scanBasePackageClasses = BoundScheduleService.class` 选择示例服务所在的包。

<<< @/../examples/src/main/java/com/ultikits/docs/scheduled/MyPlugin.java

## 完整示例

这个 Bean 按实际时间每分钟调度一次堆内存检查，仅在需要时将 Bukkit 操作提交到 `global()`。

```java
@Service
public class ServerMonitorService {
    @Autowired
    private Scheduler scheduler;

    @Scheduled(delay = 1200, period = 1200, async = true)
    public void checkHeap() {
        Runtime runtime = Runtime.getRuntime();
        long used = runtime.totalMemory() - runtime.freeMemory();
        if (used > runtime.maxMemory() * 0.9) {
            scheduler.global().run(() -> Bukkit.getLogger().warning("Heap usage is above 90%"));
        }
    }
}
```
