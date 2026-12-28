# Economy

::: info As of v7.0.0
This page describes the economy API in UltiTools-API 7.x (examples target 7.14). For 6.x, see the [archived v6.5.0 economy guide](/v6.5.0/guide/advanced/economy.html).
:::

Use the static methods on `com.ultikits.ultitools.utils.EconomyUtils`. Vault is an optional server dependency in `paper-plugin.yml` (`required: false`), so UltiTools can start without it. Economy operations still need Vault and a registered economy provider.

## Economy states

UltiTools schedules one INFO message at startup. Its text is English regardless of the configured language:

| State | Message |
|---|---|
| Vault not installed | `[UltiTools-API] Vault not installed - economy service unavailable.` |
| Vault present, no provider of either kind | `[UltiTools-API] Vault detected, but no economy provider is registered - economy service unavailable.` |
| Only VaultUnlocked registered (as of v7.14.1) | `[UltiTools-API] <plugin> registered only a VaultUnlocked economy. Enable legacy Vault support in that plugin to make economy features available.` |
| Available | `[UltiTools-API] Hooked into Vault, economy provider: <provider name>.` |

The façade looks up the current Vault `Economy` registration through Bukkit's `ServicesManager`; the startup result is not cached. If several providers are registered, UltiTools uses the one Bukkit selects by service priority. It does not combine balances, select a provider per module or currency, or try another provider if an operation fails. The framework's `EconomyProvider` interface is internal, not a public registration or multi-currency API.

## Calling the façade

The player operations accept `OfflinePlayer` or `UUID` (`transfer` takes two players of the same type). The UUID overloads resolve players through Bukkit.

| Method | Result |
|---|---|
| `isAvailable()`, `setup()` | `true` if a provider is currently available; `false` otherwise. Neither registers a provider. |
| `getBalance(player)` | Provider balance, or `0` when unavailable. A zero alone does not prove that the account is empty. |
| `has(player, amount)` | Provider's answer, or `false` when unavailable. |
| `deposit(player, amount)`, `withdraw(player, amount)` | `false` when unavailable, when the amount is not a finite number greater than zero, or when the provider reports failure. As of v7.10.1, this includes `NaN` and positive infinity, which are no longer passed to the provider. Withdrawal also returns `false` if the provider's `has` check fails. |
| `transfer(from, to, amount)` | Returns `false` for an amount that is not a finite number greater than zero (as of v7.10.1, including `NaN` and positive infinity), a failed funds check, or a failed withdrawal. Otherwise withdraws first, then deposits. If the recipient deposit returns `false`, it attempts to refund the sender and returns `false` without checking the refund result. This is not an atomic transaction. |
| `format(amount)` | Provider formatting, or `String.format("%.2f", amount)` when unavailable. As of v7.10.0, the same fallback applies when the provider's formatting returns `null` or throws, and one WARNING per provider and server session names it. |
| `getCurrencyName()`, `getCurrencyNamePlural()` | Singular and plural names. Both default to `coins` when unavailable and, as of v7.14.1, on `null`. Empty names stay empty. Prefer `EconomyUtils.format` for amounts. |
| `getEconomy()` | Raw Vault `Economy`, or `null` when unavailable. Its signature uses a Vault type; prefer the other methods if your code must not depend on Vault classes. |

