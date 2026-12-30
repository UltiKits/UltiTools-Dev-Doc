# 经济系统

::: info 自 v7.0.0 起
本页介绍 UltiTools-API 7.x（示例面向 7.15） 的经济系统。6.x 用户请参阅[归档的 v6.5.0 经济系统指南](/zh/v6.5.0/guide/advanced/economy.html)。
:::

请使用 `com.ultikits.ultitools.utils.EconomyUtils` 的静态方法。Vault 是 `paper-plugin.yml` 中的可选服务器依赖（`required: false`），因此不装 Vault 也能启动 UltiTools。经济操作仍需要 Vault 和已注册的经济提供者。

## 经济状态

UltiTools 启动时会安排输出一条 INFO 日志。无论选择哪种语言，日志都是以下英文原文：

| 状态 | 日志 |
|---|---|
| Vault 未安装 | `[UltiTools-API] Vault not installed - economy service unavailable.` |
| 已安装 Vault，两类提供者都未注册 | `[UltiTools-API] Vault detected, but no economy provider is registered - economy service unavailable.` |
| 仅注册 VaultUnlocked（自 v7.14.1 起） | `[UltiTools-API] <plugin> registered only a VaultUnlocked economy. Enable legacy Vault support in that plugin to make economy features available.` |
| 可用 | `[UltiTools-API] Hooked into Vault, economy provider: <provider name>.` |

统一入口通过 Bukkit 的 `ServicesManager` 查询当前的 Vault `Economy` 注册项，不缓存启动时的结果。有多个提供者时，UltiTools 使用 Bukkit 按服务优先级选出的那个，不合并余额、不按模块或币种选择提供者，也不会在操作失败后改用另一个。框架的 `EconomyProvider` 是内部接口，不是公开的注册接口或多币种 API。

## 调用统一入口

涉及玩家的操作支持 `OfflinePlayer` 或 `UUID`（`transfer` 的两个玩家参数类型须相同）。`UUID` 重载通过 Bukkit 查找玩家。

| 方法 | 返回结果 |
|---|---|
| `isAvailable()`、`setup()` | 当前有可用提供者时返回 `true`，否则返回 `false`。两者都不注册提供者。 |
| `getBalance(player)` | 提供者给出的余额；不可用时返回 `0`。仅凭 `0` 无法判断账户余额是否真的为零。 |
| `has(player, amount)` | 提供者给出的结果；不可用时返回 `false`。 |
| `deposit(player, amount)`、`withdraw(player, amount)` | 不可用、金额不是大于零的有限数值，或提供者报告失败时返回 `false`。自 v7.10.1 起，这也包括 `NaN` 和正无穷，它们不再传给提供者。提款时，提供者的 `has` 检查未通过也返回 `false`。 |
| `transfer(from, to, amount)` | 金额不是大于零的有限数值（自 v7.10.1 起也包括 `NaN` 和正无穷）、付款方余额检查未通过或扣款失败时返回 `false`。否则先扣款，再入账。收款方入账返回 `false` 时，会尝试退款，然后返回 `false`，但不检查退款结果。这不是原子事务。 |
| `format(amount)` | 由提供者格式化；不可用时使用 `String.format("%.2f", amount)`。自 v7.10.0 起，提供者的格式化返回 `null` 或抛出异常时也使用这个格式，每个提供者在每次服务器运行期间记录一条 WARNING。 |
| `getCurrencyName()`、`getCurrencyNamePlural()` | 分别返回单数和复数币名。服务不可用时返回 `coins`，自 v7.14.1 起提供者返回 `null` 时也如此。空字符串原样保留。显示金额优先使用 `EconomyUtils.format`。 |
| `getEconomy()` | 返回 Vault 的原始 `Economy` 实例；不可用时返回 `null`。签名引用了 Vault 类型；代码不应依赖 Vault 类型时，请使用其他方法。 |

