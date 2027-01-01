# 箱子界面

`Grid`（网格）是一个箱子样式的菜单：1 到 6 行，每行 9 个槽位，槽位里放可以点击的图标。模块和[外部插件](../external-plugin-api)的用法相同，`UiService` 怎样取得见[获取服务](../ui-service#obtaining-the-service)。

- 要让玩家放入或取出真实物品，见[存放真实物品](./containers)。
- 界面由很多会变化的小块组成时，用[声明式界面](../declarative-gui)更好写。

## 打开一个菜单 {#menu}

<<< @/../examples/src/main/java/com/ultikits/docs/ui/KitMenu.java#menu

- `set(行, 列, 图标, 动作)` 的行和列都从 0 开始。只用来看的图标，动作写 `null`。
- 图标用 `ItemSpec` 描述，名字和说明行按玩家的语言显示，写法见[物品](../../essentials/items)。
- 玩家拿不走图标。箱子里显示的都是展示副本。
- `click` 里有 `viewer()`（点击的玩家）、`slot()`、`kind()`（点击方式）和 `session()`（当前界面）。
- 界面默认没有超时。关掉它用 `click.session().close()`。

动作在服务器线程上运行，不要在里面等待数据库。动作抛出 [`Refusal`](../exception-handling#refusals) 时，玩家在聊天栏看到那句话，界面不关闭。抛出其他异常时，框架写进日志，界面也不关闭。

::: warning 回调里的异常不会自动显示
只有图标动作会这样处理。`result()` 的回调抛出任何异常都没有提示，也没有日志；容器的回调只写日志。请自己捕获，把 `Refusal` 的 `getText()` 发给玩家，其他异常写进日志。
:::

## 先问一句再执行 {#ask}

<Badge type="info" text="7.10+" /> `session.ask(...)` 在菜单上弹出一个对话框，结束后菜单自动回来：

<<< @/../examples/src/main/java/com/ultikits/docs/ui/KitMenu.java#ask

除了另一个 `Grid`，所有界面都可以用来提问。不要在这里用 `ui.show`，它会结束菜单，绑定的容器也可能随之结束。

提问完成后菜单才回来，所以可以在回调里先更新菜单，玩家不会看到旧画面。回答只代表玩家那一刻的选择，扣款前要重新检查余额和物品。

| 提问期间发生了什么 | 提问的结果 | 菜单 |
|---|---|---|
| 玩家作答 | `Completed` | 回来 |
| 玩家取消、提问超时、代码关闭提问 | `PLAYER`、`TIMED_OUT`、`CLOSED_BY_CODE` | 回来 |
| 菜单又提了一个问题 | `REPLACED` | 第二个问题结束后回来 |
| 这个玩家看不到这种对话框 | `UNSUPPORTED` | 留在屏幕上 |
| 玩家死亡、换世界、打开了别的物品栏 | `INTERRUPTED` | 结束，原因相同 |
| 菜单自己结束 | 与菜单相同 | 结束 |

- 菜单回来时也可能被拒绝，例如别的插件取消了打开事件。这时菜单以 `INTERRUPTED` 结束，即使提问已经有了回答。
- 回调里要打开别的插件的菜单时，先调用菜单的 `close()`。否则菜单回来时会盖住它。
- 给提问设一个较短的超时。别的插件的对话框盖住提问时，服务器收不到通知，提问要等到超时才结束，默认 10 分钟。
- 绑定的真实物品留在容器里，其他观看者可以继续操作。玩家光标上的物品回到他的背包，放不下的掉在脚下。

## 更新界面 {#update}

`session.update(next)` 用新的 `Grid` 替换当前内容。

- 行数不能变，否则抛出 `IllegalArgumentException`。标题可以变，这时箱子会重新打开一次，不会结束会话。玩家光标上有物品时，标题暂时不换。
- 文字参数要传当时的值，例如 `counter.get()`，不要传 `counter` 本身。框架看到参数没有变，就不会重新绘制图标。
- 不要直接写入这个界面的物品栏。改动保留不到下一次更新，日志里还会有一条警告。
- 绑定容器的槽位会随容器自动更新。

玩家点击时看到的可能还是旧画面，服务器执行的是这个槽位现在的动作。动作无法撤销时，先用 `ask` 确认。

## 分页列表 {#paged}

<Badge type="info" text="7.10+" /> `PagedGrid` 把一个列表分成多页：

<<< @/../examples/src/main/java/com/ultikits/docs/ui/WarpList.java#paged

- `area(行, 列, 行数, 列数)` 是放条目的区域。`area` 和 `item` 必须写，按钮和页码可以不写。
- 页码从 1 开始。超出范围时取第一页或最后一页，空列表有一页。
- 某一页用不到的槽位显示 `frame` 在那里的内容。
- 区域、按钮和页码不能重叠，也不能盖住 `frame` 里绑定容器的槽位，否则 `build()` 抛出 `IllegalArgumentException`。
- `item` 和 `indicator` 在每次绘制时运行，耗时的数据请先准备好。

列表变化后，在玩家的任务里重新生成，并留在同一页：

<<< @/../examples/src/main/java/com/ultikits/docs/ui/WarpList.java#refresh

读取页码和更新要放在同一个任务里。分开执行时，中间的一次翻页会被覆盖。图标动作已经在这个任务里，可以直接调用 `update`。

## 连续点击 {#rapid-clicks}

默认情况下，同一个槽位在 250 毫秒内的第二次左键点击不生效，更新界面不会重新计时。双击事件永远不执行动作。

- 数量按钮和数字键盘需要连点时，用 `GridItem.of(图标, 动作).repeatable()`，再用 `set(GridSlot.of(行, 列), 图标)` 放入。这时一次双击会执行两次动作。
- 250 毫秒的检查在换界面后重新开始。要防止连点的第二下落到下一个界面上，让几个界面共用一个 `ClickThrottle` <Badge type="info" text="7.10+" />：

```java
private final ClickThrottle clicks = ClickThrottle.of(Duration.ofMillis(300));

private void buy(GridClick click) {
    if (!clicks.tryAcquire(click)) {
        return;
    }
    // 在这里扣款并发放物品
}
```

每个动作的开头都要调用一次，打开下一个界面的动作也要。把它放在普通字段里，不要用静态字段。

要自己计算两次点击的间隔，用 `click.arrivedAtNanos()` <Badge type="info" text="7.10+" />，不要在动作里取当前时间。

## 光标上的物品 {#cursor}

玩家在任何箱子界面里都能拿起自己背包里的物品。关闭界面时，光标上的物品回到背包，放不下的掉在脚下。

打开界面之前，光标上和 2×2 合成格里的物品也这样处理。界面绑定了存储容器时，不能把物品丢到窗外，也不能用丢弃键扔出容器里的物品。

## 识别自己的界面 {#own-screens}

<Badge type="info" text="7.10+" /> `ui.owns(inventory)` 判断一个物品栏是不是你自己打开的箱子界面。登录插件可以用它拦下其他所有物品栏：

```java
@EventHandler
public void onOpen(InventoryOpenEvent event) {
    if (isFrozen(event.getPlayer()) && !ui.owns(event.getInventory())) {
        event.setCancelled(true);
    }
}
```

别的模块和插件打开的界面返回 `false`。不要比较物品栏持有者的类名，它会变。对话框没有物品栏，不触发这个事件。

## 排错 {#troubleshooting}

| 现象 | 原因 |
|---|---|
| 点击没有反应 | 250 毫秒内重复点击，或点的是双击。见[连续点击](#rapid-clicks) |
| 点击执行了另一个条目的动作 | 点击在更新之后才到达。见[更新界面](#update) |
| 日志提示界面里有槽位被改动 | 别的插件在整理打开的物品栏。让它跳过警告里写的模块或插件的界面 |
| 画面闪一下 | 框架拒绝了这次点击，客户端先画出了自己的预测。这是正常现象 |
| 菜单刚打开就以 `INTERRUPTED` 结束 | 别的插件取消了打开事件，或玩家已经死亡。用 [`closeCause()`](../ui-service#close-reasons) 查看 |
