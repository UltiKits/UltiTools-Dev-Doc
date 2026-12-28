# Player Cache

This page describes the player cache API as of v7.0.0. See the [7.0.0 release notes](../release-notes/7.0.0) for an overview.

`@PlayerCache` removes a player’s entries from managed collections on quit. It does not load data or guarantee persistence. To load a stored row for each online player, use [`PlayerDataService`](#player-data) (as of v7.10.0).

## Basic Usage

Declare a mutable `Map<UUID, ?>` field in a managed singleton and annotate it with `@PlayerCache`:

<<< @/../examples/src/main/java/com/ultikits/docs/cache/CooldownService.java

On `PlayerQuitEvent`, the framework calls `cooldowns.remove(playerUuid)`. It does not populate the map on join or load it from storage; the bean decides when to add or load entries.

For cooldowns, the framework provides a service, so you do not need a map of your own as of v7.10.0. See [Cooldowns Outside Commands](#cooldowns-outside-commands).

## Cooldowns Outside Commands {#cooldowns-outside-commands}

As of v7.10.0, modules and connected external plugins can inject `com.ultikits.ultitools.services.Cooldowns` to limit how often a player can click, chat or trigger a listener. For commands, keep using [`@CmdCD`](../essentials/cmd-executor#cooldown-and-execution-lock).

```java
@Service
public class MentionLimiter {
    @Autowired
    private Cooldowns cooldowns;

    public boolean allow(Player player) {
        if (cooldowns.tryStart(player, "mention", Duration.ofSeconds(30))) {
            return true;
        }
        long seconds = cooldowns.remaining(player, "mention").toSeconds() + 1;
        player.sendMessage(Component.text("Wait " + seconds + " seconds."));
        return false;
    }
}
```

| Method | Behavior |
|--------|----------|
| `tryStart(player, key, duration)` | Starts the cooldown and returns `true` if none is running for this player and key. Otherwise returns `false` and keeps the running end time. A zero duration starts nothing, and a negative one throws `IllegalArgumentException`. |
| `remaining(player, key)` | Returns the time left as a `Duration`, or `Duration.ZERO`. |

The framework starts no cooldown and sends no message on its own. To limit attempts, call `tryStart` before the action, as above. To count only successful actions, check `remaining` first and call `tryStart` after the action succeeds.

Each module or external plugin has its own cooldowns, so two of them can use the same key. Both methods can be called from any thread. If several threads call `tryStart` for the same player and key at once, one call succeeds.

Cooldowns are kept in memory and follow the same clean-up rules as `@CmdCD`. The framework removes them when the player quits, so reconnecting clears them. They are also lost when the module is unloaded, the external plugin disconnects or the server restarts, but a configuration reload keeps them. If a limit must survive a reconnect or a restart, [store](../essentials/data-storage) the end time yourself.

## One Stored Row per Player {#player-data}

For a switch that players turn on or off for themselves, use [player toggles](./player-toggles) (v7.14.0+).

As of v7.10.0, `PlayerDataService` keeps one stored row per online player in memory. It reads the row off the server thread when the player joins and drops it when the player quits. A quit listener that needs the row must use a priority below `MONITOR`. Modules and external plugins inject it in the same way. Open the data in the constructor, so that rows load from the first join on:

```java
@Service
public class TradeSettingsService {
    private final PlayerData<TradeSettings> settings;

    public TradeSettingsService(PlayerDataService players) {
        settings = players.of(TradeSettings.class); // a @Table entity with BaseDataEntity<String>
    }

    public String describe(UUID player) {
        PlayerRow<TradeSettings> known = settings.get(player); // memory only, safe on every tick
        if (!known.isLoaded()) {
            return "loading";
        }
        return known.row().map(row -> row.isEnabled() ? "on" : "off").orElse("on"); // no row: the default
    }

    public CompletableFuture<ModifyResult> setEnabled(UUID player, boolean enabled) {
        return settings.change(player, row -> { // the stored row, or a new one
            row.setEnabled(enabled);
            return true; // false stores nothing
        });
    }
}
```

:::warning The row ID must be the player's UUID
The ID is `player.getUniqueId().toString()`. In a table with other IDs, every player looks as if they had no row.
:::

`get` has three answers:

| `isLoaded()` | `row()` | Meaning |
|--------------|---------|---------|
| `false` | empty | The player is offline, the row is still loading, or storage could not be read. |
| `true` | empty | Storage was read and has no row for this player. |
| `true` | the row | The stored row. Do not edit it; use `change`. |

A failed read logs one warning and is repeated after 5 seconds, then less often, up to every 60 seconds. The answer stays "not loaded" until a read succeeds.

### Changing the Row {#player-data-change}

`change` runs on an async thread and uses [`modify`](/guide/essentials/data-storage#modify), so it starts from the stored row and never writes an old copy back. If the player has no row, your function receives a new entity. It also works for offline players.

- Only read and edit the row in the function. It can run more than once, and it is not on the server thread. Send messages or give items after the future completes with `WRITTEN`, on the player's scheduler: `thenAcceptAsync(..., scheduler.entity(player))`.
- If the player has quit by then, that scheduler takes no more tasks, and the stage that `thenAcceptAsync` returns fails with `RejectedExecutionException`. The scheduler can also accept the work and never start it: the player quits first or is on the death screen, the module unloads, or the external plugin disconnects. Then that stage never completes. If the change took something from the player, submit the work with [`runOrElse`](./scheduled-tasks#run-or-else) instead, which reports all these cases, and give it back there with a second `change`. As of v7.11.0, this also works for `OWNER_UNLOADED`. Earlier versions refuse `change` there. To support them too, see [Unload and Server Stop](#player-data-unload).
- Calls for one player run in the order you made them. Do not wait for a second call for the same player inside the function.
- A change that fails, or ends `CONTENDED`, is logged as a warning and is not repeated. The future reports it too. `CONTENDED` means that other writers kept changing the row. That can be another server, or a write through a `DataOperator`.
- As of v7.12.1, while other code or another program holds the write lock of the SQLite file, the change is repeated from its read on for about 30 seconds, so your function can run again. It fails only after that, with nothing stored. Earlier versions fail after about 3 seconds. Later changes of the same player wait meanwhile, so do not wait for a change on the server thread.
- On SQLite as of v7.12.1, do not wait for another change, or for the server thread, in `onUpdate` or `onCreate` of the entity. No other player data of the module or plugin is stored meanwhile, for up to 30 seconds. The function that you pass to `change` can still wait for a change of another player.
- SQLite does not queue those who wait for the write lock. If another writer takes the lock again almost at once each time, a change can still fail after 30 seconds. Leave a pause of a few milliseconds between long transactions.
- `change` does not join a transaction that you have open.

### Several Servers on One Database {#player-data-servers}

The copy does not see writes from another server, or writes you make with a `DataOperator`. Use it for display and for settings. If a decision must be right, such as whether a player can pay, check it inside the function that you pass to `change`. `load(playerId)` reads the row again and replaces the copy.

### Unload and Server Stop {#player-data-unload}

Changes are stored when you call `change`, so there is nothing to save at the end. Module unload and external plugin disconnect wait up to 10 seconds for changes that were already called. A server stop does so for each module and plugin, one after another. As of v7.12.1, this includes a change that is being repeated because the SQLite file is locked. Earlier versions lose it after about 3 seconds. If the file is still locked when the 10 seconds are over, each change that has begun makes one last try. A direct read or write of the same database in `@PreDestroy` or `unregisterSelf()` can then wait a few seconds. What has not started when the 10 seconds are over is dropped and logged, and its future fails with `RejectedExecutionException`. After that, `load` and `change` throw `RejectedExecutionException`. This includes calls from `@PreDestroy` and `unregisterSelf()`. As of v7.11.0, a refused `change` also logs a warning with the entity and the player's UUID.

As of v7.11.0, `load` and `change` still work while the unload waits, and the unload also waits for these changes within the same 10 seconds. You can therefore give something back with `change` in these places:

- a [`runOrElse`](./scheduled-tasks#run-or-else) callback that receives `OWNER_UNLOADED`;
- code that depends on an [`EconomyUtils.purchase`](./economy#purchases-with-refund) that the unload ends;
- a stage added without `Async` to the future of a change that is still being stored.

Before v7.11.0, `change` is refused there. Code that also supports those versions still calls `change` first. If that call itself throws `RejectedExecutionException`, nothing was queued: then call `DataOperator#modify` on an operator you got before the unload, and check the result. Do this only for the exception that the call throws. If the future fails instead, for example with `TimeoutException`, the change may already be stored, and a second refund would give it twice.

Follow these rules in such code:

- Open the data before the unload, for example in a constructor. Once the unload has started, the first `PlayerDataService#of` for an entity class is refused.
- Do not wait for the change, for example with `join()`. The callback can run inside a stage of the change before it. The wait then lasts until the 10 seconds are over, and the refund is dropped.
- Do not call `DataOperator#modify` first, not even to support earlier versions. As of v7.11.0, earlier changes of the player may still be stored at that moment. `change` queues behind them, but `modify` does not: it can return `MISSING` while the change that creates the row is being stored, and an earlier change that sets an absolute value can overwrite it. A refund that follows a payment that has succeeded is not affected.
- Do not use a stage added with `Async`. The unload does not wait for other thread pools, and your own schedulers already refuse tasks. The future of that stage then fails with `RejectedExecutionException`, which is not logged. Submit work that must not be missed with `runOrElse`, in a stage without `Async`.

Tasks that a [serial queue](./scheduled-tasks#ordered-background-work) accepted before the unload run first, so the changes they make are stored too. The queues are closed by then: work that you submit to one when such a change completes is refused. Do that work in the queued task itself, which can wait for its change.

### Replacing a Running Module {#player-data-replacement}

A module can be replaced while the server runs through `PluginManager#register` with a copy from another class loader. As of v7.12.1, both copies work on one set of rows for each table with the storage type `json`, as they already do with SQLite and MySQL. Each copy sees what the other one has saved. The earlier advice not to replace a running module with `json` storage no longer applies. In earlier versions the last changes of the old copy can be lost on `json` ([#1981](https://github.com/UltiKits/UltiTools-Reborn/issues/1981)), so restart the server instead there. Updates installed through `/upm` take effect at a restart and are not affected.

With `json`, three things are different from earlier versions during a replacement as of v7.12.1. The first two have always been so with SQLite and MySQL:

- What the new copy changes during its start can be overwritten. If the old copy saves a row while it unloads, the values that it still holds replace what the new copy stored in the same fields.
- What the new copy has stored stays, even if the new copy then fails to start. The old copy sees it at once.
- While the old copy has a transaction open on a table, opening that table or writing to it from the new copy waits for that transaction, for up to 5 seconds. After that the call throws `DataAccessException`, and the new copy may fail to start. The old copy keeps running. Try the update again later, or restart the server. In the same way, if a transaction of the new copy holds a table for more than 5 seconds, a write of the old copy to that table throws `DataAccessException` and is not stored. This includes its last save during the unload. Each such write waits up to 5 seconds of its own. Do not keep a transaction open for long while a new version starts.

::: warning Conversion of stored values
Do not convert stored values while a running module is replaced; stop the server for an update that converts them. The old copy saves its last values after the new copy has started. A field converted in place can get its old value back, and a converted value in a new field lacks what the old copy saved last.
:::

This warning applies to every storage type. It concerns modules only: an external plugin of the same name can connect only after the old connection has ended. For renamed fields and the rows of a shared table, see [JSON tables with several entity classes](/guide/essentials/data-storage#json-shared-tables).

### When the Time Runs Out {#player-data-unload-timeout}

If a callback is still running when the 10 seconds are over, the future of a change that is being stored fails with `TimeoutException` as of v7.11.0. Nobody knows then whether the change was stored. Do not refund or repeat it automatically, because a refund for a payment that was never stored gives money away. Log it and check the row. A `thenRun` stage does not run after this failure, so a refund that follows from there does not happen, although the payment may still be stored.

The unload does not wait for the stages of futures that fail at the limit. They run on other threads and can still be running after `@PreDestroy` or after storage has closed. The warning about unfinished storage names the players concerned as of v7.11.0.

## Caching Stored Data

Use `@PlayerCache` for stored data if you need a version before v7.10.0, or if a player has more than one row.

A `@PlayerCache` map works best as a read cache for data that is stored elsewhere, such as a database table. Read through the cache, write each change when it is made, and let the framework drop the entry when the player quits:

<<< @/../examples/src/main/java/com/ultikits/docs/cache/PlayerSettingsService.java

The row's ID is the player's UUID, so a player can have only one row. `setShowScoreboard` inserts that row if it does not exist, writes just the changed column, and invalidates the cache so the next read loads from storage. Quit does not write the cached copy back. See [Caching on a Shared MySQL Database](#caching-on-a-shared-mysql-database).

Package the `@Table` entity in the owning module’s JAR. This also applies to `PlaySessionEntity` and `TeleportPrefsEntity` below. See [Entity Registration](../essentials/data-storage#entity-registration) for entity ownership and the standalone Paper plugin API.

## Save Before Remove

Set `saveBeforeRemove = true` and implement `PlayerCacheSaver` to run `savePlayerData(playerUuid)` before removal. Use it for state that exists only in memory and needs to be written on quit, not for a cached copy of a stored row.

Through v7.14.0, the framework removed entries at `NORMAL` before module and connected plugin listeners ran at that priority. Code that skipped missing entries may now run. If you still support those versions, read entries at `LOW` or `LOWEST`. Check quit listeners at `NORMAL` through `HIGHEST`. Skip the leaving player when counting those left. Avoid paying or saving twice, including in `@PreDestroy` if you unload during quit. Later changes are discarded, including new cooldowns. Keep data that must survive quit outside `@PlayerCache`. Load on join or check then that a previous connection’s cleanup has not removed data prepared at login.

The time a player joined this server is such state: no stored row holds it. The service below appends one new row for the finished session when the player quits, and reads or overwrites no stored row:

<<< @/../examples/src/main/java/com/ultikits/docs/cache/PlaySessionService.java

At module unload or server shutdown, the framework unregisters tracked beans before closing their container. Unregistering neither empties the collections nor invokes `savePlayerData`. The example uses a separate `@PreDestroy` method to write sessions still in memory at container close. Do not rely on a quit event to save them.

As of v7.14.1, `PlayerQuitEvent` normally saves at `NORMAL` and removes entries at `MONITOR`. Modules and connected plugins can read them through `HIGHEST`. Make changes to save at `LOWEST` or `LOW`. For each field the framework performs these steps.
1. Calls `savePlayerData(playerUuid)` if `saveBeforeRemove = true`, even when the field is `null` or has no entry for that player.
2. At `MONITOR`, removes the player’s entries from each non-null collection.

A save failure does not prevent the removal attempt. A removal failure may leave the entry in the collection. Each failed operation logs one `WARNING` with its exception or `Error`; the other fields and beans are still processed. The messages below are logged directly in English on both locales. Angle brackets indicate runtime values.

```text
Failed to save @PlayerCache field '<field>' on <bean class> for player <UUID> on quit; continuing with the remaining entries
Failed to remove the entry of @PlayerCache field '<field>' on <bean class> for player <UUID> on quit; continuing with the remaining entries
```

## Caching on a Shared MySQL Database

Several servers can share one MySQL database, for example behind a proxy. A copy of a row that one server holds in memory can then be older than the stored row. A player leaves server A for server B and changes a setting there. If A still holds the row from before the change and writes it when the player quits, A's write replaces B's change with the old value. Writing cached copies at shutdown, or whole copies on every later change, has the same effect.

For data that is stored in a database, follow these rules:

1. Scope the cache to the player’s time on this server. Load it in your join handler or on first read and let `@PlayerCache` drop the entry on quit. It does not invalidate entries when another server writes.
2. Never write a cached copy back: not when a value changes, not on quit (`saveBeforeRemove`), and not at shutdown.
3. Use a single-column write by ID for an independent change, or read the current stored row before computing a change that depends on the old value.
4. For a change that depends on the old value, such as an increment, use `modify` (as of v7.10.0). Never write the cached value plus the amount.

[`PlayerDataService`](#player-data) follows these rules for you.

`DataOperator#modify` reads the stored row, runs your function on it, and writes it only if no other server changed it in between. Otherwise it reads the row again and runs the function again, up to a limit. The function can run more than once, so only edit the row in it. See [Modify a Row Safely](/guide/essentials/data-storage#modify). Before v7.10.0, write that loop yourself with [`updateIf`](/guide/essentials/data-storage#conditional-update). This example assumes `PlayerStats` uses the player UUID string as its ID:

```java
public boolean addCoins(UUID playerId, int amount) {
    DataOperator<PlayerStats> stats = plugin.getDataOperator(PlayerStats.class);
    return stats.modify(playerId.toString(), row -> { // the stored row, never the cache
        row.setCoins(row.getCoins() + amount); // apply this one change
        return true;
    }) == ModifyResult.WRITTEN; // otherwise the row is gone or contended: tell the player
}
```

If a change does not depend on the old value, use `update(column, value, id)` to write just that column of an existing row, as `PlayerSettingsService` does. This also works on SQLite and JSON.

The settings examples look up a row by ID and insert it if it is missing. If two servers do this for the same player at the same time, the database refuses the second insert. That server then finds the row and writes its own column to it. See [Choosing the ID to Keep Rows Unique](/guide/essentials/data-storage#business-key-id).

Earlier versions of these examples generated a random ID and stored the player's UUID in a `player_id` column, which could leave two rows for one player. The current code does not find those rows. If you shipped the earlier code, [move the existing rows](/guide/essentials/data-storage#moving-to-chosen-ids) before you switch.

## Annotation Reference

| Attribute | Type | Default | Description |
|-----------|------|---------|-------------|
| `saveBeforeRemove` | `boolean` | `false` | If `true`, calls `savePlayerData(UUID)` once for this field on quit, before attempting removal. The bean must implement `PlayerCacheSaver`. |

## PlayerCacheSaver Interface

```java
public interface PlayerCacheSaver {
    void savePlayerData(UUID playerId);
}
```

The interface is in `com.ultikits.ultitools.annotations`. It is required only for beans with a field that sets `saveBeforeRemove = true`, and registration has enforced that requirement since v6.5.0.

Direct calls to `PlayerCacheManager.tryRegister(instance)` do nothing if the framework manager is unavailable. If the manager is live, an unsupported cache field or a missing required saver throws `PluginModuleException` to the caller.

::: warning Cache validation failure
As of v7.2.0, UltiTools rejects an unsupported field shape or a missing `PlayerCacheSaver` before a module's `registerSelf()` or an external plugin's automatic registration. Implement `PlayerCacheSaver` on the bean if you set `saveBeforeRemove = true`.
:::

A missing saver throws `PluginModuleException` (`ULTI-1001`) with the detail `@PlayerCache field '<field>' declared on <declaring class> requests saveBeforeRemove = true, but bean <bean class> does not implement PlayerCacheSaver`. As of v7.2.0, `<bean class>` is the author's class, not a generated proxy. For external plugins, the [connection exception](./external-plugin-api#_3-connection-and-disconnection) includes the first line of the diagnostic and retains the original cause.

## Multiple Maps

A bean with several save-marked fields receives one callback per field, even after an earlier callback fails. Later callbacks can see earlier fields already cleaned. If one callback saves the entire bean’s state, mark only one field or make the save safe to repeat. Separate callbacks are not retries.

Here only `openInventories` requests a save, so the saver can also read `scores`. With two or more save requests on one bean, the framework still saves and removes field by field at `NORMAL` and clears all fields again at `MONITOR`. A removal that fails both times logs twice. If a quit listener needs the entries, mark only one field for saving and check that the saver writes each value only once.

<<< @/../examples/src/main/java/com/ultikits/docs/cache/GameService.java

## Requirements

- Declare a mutable `Map<UUID, ?>`, `Map<?, UUID>`, or `Set<UUID>` with explicit `UUID` on the relevant side. Raw collections and UUID wildcards are not accepted.
- UUID-keyed maps remove the player’s key, including `Map<UUID, UUID>`. Otherwise a UUID-valued map removes all entries whose value equals the player’s UUID. A set removes the UUID itself.
- Unsupported field types are rejected with `PluginModuleException` (`ULTI-1001`): `@PlayerCache field '<field>' on <declaring class> has an unsupported shape; PlayerCacheManager can only sweep Map<UUID, ?> (key-side), Map<?, UUID> (value-side), and Set<UUID>`.
- The framework scans the existing container singletons after `registerSelf()` succeeds for a module, or during a connected Paper plugin’s registration. A managed `@Service` or an object added with `registerSingleton(...)` before the scan can be tracked. `registerType(...)` alone does not make an object a tracked singleton. External disconnect also unregisters tracked beans before closing the container.
- Saver validation checks the actual bean instance, not the class that declares the field. A subclass implementing `PlayerCacheSaver` can therefore inherit a save-marked field.
- If async code accesses a map, use a thread-safe collection such as `ConcurrentHashMap`. This does not make a sequence of cache and database operations atomic.

## Complete Example

<<< @/../examples/src/main/java/com/ultikits/docs/cache/TeleportPrefsService.java

## Requests Between Two Players {#player-requests}

`@PlayerCache` does not fit teleport, trade or friend requests. Such an entry belongs to two players and must go when either of them leaves, but the annotation removes an entry only for the one player it is stored under. It also has no time limit.

Keep the requests in one bean of your own. This one works in a module and in a [connected plugin](./external-plugin-api); a module needs [listener auto-registration](./auto-register):

<<< @/../examples/src/main/java/com/ultikits/docs/requests/TeleportRequests.java

The bean follows three rules:

- Every method drops expired requests before it does anything else. An expired request is never returned and never blocks a new one, and no cleanup task is needed.
- The bean listens for the quit event itself and checks both sides of each request.
- All calls must run on the server thread, so that nothing changes the map while a method reads it. `incoming` returns a copy. From a `@RunAsync` command or another worker, go through [`scheduler.global()`](./scheduled-tasks#scheduler-api) first.

A command then needs one call per action. To deny or withdraw a request, call `take` and ignore the request:

<<< @/../examples/src/main/java/com/ultikits/docs/requests/TeleportRequestCommand.java

Always pass the player who asked as `from` and the player who was asked as `to`. In `accept`, the player who runs the command is `to`, so nobody can accept a request that was sent to someone else.

The rest depends on your feature:

| Rule you want | Change |
|---|---|
| One open request per receiver | Refuse the new request if `incoming(to)` is not empty. |
| Asking back accepts | Call `take(to, from)` first. If it returns `true`, act as if the request was accepted; otherwise call `offer(from, to)`. |
| Keep the request if the action fails | Check `incoming(to).contains(from)`, act, and call `take` only after success. Do all of it in one handler call, without waiting for a future in between. |
| Keep requests when a player leaves | Remove `onQuit`. The request still expires, so check that both players are online before you act. |
| Tell players that a request expired | Call `dropExpired` from a `@Scheduled(period = 20)` method in this bean as well, and send the message in `dropExpired` for each request it removes. |
| Keep requests across a restart | Store them in a [table](../essentials/data-storage) with a deadline from `System.currentTimeMillis()`. A `System.nanoTime()` value has no meaning after a restart. |

Unloading the module or disconnecting the plugin discards the open requests.
