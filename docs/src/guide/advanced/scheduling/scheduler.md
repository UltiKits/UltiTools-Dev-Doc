# The Scheduler

With `Scheduler` you arrange work from a command, a listener or a service: run it later, repeat it, or run it on the right thread. Every module and every connected external plugin has its own one, and on unload the framework cancels the tasks in it.

To run something at a fixed interval all the time, a [scheduled method](../scheduled-tasks) is simpler.

[Inject](../ioc-container) it through the constructor. Do not create one yourself. For features marked 7.10+ on this page, a module declares `api-version: 71000` or higher.

## Choosing Where to Run {#contexts}

![Choosing a part of the scheduler. For files, the network or a database, use serial if the work has to be done in order and finished before the unload, and async otherwise. For changes in the game, use entity for work about one player or entity, region for blocks at one place, and global for everything else.](./choose-context.svg)

| Method | Where it runs | How time is counted |
|---|---|---|
| `global()` | Server thread | Ticks |
| `region(location)` | Server thread. Throws `IllegalArgumentException` if the location has no world | Ticks |
| `entity(entity)` | Server thread. No longer runs after the entity is gone | Ticks |
| `async()` | Background threads, in no fixed order | Real time |
| `serial("name")` <Badge type="info" text="7.10+" /> | One background thread per name, in the order of submission | Real time |

The framework does not support Folia.

## Submitting a Task {#submit}

Send a player a message in five seconds:

<<< @/../examples/src/main/java/com/ultikits/docs/timing/Arena.java#later

| Method | What it does |
|---|---|
| `run(task)` | Runs it once, as soon as possible. Never on the spot: on the server thread, at the next tick at the earliest |
| `runLater(wait, task)` | Runs it once after a while |
| `runRepeating(wait, interval, task)` | Repeats it. The task receives a `TaskHandle`, and calling its `cancel()` stops it |
| `supply(task)` | Runs it once and returns a `CompletableFuture` with its result |

- Give times as a `Duration`, or with `Ticks.of(10)`. Times counted in ticks are rounded up, so 51 milliseconds are two ticks. A negative wait throws an exception.
- A repeating task runs at a fixed rate. It does not wait one interval after each run ends. After a run that takes too long, the next one comes sooner.
- A background task that is due may still have to wait for a free thread.

### Back to the Server Thread {#return}

Read the data in the background first, then go back to the thread of the player:

<<< @/../examples/src/main/java/com/ultikits/docs/timing/Arena.java#load

You can pass `scheduler.entity(player)` to a `CompletableFuture` as its `Executor`.

### When a Task Throws an Exception {#failures}

- If a task given to `run` or `runLater` throws, the log has a warning.
- If a repeating task throws, the log has it too, and the next run comes as usual.
- An exception from `supply` is only in the returned future and not in the log. If you do not check it, nobody learns of the error.

## Players Who Leave or Die {#entity}

