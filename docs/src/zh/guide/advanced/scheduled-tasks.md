# 定时方法 @Scheduled

在方法上加 `@Scheduled`，框架就按时间执行它，例如每十分钟发一条提醒。模块和外部插件都能用。

| 要做的事 | 看哪里 |
|---|---|
| 一直按固定间隔执行，或启动后执行一次 | 本页 |
| 在命令或事件里安排稍后执行、换线程 | [调度器](./scheduling/scheduler) |
| 倒数几秒再传送玩家 | [传送](./scheduling/teleports) |
| 服主设定每天几点重启、执行命令 | [服务器定时任务](./server-schedule)，不用写代码 |

本页标了 7.10+ 的功能，模块要在 `plugin.yml` 里声明 `api-version: 71000` 或更高。

## 第一个定时方法 {#basic-usage}

<<< @/../examples/src/main/java/com/ultikits/docs/timing/Announcements.java

时间的单位是 tick，20 tick 是一秒。服务器卡顿时，实际的间隔会变长。

方法要满足这些条件：

- 返回 `void`，没有参数。从 7.10 起也可以有一个[停止信号](#stop-signal)参数。写错时方法不执行，日志里有警告。
- 写在框架创建的对象里，例如带 `@Service` 的类，而且这个类在[扫描范围](./auto-register)内。
- 子类重写父类的定时方法时，要在子类的方法上再写一次 `@Scheduled`。漏写时它不会执行，也没有提示。

方法抛出异常时，日志里有一条警告，以后照常执行。

## 属性 {#attributes}

| 属性 | 默认 | 说明 |
|---|---|---|
| `delay` | `0` | 第一次执行前等多少 tick。不能是负数 |
| `period` | `-1` | 每隔多少 tick 执行一次。不写就只执行一次 |
| `async` | `false` | 在后台线程上执行 |
| `overlap` <Badge type="info" text="7.10+" /> | `ALLOW` | 上一次没做完时怎么办，见[下文](#overlapping-runs) |
| `config`、`periodKey`、`delayKey`、`unit`、`enabledKey` | 空 | [从配置读取时间和开关](#config-bound) |

## 在后台执行 {#async}

读写文件、访问网络或数据库要设 `async = true`，否则服务器会卡住。后台线程里不要访问世界、方块和玩家。要用结果改游戏里的东西时，[切回服务器线程](./scheduling/scheduler#return)。

`delay` 和 `period` 写固定数字时，后台任务按实际时间计算，每 tick 算 50 毫秒。时间来自配置时，仍按服务器的 tick 计算。

::: warning 不要先读余额、再写回余额
后台任务读出余额以后，玩家可能已经花掉一部分。请用[条件更新](../essentials/data/operations#conditional-update)，只在余额没变时写入。
:::

### 上一次还没做完 <Badge type="info" text="7.10+" /> {#overlapping-runs}

只有后台的重复任务会遇到这种情况。默认是这样：

- 间隔写固定数字时，上一次结束后马上开始下一次。
- 间隔来自配置时，两次会同时运行。

设 `overlap = Overlap.SKIP` 后，到时间而上一次没做完，就跳过这一次，等下一个间隔。

### 停止信号 <Badge type="info" text="7.10+" /> {#stop-signal}

卸载模块或停服时，框架不会中断正在运行的方法，也不等它。做得久的方法要接收一个 `StopSignal` 参数，做完一部分就检查一次 `isCancelled()`，像下面的例子那样。服主在重载时关掉任务的开关，它也会变成 `true`。

测试里可以直接调用：`backups.backUp(() -> false)`。

## 让服主设置时间 {#config-bound}

先把时间和开关写成[设置](../essentials/config-file)：

<<< @/../examples/src/main/java/com/ultikits/docs/timing/BackupConfig.java#settings

再在注解里写配置类和设置的路径：

<<< @/../examples/src/main/java/com/ultikits/docs/timing/BackupService.java#backup

- `delayKey` 和 `periodKey` 可以用同一个设置，这样启动后先等一个间隔。
- 设置的类型可以是 `Duration` <Badge type="info" text="7.13+" />，也可以是 `int` 或 `long`。数字默认以秒为单位，用 `unit = TimeUnit.MINUTES` <Badge type="info" text="7.10+" /> 改成分钟。
- 默认值只写在配置类里，注解里不要再写 `period` 或 `delay`。

### 开关 <Badge type="info" text="7.10+" /> {#on-off-setting}

`enabledKey` 指向一个 `boolean` 设置，可以单独使用。

- 关掉以后不再执行。正在运行的那一次会做完，它的停止信号变成 `true`。
- 重新打开时，从那时起等 `delay`，而且离上一次至少一个间隔。只执行一次的任务不会再执行。

要用同一个设置关掉命令和监听器，见 [`@EnabledBy`](./conditional-registration#enabled-by)。

### 重载以后 {#reload}

`/ul reload` 后，改过的时间马上生效，下一次从上一次执行时算起。没改的任务不受影响。

新的时间不合要求时，任务继续用原来的时间，重载结果里会说明原因。

::: warning 不要给这些设置加 @Range
`@Range` 会让整个文件重载失败，任务和其他设置都不会更新。框架已经会检查时间的范围。
:::

### 模块没有加载 {#load-errors}

下面的情况会让模块不加载，或让外部插件连接失败。日志写着方法名和原因。

| 原因 | 改法 |
|---|---|
| 写了键却没写 `config`，或写了 `config` 却没有键 | 两样都写 |
| 同时写了键和固定的数字，例如 `periodKey` 和 `period` | 删掉数字 |
| 键和 `@ConfigEntry` 的路径对不上 | 改正路径 |
| 配置类没有注册，注册了不止一次，或是[一个目录放多个文件](../essentials/config-file#directory)的那种 | 恰好注册一次 |
| 时间的类型不是 `Duration`、`int`、`long`、`Integer` 或 `Long`，开关的类型不是 `boolean` | 换类型 |
| 时间是空的、小于 1 秒，`Duration` 不是整秒，或超过 107,374,182 秒（约 3.4 年） | 改设置。`0` 不表示关闭，用 `enabledKey` 关闭 |
| `unit` 不是 `SECONDS`、`MINUTES`、`HOURS` 或 `DAYS` | 换成这四个之一 |
| 写了 `unit`，却没有 `periodKey` 或 `delayKey` | 删掉 `unit`，固定数字的单位总是 tick |
| 写了 `unit`，而设置都是 `Duration` | 删掉 `unit`，`Duration` 自带单位 |
| 固定的 `delay` 是负数，或旁边有键时固定的数字超过 2,147,483,640 tick | 改小，或改成不小于 0 的数 |
| 模块用了 `enabledKey` 或 `unit`，`api-version` 却低于 `71000` | 声明 `71000` |

::: warning overlap 没有这项检查
`api-version` 太低时，模块可能装到 7.10 之前的框架上。那时 `overlap` 被忽略，任务会重叠，而且没有提示。
:::

## 开始和结束 {#lifecycle}

模块的定时方法在 `registerSelf()` 成功以后开始计时，外部插件的在连接时开始。模块卸载或插件断开时，框架取消以后的执行。详细的顺序见[卸载时](./scheduling/scheduler#unload)。

## 旧链接去哪了 {#moved}

打开旧链接时，可以在这里找到原来的内容。

| 现在的页面 | 原来的标题 |
|---|---|
| 本页 | [基本用法](#basic-usage){#基本用法 .moved-anchor}、[注解属性](#attributes){#注解属性 .moved-anchor}、[继承的方法](#basic-usage){#继承的方法 .moved-anchor}、[一次性延迟任务](#attributes){#一次性延迟任务 .moved-anchor}、[重复任务](#attributes){#重复任务 .moved-anchor}、[异步任务](#async){#异步任务 .moved-anchor}、[绑定到配置项的时间](#config-bound){#绑定到配置项的时间 .moved-anchor}、[加载时检查](#load-errors){#加载时检查 .moved-anchor}、[重载行为](#reload){#重载行为 .moved-anchor}、[绑定的限制](#reload){#绑定的限制 .moved-anchor}、[配置绑定的异步执行](#overlapping-runs){#配置绑定的异步执行 .moved-anchor}、[必需的 api-version](#load-errors){#必需的-api-version .moved-anchor}、[自动生命周期管理](#lifecycle){#自动生命周期管理 .moved-anchor}、[使用要求](#basic-usage){#使用要求 .moved-anchor}、[完整示例](#basic-usage){#完整示例 .moved-anchor} |
| 调度器 | [调度器 API](./scheduling/scheduler){#调度器-api .moved-anchor}、[提交任务](./scheduling/scheduler#submit){#提交任务 .moved-anchor}、[有序后台任务](./scheduling/scheduler#serial){#有序后台任务 .moved-anchor}、[句柄与取消](./scheduling/scheduler#cancel){#句柄与取消 .moved-anchor}、[等过死亡界面](./scheduling/scheduler#when-unavailable){#when-unavailable .moved-anchor}、[每个玩家只等一个任务](./scheduling/scheduler#pending-tasks){#pending-tasks .moved-anchor}、[执行，否则撤销](./scheduling/scheduler#run-or-else){#run-or-else .moved-anchor}、[需要提前考虑的行为](./scheduling/scheduler#entity){#需要提前考虑的行为 .moved-anchor}、[分批、倒计时与重试](./scheduling/scheduler#helpers){#scheduling-helpers .moved-anchor}、[卸载与关服](./scheduling/scheduler#unload){#卸载与关服 .moved-anchor}、[框架调度的工作](./scheduling/scheduler#paused){#框架调度的工作 .moved-anchor} |
| 传送 | [传送结果与传送预热](./scheduling/teleports){#传送结果与传送预热 .moved-anchor} |
