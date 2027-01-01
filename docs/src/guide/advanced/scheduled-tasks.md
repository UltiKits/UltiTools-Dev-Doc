# Scheduled Methods

Put `@Scheduled` on a method and the framework runs it at set intervals, for example to send a reminder every ten minutes. It works in modules and external plugins.

| What you want | Where to look |
|---|---|
| Run at a fixed interval all the time, or once after the start | This page |
| Run something later from a command or an event, or on another thread | [The Scheduler](./scheduling/scheduler) |
| Teleport a player after a countdown | [Teleports](./scheduling/teleports) |
| Let the server owner restart or run commands at a time of day | [Server Scheduled Tasks](./server-schedule), without any code |

For features marked 7.10+ on this page, a module declares `api-version: 71000` or higher in `plugin.yml`.

## A First Scheduled Method {#basic-usage}

<<< @/../examples/src/main/java/com/ultikits/docs/timing/Announcements.java

Times are in ticks, and 20 ticks are one second. When the server lags, the real interval gets longer.

The method has to meet these conditions:

- It returns `void` and has no parameters. Since 7.10 it may have one parameter, a [stop signal](#stop-signal). Otherwise it does not run, and the log has a warning.
- It belongs to an object that the framework creates, such as a class with `@Service`, and that class is in the [scanned package](./auto-register).
- A subclass that overrides a scheduled method has to repeat `@Scheduled` on its own method. Without it, the method does not run, and nothing tells you so.

If the method throws an exception, the log has a warning and later runs go on as usual.

## Attributes {#attributes}

| Attribute | Default | Meaning |
|---|---|---|
| `delay` | `0` | Ticks to wait before the first run. Cannot be negative |
| `period` | `-1` | Ticks between two runs. Without it, the method runs once |
| `async` | `false` | Run on a background thread |
| `overlap` <Badge type="info" text="7.10+" /> | `ALLOW` | What to do if the previous run is not finished, see [below](#overlapping-runs) |
| `config`, `periodKey`, `delayKey`, `unit`, `enabledKey` | Empty | [Read the time and a switch from the configuration](#config-bound) |

## Running in the Background {#async}

Set `async = true` for work with files, the network or a database. Otherwise the server freezes meanwhile. Do not touch worlds, blocks or players on the background thread. To change something in the game with the result, [go back to the server thread](./scheduling/scheduler#return).

With plain numbers in `delay` and `period`, a background method follows real time, at 50 milliseconds per tick. If the time comes from the configuration, it follows the ticks of the server.

::: warning Do not read a balance and write it back
After the background method has read a balance, the player may spend some of it. Use a [conditional update](../essentials/data/operations#conditional-update), which writes only if the balance is still the same.
:::

### When the Previous Run Is Not Finished <Badge type="info" text="7.10+" /> {#overlapping-runs}

This happens only to repeating background methods. By default:

- With a plain number as the interval, the next run starts right after the previous one ends.
- With an interval from the configuration, both runs go on at the same time.

With `overlap = Overlap.SKIP`, a run that is due while the previous one is not finished is skipped. The next chance comes one interval later.

### Stop Signal <Badge type="info" text="7.10+" /> {#stop-signal}

When the module unloads or the server stops, the framework neither interrupts a running method nor waits for it. Give a long method a `StopSignal` parameter and check `isCancelled()` after each part of the work, as in the example below. It also becomes `true` when the server owner turns off the switch of the task and reloads.

In a test you can call the method directly: `backups.backUp(() -> false)`.

## Letting the Server Owner Set the Time {#config-bound}

First declare the time and the switch as [settings](../essentials/config-file):

<<< @/../examples/src/main/java/com/ultikits/docs/timing/BackupConfig.java#settings

Then name the configuration class and the paths of the settings in the annotation:

<<< @/../examples/src/main/java/com/ultikits/docs/timing/BackupService.java#backup

- `delayKey` and `periodKey` may use the same setting. The first run then comes one interval after the start.
- A setting can be a `Duration` <Badge type="info" text="7.13+" />, or an `int` or `long`. Numbers are in seconds. Use `unit = TimeUnit.MINUTES` <Badge type="info" text="7.10+" /> for minutes.
- The default value belongs in the configuration class only. Leave out `period` and `delay` in the annotation.

### The Switch <Badge type="info" text="7.10+" /> {#on-off-setting}

`enabledKey` names a `boolean` setting. It can be used alone.

- Once turned off, the method no longer runs. A run in progress finishes, and its stop signal becomes `true`.
- When it is turned on again, `delay` is counted from that moment, and at least one interval lies between it and the last run. A method that runs once does not run again.

To switch commands and listeners off with the same setting, see [`@EnabledBy`](./conditional-registration#enabled-by).

### After a Reload {#reload}

After `/ul reload`, a changed time applies at once, and the next run is counted from the last one. Methods whose times did not change are not affected.

If a new time is not allowed, the method keeps the old one, and the result of the reload says why.

::: warning Do not put @Range on these settings
`@Range` makes the reload of the whole file fail, so neither the method nor any other setting is updated. The framework already checks the range of the times.
:::

### The Module Did Not Load {#load-errors}

In these cases the module does not load, or the external plugin cannot connect. The log names the method and the reason.

| Cause | Correction |
|---|---|
| A key without `config`, or `config` without a key | Write both |
| A key and a plain number for the same thing, such as `periodKey` and `period` | Delete the number |
| The key matches no path of an `@ConfigEntry` | Correct the path |
| The configuration class is not registered, is registered more than once, or is one that reads [several files in a directory](../essentials/config-file#directory) | Register it exactly once |
| A time is not a `Duration`, `int`, `long`, `Integer` or `Long`, or the switch is not a `boolean` | Change the type |
| A time is empty, shorter than 1 second, a `Duration` that is not in whole seconds, or longer than 107,374,182 seconds (about 3.4 years) | Correct the setting. `0` does not mean off, use `enabledKey` for that |
| `unit` is not `SECONDS`, `MINUTES`, `HOURS` or `DAYS` | Use one of these four |
| `unit` without `periodKey` or `delayKey` | Delete `unit`. Plain numbers are always in ticks |
| `unit` while every time is a `Duration` | Delete `unit`. A `Duration` has its own unit |
| A plain `delay` is negative, or a plain number beside a key is above 2,147,483,640 ticks | Use a smaller number that is not negative |
| A module uses `enabledKey` or `unit` with an `api-version` below `71000` | Declare `71000` |

::: warning There is no such check for overlap
With a lower `api-version`, the module may run on a framework older than 7.10. That version ignores `overlap`, so runs overlap without any notice.
:::

## Start and End {#lifecycle}

The scheduled methods of a module start counting after `registerSelf()` succeeds, those of an external plugin when it connects. When the module unloads or the plugin disconnects, the framework cancels all later runs. For the exact order, see [On Unload](./scheduling/scheduler#unload).

## Where Old Links Went {#moved}

If you followed an old link, find the former heading here.

| Page | Former heading |
|---|---|
| This page | [Annotation Attributes](#attributes){#annotation-attributes .moved-anchor}, [Inherited Methods](#basic-usage){#inherited-methods .moved-anchor}, [One-Time Delayed Task](#attributes){#one-time-delayed-task .moved-anchor}, [Repeating Task](#attributes){#repeating-task .moved-anchor}, [Async Tasks](#async){#async-tasks .moved-anchor}, [Config-Bound Timing](#config-bound){#config-bound-timing .moved-anchor}, [Load-time checks](#load-errors){#load-time-checks .moved-anchor}, [Applying changes on reload](#reload){#applying-changes-on-reload .moved-anchor}, [Binding restrictions](#reload){#binding-restrictions .moved-anchor}, [Config-bound async execution](#overlapping-runs){#config-bound-async-execution .moved-anchor}, [Required api-version](#load-errors){#required-api-version .moved-anchor}, [Automatic Lifecycle](#lifecycle){#automatic-lifecycle .moved-anchor}, [Requirements](#basic-usage){#requirements .moved-anchor}, [Complete Example](#basic-usage){#complete-example .moved-anchor} |
| The Scheduler | [Scheduler API](./scheduling/scheduler){#scheduler-api .moved-anchor}, [Submitting tasks](./scheduling/scheduler#submit){#submitting-tasks .moved-anchor}, [Ordered background work](./scheduling/scheduler#serial){#ordered-background-work .moved-anchor}, [Handles and cancellation](./scheduling/scheduler#cancel){#handles-and-cancellation .moved-anchor}, [Waiting out the death screen](./scheduling/scheduler#when-unavailable){#when-unavailable .moved-anchor}, [One waiting task per player](./scheduling/scheduler#pending-tasks){#pending-tasks .moved-anchor}, [Run it or undo it](./scheduling/scheduler#run-or-else){#run-or-else .moved-anchor}, [Behaviour to plan for](./scheduling/scheduler#entity){#behaviour-to-plan-for .moved-anchor}, [Batches, countdowns and retries](./scheduling/scheduler#helpers){#scheduling-helpers .moved-anchor}, [Unload and shutdown](./scheduling/scheduler#unload){#unload-and-shutdown .moved-anchor}, [Framework-scheduled work](./scheduling/scheduler#paused){#framework-scheduled-work .moved-anchor} |
| Teleports | [Teleport results and warm-ups](./scheduling/teleports){#teleport-results .moved-anchor} |
