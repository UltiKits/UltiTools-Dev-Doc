# 通知

`NotificationService` 给一名玩家显示标题、动作栏文字，或一条会自己消失的 Boss 栏。文字来自[语言文件](./messages)，按玩家的语言显示。

## 标题 {#titles}

<<< @/../examples/src/main/java/com/ultikits/docs/market/MarketNotices.java#title

`notifications` 是[注入的](../advanced/ioc-container#provided) `NotificationService`，`messages` 是 `Messages`。

标题用 0.5 秒出现，停留 2.5 秒，用 1 秒消失。需要别的时间时：

<<< @/../examples/src/main/java/com/ultikits/docs/market/MarketNotices.java#times

## Boss 栏 {#boss-bars}

<<< @/../examples/src/main/java/com/ultikits/docs/market/MarketNotices.java#bar

它从满格开始，10 秒后变空并消失。不写时间时是 25 秒，不写颜色和样式时是绿色、不分段。时间必须大于 0。

每个玩家最多有一条。再发一条会替换原来的，重新计时。

## 所有方法 {#methods}

| 显示 | 方法 | 可以再加的参数 |
|---|---|---|
| 聊天消息 | `sendMessageNotification(player, text)` | 声音 |
| 标题和副标题 | `sendTitleNotification(player, title, subtitle)` | 声音，再加时间 |
| 只有副标题 | `sendSubTitleNotification(player, text)` | 声音 |
| 动作栏 | `sendActionBarNotification(player, text)` | 无 |
| Boss 栏 | `sendBossBarNotification(player, text)` | 时间、颜色和样式、声音 |

声音是 Adventure 的 `Sound`，可以是 `null`。其他参数都不能是 `null`。

玩家输入的文字要用 [`Arg.string`](./messages#player-text) 传入，不要拼进消息。服主在配置里写的文字用 [`ConfigText`](./message/config-text)。

## 注意 {#threads}

- 可以在任何线程上调用。Boss 栏在之后的 tick 才出现，别的马上发送。
- 玩家离开后 Boss 栏就结束了，回来时不会恢复。对已经离开的玩家发送 Boss 栏没有效果。
- 停服过程中发送 Boss 栏，可能抛出 `RejectedExecutionException`。

## 旧链接去哪了 {#moved}

打开旧链接时，可以在这里找到原来的内容。

| 现在的页面 | 原来的标题 |
|---|---|
| 本页 | [获取服务](#titles){#获取服务 .moved-anchor}、[方法](#methods){#方法 .moved-anchor}、[聊天](#methods){#聊天 .moved-anchor}、[标题与副标题](#titles){#标题与副标题 .moved-anchor}、[动作栏](#methods){#动作栏 .moved-anchor}、[Boss 栏](#boss-bars){#boss-栏 .moved-anchor}、[语言与参数](#methods){#语言与参数 .moved-anchor}、[Boss 栏的替换](#boss-bars){#boss-bar-replacement .moved-anchor}、[已知限制](#threads){#known-limitations .moved-anchor} |