- After an entity is removed or a player leaves, its tasks end without running and without a log entry. If you have to make up for that, use [`runOrElse`](#run-or-else).
- While a player is on the death screen, a one-time task that is due ends without running. A repeating task skips these runs and goes on after the respawn.
- During the death animation, tasks still run. Check `player.isDead()` in the task if you do not want that.

### Waiting for the Respawn <Badge type="info" text="7.10+" /> {#when-unavailable}

With `WhenUnavailable.DEFER`, a one-time task waits and runs after the player respawns. It still ends when the player leaves.

### One Waiting Task per Player <Badge type="info" text="7.10+" /> {#pending-tasks}

`PendingTasks` remembers who already has a waiting task. Create one for each purpose, for example with `greetings = new PendingTasks(scheduler)` in the constructor:

<<< @/../examples/src/main/java/com/ultikits/docs/timing/Arena.java#greet

If the player already has a waiting task, no second one is added. `isPending(player)` tells you whether there is one. Another can be added once the task has started, was cancelled, or the player left.

## Making Up for a Task That Did Not Run <Badge type="info" text="7.10+" /> {#run-or-else}

A player has paid but leaves before the delivery. With `runOrElse`, exactly one of two pieces of code runs:

<<< @/../examples/src/main/java/com/ultikits/docs/timing/Arena.java#deliver

| `reason` | When |
|---|---|
| `ENTITY_UNAVAILABLE` | The entity is gone, or the player is on the death screen |
| `OWNER_UNLOADED` | The module has unloaded or the plugin has disconnected |
| `CANCELLED` | It was cancelled before it started |
| `SUBMISSION_FAILED` | The server did not accept the task. The log has the reason |

- If the first piece throws after it started, it counts as run, and the second one does not run. The same holds for a full inventory, so the example drops what does not fit at the player's feet.
- The second piece can run on any thread, and even before `runOrElse` returns. Do not wait in it, and do not touch worlds.
- During an unload the scheduler accepts no new tasks, so do all of the work directly in the second piece. To refund player data stored in the database, call [`PlayerData#change`](../player-data#player-data-unload) <Badge type="info" text="7.11+" /> and do not wait for its result.
- If the server crashes, neither runs.
- New reasons may be added later, so give a `switch` a `default`.

## Writing in Order <Badge type="info" text="7.10+" /> {#serial}

Tasks on `async()` have no fixed order, and those that have not started are cancelled on unload. For work such as saving files, use `serial`:

<<< @/../examples/src/main/java/com/ultikits/docs/timing/Arena.java#serial

- The same name is the same queue, which runs one task at a time. Use a few fixed names.
- A task that throws does not affect the ones after it.
- A queue has no length limit.
- Do not wait in a task for another task of the same queue. That one can never start.

## Helpers <Badge type="info" text="7.10+" /> {#helpers}

They end by themselves when the module unloads or the plugin disconnects. A reload does not affect them.

### Working in Batches {#batch}

Handling thousands of objects at once freezes the server. `BatchRun` handles only a few per tick, here 50:

<<< @/../examples/src/main/java/com/ultikits/docs/timing/Arena.java#batch

- Pass IDs, not entities. Things may have changed by the time it gets to an item, so look it up and check it again.
- An item that fails does not affect the others. Only the first failure is logged, and `failed()` is the total.

### Countdowns {#countdown}

`Countdown` runs something at an interval and announces it at the remaining times you choose:

<<< @/../examples/src/main/java/com/ultikits/docs/timing/Arena.java#countdown

- All times have to be whole seconds. A reminder that is not shorter than the interval is skipped.
- `remaining()` is the time left, `restart()` starts a full interval again, and `cancel()` ends it.
- When the server owner changes the interval, cancel the old countdown and start a new one.

### Trying Again After a Failure {#retry}

`RetryingTask` runs in the background and tries again after a failure. The wait doubles each time, up to a limit:

```java
RetryingTask.untilSuccess(scheduler, "Shop sync",
        Duration.ofSeconds(5), Duration.ofMinutes(5), this::syncShop);
```

`untilSuccess` ends after one success. `repeating` goes on at its interval after each success. In a row of failures, only the first one is logged in full, and each later one takes one line.

::: warning Repeat only work that can be done twice
The failed attempt may have done part of the work, and the next one starts from the beginning. For work that may happen only once, such as a payment, check first whether it was already done.
:::

## Cancelling a Task {#cancel}

`run`, `runLater` and `runRepeating` return a `TaskHandle`:

- `cancel()` prevents every run that has not started and does not interrupt one in progress. For a one-time task that has started, it returns `false`.
- `completion()` completes when the task will never run again. If the task failed, was cancelled, or its entity is gone, it completes with an exception.
- `state()` is the current state.

If you cancel the future returned by `supply`, a task that has not started does not run. One that has started finishes, and its result is dropped.

## On Unload {#unload}

![Order of an unload. First, the tasks in the serial queues are finished, for at most ten seconds together with asynchronous commands. Then all other tasks are cancelled, onUnregister is called, and then @PreDestroy. Tasks submitted after the queues are closed are refused.](./unload-order.svg)

- When the ten seconds are over, tasks that have not started are lost. The log names the queue and how many were dropped. When the server stops, all modules share these ten seconds.
- Repeating tasks and tasks whose wait is not over are cancelled at once, also on `serial`.
- While waiting, the server thread does nothing else. A task in a queue must not wait for work on `global()`, `region` or `entity`, or it waits until the time is over.
- Submitting a task after the unload throws a `RejectedExecutionException`. `runOrElse` does not throw and runs its second piece.
- The framework does not cancel tasks given directly to Bukkit.
- If a module fails to load, the tasks it already submitted are cancelled too.

::: danger Do not hand the last save to the scheduler
When `onUnregister()`, `@PreDestroy` and the `onDisable()` of an external plugin run, the scheduler is already closed. Save directly in these methods.
:::

## While Nobody Is Online {#paused}

Paper can pause the server while it is empty. During that time, tasks on `global()`, `region` and `entity` wait until somebody joins. So do scheduled methods on the server thread and those with a time from the configuration. `async()` and `serial` are not affected. Commands from the panel or the console still run, but work they submit to `global()` waits.
