# 异步命令

命令方法默认在服务器的主线程上运行。查数据库、访问网络或大量计算会让全服卡顿，请把这样的方法改成异步的。

## 写一个异步命令 {#run-async}

加上 `@RunAsync`，方法就在后台运行：

<<< @/../examples/src/main/java/com/ultikits/docs/town/ReportCommand.java#async

`reports` 是你自己的服务，`scheduler` 是注入的 [`Scheduler`](../../advanced/scheduled-tasks)。

- 发送消息可以直接在后台做。
- 改动玩家、世界、方块或物品栏时，像例子那样交给 `scheduler.entity(player)`，那段代码会回到服务器线程上运行。
- `@UsageLimit` 防止玩家在上一次做完之前再来一次。[冷却](./guards#cooldown)不能代替它。

::: danger 不要在后台碰世界和实体
在异步方法里直接传送玩家、放方块或改物品栏，会抛出异常，或者损坏数据。
:::

## 显示进度和超时 {#async-command}

`@AsyncCommand` 也在后台运行，还会先回复「处理中...」，并在太久没做完时告诉发送者：

```java
@AsyncCommand(timeout = 60, processingMessageKey = "town:backup.running")
@CmdMapping(format = "backup")
public void backup(@CmdSender CommandSender sender) { /* … */ }
```

| 属性 | 默认值 | 含义 |
|---|---|---|
| `showProcessing` | `true` | 是否回复「处理中...」 |
| `processingMessageKey` | `""` | 换成你的[语言文件](../messages)里的键。写错时用默认文字，并警告一次 `ULTI-4021` |
| `timeout` | `30` | 多少秒后提示超时，`0` 表示不提示 |

::: warning 超时只是提示
方法不会被取消，它会继续运行，`@UsageLimit` 的锁也继续占用。数据库和网络请求要自己设超时。
:::

## 卸载和停服时 {#unload}

模块卸载或停服时，新的异步命令会被拒绝。已经在运行的命令，框架总共等约 10 秒。到时间还没做完，就继续卸载，控制台记录：

```text
Async command unload wait expired for <类名>: <n> invocation(s);
work continues in the background
```

- 停服时，所有模块的命令和[有序后台任务](../../advanced/scheduling/scheduler#serial)共用这 10 秒。
- 卸载期间主线程正在等你的方法。不要在异步方法里等待主线程上的任务做完，两边会一直互相等到超时。
- 卸载之后，`scheduler` 不再接受任务。需要一定保存下来的数据，请在方法里先写入，再做别的。

## 命令里的同步部分 {#sync}

- 没有注解的方法在主线程上立即运行。从别的线程发来的命令，会先回到主线程。
- 在界面的点击事件里执行会打开或关闭界面的命令时，推迟到下一 tick 再执行。
- 从[面板](../../advanced/panel/reference#command-output)执行命令时，只有方法返回之前的回复会作为结果显示。异步方法的回复出现在控制台日志里。
