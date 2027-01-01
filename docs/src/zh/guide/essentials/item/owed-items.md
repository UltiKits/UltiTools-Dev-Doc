# 补发物品

<Badge type="info" text="7.10+" /> 收物品的玩家可能不在线、背包满了，或者正好死亡。`OwedItems` 先把物品存下来，等他能收的时候再发，不会掉在地上。

模块和外部插件都可以注入它。服主怎样查看和处理这些记录，见[界面与物品运维](../../server/ui-and-items#owed-items)。

## 发放 {#give}

<<< @/../examples/src/main/java/com/ultikits/docs/items/Prizes.java#award

物品放进背包，不会放进盔甲和副手。放不下的部分继续存着，玩家下次进服、重生，或你调用 `owed.deliver(player)` 时再发。背包[被保管](../../advanced/player-holds)时，等玩家拿回背包再发。

第三个参数是给管理员看的原因，不能为空，最长 255 个字符。

## 结果 {#outcome}

![欠玩家的物品的状态。give 先存下来，记录等待发放。玩家在线并且活着时变成正在发放。全部放下是已发放，放不下的部分回到等待。途中崩溃或出错时结果不明，由管理员处理。](./owed-states.svg)

| 结果 | 含义 |
|---|---|
| `DELIVERED` | 玩家已经拿到全部物品 |
| `WAITING` | 还有物品存着，以后会发 |
| `UNCLEAR` | 发放没有正常结束，玩家可能拿到了一部分或全部 |

得到这三种结果时，物品都已经归框架管，不要再发一次，否则会多出来。

阶段以异常结束时，看原因：

- [`CommitOutcomeUnknownException`](../../advanced/transactions#commit-outcome-unknown)：数据库没有确认，物品可能已经存下。也不要再发。
- 其他原因：没有存下来。日志里有这些物品的内容。

物品无法转换成文本时，`give` 直接抛出 `IllegalArgumentException`，也没有存下来。

原因可能包在 `CompletionException` 里，示例用 `getCause()` 取出。回调在框架的线程上运行，不要在里面等待。要操作服务器，用 [`scheduler.global()`](../../advanced/scheduling/scheduler)。

`deliver(player)` 只发放你自己的模块或插件欠的物品。

## 接收容器归还的物品 {#handler}

`owed.handler("原因")` 可以直接用作[容器](../../advanced/ui/containers)的 `undelivered` 处理器：

```java
ContainerSpec.storage(27)
        .disposition(Disposition.RETURN_TO_CONTRIBUTORS)
        .undelivered(owed.handler("trade window"))
        .build();
```

容器里不是玩家放入的物品也会存下来，但没有人会收到，日志里有一条警告。这类物品要自己处理，见[结束时物品归谁](../../advanced/ui/containers#end)。

## 崩溃和多台服务器 {#crashes}

服务器在发放途中崩溃，没有人知道玩家拿到了没有。框架把这条记录留作「不明」，不会自动重发，由管理员（OP）在 `/ul owed` 打开的页面里决定 <Badge type="info" text="7.18+" />，也可以用 `/ul owed` 命令。`重新发放` 可能让玩家拿到两份，`作废` 不能恢复，所以要先问玩家。步骤见[欠玩家的物品](../../server/ui-and-items#owed-items)。

两种情况会丢物品或发错地方，框架发现不了：

- 别的插件在玩家进服后换掉整个背包，例如跨服同步背包，或登录前隐藏背包的插件。先发进去的物品会被一起换掉。
- 几台服务器共用数据库，但背包不互通。玩家进入哪台服务器，物品就发到哪台。

::: tip 改名或删除以后
你的模块改名或被删除后，欠的物品仍会在玩家进服时发放。前提是服务器上至少还有一个模块或插件注入了 `OwedItems`。
:::