除自 v7.10.0 起的 `format` 外，服务不可用时的默认值不适用于 Bukkit 或提供者抛出的异常。这些异常可能直接传给调用方；例如，收款方入账抛异常时，转账不会尝试退款。自 v7.10.0 起，[`purchase`](#带退款的购买) 会把提供者抛出的异常作为结果返回。即使之前检查过服务可用，也要检查操作结果：

```java
import com.ultikits.ultitools.utils.EconomyUtils;

// 方法内已有一个名为 player 的 OfflinePlayer：
if (EconomyUtils.withdraw(player, 10.0)) {
    // 扣款成功后再交付购买的物品。
}
```

## 带退款的购买

自 v7.10.0 起，`EconomyUtils.purchase` 立即向在线玩家扣款，在该玩家的下一个 tick 执行发货，发货没有开始时自动退款。请传入注入到模块或已连接外部插件中的 `Scheduler`。模块需要声明 `api-version: 71000`，外部插件应在文档中注明最低版本为 UltiTools 7.10.0。

```java
import com.ultikits.ultitools.utils.EconomyUtils;
import com.ultikits.ultitools.utils.FailedDelivery;

EconomyUtils.purchase(scheduler, player, 100, FailedDelivery.REFUND, () -> giveKit(player))
        .thenAccept(result -> {
            switch (result) {
                case DELIVERED -> player.sendMessage("Enjoy your kit.");
                case DECLINED -> player.sendMessage("You cannot afford this kit.");
                case REFUNDED -> player.sendMessage("The kit was not delivered. You got your money back.");
                default -> player.sendMessage("Something went wrong. Please contact an administrator.");
            }
        });
```

该方法须在服务器线程调用。在其他线程调用时，它会在扣款之前抛出 `IllegalStateException`，因为 Vault 没有承诺经济插件可以从其他线程调用。在异步命令中，请把调用提交到 `scheduler.global()`。价格必须是大于零的有限数值，免费物品请直接发放，不要使用此方法。

### 购买结果

| 结果 | 款项 | 发货 |
|---|---|---|
| `DECLINED` | 未扣款。玩家付不起、经济插件拒绝扣款或无法查询余额，或者没有可用的经济服务。 | 未开始 |
| `CHARGE_UNKNOWN` | 不明。经济插件在扣款时抛出异常。 | 未开始 |
| `DELIVERED` | 已扣款 | 正常返回 |
| `REFUNDED` | 已退回 | 未开始，或在 `FailedDelivery.REFUND` 下抛出异常 |
| `DELIVERY_FAILED` | 保留扣款 | 在 `FailedDelivery.KEEP_CHARGE` 下抛出异常 |
| `REFUND_UNCONFIRMED` | 应当退款，但经济插件没有确认。 | 未开始，或在 `FailedDelivery.REFUND` 下抛出异常 |

不要把 `CHARGE_UNKNOWN` 当作扣款被拒绝，因为款项可能已经扣除。`CHARGE_UNKNOWN` 和 `REFUND_UNCONFIRMED` 各输出一条 WARNING，写明玩家、金额和原因，供管理员更正余额。退款只尝试一次，并且只退到原来扣款的经济插件。后续版本可能增加结果，因此 `switch` 需要默认分支。

### 发货中断与发货失败

玩家离开或处于死亡界面、模块被卸载、插件断开连接，或服务器先停止时，发货不会开始。此时无论 `FailedDelivery` 参数是什么，都会退款。

发货开始后抛出异常时，可能已经发出了一部分物品。框架无法判断，因此该参数必须填写。如果失败意味着玩家什么都没有得到，例如发货只有一步，选择 `REFUND`。如果玩家可能既保留物品又拿回款项，选择 `KEEP_CHARGE`。发货方法返回即视为完成，由它启动的异步操作不在保证范围内。不要在自己的代码中再次退款。

### 服务器停止与崩溃

服务器正常停止时，等待中的购买会在模块或插件卸载期间退款。如果经济插件此前已被禁用，结果为 `REFUND_UNCONFIRMED`。外部插件在 `softdepend` 中列出经济插件即可避免，因为服务器会先禁用依赖方。模块无法控制这一顺序。自 v7.11.0 起，卸载期间处理购买结果的回调仍可用 [`PlayerData#change`](./player-cache#player-data-unload) 写入已存储的行。更早的版本会拒绝它，请改用卸载前取得的 `DataOperator` 调用 `modify`。

崩溃不在保证范围内。如果服务器进程在扣款之后、发货完成之前终止，不会退款，也没有记录。如果需要处理这种情况，请自行记录贵重物品的购买。

## 外部 JavaPlugin 调用方

声明对 UltiTools 的依赖，并在 `onEnable()` 中调用 `UltiToolsAPI.connect(this)`。经济操作使用同一组 `EconomyUtils` 静态方法；`UltiToolsAPI` 没有单独的经济接口。若在 `onDisable()` 中显式断开连接，调用 `UltiToolsAPI.disconnect(this)`。连接方式见[外部插件 API](./external-plugin-api.md)。

## 服务不可用警告

同一次服务器运行期间，每个识别出的模块名或外部插件名首次请求不可用的经济服务时，会输出一条 WARNING。归属以调用栈中最近的匹配帧为准；在该帧中，最具体的包优先。已加载模块提供扫描包和主类所在的包；注册中的模块在注册线程上提供同样的包；外部插件连接期间提供其扫描包。最具体的包有归属冲突或没有匹配帧时，调用方记为未知；能辨认调用包时，未知调用方按包去重。请把模块主类放进专用包：宽泛的包根也会匹配子包，可能把无关调用记到你的模块名下。

自 v7.14.1 起，仅注册 VaultUnlocked 时，警告以 `[UltiTools-API] Module '<name>' requested the unavailable economy service.` 开头，随后是启动表中的插件名和建议。请在该插件中开启旧版 Vault 支持，注册旧版服务之前经济仍不可用。注册前的请求使用下方普通模板，也占用该调用方的一次警告。

警告也是固定的英文。以下模板两处 `<name>` 使用同一名称，归属不明时原文是 `an unknown caller`。`<cause>` 的原文是 `Vault is not installed on this server` 或 `Vault is installed, but no economy provider is registered with it`。

```text
[UltiTools-API] Module '<name>' requested the economy service, but <cause>. This is the server's environment, not a defect in UltiTools or in '<name>'. Install Vault and an economy plugin (e.g. EssentialsX) that registers a Vault economy provider to enable economy features.
```