Except for `format` as of v7.10.0, the unavailable-service defaults do not handle exceptions thrown by Bukkit or the provider. Those exceptions can propagate; in particular, an exception from the recipient deposit does not trigger the transfer refund. As of v7.10.0, [`purchase`](#purchases-with-refund) reports an exception from the provider as a result instead. Check the operation's result even if an earlier availability check succeeded:

```java
import com.ultikits.ultitools.utils.EconomyUtils;

// Inside a method with an OfflinePlayer named player:
if (EconomyUtils.withdraw(player, 10.0)) {
    // Grant the purchase only after a successful withdrawal.
}
```

## Purchases with refund

As of v7.10.0, `EconomyUtils.purchase` charges an online player at once, runs the delivery on the player's next tick, and refunds a delivery that never started. Pass the `Scheduler` injected into your module or into your connected external plugin. Modules need `api-version: 71000`. External plugins should document UltiTools 7.10.0 as their minimum.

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

Call it on the server thread. Elsewhere it throws `IllegalStateException` before taking anything, because Vault does not promise that an economy plugin can be called from other threads. In an asynchronous command, submit the call to `scheduler.global()`. The price must be finite and greater than zero, so deliver free items without this method.

### Purchase results

| Result | Money | Delivery |
|---|---|---|
| `DECLINED` | Not taken. The player cannot pay, the economy refused or could not check the balance, or no economy is available. | Not started |
| `CHARGE_UNKNOWN` | Unknown. The economy plugin threw while it was charged. | Not started |
| `DELIVERED` | Taken | Returned normally |
| `REFUNDED` | Returned | Not started, or threw with `FailedDelivery.REFUND` |
| `DELIVERY_FAILED` | Kept | Threw with `FailedDelivery.KEEP_CHARGE` |
| `REFUND_UNCONFIRMED` | A refund was due, but the economy did not confirm it. | Not started, or threw with `FailedDelivery.REFUND` |

Do not treat `CHARGE_UNKNOWN` as a refusal, because the money may be gone. `CHARGE_UNKNOWN` and `REFUND_UNCONFIRMED` each log one WARNING with the player, the amount and the reason, so that an administrator can correct the balance. A refund is tried once, and only in the economy that took the money. Later versions may add results, so give a `switch` a default branch.

### Interrupted and failed deliveries

A delivery does not start if the player leaves or is on the death screen, if the module is unloaded or the plugin disconnects, or if the server stops first. The player is then refunded, whatever the `FailedDelivery` argument says.

A delivery that starts and throws may already have handed something over. The framework cannot tell, so the argument is required. Choose `REFUND` if a failure means that the player got nothing, for example because the delivery is a single step. Choose `KEEP_CHARGE` if the player could keep items and get the money back. A delivery counts as done when it returns, so asynchronous work that it starts is not covered. Do not refund in your own code as well.

### Server stop and crash

At a normal stop, waiting purchases are refunded while the module or plugin is unloaded. If the economy plugin was disabled earlier, the result is `REFUND_UNCONFIRMED`. An external plugin avoids this by listing the economy plugin in `softdepend`, because the server disables dependents first. A module cannot control this order. As of v7.11.0, code that depends on the result can still write stored rows with [`PlayerData#change`](./player-cache#player-data-unload) during an unload. Earlier versions refuse it. There, use `DataOperator#modify` on an operator you got before the unload.

A crash is not covered. If the server process dies between the charge and the end of the delivery, nothing is refunded or recorded. Keep your own record of valuable purchases if you need to resolve that case.

## External JavaPlugin consumers

Declare the UltiTools dependency and call `UltiToolsAPI.connect(this)` from `onEnable()`. Use the same static `EconomyUtils` methods; there is no economy accessor on `UltiToolsAPI`. If you disconnect explicitly in `onDisable()`, call `UltiToolsAPI.disconnect(this)`. See [External Plugin API](./external-plugin-api.md) for setup.

## Unavailable-service warnings

The first unavailable request per attributed module or external plugin name in a server session produces a WARNING. The closest matching call-stack frame is used. Within that frame, the most specific package wins: loaded modules contribute their scan packages and the main class's package, a module being registered contributes those roots on its registering thread, and an external plugin contributes its scan package while connected. If the best package has conflicting owners or no frame matches, the caller is unknown. Unknown callers are deduplicated by caller package when it can be determined. Keep your main class in a package dedicated to your module: a broad package root also matches its subpackages and may attribute unrelated calls to your module.

As of v7.14.1, with only VaultUnlocked registered the warning starts with `[UltiTools-API] Module '<name>' requested the unavailable economy service.` followed by the plugin name and advice from the startup table. Economy remains unavailable until a legacy provider registers. A request before registration uses the ordinary template below and counts as the caller’s one warning.

The warning is also fixed English. In the template below, `<name>` is used in both positions and is literally `an unknown caller` when attribution fails. `<cause>` is either `Vault is not installed on this server` or `Vault is installed, but no economy provider is registered with it`.

```text
[UltiTools-API] Module '<name>' requested the economy service, but <cause>. This is the server's environment, not a defect in UltiTools or in '<name>'. Install Vault and an economy plugin (e.g. EssentialsX) that registers a Vault economy provider to enable economy features.
```
