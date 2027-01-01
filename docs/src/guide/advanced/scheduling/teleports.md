# Teleports

`TeleportService` teleports a player after a countdown and tells you whether the player really moved. Charge money or start a cooldown only when the result is `MOVED`.

A module takes it as a constructor parameter. An external plugin calls `UltiToolsAPI.getBeanRegistry(this).getBean(TeleportService.class)`. The methods on this page exist since 7.10 <Badge type="info" text="7.10+" />, and a module declares `api-version: 71000` or higher.

## Teleporting at Once {#now}

<<< @/../examples/src/main/java/com/ultikits/docs/timing/Ferry.java#now

## Teleporting After a Countdown {#warmup}

Count down three seconds, and cancel if the player moves more than half a block:

<<< @/../examples/src/main/java/com/ultikits/docs/timing/Ferry.java#warmup

Call `startWarmup` on the server thread. You can leave out the last two arguments. Any movement then cancels, and the framework shows its own title.

- The distance is measured from where the player stood at the start, height included. Turning the head is not a movement, and changing worlds always cancels.
- Your function is called once for each second left, and its title is shown. If it throws, the countdown ends with `CANCELLED`.
- A new countdown for the same player cancels the previous one.
- The titles for success and failure always come from the framework.
- With `0` seconds there is no countdown and no check for movement. The player is teleported at the next tick.

To cancel when the player is hurt, keep the `TeleportWarmup` and call its `cancel()`.

## Results {#results}

| `TeleportResult` | Meaning |
|---|---|
| `MOVED` | The player has arrived |
| `REFUSED` | No teleport, for example because another plugin prevented it or the target world is not loaded |
| `CANCELLED` | The countdown ended: the player moved or changed worlds, you called `cancel()`, a new countdown replaced it, your title function failed, or UltiTools was disabled |
| `PLAYER_LEFT` | The player left first |

- Code after `result()` usually runs on the server thread. If the player leaves or UltiTools is disabled while the target is loading, it can run on another thread.
- If the target world is unloaded while the target is loading, `result()` may never complete. Do not let the server thread wait for it.

::: warning Cancel countdowns yourself on unload
The framework does not know who started a countdown. If your module or plugin can unload while the server is running, cancel the countdowns that are not finished.
:::

## Back to the Previous Place {#last-location}

`getLastTeleportLocation(uuid)` returns where the player was before the last teleport through this service, for example for a `/back` command. It is empty if there is no record.

`teleport` and `delayTeleport` teleport too, but do not tell you the result.
