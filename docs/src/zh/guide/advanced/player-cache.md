# 玩家缓存

有些玩家数据只在这次上线期间有用，例如本局的击杀数。放进 `Map` 很方便，但玩家退出后要记得删，不然会越积越多。给字段加上 `@PlayerCache`，UltiTools 会在玩家退出时删掉他的那一条。

先看看你要的是不是它：

| 你要存的东西 | 用什么 |
|---|---|
| 只在内存里，退出就不要了 | `@PlayerCache`，本页 |
| 每名玩家一行，存进数据库 | [玩家数据](./player-data)（7.10+） |
| 玩家自己开关的选项 | [玩家开关](./player-toggles)（7.14+） |
| 多久才能再做一次 | [冷却](./cooldowns)（7.10+） |
| 两名玩家之间的传送、交易请求 | [玩家之间的请求](./player-requests) |

## 基本用法 {#基本用法}

<<< @/../examples/src/main/java/com/ultikits/docs/cache/RoundKills.java

类要由 UltiTools 管理，例如加上 `@Service`。模块和外部插件的用法相同。

UltiTools 只负责删除，不会替你放入数据，也不会保存。字段可以是下面几种：

| 字段类型 | 玩家退出时删除 |
|---|---|
| `Map<UUID, ?>` | 键是这名玩家的那一条 |
| `Map<?, UUID>` | 值是这名玩家的所有条目 |
| `Set<UUID>` | 这名玩家的 UUID |

- `UUID` 要明确写出来。类型不对时，模块不会加载，日志会写明是哪个字段。
- 有异步代码用到它，就要用 `ConcurrentHashMap` 这类线程安全的集合。
- 删除发生在 `PlayerQuitEvent` 的 `MONITOR` 优先级。更早的退出监听器还能读到，所以统计剩下几名玩家时，要排除正在退出的这一名。
- 玩家退出以后才放进去的条目，要等他下次退出才会删。异步读完数据时，先检查玩家还在不在线。

## 缓存数据库里的多行 {#缓存已存储的数据}

一名玩家有好几行，例如他的所有家，可以把整个列表缓存起来：

<<< @/../examples/src/main/java/com/ultikits/docs/cache/HomeService.java#cache

外部插件把构造方法的参数类型换成 `JavaPlugin`，用 `UltiToolsAPI.getDataOperator(plugin, PlayerHome.class)` 取得操作器，其余相同。

修改时直接写数据库，再删掉缓存，下次读取就是新的。不要反过来，把缓存里的内容写回数据库。

第一次调用 `of` 会读数据库，所以要[放到异步线程上](../essentials/data/operations#when-saved)。

几台服务器共用一个数据库时，别的服务器改了数据，这里的缓存不会更新。怎么处理，见[缓存会过时](../essentials/data/shared-database#stale-cache)。

## 退出时保存 {#移除前保存}

有的数据平时只在内存里，退出时才需要存下来，例如这次玩了多久。设置 `saveBeforeRemove = true`，并实现 `PlayerCacheSaver`：

<<< @/../examples/src/main/java/com/ultikits/docs/cache/PlaySessionService.java

外部插件同样把 `plugin` 字段换成 `JavaPlugin`，用 `UltiToolsAPI.getDataOperator` 取得操作器。

::: danger 停服和卸载时不会调用 savePlayerData
要像例子那样再写一个 `@PreDestroy` 方法，保存还在内存里的数据。否则每次停服，在线玩家的这部分数据都会丢失。
:::

- 每次退出都会调用 `savePlayerData`，即使没有这名玩家的条目。
- 它在退出事件的 `NORMAL` 优先级运行。最后要改的内容，在 `LOWEST` 或 `LOW` 改完。
- 一个类里只给一个字段打开 `saveBeforeRemove`。打开几个，就会保存几次，而且后几次保存时，前面的字段可能已经清空。
- 保存时抛出异常，日志里会有一条警告，条目照样会删掉。
- 没有实现 `PlayerCacheSaver` 时，模块不会加载。

已经存在数据库里的行，不要用这种方式写回。服务器崩溃时会丢掉整段时间的修改，几台服务器之间还会互相覆盖。每次修改时就保存。

## 旧链接去哪了 {#moved}

本页原来的一部分内容搬到了别的页。打开旧链接会自动转到新位置。没有转过去时，在这里查找。

| 现在的页面 | 原来的标题 |
|---|---|
| 本页 | [注解属性](#移除前保存){#注解属性 .moved-anchor}、[PlayerCacheSaver 接口](#移除前保存){#playercachesaver-接口 .moved-anchor}、[多个 Map](#移除前保存){#多个-map .moved-anchor}、[使用要求](#基本用法){#使用要求 .moved-anchor}、[完整示例](#基本用法){#完整示例 .moved-anchor} |
| 玩家数据 | [每名玩家一行已存储的数据](./player-data){#player-data .moved-anchor}、[修改这一行](./player-data#player-data-change){#player-data-change .moved-anchor}、[多台服务器共用一个数据库](./player-data#player-data-servers){#player-data-servers .moved-anchor}、[卸载与停服](./player-data#player-data-unload){#player-data-unload .moved-anchor}、[时限用完时](./player-data#player-data-unload-timeout){#player-data-unload-timeout .moved-anchor} |
| 冷却 | [命令以外的冷却](./cooldowns){#cooldowns-outside-commands .moved-anchor} |
| 玩家之间的请求 | [两个玩家之间的请求](./player-requests){#player-requests .moved-anchor} |
| 多台服务器共用数据库 | [在共享 MySQL 数据库上使用缓存](../essentials/data/shared-database#stale-cache){#在共享-mysql-数据库上使用缓存 .moved-anchor} |
| 改表结构与升级 | [替换运行中的模块](../essentials/data/upgrades#replacing-running-module){#player-data-replacement .moved-anchor} |
