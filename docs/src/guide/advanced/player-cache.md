# Player Cache

Some player data is only useful until the player leaves, such as the kills of this round. A `Map` is convenient, but you have to remove each player who quits, or it keeps growing. Put `@PlayerCache` on the field, and UltiTools removes the entry of a player who quits.

Check first whether it is what you need:

| What you want to keep | Use |
|---|---|
| In memory only, gone when the player quits | `@PlayerCache`, this page |
| One row for each player, in the database | [Player data](./player-data) (7.10+) |
| An option that players switch themselves | [Player toggles](./player-toggles) (7.14+) |
| How long until something is allowed again | [Cooldowns](./cooldowns) (7.10+) |
| Teleport or trade requests between two players | [Requests between players](./player-requests) |

## Basic Usage {#basic-usage}

<<< @/../examples/src/main/java/com/ultikits/docs/cache/RoundKills.java

UltiTools must manage the class, for example through `@Service`. Modules and external plugins use it in the same way.

UltiTools only removes entries. It does not add or store anything. The field can have one of these types:

| Field type | Removed when a player quits |
|---|---|
| `Map<UUID, ?>` | The entry whose key is this player |
| `Map<?, UUID>` | All entries whose value is this player |
| `Set<UUID>` | The UUID of this player |

- Write `UUID` explicitly. With any other type the module is not loaded, and the log names the field.
- If asynchronous code uses the field, take a thread-safe collection such as `ConcurrentHashMap`.
- Entries are removed at `MONITOR` priority of `PlayerQuitEvent`. Earlier quit listeners still see them, so leave out the quitting player when you count who remains.
- An entry added after the player has quit stays until their next quit. When an asynchronous read completes, check first that the player is still online.

## Caching Several Stored Rows {#caching-stored-data}

If a player has several rows, such as all their homes, you can cache the whole list:

<<< @/../examples/src/main/java/com/ultikits/docs/cache/HomeService.java#cache

In an external plugin, change the type of the constructor parameter to `JavaPlugin` and get the operator with `UltiToolsAPI.getDataOperator(plugin, PlayerHome.class)`. Everything else is the same.

A change goes straight to the database, and the cached list is removed, so the next read is fresh. Do not do it the other way round by writing the cached content back to the database.

The first call of `of` reads the database, so [make it on an asynchronous thread](../essentials/data/operations#when-saved).

If several servers share one database, this cache does not notice changes by other servers. See [Stale Caches](../essentials/data/shared-database#stale-cache).

## Saving on Quit {#save-before-remove}

Some data lives in memory and has to be stored only when the player quits, such as how long this visit lasted. Set `saveBeforeRemove = true` and implement `PlayerCacheSaver`:

<<< @/../examples/src/main/java/com/ultikits/docs/cache/PlaySessionService.java

In an external plugin, change the `plugin` field to `JavaPlugin` here too, and get the operator with `UltiToolsAPI.getDataOperator`.

::: danger Server stop and unload do not call savePlayerData
Add a `@PreDestroy` method as in the example, which stores what is still in memory. Otherwise every server stop loses this data of all players who are online.
:::

- `savePlayerData` is called on every quit, even if the player has no entry.
- It runs at `NORMAL` priority of the quit event. Make your last changes at `LOWEST` or `LOW`.
- Use `saveBeforeRemove` on one field of a class only. With several, the data is saved several times, and fields may already be empty in the later calls.
- If saving throws an exception, a warning is logged and the entry is removed all the same.
- Without `PlayerCacheSaver` the module is not loaded.

Do not write rows back this way that are already in the database. A server crash would lose all changes since the join, and several servers would overwrite each other. Store each change when it happens.

## Where Old Links Went {#moved}

Some of this page moved to other pages. Old links take you to the new place by themselves. If one does not, look it up here.

| Now on | Old heading |
|---|---|
| This page | [Annotation Reference](#save-before-remove){#annotation-reference .moved-anchor}, [PlayerCacheSaver Interface](#save-before-remove){#playercachesaver-interface .moved-anchor}, [Multiple Maps](#save-before-remove){#multiple-maps .moved-anchor}, [Requirements](#basic-usage){#requirements .moved-anchor}, [Complete Example](#basic-usage){#complete-example .moved-anchor} |
| Player Data | [One Stored Row per Player](./player-data){#player-data .moved-anchor}, [Changing the Row](./player-data#player-data-change){#player-data-change .moved-anchor}, [Several Servers on One Database](./player-data#player-data-servers){#player-data-servers .moved-anchor}, [Unload and Server Stop](./player-data#player-data-unload){#player-data-unload .moved-anchor}, [When the Time Runs Out](./player-data#player-data-unload-timeout){#player-data-unload-timeout .moved-anchor} |
| Cooldowns | [Cooldowns Outside Commands](./cooldowns){#cooldowns-outside-commands .moved-anchor} |
| Requests Between Players | [Requests Between Two Players](./player-requests){#player-requests .moved-anchor} |
| Several Servers, One Database | [Caching on a Shared MySQL Database](../essentials/data/shared-database#stale-cache){#caching-on-a-shared-mysql-database .moved-anchor} |
| Changing Tables | [Replacing a Running Module](../essentials/data/upgrades#replacing-running-module){#player-data-replacement .moved-anchor} |
