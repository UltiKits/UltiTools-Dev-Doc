# Scheduled Tasks

This guide describes scheduling as of v7.0.0. For 6.x examples, see the [archived v6.5.0 guide](/v6.5.0/guide/advanced/scheduled-tasks.html).

Use `@Scheduled` for tasks attached to managed beans. Use an injected `com.ultikits.ultitools.scheduling.Scheduler` to submit work directly.

This page is for code in modules and plugins. For tasks that a server owner sets up in the panel, such as a daily restart, see [Server Scheduled Tasks](./server-schedule).

## Basic Usage

Add `@Scheduled` to any `void`, no-argument method inside a managed bean (such as a `@Service`). As of v7.10.0, the method can also take one [stop signal](#stop-signal):

<<< @/../examples/src/main/java/com/ultikits/docs/scheduled/AutoSaveService.java

::: tip Tick Conversion
At 20 ticks per second, 20 server ticks take one second; a slow server takes longer. A literal async annotation instead uses a fixed conversion of 50 ms per configured tick.
:::

## Annotation Attributes

| Attribute | Type | Default | Description |
|-----------|------|---------|-------------|
| `delay` | `long` | `0` | Initial delay in ticks before first execution; a negative literal delay refuses module load as of v7.0.0 |
| `period` | `long` | `-1` | Repeat interval in ticks; a non-positive period means run once |
| `async` | `boolean` | `false` | Run the method body on an async worker rather than the main thread |
| `overlap` | `Overlap` | `Overlap.ALLOW` | As of v7.10.0, `Overlap.SKIP` drops a due run while the previous one is unfinished; see [Overlapping Runs](#overlapping-runs) |

`period` and `delay` can instead be read from a config key through `config`, `periodKey` and `delayKey`; see [Config-Bound Timing](#config-bound-timing).

## Inherited Methods

The framework searches the bean class and its superclasses. A method inherited from a superclass is scheduled for each managed bean that inherits it. An override uses only the most derived declaration: if that declaration has no `@Scheduled`, the method is not scheduled. This applies to config-bound methods too.

As of v7.3.0, for a given bean the framework checks config bindings in the same order in which it registers eligible methods: by method name, then by parameter type names.

## One-Time Delayed Task

Set only `delay` (leave `period` at default `-1`) to run a task once after a delay:

<<< @/../examples/src/main/java/com/ultikits/docs/scheduled/WelcomeService.java

## Repeating Task

Set `period` to a positive value to create a repeating task:

<<< @/../examples/src/main/java/com/ultikits/docs/scheduled/ScoreboardService.java

## Async Tasks

Set `async = true` for work that does not access thread-unsafe Bukkit state, such as I/O or computation. With literal timing, both delay and period use wall-clock time (50 ms per configured tick); the following method is scheduled without an initial delay and repeats every 30 minutes, independent of server tick rate. This is different from [config-bound async execution](#config-bound-async-execution), which uses a server-tick trigger.

<<< @/../examples/src/main/java/com/ultikits/docs/scheduled/InterestService.java

A purchase can change a balance between the bulk read and the interest write. The task uses the bulk read to find account IDs, then reads each current balance and uses a [conditional update](/guide/essentials/data-storage#conditional-update) to write only if that balance still matches. It skips deleted accounts, tries up to three times per account, and logs a warning if all three writes conflict. If you add other mutable fields to the entity, include their previous values in the conditions because the update writes the whole entity.

If you used an earlier version of this example that stored `balance`, [fill `balance_cents` in `account_data`](/guide/essentials/data-storage#mysql-balance) before you switch. Otherwise the task skips old accounts on MySQL and SQLite and saves their balance as `0` on JSON.

If the result requires Bukkit access, submit that part to the matching [scheduler context](#scheduler-api), for example `scheduler.entity(player).run(...)` for one player.

## Overlapping Runs {#overlapping-runs}

A slow asynchronous method can still be running when its next run is due. By default, a config-bound task starts the next run anyway, and a task with a literal period starts it as soon as the previous one ends.

As of v7.10.0, set `overlap = Overlap.SKIP` to drop the due run instead. It is not queued: the next attempt is one period later. A run that was handed to a worker but has not started counts as unfinished. The setting changes nothing for synchronous or one-time tasks, which cannot overlap.

## Stop Signal {#stop-signal}

The framework never interrupts a running method. As of v7.10.0, a scheduled method can take one `com.ultikits.ultitools.scheduling.StopSignal` parameter and check it between units of work:

```java
@Scheduled(config = BackupConfig.class, enabledKey = "backup.enabled",
        periodKey = "backup.minutes", unit = TimeUnit.MINUTES,
        async = true, overlap = Overlap.SKIP)
public void backUp(StopSignal stop) {
    for (Path file : pendingFiles()) {
        if (stop.isCancelled()) {
            return;
        }
        copy(file);
    }
}
```

`isCancelled()` returns `true` once the module unloads, the external plugin disconnects, the server stops, or a reload turns the task's [on/off setting](#on-off-setting) off. On unload it changes before `@PreDestroy` methods run. The framework does not wait for the method to return. In a unit test, call the method directly with `() -> false`.

## Config-Bound Timing {#config-bound-timing}

A module can let a server operator tune its task timing through the module's configuration.

Use `periodKey`, `delayKey`, or both to replace the corresponding literal with a `@ConfigEntry` path. Give the config entity class with `config`. The value is read in seconds and multiplied by 20 to get ticks. The default lives only in the config field:

Before compiling the `BoundScheduleConfig` example, [configure Lombok](../quick-start#lombok).

<<< @/../examples/src/main/java/com/ultikits/docs/scheduled/BoundScheduleConfig.java

<<< @/../examples/src/main/java/com/ultikits/docs/scheduled/BoundScheduleService.java

For 7.0, put these two classes in the same scanned package in your module, in separate `.java` files named after the classes. With automatic config registration enabled, let the framework discover the config class. With it disabled, return one instance of that class from `getAllConfigs()`. Do not create a separate config object for the task to read.

```java
package com.example.mymodule.scheduling;

import com.ultikits.ultitools.abstracts.AbstractConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntry;

@ConfigEntity("config/economy.yml")
public class BoundScheduleConfig extends AbstractConfigEntity {
    @ConfigEntry(path = "interest.interval", comment = "Seconds between interest payouts")
    private int interestInterval = 1800;

    public BoundScheduleConfig(String configFilePath) {
        super(configFilePath);
    }
}
```

```java
package com.example.mymodule.scheduling;

import com.ultikits.ultitools.annotations.Scheduled;
import com.ultikits.ultitools.annotations.Service;

@Service
public class BoundScheduleService {
    @Scheduled(config = BoundScheduleConfig.class, periodKey = "interest.interval", delayKey = "interest.interval")
    public void distributeInterest() {
        // Add the payout logic here.
    }
}
```

`delayKey` may name the same key as `periodKey`. The first run then waits one full interval, which is what a task such as a payout usually wants instead of running at load. A key is matched against `@ConfigEntry(path = ...)` as declared, or against the field name when `path` is empty.

As of v7.13.0, a key can also name a [`Duration`](../essentials/config-file#durations) setting of whole seconds, which the operator writes as `30s` or `1h30m`. This applies to modules and connected external plugins. The length has its own unit, so `unit` does not apply to it. The range below does, and `1500ms` is refused, not rounded.

| Attribute | Type | Default | Description |
|-----------|------|---------|-------------|
| `config` | `Class<? extends AbstractConfigEntity>` | `AbstractConfigEntity.class` (unbound) | The config entity whose keys `periodKey` and `delayKey` name |
| `periodKey` | `String` | `""` (unbound) | Key whose value, in seconds, is the repeat interval. Replaces `period` |
| `delayKey` | `String` | `""` (unbound) | Key whose value, in seconds, is the initial delay. Replaces `delay` |
| `unit` | `TimeUnit` | `SECONDS` | As of v7.10.0, the unit of both keys: `SECONDS`, `MINUTES`, `HOURS` or `DAYS`. Not used for a `Duration`. Literal `period` and `delay` stay in ticks |
| `enabledKey` | `String` | `""` (always on) | As of v7.10.0, key of a boolean that turns the task on and off; see [On/off setting](#on-off-setting) |

### Load-time checks

The framework checks bindings at module load and, as of v7.2.0, at [external plugin connection](./external-plugin-api#config-bound-timing). It refuses the load or connection when, for example:

- `config` is missing or no key is set, or a key is paired with a non-default literal for the same setting;
- the config class is not registered exactly once for the module or external plugin. A directory `@ConfigEntity` cannot be bound;
- the key matches no `@ConfigEntry` path;
- the bound field is not an `int`, `long`, `Integer` or `Long` or, as of v7.13.0, a `Duration`;
- `unit` is set to anything but `SECONDS` although every bound timing is a `Duration`. Remove `unit`;
- the value is `null`, below 1 second, a `Duration` that is not whole seconds, or above 107,374,182 seconds (`Integer.MAX_VALUE / 20`). `0` does not mean off;
- the literal delay in a partially bound task is negative, or the literal delay or period exceeds 2,147,483,640 ticks (107,374,182 × 20).

### Applying changes on reload

A valid change takes effect on `/ul reload`. The next trigger is calculated from the last trigger plus the new period, or from the original arm tick plus the new delay before the first trigger. If it is already due, the trigger runs on the next tick. Reload leaves unchanged timings alone and does not restart a one-shot task that has already fired.

For a refused value, the running timing is kept, the framework logs a WARNING, and the reload report records a partial result with the key, refused value and timing kept. The framework localizes its own binding reasons. If an update fails partway through the binding step, the report says which outcome applies: changes already applied remain in effect, and the remaining updates did not complete. A panel edit takes effect at the next reload; an out-of-range bound value is refused before it can be written.

### On/off setting {#on-off-setting}

As of v7.10.0, `enabledKey` names a `@ConfigEntry` whose field is a primitive `boolean`. It can be used with or without the timing keys. The framework reads it at load or connection and at each reload.

- Turning the task off cancels its trigger and queued bodies. A running body finishes, and its [stop signal](#stop-signal) is set.
- Turning it on counts the delay from the reload, but the task never runs sooner than one period after its last run. A one-time task runs at most once per load.
- The task counts server ticks like any other config-bound task, even when its period is a literal.

To switch a command or a listener with the same key, use [`@EnabledBy`](./conditional-registration#enabled-by).

### Binding restrictions

- Avoid adding `@Range` to a bound field. A custom range can make configuration reload fail before the task binding can handle the value and keep the running timing.

### Config-bound async execution

A bound method can set `async = true`. The `global()` trigger records its server tick and submits the method body to `async()` with a wall-clock delay of 50 ms. This is not a wait for the next server tick. The timing and reload phase are measured between trigger ticks, not worker starts or completions.

Reload leaves already dispatched bodies alone. Slow bodies from separate triggers may overlap unless the method sets [`overlap = Overlap.SKIP`](#overlapping-runs). Unload cancels pending triggers and queued bodies, but a body already running may finish.

### Required `api-version`

The 7.0 module descriptor must declare an integer `api-version` of at least `700` and no higher than the running framework’s API level, whether or not the module uses bindings.

A module that uses `enabledKey` or `unit` must declare at least `71000`, or the framework refuses it. Earlier releases ignore both elements, so the task would run while its setting says off. They also ignore `overlap`, without this check, and cannot load a class that uses `StopSignal`.

::: tip Binding a cooldown
`@CmdCD` accepts the same kind of binding for command cooldowns, see [Command cooldown](/guide/essentials/cmd-executor#binding-the-cooldown-to-a-config-key).
:::

## Scheduler API {#scheduler-api}

Each module instance owns one `Scheduler`. As of v7.2.0, each external plugin connection also owns a `Scheduler`. Inject it into a managed bean:

```java
@Service
public class RewardService {
    @Autowired
    private Scheduler scheduler;

    public void rewardLater(Player player) {
        scheduler.entity(player).runLater(Duration.ofSeconds(5), () -> player.sendMessage("Thanks for playing!"));
    }
}
```

A `Scheduler` hands out a `TaskContext` per thread affinity. Pick the one that matches the data the task touches:

| Method | Runs on | Use for |
|--------|---------|---------|
| `global()` | Server main thread, tick based | World time, weather, server state |
| `region(Location)` / `region(World, chunkX, chunkZ)` | Server main thread, tick based | Blocks and chunks; `region(Location)` throws `IllegalArgumentException` if the location has no world |
| `entity(Entity)` | Server main thread, tick based | Work that follows one entity or player |
| `async()` | Async pool, wall-clock based | I/O, networking, computation; never Bukkit API work |
| `serial(String)`, as of v7.10.0 | One background thread per queue, wall-clock based | Writes that must keep their order and finish before an unload; see [Ordered background work](#ordered-background-work) |

On Paper all three tick contexts run on the main thread; the contract does not declare Folia support.

### Submitting tasks

A `TaskContext` offers these methods, which also make it a `java.util.concurrent.Executor`:

| Method | Behaviour |
|--------|-----------|
| `run(Runnable)` | Runs once, never inline; on a tick context, on the next tick |
| `runLater(Duration, Runnable)` | Runs once after a delay; a zero delay behaves as `run`; a negative delay throws `IllegalArgumentException` |
| `runRepeating(Duration, Duration, Consumer<? super TaskHandle>)` | Runs after the initial delay, then at the period, until cancelled, retired or unloaded. The consumer receives its own handle and may cancel itself |
| `supply(Supplier<? extends T>)` | Runs once and completes the returned `CompletableFuture` with the result or the exception |
| `isCurrentThread()` | Whether the calling thread owns this context. The async context always answers `false`; a serial context answers `true` inside its own tasks |

Tick contexts round durations up to whole ticks with `Ticks.ceil(Duration)`; for example, 51 ms rounds up to two ticks. One tick is nominally 50 ms, so a tick-based delay can take longer when the server lags. A period must be at least one tick on a tick context and positive on the async context. `Ticks.of(long)` converts a tick count to a `Duration` at 50 ms per tick.

As of v7.3.0, both modules and external plugins connected through `UltiToolsAPI.connect(this)` can use these `TaskContext` overloads:

| Method | Equivalent call |
|--------|-----------------|
| `runLater(long ticks, Runnable task)` | `runLater(Ticks.of(ticks), task)` |
| `runRepeating(Duration period, Consumer<? super TaskHandle> task)` | `runRepeating(Duration.ZERO, period, task)` |
| `runRepeating(long delayTicks, long periodTicks, Consumer<? super TaskHandle> task)` | `runRepeating(Ticks.of(delayTicks), Ticks.of(periodTicks), task)` |

Tick counts must be non-negative, and a period passed as ticks must be at least one tick. A zero initial delay on a tick context starts on the next tick. On `async()`, tick counts use exactly 50 ms per tick of wall-clock time, regardless of server tick rate; this sets the delay, not a deadline for the task to start.

Also as of v7.3.0, `Ticks.seconds(long)` and `Ticks.minutes(long)` return a `Duration` for a non-negative count of seconds or minutes. For example, `Ticks.seconds(5)` returns five seconds, not five ticks.

For these `TaskContext` overloads and `Ticks` helpers, module authors must declare an `api-version` of at least `730` in the module descriptor; external plugins need UltiTools 7.3.0 or later installed on the server and still declare the Paper API version in their own descriptor.

A failure thrown by one execution of a repeating task is logged with the owner's name and does not stop repetition. A one-shot task that throws ends `FAILED`. Failure to submit a subsequent delivery can also end a repeating task; this is distinct from a failure in the current body.

As of v7.0.0, a one-shot task submitted through `run`, `runLater` or `execute` that throws also logs exactly one WARNING, `[UltiTools-API] Error executing scheduled task of <owner>`, with the original exception and its stack trace. Its `completion()` still fails with that exception. A failing `supply` is reported only through its future and logs nothing, unless the future was cancelled after the task started; that otherwise unobservable failure is logged once.

As documented in v7.3.0, those body-failure rules also apply to an `Error` thrown by the task: it does not escape the delivery callback. An `Error` submitting the initial delivery instead propagates to the submitting caller.

### Ordered background work {#ordered-background-work}

Tasks on `async()` can finish in any order, and an unload cancels those that have not started. As of v7.10.0, `scheduler.serial(name)` returns a context for work that must not behave that way, such as saving files:

```java
@Service
public class BackupService {
    @Autowired
    private Scheduler scheduler;

    public void save(Player player, Backup backup) {
        scheduler.serial("backup-writes")
                .supply(() -> write(backup))
                .thenAcceptAsync(file -> player.sendMessage("Saved " + file), scheduler.global());
    }
}
```

- The same name always means the same queue. Other names, and other modules or plugins, have separate queues that run side by side. Use a fixed set of names.
- A queue runs one task at a time off the main thread, in the order you submitted them. A task that throws does not stop the next one.
- A delayed task joins the end of the queue when its delay ends, and so does each run of a repeating task.
- The queue has no size limit. Do not wait inside a task for another task of the same queue, because it cannot start.

When the module unloads, the external plugin disconnects or the server stops, the queues refuse new work with `RejectedExecutionException`, except [`runOrElse`](#run-or-else), which calls `otherwise`. The framework then waits for the tasks already in them before it calls `onUnregister()` and `@PreDestroy`. A write submitted while a screen closes during the unload is still accepted.

::: warning Submit final writes early
`onUnregister()`, `@PreDestroy` and an external plugin's `onDisable()` run after the queues have closed. Write directly in those callbacks.
:::

The wait uses the same ten seconds as [asynchronous commands](../essentials/cmd-executor) of that unload. At server stop all modules share one such allowance, while an external plugin that is disabled before UltiTools has its own. When it is used up, tasks that have not started are cancelled and lost. A running task is no longer waited for. The framework logs one WARNING per queue with its name and the number of dropped tasks. Repeating tasks, and delayed tasks whose delay has not ended, are cancelled without waiting.

The main thread runs nothing else while it waits. A queued task must therefore not wait for `global()`, `region(...)` or `entity(...)` work, and a continuation sent to one of them during the unload does not run.

Module authors must declare an `api-version` of at least `71000` to use `serial`. External plugins need UltiTools 7.10.0 or later on the server.

### Handles and cancellation

`run`, `runLater` and `runRepeating` return a `TaskHandle` with `state()`, `isRepeating()`, `cancel()` and `completion()`. States are `SCHEDULED`, `RUNNING`, `COMPLETED`, `FAILED`, `CANCELLED` and `RETIRED`.

- `cancel()` stops every run that has not started and never interrupts a run in progress. It returns `true` only for the call that moved the task to `CANCELLED`.
- A one-shot task that is already `RUNNING` cannot be cancelled: `cancel()` returns `false` and the task ends `COMPLETED` or `FAILED`.
- `completion()` completes normally after a successful one-shot, and exceptionally with the thrown exception (`FAILED`), a `CancellationException` (`CANCELLED`, including module unload) or a `TaskRetiredException` (`RETIRED`).
- Cancelling the future returned by `supply` before it completes always succeeds. A task that has not started never runs; one that has started finishes and its result is discarded.

### Waiting out the death screen {#when-unavailable}

As of v7.10.0, `runLater(Duration, WhenUnavailable, Runnable)` decides what a one-shot entity task does if it falls due while the player is on the death screen:

```java
scheduler.entity(player).runLater(Ticks.of(10), WhenUnavailable.DEFER, () -> show(player));
```

| Policy | Behaviour |
|--------|-----------|
| `WhenUnavailable.RETIRE` | The same as `runLater` without a policy: the task ends `RETIRED` if Paper cannot deliver it |
| `WhenUnavailable.DEFER` | The task stays `SCHEDULED` while the entity is dead or temporarily removed, then runs once, after the respawn. It does not run during the death animation either |

A player who quits still ends the task `RETIRED`. Cancelling it or unloading its owner ends the wait. On `global()`, `region(...)`, `async()` and `serial(...)` the policy has no effect.

### One waiting task per player {#pending-tasks}

As of v7.10.0, `PendingTasks` replaces a hand-written map from player to pending task. Create one instance for each purpose:

```java
@Service
public class JoinGreeting {
    private final PendingTasks greetings;

    public JoinGreeting(Scheduler scheduler) {
        greetings = new PendingTasks(scheduler);
    }

    public void greetSoon(Player player) {
        greetings.runLaterIfAbsent(player, Ticks.of(10), WhenUnavailable.DEFER,
                () -> player.sendMessage("Welcome!"));
    }
}
```

While a task for that player is waiting, another `runLaterIfAbsent` submits nothing and returns the handle of the waiting task. `isPending(player)` tells whether one is waiting. A task stops counting as waiting when it starts, so its body can submit the next one. The entry also goes away when the task is cancelled, the player quits, the module unloads or the plugin disconnects.

### Run it or undo it {#run-or-else}

As of v7.10.0, `runOrElse(task, otherwise)` calls exactly one of the two callbacks, once. Use it when work that will not run needs a reaction, such as a refund:

```java
scheduler.entity(player).runOrElse(
        () -> deliver(player, item),
        reason -> refund(player.getUniqueId()));
```

| Reason | When |
|--------|------|
| `CANCELLED` | `cancel()` was called before the task started |
| `OWNER_UNLOADED` | The module was unloaded or the external plugin disconnected, before the call or while the task was waiting |
| `ENTITY_UNAVAILABLE` | The entity was removed, or was temporarily unavailable, as on the death screen |
| `SUBMISSION_FAILED` | The server refused the task. The framework also logs a WARNING with the exception |

Unlike `run`, `runOrElse` does not throw `RejectedExecutionException` after an unload. A task that starts and then throws has run, so `otherwise` is not called. On a [serial queue](#ordered-background-work), a task that the queue has accepted still runs while the unload waits for the queue. `otherwise` is called only if that wait ends first.

`otherwise` runs on the thread that found out, possibly before `runOrElse` returns. Do not block in it, and do not assume it is the entity's thread. For `OWNER_UNLOADED`, do the work directly, because the scheduler refuses new tasks. To give back something taken from a stored row, call [`PlayerData#change`](./player-cache#player-data-unload) there and do not wait for its result. This works as of v7.11.0, unless the unload is already over or has used up its time. Earlier versions refuse it. There, call `DataOperator#modify` on an operator you got before the unload. Call it in `otherwise` itself, not on another thread, even though it waits for storage. If the server crashes, neither callback runs. Later versions may add reasons, so give a `switch` a default branch.

The methods in these three sections work for modules and for external plugins connected through `UltiToolsAPI.connect(this)`. Module authors must declare an `api-version` of at least `71000`; external plugins need UltiTools 7.10.0 or later on the server.

### Behaviour to plan for

::: warning Fixed-rate repeating tasks
As documented in v7.3.0, every `TaskContext.runRepeating` overload uses a fixed rate, not a fixed delay: it schedules the next delivery before invoking the current body. There is no guaranteed full period after the body finishes, and late async runs can leave less than a full period between starts.
:::

The current implementation serializes the runs of a task, but the contract does not specify whether they overlap.

::: warning Entity tasks end when the entity is removed
A task bound to an entity is retired (`RETIRED`) when a non-player entity dies, despawns or is discarded, or when a player disconnects. As of v7.3.0, repeating tasks keep the same handle across player death and respawn or an entity's dimension change. They skip unavailable runs and try again at the next period without replaying missed runs.
:::

On Paper 26.3 a repeating task can still run during a player's death animation because Paper has not yet retired the entity. If the task must skip dead players, check `player.isDead()` in the task body.

A one-shot delivery that Paper skips because the entity is unavailable ends `RETIRED`, unless the task was submitted with [`WhenUnavailable.DEFER`](#when-unavailable). For a permanently removed entity, `run`, `runLater` and `runRepeating` return an already `RETIRED` handle, `supply` returns a future failed with `TaskRetiredException`, and `execute` throws `RejectedExecutionException`.

An async delay is not a deadline: the actual start depends on the server’s async pool. Do not call thread-unsafe Bukkit API from it.

### Batches, countdowns and retries {#scheduling-helpers}

As of v7.10.0, three helpers cover work that otherwise needs hand-written state. Modules and connected external plugins pass them their injected `Scheduler` or one of its contexts. All three end when the module unloads or the plugin disconnects, and none of them is changed by a configuration reload.

**`BatchRun`** works through a long list, a few items per tick, so that the server does not freeze:

```java
BatchRun<UUID> removal = BatchRun.start(scheduler.global(), entityIds, 50, id -> {
    Entity entity = Bukkit.getEntity(id);
    if (entity != null && mayRemove(entity)) {
        entity.remove();
    }
});
removal.completion().thenRun(() -> announce(removal.processed()));
```

- The list is copied at the start, and conditions can change while an item waits. Pass ids, look the object up in the action and repeat every check there. For example, a player may have named the entity since the list was built.
- `isRunning()` answers "is a run already going?". `total()`, `processed()` and `failed()` report progress. `cancel()` stops before the next item.
- A failing item does not stop the others. Only the first failure is logged, with its stack trace; the rest are counted in `failed()`.

**`Countdown`** repeats a task and reports the remaining times you choose before each run:

```java
Countdown cleanup = Countdown.start(scheduler.global(), Duration.ofMinutes(10),
        List.of(Duration.ofSeconds(60), Duration.ofSeconds(30), Duration.ofSeconds(10)),
        left -> warn(left.toSeconds()), this::cleanUp);

cleanup.remaining(); // time left until the next run
cleanup.restart();   // begin the full interval again, for example after a manual run
```

- All times are whole seconds. A reminder that is not shorter than the interval is skipped, so a default list of reminders also works with a short interval.
- To apply an interval changed in the configuration, `cancel()` the countdown and start another.

**`RetryingTask`** runs background work on `scheduler.async()` and tries again after a failure, with growing delays:

```java
RetryingTask.untilSuccess(scheduler, "Stake recovery",
        Duration.ofSeconds(5), Duration.ofMinutes(5), this::recoverStakes);
RetryingTask.repeating(scheduler, "Balance sync",
        Duration.ofMinutes(1), Duration.ofMinutes(30), this::syncBalances);
```

- `untilSuccess` ends after the first success. `repeating` goes on and waits the given period after each successful run. In both, each further failure in a row doubles the delay up to the maximum.
- The first failure in a row is logged with its stack trace, each following one as a single line, and the recovery as one line. Every line names the task and its owner.

::: warning Retry only repeatable work
A failed attempt may already have done part of its work, and the next one starts from the beginning. Do not retry a payment or another step that must happen once, unless the task first checks what was already done.
:::

Module authors must declare an `api-version` of at least `71000` to use these helpers. External plugins need UltiTools 7.10.0 or later on the server.

### Unload and shutdown

Unloading a module retires its scheduler before `onUnregister()` or `@PreDestroy`: queued work and repeating tasks are cancelled, and a running one-shot may finish. As of v7.10.0, work already accepted by a [serial queue](#ordered-background-work) is finished first, within a time limit. Submission to a retired owner throws `RejectedExecutionException`, except [`runOrElse`](#run-or-else), which calls `otherwise`. Perform cleanup directly in `onUnregister()` and `@PreDestroy`. A failed module load also retires the instance’s scheduler, including work submitted in bean construction, `@PostConstruct` or `registerSelf()`. Neither path cancels another module instance’s work or direct Bukkit tasks.

As of v7.2.0, an external plugin's `@Scheduled` methods and work submitted through its injected `Scheduler` share the connection's scheduler. Disconnect cancels queued and repeating tasks from both sources before `@PreDestroy`; a task body already running can finish. As of v7.10.0, disconnect also finishes accepted [serial queue](#ordered-background-work) work first, as for a module. After disconnect, submissions through the old scheduler throw `RejectedExecutionException`, except [`runOrElse`](#run-or-else). Reconnecting gives you a new scheduler. See [External Plugin API](./external-plugin-api) for the disconnect order.

### Framework-scheduled work {#framework-scheduled-work}

As of v7.0.0, the framework schedules its own background and main-thread work on a framework-owned `Scheduler` whose owner name is `UltiTools`, with the same contexts and rules as a module's scheduler ([#963](https://github.com/UltiKits/UltiTools-Reborn/pull/963)). Module code does not change; the differences you can observe are these:

| Framework work | Context |
|----------------|---------|
| `TeleportService#delayTeleport` countdown | `entity(player)` |
| Move check that cancels a delayed teleport | `global()` |
| Update check, periodic JSON flush (`datasource.flushRate`), credential revoke on panel logout | `async()` |
| PlaceholderAPI expansion download on join, the start-up economy report, telemetry and metrics hand-offs | `global()` |
| `PanelMessageEvent` publish, panel requests that need the server thread, panel power actions | Server thread through Bukkit's scheduler as of v7.12.1; `global()` in earlier versions |

As of v7.12.1, the work in the last row also runs [while Paper has paused an empty server](./panel-integration#paused-server). Tasks in `global()` wait until the server runs again.

As of v7.7.2, joins share one pending download per missing PlaceholderAPI expansion. Existing expansion JARs are left alone.

As of v7.13.1, UltiTools registers each of these expansions as soon as its file has been downloaded, and no longer reloads PlaceholderAPI. It reads PlaceholderAPI's `config.yml` again and runs `placeholderapi register <file name>` for the new file. In earlier versions, each group of downloads ended with one `papi reload`. The reload also removed expansions that other plugins had registered in code without overriding `persist()`, and it missed files that arrived after about a minute.

- Module authors and external plugin developers: still override `persist()` to return `true` in an expansion that you register in code. An operator's own `/papi reload` removes other expansions as before. As of v7.14.0, placeholders declared with [`@Placeholder`](./placeholders) need no expansion class and stay registered.
- PlaceholderAPI's `ExpansionsLoadedEvent` is no longer fired after these downloads. To wait for an expansion, listen to `ExpansionRegisterEvent`, which PlaceholderAPI fires for each one.
- Server owners: an expansion file that you put into the `expansions` folder yourself is not loaded by these downloads. Run `/papi reload` or restart the server.

- **Delayed teleport.** The countdown runs on the player's entity context. Another `delayTeleport` replaces a pending countdown for that player. As of v7.8.0, the framework requests an asynchronous chunk load at the start and calls Paper's `teleportAsync` at expiry. Detected movement or a world change cancels a positive countdown. A zero delay skips movement checks. Disconnect, destination world unload or framework disable cancels a pending request. Once submitted to Paper, the move can finish later. Only after Paper confirms success does the framework report it and record the player's location immediately before the move.
- **Failures.** A framework one-shot task that throws logs the WARNING described in [Submitting tasks](#submitting-tasks), naming `UltiTools`. Log records emitted inside a framework scheduler task are attributed as a scheduled task named `Scheduler`; records from a `BukkitRunnable` keep their `BukkitRunnable` attribution.
- **Lifetime.** `/ul reload` neither cancels nor restarts framework work; repeating framework tasks keep running once each. A module unload does not touch it. Framework work is cancelled when UltiTools is disabled, after every module has been unloaded. A panel message that arrives while UltiTools is disabling is dropped with one `FINE` log line instead of being scheduled.
- **Threading for callbacks.** Handlers of `PanelMessageEvent` run on the main thread, as of v7.12.1 through Bukkit's scheduler instead of the framework's `global()` context. A panel responder still runs on a framework worker thread; see [Panel Integration](/guide/advanced/panel-integration).

::: warning Known limitations
A positive `datasource.flushRate` sets the JSON flush period in wall-clock seconds; a missing value or `0` uses `10` seconds, and a negative value disables periodic flushing and triggers one startup warning. Normal shutdown still attempts a final checkpoint.
:::

As of v7.0.0, async command bodies (`@RunAsync`, `@AsyncCommand`) and the command timeout watcher run on the framework scheduler; during module unload the framework waits for bodies still running; see [Command Executor](../essentials/cmd-executor). The framework’s startup messages also use its `global()` context.

### Teleport results and warm-ups {#teleport-results}

As of v7.10.0, `TeleportService` can tell you how a teleport ended. Charge a price or start a cooldown only for `MOVED`.

| Result | Meaning |
|--------|---------|
| `MOVED` | The server moved the player. |
| `REFUSED` | The player was not moved, for example because another plugin cancelled the teleport event, or the destination world is not loaded. |
| `CANCELLED` | The warm-up ended before the move: the player moved too far or changed worlds, you cancelled it, a newer countdown replaced it, your countdown text failed, or UltiTools was disabled. |
| `PLAYER_LEFT` | The player left the server first. |

`teleportNow(player, target)` teleports immediately and returns the result. `startWarmup(player, target, seconds)` runs the same countdown as `delayTeleport` and returns a `TeleportWarmup`. Its `result()` completes once, and `cancel()` ends the countdown, for example when the player takes damage. The longer overload also takes a movement tolerance in blocks and your own countdown title:

```java
public void warp(Player player, Location target) {
    TeleportWarmup warmup = teleports.startWarmup(player, target, 3, 0.5,
            left -> Title.title(Component.text("To the harbour"), Component.text(left + " s")));
    warmup.result().thenAccept(result -> {
        if (result == TeleportResult.MOVED) {
            startCooldown(player);
        }
    });
}
```

- **Tolerance.** The distance is measured from where the player stood when the warm-up started, height included. Turning the head does not count, and changing worlds always cancels. `0` cancels on any movement.
- **Titles.** Your function is called once for each full second left and replaces the framework's countdown title. Pass `null` to keep the framework's text. Success and failure titles stay. `cancel()` shows no title.
- **Threads.** Call `startWarmup` on the server thread. Actions on `result()` normally run there too. If the player leaves or UltiTools is disabled while the destination is loading, they can run on another thread.
- **World unloads.** If the destination world is unloaded while the server is already loading the destination, the server may drop the move, and `result()` may then never complete.
- **Unloading.** The framework does not know who started a warm-up. If your code can be unloaded while the server runs, cancel its pending warm-ups then.

Modules get `TeleportService` by [constructor injection](./ioc-container). A connected external plugin calls `UltiToolsAPI.getBeanRegistry(this).getBean(TeleportService.class)`. To use these methods, a module must declare at least `api-version: 71000`; for an external plugin, the server needs UltiTools 7.10.0 or later. `teleport` and `delayTeleport` behave as before.

## Automatic Lifecycle

For a module, UltiTools schedules eligible bean methods after `registerSelf()` succeeds. For an external plugin, it schedules them during `connect`. When the module unloads or the plugin disconnects, the owning scheduler cancels pending and repeating tasks; a running method can finish. If an annotated method throws, the framework logs a WARNING naming the method and, as of v7.3.0, its owner. A repeating annotation continues on subsequent triggers. This warning comes from the annotation handler, not from the direct `Scheduler` task-failure contract above.

## Requirements

- The annotated method must be `void` and take **no parameters** or, as of v7.10.0, only a `StopSignal`
- The method must be inside a bean managed by the container (e.g., `@Service`)
- Put auto-discovered beans in a scanned package. The module’s own package is the default; the main class below selects the example services’ package with `scanBasePackageClasses = BoundScheduleService.class`.

<<< @/../examples/src/main/java/com/ultikits/docs/scheduled/MyPlugin.java

## Complete Example

This bean schedules a heap check once a minute in wall-clock time, then submits the Bukkit operation to `global()` only when needed.

```java
@Service
public class ServerMonitorService {
    @Autowired
    private Scheduler scheduler;

    @Scheduled(delay = 1200, period = 1200, async = true)
    public void checkHeap() {
        Runtime runtime = Runtime.getRuntime();
        long used = runtime.totalMemory() - runtime.freeMemory();
        if (used > runtime.maxMemory() * 0.9) {
            scheduler.global().run(() -> Bukkit.getLogger().warning("Heap usage is above 90%"));
        }
    }
}
```
