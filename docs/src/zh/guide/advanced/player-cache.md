# 玩家缓存

本页介绍自 v7.0.0 起适用的玩家缓存 API，概览见 [7.0.0 发布说明](../release-notes/7.0.0)。

`@PlayerCache` 在玩家退出时清理托管集合中的对应条目。它不负责载入数据，也不保证持久化。如果要为每名在线玩家载入一行已存储的数据，使用 [`PlayerDataService`](#player-data)（自 v7.10.0 起）。

## 基本用法

在托管的单例 Bean 中声明一个可变的 `Map<UUID, ?>` 字段，并添加 `@PlayerCache` 注解：

<<< @/../examples/src/main/java/com/ultikits/docs/cache/CooldownService.java

收到 `PlayerQuitEvent` 时，框架调用 `cooldowns.remove(playerUuid)`。框架不会在玩家加入时填充 Map，也不会从存储中载入数据；添加或读取条目的时机由 Bean 决定。

自 v7.10.0 起，框架提供了冷却服务，无需再为冷却自行维护 Map，见[命令以外的冷却](#cooldowns-outside-commands)。

## 命令以外的冷却 {#cooldowns-outside-commands}

自 v7.10.0 起，模块和已连接的外部插件可以注入 `com.ultikits.ultitools.services.Cooldowns`，限制玩家点击、聊天或触发监听器的频率。命令的冷却仍使用 [`@CmdCD`](../essentials/cmd-executor#冷却与执行锁)。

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
        player.sendMessage(Component.text("请等待 " + seconds + " 秒。"));
        return false;
    }
}
```

| 方法 | 行为 |
|------|------|
| `tryStart(player, key, duration)` | 该玩家的这个键没有正在进行的冷却时，开始冷却并返回 `true`；否则返回 `false`，原结束时间不变。时长为零时不开始冷却，为负时抛出 `IllegalArgumentException`。 |
| `remaining(player, key)` | 以 `Duration` 返回剩余时间，没有冷却时返回 `Duration.ZERO`。 |

框架不会自行开始冷却，也不会发送提示。要限制尝试次数，在动作之前调用 `tryStart`，如上例。只想统计成功的动作时，先检查 `remaining`，动作成功后再调用 `tryStart`。

每个模块或外部插件都有自己的冷却，使用相同的键也互不影响。两个方法都可以在任意线程调用。多个线程同时为同一玩家的同一个键调用 `tryStart` 时，只有一次调用成功。

冷却保存在内存中，清理规则与 `@CmdCD` 相同。玩家退出时框架会移除其冷却，因此重新连接会清除冷却。模块卸载、外部插件断开连接或服务器重启后冷却也会丢失，重载配置则会保留。如果限制需要在重新连接或重启后仍然有效，请自行[存储](../essentials/data-storage)结束时间。

## 每名玩家一行已存储的数据 {#player-data}

由玩家自己开关的选项请使用[玩家开关](./player-toggles)（v7.14.0+）。

自 v7.10.0 起，`PlayerDataService` 在内存中为每名在线玩家保留一行已存储的数据。玩家加入时，它在服务器线程之外读取这一行；玩家退出时丢弃。退出监听器如果要用这一行，优先级必须低于 `MONITOR`。模块和外部插件的注入方式相同。请在构造函数中打开数据，这样从第一名玩家加入起就会载入：

```java
@Service
public class TradeSettingsService {
    private final PlayerData<TradeSettings> settings;

    public TradeSettingsService(PlayerDataService players) {
        settings = players.of(TradeSettings.class); // 继承 BaseDataEntity<String> 的 @Table 实体
    }

    public String describe(UUID player) {
        PlayerRow<TradeSettings> known = settings.get(player); // 只读内存，可以每 tick 调用
        if (!known.isLoaded()) {
            return "载入中";
        }
        return known.row().map(row -> row.isEnabled() ? "开" : "关").orElse("开"); // 没有行：使用默认值
    }

    public CompletableFuture<ModifyResult> setEnabled(UUID player, boolean enabled) {
        return settings.change(player, row -> { // 已存储的行，没有时是新建的行
            row.setEnabled(enabled);
            return true; // 返回 false 则不写入
        });
    }
}
```

:::warning 行 ID 必须是玩家的 UUID
ID 即 `player.getUniqueId().toString()`。如果表使用其他 ID，每名玩家看起来都没有行。
:::

`get` 有三种结果：

| `isLoaded()` | `row()` | 含义 |
|--------------|---------|------|
| `false` | 空 | 玩家不在线、行仍在载入，或存储读取失败。 |
| `true` | 空 | 已读取存储，该玩家没有行。 |
| `true` | 该行 | 已存储的行。不要修改它，请使用 `change`。 |

读取失败时记录一条警告，5 秒后重试，之后间隔逐渐变长，最长 60 秒。读取成功之前，结果一直是「未载入」。

### 修改这一行 {#player-data-change}

`change` 在异步线程上运行，并使用 [`modify`](/zh/guide/essentials/data-storage#modify)，所以它从已存储的行开始修改，不会把旧副本写回。玩家没有行时，你的函数会收到一个新实体。它也可用于离线玩家。

- 在函数里只读取和修改这一行。函数可能运行多次，而且不在服务器线程上。发送消息或给予物品，要等 future 以 `WRITTEN` 完成之后，在该玩家的调度器上执行：`thenAcceptAsync(..., scheduler.entity(player))`。
- 如果玩家此时已经退出，该调度器不再接受任务，`thenAcceptAsync` 返回的 stage 会以 `RejectedExecutionException` 失败。调度器也可能接受了任务却始终没有开始：玩家先退出或停在死亡界面，模块被卸载，或外部插件断开连接。这时该 stage 永远不会完成。如果这次修改从玩家那里扣除了什么，请改用 [`runOrElse`](./scheduled-tasks#run-or-else) 提交，这些情况它都会通知，然后在其中再调用一次 `change` 退还。自 v7.11.0 起，原因为 `OWNER_UNLOADED` 时也可以这样做。更早的版本会在此时拒绝 `change`，需要同时兼容它们时，见[卸载与停服](#player-data-unload)。
- 同一名玩家的调用按你调用的顺序执行。不要在函数里等待同一名玩家的另一次调用。
- 修改失败或以 `CONTENDED` 结束时，会记录一条警告，不会自动重试，future 也会给出这个结果。`CONTENDED` 表示其他写入者一直在修改这一行，可能是另一台服务器，也可能是通过 `DataOperator` 的写入。
- 自 v7.12.1 起，其他代码或其他程序占用 SQLite 文件的写锁时，修改会从读取开始重做，最多约 30 秒，因此你的函数可能再次运行。超过这个时间才会失败，且不写入任何内容。更早的版本约 3 秒后失败。在此期间，同一名玩家之后的修改也要等待，所以不要在服务器线程上等待修改完成。
- 自 v7.12.1 起，使用 SQLite 时，不要在实体的 `onUpdate` 或 `onCreate` 中等待另一次修改或服务器线程。等待期间，该模块或插件的其他玩家数据都无法写入，最长 30 秒。传给 `change` 的函数仍可等待另一名玩家的修改。
- SQLite 不会让等待写锁的各方排队。如果其他写入者每次释放后几乎立即再次占用写锁，修改仍可能在 30 秒后失败。请在较长的事务之间留出几毫秒的间隔。
- `change` 不会加入你已经打开的事务。

### 多台服务器共用一个数据库 {#player-data-servers}

内存中的副本看不到其他服务器的写入，也看不到你通过 `DataOperator` 做的写入。它适合用于显示和设置。必须准确的判断，例如玩家是否付得起，请放在传给 `change` 的函数里。`load(playerId)` 会重新读取这一行并替换副本。

### 卸载与停服 {#player-data-unload}

调用 `change` 时就会写入，所以结束时没有需要保存的内容。卸载模块和断开外部插件时，最多等待 10 秒，让已经调用的修改完成。停服时依次对每个模块和插件这样等待。自 v7.12.1 起，因 SQLite 文件被锁定而正在重做的修改也在等待之列，更早的版本约 3 秒后就会丢失它。如果 10 秒用完时文件仍被锁定，每个已开始的修改会再尝试最后一次。这时在 `@PreDestroy` 或 `unregisterSelf()` 中直接读写同一数据库，可能要等待几秒。10 秒用完时仍未开始的修改会被丢弃并记录日志，其 future 以 `RejectedExecutionException` 失败。此后 `load` 和 `change` 抛出 `RejectedExecutionException`，在 `@PreDestroy` 和 `unregisterSelf()` 中调用也是如此。自 v7.11.0 起，被拒绝的 `change` 还会记录一条警告，写明实体和玩家的 UUID。

自 v7.11.0 起，卸载等待期间 `load` 和 `change` 仍然可用，卸载也会在同一个 10 秒内等待这些修改完成。因此可以在以下位置用 `change` 退还：

- 收到 `OWNER_UNLOADED` 的 [`runOrElse`](./scheduled-tasks#run-or-else) 回调；
- 卸载所结束的 [`EconomyUtils.purchase`](./economy#带退款的购买) 的后续代码；
- 给仍在写入的修改的 future 添加的、不带 `Async` 的 stage。

v7.11.0 之前，`change` 在这些位置会被拒绝。需要同时兼容这些版本的代码，仍应先调用 `change`。如果这次调用本身抛出 `RejectedExecutionException`，说明没有任何修改进入队列，这时再用卸载前取得的 `DataOperator` 调用 `modify`，并检查结果。只对调用时抛出的这个异常这样处理。如果是 future 失败，例如 `TimeoutException`，修改可能已经写入，再退一次就会重复退还。

在这类代码中请遵守以下规则：

- 在卸载之前打开数据，例如在构造方法中。卸载开始后，首次对某个实体类调用 `PlayerDataService#of` 会被拒绝。
- 不要等待这次修改，例如调用 `join()`。回调可能就运行在前一次修改的 stage 中，这时会一直等到 10 秒用完，退款随之被丢弃。
- 不要先调用 `DataOperator#modify`，需要兼容更早的版本时也是如此。自 v7.11.0 起，该玩家之前的修改此时可能仍在写入。`change` 会排在它们之后，`modify` 不会：创建该行的修改仍在写入时，`modify` 可能返回 `MISSING`；之前的修改如果写入的是绝对值，也可能覆盖它的结果。在付款成功之后进行的退款不受影响。
- 不要使用带 `Async` 的 stage。卸载不等待其他线程池，你自己的调度器此时也已拒绝任务。该 stage 的 future 会以 `RejectedExecutionException` 失败，且不会记录日志。不能遗漏的工作，请在不带 `Async` 的 stage 中用 `runOrElse` 提交。

卸载前已被[串行队列](./scheduled-tasks#有序后台任务)接受的任务会先执行，所以它们所做的修改也会写入。这时队列已经关闭：在这样的修改完成后再向队列提交的工作会被拒绝。请在队列任务本身里做这些工作，它可以等待自己的修改完成。

### 替换运行中的模块 {#player-data-replacement}

服务器运行时，可以通过 `PluginManager#register` 用来自另一个类加载器的副本替换模块。自 v7.12.1 起，存储类型为 `json` 时，两个副本在每张表上使用同一份行数据，与 SQLite 和 MySQL 一致。每个副本都能看到另一个副本保存的内容。以前的说明建议使用 `json` 存储时不要替换运行中的模块，这条建议不再适用。在更早的版本中，旧副本最后的修改在 `json` 上可能丢失（[#1981](https://github.com/UltiKits/UltiTools-Reborn/issues/1981)），请改为重启服务器。通过 `/upm` 安装的更新在重启时生效，不受影响。

自 v7.12.1 起，使用 `json` 时，替换期间有三处与以前的版本不同，其中前两处在 SQLite 和 MySQL 上一直如此：

- 新副本在启动期间所做的修改可能被覆盖。如果旧副本在卸载时保存某一行，它仍持有的值会替换新副本在相同字段中存储的值。
- 新副本已存储的内容会保留，即使新副本随后启动失败。旧副本立即就能看到这些内容。
- 旧副本在某张表上有未结束的事务时，新副本打开或写入这张表会等待该事务，最多 5 秒。超过后调用抛出 `DataAccessException`，新副本可能无法启动，旧副本继续运行。请稍后重试更新，或重启服务器。反过来也一样：如果新副本的事务占用某张表超过 5 秒，旧副本对这张表的写入会抛出 `DataAccessException`，内容不会存储，卸载时的最后一次保存也不例外。每次这样的写入各自最多等待 5 秒。新版本启动期间，不要让事务长时间不结束。

::: warning 换算已存储的值
替换运行中的模块时，不要换算已存储的值；需要换算的更新，请停服后进行。旧副本会在新副本启动之后才保存最后的值。就地换算的字段可能变回旧值，存入新字段的换算结果则缺少旧副本最后保存的内容。
:::

这条警告适用于所有存储类型。它只涉及模块：同名的外部插件要等旧连接结束后才能连接。字段改名和共用表的行数据，见[多个实体类共用的 JSON 表](/zh/guide/essentials/data-storage#json-shared-tables)。

### 时限用完时 {#player-data-unload-timeout}

自 v7.11.0 起，如果 10 秒用完时仍有回调在运行，正在写入的修改的 future 会以 `TimeoutException` 失败。此时无法确定这次修改是否已经写入。不要自动退款或重做，因为给从未写入的付款退款等于白送。请记录日志并检查该行。`thenRun` 的 stage 在这种失败之后不会运行，因此写在其中的退款不会执行，而付款仍可能已经写入。

对于在时限用完时失败的 future，卸载不等待它们的 stage。这些 stage 在其他线程上运行，在 `@PreDestroy` 之后或存储关闭之后仍可能在运行。自 v7.11.0 起，存储未完成的警告会列出相关玩家。

## 缓存已存储的数据

如果你需要支持 v7.10.0 之前的版本，或者一名玩家有多行数据，用 `@PlayerCache` 缓存已存储的数据。

`@PlayerCache` 的 Map 最适合用作存放在别处（例如数据库表）的数据的读缓存。通过缓存读取，每次修改在发生时就写入，玩家退出时由框架移除条目：

<<< @/../examples/src/main/java/com/ultikits/docs/cache/PlayerSettingsService.java

行的 ID 就是玩家的 UUID，因此每名玩家只能有一行。`setShowScoreboard` 在该行不存在时插入它，只写入发生变化的一列，再使缓存失效，让下次读取从存储载入。退出时不会写回缓存副本。见[在共享 MySQL 数据库上使用缓存](#在共享-mysql-数据库上使用缓存)。

请将带 `@Table` 的实体随所属模块打包。下文的 `PlaySessionEntity` 和 `TeleportPrefsEntity` 也一样。实体所有权与独立 Paper 插件的 API 见[实体注册](../essentials/data-storage#entity-registration)。

## 移除前保存

设置 `saveBeforeRemove = true` 并实现 `PlayerCacheSaver`，即可在移除前运行 `savePlayerData(playerUuid)`。它适用于仅存于内存、需要在退出时写入的状态，不适用于已存储行的缓存副本。

在 v7.14.0 及以前，框架在 `NORMAL` 移除条目，早于同优先级的模块和已连接插件监听器。原先因取不到条目而跳过的代码现在可能执行。仍需兼容旧版时，请在 `LOW` 或 `LOWEST` 读取条目。检查优先级从 `NORMAL` 到 `HIGHEST` 的退出监听器。统计剩余人数时排除退出的玩家，避免重复发奖或保存，尤其是在退出期间卸载时还会执行 `@PreDestroy` 的情况。保存后的修改和新增的冷却都会被清除。退出后仍需保留的数据请存放在未标注 `@PlayerCache` 的字段中。请在进服时加载数据，或检查上一次连接的清理是否移除了登录期间准备的数据。

玩家加入本服务器的时间就是这类状态：没有任何已存储的行保存它。下面的服务在玩家退出时为已结束的会话追加一行新记录，不读取也不覆盖任何已存储的行：

<<< @/../examples/src/main/java/com/ultikits/docs/cache/PlaySessionService.java

卸载模块或停服时，框架先注销跟踪的 Bean，再关闭容器。注销不会清空集合，也不会调用 `savePlayerData`。示例使用独立的 `@PreDestroy` 方法，在容器关闭时写入仍在内存中的会话。不要依赖退出事件来保存这些会话。

自 v7.14.1 起，框架通常在 `PlayerQuitEvent` 的 `NORMAL` 优先级保存，在 `MONITOR` 移除条目。模块和已连接插件的监听器在 `HIGHEST` 及之前仍能读取条目。要保存的修改请在 `LOWEST` 或 `LOW` 完成。框架对每个字段执行以下操作。
1. 若 `saveBeforeRemove = true`，调用 `savePlayerData(playerUuid)`，即使该字段为 `null` 或没有该玩家的条目。
2. 在 `MONITOR` 从每个非空引用的集合中移除玩家条目。

保存失败不影响随后的移除尝试。移除失败时，条目可能留在集合中。每个失败的操作都会记录一条带有异常或 `Error` 的 `WARNING`，其余字段和 Bean 继续处理。以下日志在两种语言下均直接输出英文，尖括号表示运行时填入的值。

```text
Failed to save @PlayerCache field '<field>' on <bean class> for player <UUID> on quit; continuing with the remaining entries
Failed to remove the entry of @PlayerCache field '<field>' on <bean class> for player <UUID> on quit; continuing with the remaining entries
```

## 在共享 MySQL 数据库上使用缓存

多台服务器可以共用一个 MySQL 数据库，例如放在代理端后面。这时某台服务器在内存里持有的行副本，可能比数据库里的行更旧。玩家从服务器 A 去了服务器 B，并在 B 上修改了一项设置。如果 A 仍然持有修改之前的行，并在玩家退出时把它写回，A 的写入会用旧值覆盖 B 上的修改。关服时写回缓存，或者之后每次修改都写回整份副本，也会出现同样的结果。

对存储在数据库中的数据，遵循下面的规则：

1. 只在玩家处于本服务器期间保留缓存。你可以在加入处理器中或首次读取时载入，退出时由 `@PlayerCache` 移除；其他服务器写入不会使本地缓存失效。
2. 永远不要把缓存中的副本写回：数值变化时不写，退出时不写（`saveBeforeRemove`），关服时也不写。
3. 不依赖旧值的修改可按 ID 只写一列；依赖旧值的修改先读取当前存储的行，再计算新值。
4. 修改依赖旧值时（例如增量），使用 `modify`（自 v7.10.0 起）。不要写入缓存值加增量。

[`PlayerDataService`](#player-data) 已经按这些规则实现。

`DataOperator#modify` 读取已存储的行，对它运行你的函数，并且只在期间没有其他服务器改过这一行时才写入。否则它会重新读取并再次运行函数，次数有上限。函数可能运行多次，所以在里面只修改这一行。见[安全地修改一行](/zh/guide/essentials/data-storage#modify)。在 v7.10.0 之前，需要用 [`updateIf`](/zh/guide/essentials/data-storage#条件更新) 自己写这个循环。本例假定 `PlayerStats` 使用玩家 UUID 字符串作为 ID：

```java
public boolean addCoins(UUID playerId, int amount) {
    DataOperator<PlayerStats> stats = plugin.getDataOperator(PlayerStats.class);
    return stats.modify(playerId.toString(), row -> { // 已存储的行，不是缓存
        row.setCoins(row.getCoins() + amount); // 只应用这一项修改
        return true;
    }) == ModifyResult.WRITTEN; // 否则该行不存在或争用过多：提示玩家
}
```

不依赖旧值的修改，可用 `update(column, value, id)` 只写现有行的一列，`PlayerSettingsService` 即采用此做法。SQLite 与 JSON 后端也支持该调用。

设置示例按 ID 查找行，不存在时插入。如果两台服务器同时为同一名玩家执行这一步，数据库会拒绝第二次插入。该服务器随后查到已有的行，并把自己的修改写入对应的列。见[选择 ID 以保证行唯一](/zh/guide/essentials/data-storage#business-key-id)。

这些示例的旧版本使用随机 ID，把玩家 UUID 存在 `player_id` 列中，可能为一名玩家留下两行。现在的代码查不到这些行。如果你发布过旧代码，请先[迁移已有的行](/zh/guide/essentials/data-storage#moving-to-chosen-ids)再切换。

## 注解属性

| 属性 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| `saveBeforeRemove` | `boolean` | `false` | 为 `true` 时，退出处理会在尝试移除前，为该字段调用一次 `savePlayerData(UUID)`。Bean 必须实现 `PlayerCacheSaver`。 |

## PlayerCacheSaver 接口

```java
public interface PlayerCacheSaver {
    void savePlayerData(UUID playerId);
}
```

该接口位于 `com.ultikits.ultitools.annotations`。仅当 Bean 的字段设置了 `saveBeforeRemove = true` 时才必须实现。自 v6.5.0 起，注册时会检查这项要求。

直接调用 `PlayerCacheManager.tryRegister(instance)` 时，若框架的缓存管理器不可用，该调用不执行任何操作。若管理器可用，遇到不受支持的缓存字段或缺少必需保存器时，会向调用者抛出 `PluginModuleException`。

::: warning 缓存校验失败
自 v7.2.0 起，字段类型不受支持或缺少 `PlayerCacheSaver` 时，UltiTools 会在模块执行 `registerSelf()` 或外部插件执行自动注册前拒绝加载。设置 `saveBeforeRemove = true` 时，Bean 必须实现 `PlayerCacheSaver`。
:::

缺少保存器时抛出 `PluginModuleException`（`ULTI-1001`），详情为 `@PlayerCache field '<field>' declared on <declaring class> requests saveBeforeRemove = true, but bean <bean class> does not implement PlayerCacheSaver`。自 v7.2.0 起，`<bean class>` 是插件作者编写的类，而不是生成的代理类。外部插件的[连接异常](./external-plugin-api#_3-连接与断开)包含诊断的首行，并保留原异常作为原因。

## 多个 Map

同一 Bean 有多个启用保存的字段时，每个字段调用一次，前一次调用失败也不例外。后续回调可能看到前面的字段已清理。如果一次回调会保存该 Bean 的全部状态，只为一个字段启用保存，或让保存可安全地重复执行。不同字段的回调并不是重试。

这里仅 `openInventories` 要求保存，回调也能读取 `scores`。同一 Bean 有两个或更多字段要求保存时，框架仍在 `NORMAL` 逐个字段保存并移除，在 `MONITOR` 再清理所有字段。两次移除都失败会记录两次警告。退出监听器需要读取条目时，请只给一个字段启用保存，并检查回调是否重复保存了其他字段的值。

<<< @/../examples/src/main/java/com/ultikits/docs/cache/GameService.java

## 使用要求

- 声明可变的 `Map<UUID, ?>`、`Map<?, UUID>` 或 `Set<UUID>`，在对应位置明确写 `UUID`。不支持原始集合类型或以通配符代替 `UUID`。
- 以 UUID 为键的 Map 移除该玩家的键，`Map<UUID, UUID>` 也如此。仅值为 UUID 的 Map 移除所有值等于该玩家 UUID 的条目。Set 移除 UUID 本身。
- 不支持的字段类型会抛出 `PluginModuleException`（`ULTI-1001`），异常原文为 `@PlayerCache field '<field>' on <declaring class> has an unsupported shape; PlayerCacheManager can only sweep Map<UUID, ?> (key-side), Map<?, UUID> (value-side), and Set<UUID>`。
- 模块的 `registerSelf()` 成功后，或独立 Paper 插件连接注册时，框架扫描容器中已有的单例。托管的 `@Service` 或扫描前通过 `registerSingleton(...)` 添加的对象可以被跟踪。只有 `registerType(...)` 不会把对象加入被跟踪的单例。外部插件断开连接时，也会先注销跟踪的 Bean，再关闭容器。
- 保存接口按实际 Bean 实例校验，而不是按声明字段的类校验。因此，实现了 `PlayerCacheSaver` 的子类可以继承启用保存的字段。
- 异步代码访问 Map 时，使用 `ConcurrentHashMap` 等线程安全集合。这不会使一连串缓存与数据库操作变成原子操作。

## 完整示例

<<< @/../examples/src/main/java/com/ultikits/docs/cache/TeleportPrefsService.java

## 两个玩家之间的请求 {#player-requests}

`@PlayerCache` 不适合传送、交易或好友请求。这类条目属于两个玩家，任何一方离开都应当移除，而该注解只为条目所属的那一个玩家清理。它也没有时限。

把请求放在你自己的一个 Bean 里。下面的写法在模块和[已连接的插件](./external-plugin-api)中都可用；模块需要启用[监听器自动注册](./auto-register)：

<<< @/../examples/src/main/java/com/ultikits/docs/requests/TeleportRequests.java

这个 Bean 遵循三条规则：

- 每个方法都先移除过期的请求，再做其他事。过期的请求不会被返回，也不会挡住新的请求，因此不需要清理任务。
- Bean 自己监听退出事件，并检查每个请求的双方。
- 所有调用都必须在服务器线程上执行，这样方法读取 Map 时不会有其他代码修改它。`incoming` 返回的是副本。在 `@RunAsync` 命令或其他工作线程中，先切换到 [`scheduler.global()`](./scheduled-tasks#调度器-api)。

这样，命令中的每个操作只需要一次调用。要拒绝或撤回请求，调用 `take` 后不执行该请求即可：

<<< @/../examples/src/main/java/com/ultikits/docs/requests/TeleportRequestCommand.java

始终把发出请求的玩家作为 `from`，把收到请求的玩家作为 `to`。在 `accept` 中，执行命令的玩家是 `to`，因此没有人能接受发给别人的请求。

其余规则取决于你的功能：

| 需要的规则 | 修改方式 |
|---|---|
| 每个接收者只能有一个未处理的请求 | `incoming(to)` 不为空时拒绝新请求。 |
| 反向请求视为接受 | 先调用 `take(to, from)`。返回 `true` 时按已接受处理，否则调用 `offer(from, to)`。 |
| 操作失败时保留请求 | 先检查 `incoming(to).contains(from)`，再执行操作，成功后才调用 `take`。这些步骤要在同一次处理方法调用中完成，中间不能等待 future。 |
| 玩家离开后保留请求 | 去掉 `onQuit`。请求仍会过期，因此执行操作前要检查双方是否在线。 |
| 请求过期时通知玩家 | 在这个 Bean 中再加一个 `@Scheduled(period = 20)` 方法调用 `dropExpired`，并在 `dropExpired` 中为每个被移除的请求发送消息。 |
| 重启后保留请求 | 存入[数据表](../essentials/data-storage)，截止时间使用 `System.currentTimeMillis()`。`System.nanoTime()` 的值在重启后没有意义。 |

卸载模块或断开插件连接时，未处理的请求会被丢弃。
