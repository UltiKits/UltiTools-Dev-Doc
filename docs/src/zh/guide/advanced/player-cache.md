# 玩家缓存

本页介绍自 v7.0.0 起适用的玩家缓存 API，概览见 [7.0.0 发布说明](../release-notes/7.0.0)。

`@PlayerCache` 在玩家退出时清理托管集合中的对应条目。它不负责载入数据，也不保证持久化。如果要为每名在线玩家载入一行已存储的数据，使用 [`PlayerDataService`](#player-data)（自 v7.10.0 起）。

## 基本用法

在托管的单例 Bean 中声明一个可变的 `Map<UUID, ?>` 字段，并添加 `@PlayerCache` 注解：

<<< @/../examples/src/main/java/com/ultikits/docs/cache/CooldownService.java

收到 `PlayerQuitEvent` 时，框架调用 `cooldowns.remove(playerUuid)`。框架不会在玩家加入时填充 Map，也不会从存储中载入数据；添加或读取条目的时机由 Bean 决定。

## 每名玩家一行已存储的数据 {#player-data}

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
- 如果玩家此时已经退出，该调度器不再接受任务，`thenAcceptAsync` 返回的 stage 会以 `RejectedExecutionException` 失败。如果这次修改从玩家那里扣除了什么，请处理这种情况，例如再调用一次 `change` 退还。
- 同一名玩家的调用按你调用的顺序执行。不要在函数里等待同一名玩家的另一次调用。
- 修改失败或以 `CONTENDED` 结束时，会记录一条警告，不会自动重试，future 也会给出这个结果。`CONTENDED` 表示其他写入者一直在修改这一行，可能是另一台服务器，也可能是通过 `DataOperator` 的写入。
- `change` 不会加入你已经打开的事务。

### 多台服务器共用一个数据库 {#player-data-servers}

内存中的副本看不到其他服务器的写入，也看不到你通过 `DataOperator` 做的写入。它适合用于显示和设置。必须准确的判断，例如玩家是否付得起，请放在传给 `change` 的函数里。`load(playerId)` 会重新读取这一行并替换副本。

### 卸载与停服 {#player-data-unload}

调用 `change` 时就会写入，所以结束时没有需要保存的内容。卸载模块和断开外部插件时，最多等待 10 秒，让已经调用的修改完成。停服时依次对每个模块和插件这样等待。到时仍未开始的修改会被丢弃并记录日志。此后 `load` 和 `change` 抛出 `RejectedExecutionException`，在 `@PreDestroy` 和 `unregisterSelf()` 中调用也是如此。

:::warning 在 JSON 存储上替换运行中的模块
存储类型为 `json` 时，不要通过 `PluginManager#register` 用来自另一个类加载器的副本替换运行中的模块：旧副本最后的修改可能丢失（[#1981](https://github.com/UltiKits/UltiTools-Reborn/issues/1981)）。请改为重启服务器。通过 `/upm` 安装的更新在重启时生效，不受影响。
:::

## 缓存已存储的数据

如果你需要支持 v7.10.0 之前的版本，或者一名玩家有多行数据，用 `@PlayerCache` 缓存已存储的数据。

`@PlayerCache` 的 Map 最适合用作存放在别处（例如数据库表）的数据的读缓存。通过缓存读取，每次修改在发生时就写入，玩家退出时由框架移除条目：

<<< @/../examples/src/main/java/com/ultikits/docs/cache/PlayerSettingsService.java

行的 ID 就是玩家的 UUID，因此每名玩家只能有一行。`setShowScoreboard` 在该行不存在时插入它，只写入发生变化的一列，再使缓存失效，让下次读取从存储载入。退出时不会写回缓存副本。见[在共享 MySQL 数据库上使用缓存](#在共享-mysql-数据库上使用缓存)。

请将带 `@Table` 的实体随所属模块打包。下文的 `PlaySessionEntity` 和 `TeleportPrefsEntity` 也一样。实体所有权与独立 Paper 插件的 API 见[实体注册](../essentials/data-storage#entity-registration)。

## 移除前保存

设置 `saveBeforeRemove = true` 并实现 `PlayerCacheSaver`，即可在移除前运行 `savePlayerData(playerUuid)`。它适用于仅存于内存、需要在退出时写入的状态，不适用于已存储行的缓存副本。

玩家加入本服务器的时间就是这类状态：没有任何已存储的行保存它。下面的服务在玩家退出时为已结束的会话追加一行新记录，不读取也不覆盖任何已存储的行：

<<< @/../examples/src/main/java/com/ultikits/docs/cache/PlaySessionService.java

卸载模块或停服时，框架先注销跟踪的 Bean，再关闭容器。注销不会清空集合，也不会调用 `savePlayerData`。示例使用独立的 `@PreDestroy` 方法，在容器关闭时写入仍在内存中的会话。不要依赖退出事件来保存这些会话。

退出处理器对每个已注册字段执行以下操作：
1. 若 `saveBeforeRemove = true`，调用 `savePlayerData(playerUuid)`，即使该字段为 `null` 或没有该玩家的条目。
2. 读取集合；集合不是 `null` 时，尝试移除该玩家的条目。

保存失败不影响随后的移除尝试。移除失败时，条目可能留在集合中。每个失败的操作都会记录一条带有异常或 `Error` 的 `WARNING`，其余字段和 Bean 继续处理。框架不会自动重试。以下日志在两种语言下均直接输出英文，尖括号表示运行时填入的值。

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

本例中只有 `openInventories` 触发回调。回调体只是保存逻辑的占位，不应假定执行时其他 Map 仍有该玩家的条目。每个字段独立清理。

例如，框架先处理 `scores` 时，等到为 `openInventories` 调用保存回调，玩家在 `scores` 中的条目已被移除。

<<< @/../examples/src/main/java/com/ultikits/docs/cache/GameService.java

## 使用要求

- 声明可变的 `Map<UUID, ?>`、`Map<?, UUID>` 或 `Set<UUID>`，在对应位置明确写 `UUID`。不支持原始集合类型或以通配符代替 `UUID`。
- 以 UUID 为键的 Map 移除该玩家的键，`Map<UUID, UUID>` 也如此。仅值为 UUID 的 Map 移除所有值等于该玩家 UUID 的条目。Set 移除 UUID 本身。
- 不支持的字段类型会抛出 `PluginModuleException`（`ULTI-1001`），异常原文为 `@PlayerCache field '<field>' on <declaring class> has an unsupported shape; PlayerCacheManager can only sweep Map<UUID, ?> (key-side), Map<?, UUID> (value-side), and Set<UUID>`。
- 模块的 `registerSelf()` 成功后，或独立 Paper 插件连接注册时，框架扫描容器中已有的单例。托管的 `@Service` 或扫描前通过 `registerSingleton(...)` 添加的对象可以被跟踪。只有 `registerType(...)` 不会把对象加入被跟踪的单例。外部插件断开连接时，也会先注销跟踪的 Bean，再关闭容器。
- 保存接口按实际 Bean 实例校验，而不是按声明字段的类校验。因此，实现了 `PlayerCacheSaver` 的子类可以继承启用保存的字段。
- 异步代码访问 Map 时，使用 `ConcurrentHashMap` 等线程安全集合。这不会使一连串缓存与数据库操作变成原子操作。

## 完整示例

<<< @/../examples/src/main/java/com/ultikits/docs/cache/TeleportRequestService.java

::: tip 退出清理
以 UUID 为键的 Map 按键清理。传送示例会移除退出玩家发出的请求，但如果该玩家只是其他请求的目标，注解不会移除那些请求。
:::
