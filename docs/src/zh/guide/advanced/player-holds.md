---
description: "小游戏或竞技场开始时收走玩家的背包和经验，结束后原样归还。玩家退出、服务器崩溃或模块卸载后也会归还。"
---

# 背包保管 <Badge type="info" text="7.14+" />

小游戏、竞技场开始时，要先收走玩家的背包和经验，结束后原样还给他。`PlayerHolds` 就是做这件事的。玩家中途退出、服务器崩溃、模块被卸载，东西也会还回去，你不用写存档和恢复的代码。

模块和外部插件都可以用。

::: danger 把玩家送到别的服务器之前，先归还
清空整个背包的插件、在服务器之间同步背包的插件，都不知道有东西正在保管，玩家的东西可能会丢。每个世界有单独的背包时，先传送再收走，先归还再传送。
:::

## 基本用法 {#基本用法}

注入 `PlayerHolds`，开始时调用 `take`，结束时调用 `giveBack`：

<<< @/../examples/src/main/java/com/ultikits/docs/holds/ArenaCommand.java

| 方法 | 作用 |
|---|---|
| `take(player, parts...)` | 收走并清空指定的部分。不能保管时抛出 [`Refusal`](#refusals)，什么都不改 |
| `giveBack(player)` | 全部归还。你手里已经没有这名玩家的东西时，返回 `true` |
| `isHeld(player)` | 你是否正在保管这名玩家的东西 |

| 部分 | 收走的内容 |
|---|---|
| `INVENTORY` | 整个背包，包括盔甲和副手 |
| `EXPERIENCE` | 等级、进度和总经验 |

- 要收走的部分写在同一次调用里。已经收走以后再调用，不会报错，最初的东西也不变，但后面的代码会再运行一次，所以先检查 `isHeld`。只收走过其中一部分时，会抛出 `IllegalStateException`。
- `take` 和 `giveBack` 会关掉玩家打开的界面，光标上的物品先回到背包。
- 所有方法都要在服务器线程上调用。
- 生命值、药水效果、游戏模式、末影箱和位置不在保管范围内，要自己处理。

### 模块 {#模块}

在 `plugin.yml` 里写 `api-version: 71400`。见[按 API 级别选择版本](./module-versioning#按-api-级别选择版本)。

### 外部插件 {#外部插件}

组件里照常注入。在主类里，`connect` 之后再取：

<<< @/../examples/src/main/java/com/ultikits/docs/holds/ArenaPlugin.java#plugin

`plugin.yml` 里要写 `depend: [UltiTools]`。这样你的插件先停用，那时背包里还是游戏的物品，可以放心清空。没写的话，你的 `onDisable()` 可能在归还之后才运行，清空的就是玩家自己的东西。

## 游戏期间得到的东西 {#void}

归还时会替换整个背包，不会合并。玩家在游戏里捡到的、投票奖励、`/give` 给的，都会消失。登录界面、管理模式这类要保留所得的功能，不适合用它。

奖品用[欠玩家的物品](../essentials/items#owed-items)发放，它会等玩家拿回自己的背包再给：

<<< @/../examples/src/main/java/com/ultikits/docs/holds/Prizes.java#prize

游戏里的物品也可能被带出去。不允许的话，要阻止玩家丢弃物品，以及把物品放进末影箱和别的箱子。

## 在事件中调用 {#events}

在事件里直接调用，服务器可能用错的背包做完这个事件，取消了也一样。按事件分两种情况：

| 事件 | 做法 |
|---|---|
| `PlayerInteractEvent`、`PlayerInteractEntityEvent`、`PlayerInteractAtEntityEvent` | 先 `setCancelled(true)`，再调用 |
| 其他和物品、界面有关的事件，例如丢弃、放置、食用、射击、拾取、点击、拖拽、关闭界面 | 下一 tick 再调用。不想让事件生效，还要取消它 |

在关闭界面的事件里马上调用 `take`，还可能抛出 `IllegalStateException`。

<<< @/../examples/src/main/java/com/ultikits/docs/holds/ArenaListener.java#events

例子里的 `map` 是你自己的类，它知道场地在哪里。

## 归还的时间 {#give-back}

| 情况 | 玩家什么时候拿回东西 |
|---|---|
| 你调用 `giveBack` | 立即 |
| 玩家已经死亡时，你调用 `giveBack` | 重生时。这时返回 `false` |
| 玩家退出 | `PlayerQuitEvent` 的最后，服务器存档之前 |
| 模块卸载或启动失败，插件停用或断开 | 下一 tick |
| 服务器停止 | 所有模块和插件结束以后，服务器存档之前 |
| 服务器崩溃 | 玩家下次进服时，即使你的模块已经删掉 |

你自己的清理代码会先运行。退出监听器、`onUnregister()`、`@PreDestroy` 和 `onDisable()` 里可以照常清空背包，那时还是游戏的背包。

::: danger 不要在 MONITOR 优先级的退出监听器里清空背包
那时玩家自己的东西可能已经还回去了，清空的就是它们。
:::

### 死亡 {#deaths}

死亡不会结束保管，玩家重生后还在游戏里。要在死亡时结束游戏，在死亡事件里归还：

<<< @/../examples/src/main/java/com/ultikits/docs/holds/ArenaListener.java#death

例子收走了背包和经验两部分。只收走一部分时，只清掉那一部分的掉落，另一部分是玩家自己的。

### 模块的新版本 {#new-versions}

在服务器运行时换上模块的新版本，东西不会还给玩家，而是由新版本继续保管。新版本启动时，把不再继续的游戏结束掉：

<<< @/../examples/src/main/java/com/ultikits/docs/holds/ArenaListener.java#replaced

### 崩溃 {#crashes}

崩溃以后，玩家进服时会先拿回东西，你的 `PlayerJoinEvent` 监听器再运行（优先级为 `LOWEST` 的除外）。UltiTools 不会移动玩家，他可能还站在场地里，要把他送走：

<<< @/../examples/src/main/java/com/ultikits/docs/holds/ArenaListener.java#join

## 拒绝 {#refusals}

不能安全保管时，`take` 什么都不改，并抛出 `Refusal`，里面有给玩家看的提示。在命令和菜单按钮里，UltiTools 会[自动显示它](./exception-handling#refusals)。在监听器和定时任务里，要像上面的 `onSign` 那样自己捕获并发送。

| 原因 | 玩家看到的提示 |
|---|---|
| 别的模块或插件正在保管他的东西 | 现在不行：`<owner>` 还替你保管着东西，先从那边退出来。 |
| 玩家已经死亡 | 你现在是死亡状态，不能这样做。 |
| 光标上或打开的界面里的物品放不进背包 | 你手上拿着的或打开的界面里的东西放不进背包，先腾出位置。 |
| 有一件物品存不下来 | 背包第 `<slot>` 格的东西没法安全保管，先放进箱子里。 |
| 服务器不保存玩家数据，例如 `spigot.yml` 里设置了 `players.disable-saving: true` | 现在不行：服务器没有保存你的背包，请告诉管理员。 |
| 以前的保管记录读不出来 | 你的东西还在，但没能还给你。东西没有丢，请找管理员。 |

一名玩家同一时间只能由一个模块或插件保管。同一个模块里的两个游戏共用一份：一个归还了，另一个手里也就没有了。

## 限制 {#limitations}

- 背包里的数据越多，`take` 越慢。装满成书的潜影盒占满背包时，可能会卡服一秒以上。
- 别的插件的界面以后还给玩家的物品，会放进他当时的背包。

### 别人给玩家的物品 {#deliveries}

你保管背包期间，其他功能想给这名玩家物品时：

| 发放方式 | 结果 |
|---|---|
| 任何人的 `OwedItems` | 一直等待，归还以后再给 |
| 别的模块或插件调用 `UiService.deliver`、`canDeliver` | 都算没有送达，`canDeliver` 返回 `false` |
| 别的模块或插件的容器归还物品 | 交给那个容器的未送达处理器 |
| 你自己的 `deliver` 和容器 | 放进游戏的背包，和它一起消失 |

### 自己的容器 {#containers}

你的 [`SlotContainer`](./ui-service) 里有玩家自己的东西时，先结束容器，再调用 `take`。不然还给他的东西会和游戏的背包一起消失。

有的容器比游戏存在得更久，例如队伍共用的箱子。玩家在游戏期间放进去的物品，游戏结束后不再属于他。容器结束时，这些物品会交给未送达处理器，玩家的 UUID 是全零的 `00000000-0000-0000-0000-000000000000`。在那里把它们丢掉：

<<< @/../examples/src/main/java/com/ultikits/docs/holds/TeamChests.java#chest

不检查的话，`owed.handler` 会存下一条不属于任何人的记录，并在日志里警告。

### 存放的位置 {#storage}

保管的东西和背包一起存在玩家自己的存档文件里，没有数据表，也没有配置项。所以崩溃以后，文件里要么是收走之前的样子，要么是收走之后的样子，不会只有一半。

记录损坏，或者由更新的版本写入时，UltiTools 读不出来。它不会改动记录和背包，对这名玩家调用 `take` 会被拒绝。服主怎么处理，见[读不出来的保管记录](../server/player-features#unreadable-hold)。

## 旧链接去哪了 {#moved}

有两节写给服主的内容搬到了别的页。打开旧链接会自动转到新位置。没有转过去时，在这里查找。

| 现在的页面 | 原来的标题 |
|---|---|
| 玩家功能的服主设置 | [无法读取的记录](../server/player-features#unreadable-hold){#unreadable .moved-anchor}、[降级](../server/player-features#downgrade){#downgrades .moved-anchor} |
