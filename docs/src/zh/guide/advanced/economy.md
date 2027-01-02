---
description: "通过服主安装的经济插件收钱和发钱，并在东西没有发出去时退款。用法是调用 EconomyUtils 的静态方法。"
---

# 经济系统

本页说明怎样收钱、发钱，以及东西没有发出去时怎样退款。框架通过 Vault 使用服主安装的经济插件，你只调用 `com.ultikits.ultitools.utils.EconomyUtils` 的静态方法。模块和外部插件的用法相同。

没有安装 Vault 或经济插件时，框架照常启动，`EconomyUtils.isAvailable()` 返回 `false`。

## 购买 <Badge type="info" text="7.10+" /> {#purchase}

卖东西时用 `purchase`，没发出去会退款：

<<< @/../examples/src/main/java/com/ultikits/docs/market/KitShop.java#buy

它马上扣款，在玩家的下一个 tick 运行最后一个参数里的发货代码，再告诉你结果。`scheduler` 是[注入的](./ioc-container#provided) `Scheduler`。

模块要声明 `api-version: 71000`，外部插件要写明需要 UltiTools 7.10.0。

- 只能在服务器线程上调用，否则不扣款并抛出 `IllegalStateException`。在异步命令里，把它交给 `scheduler.global()`。
- 价格必须大于 0。免费的东西直接发。
- 发货代码运行完就算发到了。它启动的后台任务以后失败时，不会退款。

### 结果 {#purchase-results}

| 结果 | 钱 | 发货 |
|---|---|---|
| `DECLINED` | 没有扣。钱不够、经济插件拒绝或没有经济插件 | 没有开始 |
| `DELIVERED` | 扣了 | 完成 |
| `REFUNDED` | 已经退回 | 没有开始，或在 `REFUND` 下出错 |
| `DELIVERY_FAILED` | 扣了，没有退 | 在 `KEEP_CHARGE` 下出错 |
| `CHARGE_UNKNOWN` | 不知道。扣款时经济插件出错 | 没有开始 |
| `REFUND_UNCONFIRMED` | 应该退，但经济插件没有确认 | 没有开始，或在 `REFUND` 下出错 |

::: danger 后两种结果要由人来处理
钱可能已经扣了，不要告诉玩家「没有扣款」，也不要自己再退一次。日志里有警告，写着玩家、金额和原因。
:::

以后可能增加新的结果，所以 `switch` 要有 `default`。

### 发货出错时退不退 {#delivery-failures}

发货没有开始时，不管选哪个参数都会退款，只试一次。例如玩家离开了、正在死亡界面，或者模块已经卸载。

发货做到一半出错时，由你选择：

| 参数 | 什么时候用 |
|---|---|
| `FailedDelivery.REFUND` | 出错就表示玩家什么都没得到，例如只发一样东西 |
| `FailedDelivery.KEEP_CHARGE` | 可能已经发了一部分，退款会让玩家白拿 |

### 停服和崩溃 {#shutdown-and-crashes}

正常停服时，还没发货的购买会退款。这时处理结果的代码仍然可以用 [`PlayerData#change`](./player-data#player-data-unload) 保存数据 <Badge type="info" text="7.11+" />。如果经济插件先停用了，结果是 `REFUND_UNCONFIRMED`。外部插件把经济插件写进 `softdepend` 就能避免，模块没有办法控制。

::: danger 扣款后服务器崩溃，不会退款
也没有记录。卖贵重的东西时，请自己保存购买记录。
:::

## 单独扣款和发钱 {#methods}

```java
if (EconomyUtils.withdraw(player, 10)) {
    // 已经扣款。后面出错时，要自己退款。
}
```

玩家可以是 `OfflinePlayer` 或 `UUID`。请在服务器线程上调用，Vault 没有保证经济插件可以在其他线程上使用。

| 方法 | 返回 |
|---|---|
| `isAvailable()` | 现在有没有经济插件。每次都重新检查 |
| `getBalance(player)` | 余额。没有经济插件时也是 0 |
| `has(player, amount)` | 钱够不够。没有经济插件时是 `false` |
| `withdraw(player, amount)` | 有没有扣款成功 |
| `deposit(player, amount)` | 有没有发钱成功 |
| `transfer(from, to, amount)` | 有没有转账成功 |
| `format(amount)` | 金额的文字，格式由经济插件决定。没有经济插件时保留两位小数 |

金额不是大于 0 的普通数字时，`withdraw`、`deposit` 和 `transfer` 返回 `false`。

经济插件抛出的异常会原样传给你。扣款时抛出异常，不代表没有扣。

::: danger 转账失败时，付款人可能少了钱
`transfer` 先扣款，再发钱。发钱失败时它会退款一次，但退款失败也同样返回 `false`。转账途中抛出异常时不会退款。
:::

没有经济插件而你的模块又用到它时，日志里有一条写着模块名的警告。服主该怎么做，见[常见问题](../server/common-problems#economy)。

## 旧链接去哪了 {#moved}

打开旧链接时，可以在这里找到原来的内容。

| 现在的页面 | 原来的标题 |
|---|---|
| 常见问题 | [经济状态](../server/common-problems#economy){#经济状态 .moved-anchor}、[服务不可用警告](../server/common-problems#economy){#服务不可用警告 .moved-anchor} |
| 本页 | [调用统一入口](#methods){#调用统一入口 .moved-anchor}、[带退款的购买](#purchase){#带退款的购买 .moved-anchor}、[购买结果](#purchase-results){#购买结果 .moved-anchor}、[发货中断与发货失败](#delivery-failures){#发货中断与发货失败 .moved-anchor}、[服务器停止与崩溃](#shutdown-and-crashes){#服务器停止与崩溃 .moved-anchor}、[外部 JavaPlugin 调用方](#methods){#外部-javaplugin-调用方 .moved-anchor} |
