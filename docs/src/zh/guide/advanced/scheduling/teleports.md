# 传送

`TeleportService` 让玩家倒数几秒再传送，并告诉你有没有真的传送。收费和冷却要等结果是 `MOVED` 才开始。

模块把它写进构造函数就能用。外部插件调用 `UltiToolsAPI.getBeanRegistry(this).getBean(TeleportService.class)`。本页的方法从 7.10 起可用 <Badge type="info" text="7.10+" />，模块要声明 `api-version: 71000` 或更高。

## 马上传送 {#now}

<<< @/../examples/src/main/java/com/ultikits/docs/timing/Ferry.java#now

## 倒数几秒再传送 {#warmup}

倒数三秒，玩家移动超过半格就取消：

<<< @/../examples/src/main/java/com/ultikits/docs/timing/Ferry.java#warmup

请在服务器线程上调用 `startWarmup`。最后两个参数可以不写，那时任何移动都会取消，标题用框架自己的。

- 距离从倒数开始时的位置算起，包含高度。转头不算移动，切换世界一定会取消。
- 每剩一秒调用一次你的函数，显示它返回的标题。它抛出异常时，倒数结束，结果是 `CANCELLED`。
- 同一名玩家再开始一次，会取消前一次。
- 成功和失败的标题总是由框架显示。
- 秒数是 `0` 时不倒数，也不检查移动，在下一个 tick 传送。

玩家受伤时要取消，就保存 `TeleportWarmup`，再调用它的 `cancel()`。

## 结果 {#results}

| `TeleportResult` | 含义 |
|---|---|
| `MOVED` | 玩家已经到了 |
| `REFUSED` | 没有传送，例如别的插件阻止了，或目标世界没有加载 |
| `CANCELLED` | 倒数被取消：玩家移动或换了世界、你调用了 `cancel()`、有新的倒数代替它、标题函数出错，或 UltiTools 停用 |
| `PLAYER_LEFT` | 玩家先退出了 |

- `result()` 之后的代码通常在服务器线程上运行。如果正在加载目标时玩家退出或 UltiTools 停用，它可能在别的线程上。
- 正在加载目标时，目标世界被卸载，`result()` 可能永远不完成。不要让服务器线程等它。

::: warning 卸载时自己取消倒数
框架不知道倒数是谁开始的。模块或插件可能在服务器运行时卸载的话，要在卸载时取消还没结束的倒数。
:::

## 回到原来的位置 {#last-location}

`getLastTeleportLocation(uuid)` 返回玩家上一次通过这个服务传送之前的位置，可以用来做 `/back`。没有记录时是空的。

`teleport` 和 `delayTeleport` 也能传送，但不告诉你结果。
