# 存放真实物品

本页说明怎样让玩家在箱子界面里放入和取出真实的物品，例如背包、交易窗口和出售箱。只用来点击的图标菜单见[箱子界面](./chest)。

真实物品放在 `SlotContainer`（容器）里，网格把槽位绑定到容器上。容器和界面是分开的：几名玩家可以同时看同一个容器，界面关掉后容器还要决定物品归谁。这一步写错会丢物品，请先看[结束时物品归谁](#end)。

模块和[外部插件](../external-plugin-api)的用法相同。示例里的 `UiService` 和 `OwedItems` 怎样取得，见[获取服务](../ui-service#obtaining-the-service)。

## 出售箱：关闭时归还 {#return}

玩家把物品放进去，点按钮卖掉。没有点按钮就关闭界面时，物品还给玩家：

<<< @/../examples/src/main/java/com/ultikits/docs/ui/SellBox.java#sell

- `bindRange(行, 列, 数量, 容器, 起始索引, 模式)` 绑定一排槽位。行、列和索引都从 0 开始。
- `BindingMode.EDITABLE` 允许放入和取出，`BindingMode.VIEW` 只能看。
- `drain()` 取走全部物品并结束容器。取走以后物品归你，框架不再归还。列表里有空槽位，计算价格前要去掉。
- `returnDuringQuit(true)` <Badge type="info" text="7.10+" /> 让退出的玩家在存档之前拿回物品。不写时，他的物品交给 `undelivered` 处理器。背包放不下的，以及玩家在死亡时退出的，也交给它。
- `pay` 只在确定没有付款时返回 `false`，这时才退还物品。它抛出异常时，钱可能已经付了，示例只写日志，由管理员决定。如果出现任何异常都退还，玩家可能既拿到钱又拿回物品。

## 交易：两个人一起看 {#trade}

每人一个容器，自己的用 `EDITABLE`，对方的用 `VIEW`。双方都确认后交换：

<<< @/../examples/src/main/java/com/ultikits/docs/ui/Trade.java#trade

- 容器要写 `endWhenUnviewed(false)`，并在任何一方的会话结束时调用两个容器的 `end()`。只靠 `returnDuringQuit(true)` 不够：还有别人在看，或写了 `endWhenUnviewed(false)` 时，它不会结束容器，退出的玩家就拿不回物品。
- 示例里任何一方关闭界面、退出或死亡，双方各自拿回自己的物品。
- 确认后自己的物品被锁住。任何一方改动物品，双方都要重新确认，否则先确认的玩家可能换不到他看到的东西。

## 背包：关闭时保存 {#commit}

背包里的物品要存进数据库。用 `COMMIT`，并提供一个存储：

<<< @/../examples/src/main/java/com/ultikits/docs/ui/Backpacks.java#open

存储的两个方法如下。读取失败时让阶段失败，不要当成空背包，否则下次保存会盖掉原来的物品：

<<< @/../examples/src/main/java/com/ultikits/docs/ui/BackpackStore.java#load

<<< @/../examples/src/main/java/com/ultikits/docs/ui/BackpackStore.java#save

`baseline(...)` 是打开时已有的物品，不属于任何玩家。列表长度必须等于容器大小，`ItemStackUtils.toSlots` 可以补齐。物品怎样变成文本，见[存储物品](../../essentials/item/storage)。

示例中途不保存。服务器崩溃时，这次打开以后放入的物品可能丢失，取出的物品可能多出一份，原因见[出错、退出和崩溃](#failures)。要减少损失，可以在 `onChange` 里标记，再隔一段时间调用 `commit()`。

### 存储的回答 {#store-answers}

| 回答 | 什么时候用 | 结果 |
|---|---|---|
| `StoreAnswer.written()` | 已经存好 | 完成 |
| `StoreAnswer.refused(current)` | 确定没有写入，以后也不会写入 | 容器换成 `current`，玩家放入的物品退还 |
| `StoreAnswer.unknown(cause)` | 不知道写没写进去 | 容器变成 `FAILED`，不退还，物品由你的存储负责 |

- `current` 的长度必须等于容器大小，不相等时按 `unknown` 处理，不退还物品。
- 回答 `refused` 时，玩家已经取出的物品不会收回。`current` 里还有同一件时，它就多出一份。
- 阶段以异常结束，或者超过提交时限才回答，也按 `unknown` 处理。时限默认 30 秒，用 `commitTimeout` 修改，最长 10 分钟。
- 按 `unknown` 处理以后，你要留下能找回物品的记录。示例把内容写进日志。
- 没有人放入或取出时，框架不调用存储。

存储在服务器线程上被调用，卸载时也是。写数据库请换到别的线程，完成阶段时不要等待服务器线程。

## 结束时物品归谁 {#end}

没有界面再显示容器时，容器默认就结束，并按 `disposition` 处理物品：

![容器结束后物品归谁。COMMIT：written 表示已存好，refused 退还玩家放入的物品，unknown 或超时不退还，由你的存储负责。RETURN_TO_CONTRIBUTORS：有玩家放入的还给他，没有玩家放入的以全零 UUID 交给处理器。](./container-end.svg)

- 退还的是净数，也就是一名玩家放入的减去他取出的。在容器里挪动物品不会多退。玩家已经取出的物品不会收回。
- 甲取出原有的物品，乙放入同类物品，乙放入的会补上原有的，不再退给乙。
- `drain()` 不走这张图，物品归调用它的代码。

::: danger 没有玩家放入的物品
`RETURN_TO_CONTRIBUTORS` 容器结束时，`baseline(...)` 里剩下的物品以全零 UUID 交给 `undelivered` 处理器。直接按这个 UUID 发放，没有人会收到。
:::

自己写处理器时要单独处理这种情况：

```java
.undelivered((playerId, items) -> {
    if (playerId.equals(new UUID(0, 0))) {
        keepForOwner(items); // 不属于任何玩家，由你决定去处
    } else {
        mailTo(playerId, items);
    }
})
```

`owed.handler("原因")` 会把这些物品存下来，但没有人会收到，日志里有一条警告。需要归还的初始物品请用 `initial(玩家 UUID, 物品)`，它们算作这名玩家放入的。

### 出错、退出和崩溃 {#failures}

| 情况 | 物品怎样处理 |
|---|---|
| 玩家退出，没有别人在看 | 容器结束，保存或归还。要还给他的物品交给 `undelivered`，写了 `returnDuringQuit(true)` 时先放回背包 |
| 玩家退出，还有别人在看，或写了 `endWhenUnviewed(false)` | 容器不结束，物品留在里面。等最后一人关闭，或由你调用 `end()` |
| 服务器崩溃 | 容器的内容只在内存里，玩家背包由服务器另外存档。没有保存时，放入的物品可能丢失，取出的可能多出一份 |
| `drain()` 以后，你的代码抛出异常 | 框架不归还。你要退还，或写日志交给管理员 |
| `undelivered` 处理器抛出异常 | 框架不会再交一次，日志里没有物品内容。处理器要先把物品存下来 |
| 存储抛出异常 | 按 `unknown` 处理 |

### 打开别的界面 {#open-another-screen}

`ui.show` 会替换玩家当前的界面。如果他是容器唯一的观看者，容器随之结束，物品被提交或归还。

- 只想问一句话：用 [`session.ask(...)`](./chest#ask) <Badge type="info" text="7.10+" />，容器保持打开。
- 要换到另一个网格：新网格绑定同一个容器，它就不会结束。
- 其他情况：创建时写 `endWhenUnviewed(false)`，由你自己调用 `end()` 或 `drain()`。忘记调用，物品会一直留在内存里。

从来没有显示过的容器不会自动结束。背包示例在结果里检查 `isViewed()`，处理的就是玩家在读取期间退出的情况。

## 按键打开容器 {#by-key}

<Badge type="info" text="7.10+" /> `ui.container(key, loader)` 保证一个键同时只有一个容器。两名玩家打开同一个背包，看到的是同一份物品，不会各存各的。

- 容器已经打开时直接返回它，不调用 `loader`。它可能正在保存（`COMMITTING`）或已经 `FAILED`，可以检查 `state()`。
- 上一个容器已经关闭、还在做最后的保存时，等它结束再调用 `loader`。
- 上次保存超时，而存储还没有回答时，以 `CommitPendingException` 失败。存储回答以后才能再打开，所以你的写入要有自己的时限，保证最后会完成。
- 存储回答过 `unknown` 时，仍会调用 `loader`。`loader` 要自己查明实际存了什么。
- `loader` 在服务器线程上运行，框架不限制读取时间。

`ui.findContainer(key)` 只查找已经打开的容器。

键只在你的模块或插件内有效，也只在一台服务器上有效。几台服务器共用数据库时，存储要自己发现过期的写入，并回答 `refused`，做法见[多台服务器共用数据库](../../essentials/data/shared-database)。

不用键而直接调用 `ui.container(spec)` 时，不要为同一份数据打开两个容器。先等旧的提交完，再读取。

## 发放物品 {#deliver}

`ui.deliver(player, items)` 把物品放进背包，放不下的掉在玩家脚下。掉落的物品其他玩家捡不起来，但漏斗和会捡物品的生物可以，也会照常消失。

先收钱再给物品时，扣款前先问一次能不能放下 <Badge type="info" text="7.10+" />：

```java
if (!ui.canDeliver(player, goods)) {
    return; // 请玩家腾出空间，还没有扣款
}
if (!charge(player, price)) {
    return; // 确定没有扣款
}
ui.deliver(player, goods).thenAccept(delivery -> {
    if (!delivery.undelivered().isEmpty()) {
        owed.give(player.getUniqueId(), delivery.undelivered(), "shop");
    }
});
```

`charge` 抛出异常时，不知道有没有扣款。这时不要发放物品，写日志交给管理员。

`canDeliver` 不会预留空间，所以仍然要处理 `undelivered()`。下面的情况物品都算「未送达」：

| 情况 | 做法 |
|---|---|
| 玩家已经离开 | 存下来以后再发 |
| 玩家死亡约一秒后，直到重生；播放片尾字幕时 | 重生后再发 |
| 别的插件不允许生成掉落物 | 存下来以后再发 |
| 玩家的背包[被保管](../player-holds)着 | 拿回背包后再发 |
| 玩家退出后又进来，而你还拿着旧的 `Player` | 异步操作之后用 `Bukkit.getPlayer(uuid)` 重新取得 |

旧的 `Player` 对象的 `isOnline()` 仍然是 `true`，不能用来判断。在重生事件里补发时，用 `scheduler.entity(player).run(...)` 提交。

这些情况都可以交给 [`OwedItems`](../../essentials/item/owed-items)，它会自己等到合适的时候再发。

## 限制放入和取出 {#policy}

`policy(...)` 决定每一次转移：

```java
ContainerSpec.storage(27).policy(request -> switch (request.kind()) {
    case PUT_IN -> request.item().getType() == Material.BEDROCK
            ? TransferDecision.refuse(Text.plain("不能放入基岩"))
            : TransferDecision.allow();
    case TAKE_OUT -> TransferDecision.allow();
    default -> TransferDecision.refuse(); // 以后可能增加的类型
})
```

`TransferDecision.allowAtMost(数量)` 允许一部分。策略在服务器线程上运行，不能等待。它抛出异常时，按拒绝处理。

- 可以在策略里调用 `session.close()` 和容器的 `end()`，它们等这次操作完成后才生效。
- 不能调用 `setReadOnly`、`load`、`commit`、`drain` 和 `player.closeInventory()`。
- 策略和 `onChange` 里不要改玩家的背包或光标，改动会被覆盖。

`onChange` 在每次转移之后运行。它抛出的异常只写进日志。

## 更多手势 {#gestures}

下面三种操作默认关闭。用 `allowGestures(...)` 打开：

| 手势 | 操作 |
|---|---|
| `COLLECT_TO_CURSOR` | 双击，把相同的物品收集到光标上 |
| `OFFHAND_SWAP` | 把槽位里的物品和副手交换 |
| `CROSS_DRAG` | 同时拖拽到容器和玩家背包 |

这三种手势要么全部完成，要么全部取消：策略拒绝其中一步，或只允许一部分，整个操作都不生效。

::: warning 写入背包不是一个整体
写入光标、背包和副手是分开的几步。服务器在中途抛出异常时，物品可能丢失或多出来。Paper 正常运行时不会这样。
:::

## 编辑副本 {#template}

做礼包编辑器时，放进去的应该是副本，不是玩家自己的物品。用 `ContainerSpec.template(大小)`，它没有归属，也没有存储。保存时读取 `contents()`。

## 卸载和停服 {#unload}

模块卸载、外部插件断开或服务器停止时，框架先结束你的容器并等待存储，然后才运行你的清理代码。总共最多等约 10 秒，到时还没有回答的按 `unknown` 处理。

存储用到的连接和线程池不要提前关闭：模块最早在 `onUnregister()` 里关，外部插件在 `UltiToolsAPI.disconnect(this)` 之后关。这时也不要依赖服务器线程，它正在等你的存储。

## 排错 {#troubleshooting}

| 现象 | 原因 |
|---|---|
| 打开确认框后容器里的东西没了 | `ui.show` 替换了界面，容器已经结束。见[打开别的界面](#open-another-screen) |
| 物品被复制 | 别的插件把已取消的点击改回允许，移动了界面里的展示副本。让那个插件跳过 [`ui.owns(...)`](./chest#own-screens) 为真的界面 |
| 保存失败后物品没有退还 | 存储回答了 `unknown`，或 `refused` 的列表长度不对 |
| `IllegalStateException` | 不在服务器线程上使用容器，或容器已经结束 |
| 所有容器都放不进也拿不出 | 服务端分支每次调用 `getOpenInventory()` 都返回新的对象，框架认为界面已经换了。请换成 Paper |
| 同类物品分成了几堆 | 交给处理器的物品按堆叠上限拆开。要总数时请自己相加。`changes()` 里的数量没有拆开 |
