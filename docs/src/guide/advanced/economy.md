# Economy

This page explains how to take and give money, and how to refund it when the goods were not delivered. The framework uses the economy plugin that the server owner installed, through Vault. You only call static methods of `com.ultikits.ultitools.utils.EconomyUtils`. Modules and external plugins use it the same way.

Without Vault or an economy plugin, the framework starts as usual, and `EconomyUtils.isAvailable()` returns `false`.

## Purchases <Badge type="info" text="7.10+" /> {#purchase}

To sell something, use `purchase`, which refunds the money if nothing was delivered:

<<< @/../examples/src/main/java/com/ultikits/docs/market/KitShop.java#buy

It takes the money at once, runs the delivery code in the last argument at the next tick of the player, and then tells you the result. `scheduler` is the [injected](./ioc-container#provided) `Scheduler`.

A module declares `api-version: 71000`. An external plugin states that it needs UltiTools 7.10.0.

- Call it only on the server thread. Otherwise it takes nothing and throws an `IllegalStateException`. In an asynchronous command, pass it to `scheduler.global()`.
- The price must be above 0. Give free things directly.
- The goods count as delivered when the delivery code returns. If a background task it started fails later, there is no refund.

### Results {#purchase-results}

| Result | Money | Delivery |
|---|---|---|
| `DECLINED` | Not taken. Not enough money, the economy plugin refused, or there is none | Did not start |
| `DELIVERED` | Taken | Done |
| `REFUNDED` | Given back | Did not start, or failed with `REFUND` |
| `DELIVERY_FAILED` | Taken, not given back | Failed with `KEEP_CHARGE` |
| `CHARGE_UNKNOWN` | Unknown. The economy plugin failed while taking it | Did not start |
| `REFUND_UNCONFIRMED` | Should be given back, but the economy plugin did not confirm it | Did not start, or failed with `REFUND` |

::: danger The last two results need a person
The money may have been taken. Do not tell the player that nothing was taken, and do not refund it again yourself. The log has a warning with the player, the amount and the reason.
:::

New results may be added later, so `switch` needs a `default`.

### Refunding a Failed Delivery {#delivery-failures}

If the delivery does not start, the money is given back whichever argument you choose. This is tried once. Examples are a player who has left or is on the death screen, and a module that was unloaded.

If the delivery fails halfway, you decide:

| Argument | When to use it |
|---|---|
| `FailedDelivery.REFUND` | A failure means that the player got nothing, for example with a single item |
| `FailedDelivery.KEEP_CHARGE` | Part of it may have been given, and a refund would make it free |

### Stopping and Crashing {#shutdown-and-crashes}

When the server stops normally, purchases not delivered yet are refunded. Code that handles the result can still store data with [`PlayerData#change`](./player-data#player-data-unload) then <Badge type="info" text="7.11+" />. If the economy plugin was disabled before, the result is `REFUND_UNCONFIRMED`. An external plugin avoids this by listing the economy plugin in `softdepend`. A module cannot control it.

::: danger If the server crashes after taking the money, there is no refund
There is no record either. If you sell valuable things, store the purchases yourself.
:::

## Taking and Giving Money Separately {#methods}

```java
if (EconomyUtils.withdraw(player, 10)) {
    // The money is taken. If something fails later, refund it yourself.
}
```

The player can be an `OfflinePlayer` or a `UUID`. Call these methods on the server thread, because Vault does not promise that economy plugins work on others.

| Method | Returns |
|---|---|
| `isAvailable()` | Whether there is an economy now. It checks again every time |
| `getBalance(player)` | The balance. Also 0 if there is no economy |
| `has(player, amount)` | Whether the player has enough. `false` if there is no economy |
| `withdraw(player, amount)` | Whether the money was taken |
| `deposit(player, amount)` | Whether the money was given |
| `transfer(from, to, amount)` | Whether the transfer worked |
| `format(amount)` | The amount as text, in the format of the economy plugin. With two decimals if there is none |

If the amount is not an ordinary number above 0, `withdraw`, `deposit` and `transfer` return `false`.

Exceptions of the economy plugin reach you unchanged. An exception while taking money does not mean that nothing was taken.

::: danger After a failed transfer, the payer may have lost money
`transfer` takes the money first and then gives it. If giving fails, it refunds once, but it also returns `false` if that refund fails. If an exception is thrown in between, there is no refund.
:::

If your module needs an economy and there is none, the log has a warning with the module name. What the server owner can do is in [common problems](../server/common-problems#economy).

## Where Old Links Went {#moved}

If you followed an old link, find the former heading here.

| Page | Former heading |
|---|---|
| Common Problems | [Economy states](../server/common-problems#economy){#economy-states .moved-anchor}, [Unavailable-service warnings](../server/common-problems#economy){#unavailable-service-warnings .moved-anchor} |
| This page | [Calling the façade](#methods){#calling-the-facade .moved-anchor}, [Purchases with refund](#purchase){#purchases-with-refund .moved-anchor}, [Interrupted and failed deliveries](#delivery-failures){#interrupted-and-failed-deliveries .moved-anchor}, [Server stop and crash](#shutdown-and-crashes){#server-stop-and-crash .moved-anchor}, [External JavaPlugin consumers](#methods){#external-javaplugin-consumers .moved-anchor} |
