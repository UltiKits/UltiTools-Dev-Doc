# 玩家、实体与区块选择

::: info 自 v7.6.0 起（实验性）
选择 API 可能在 7.x 的任意次版本中变更或移除。升级前请查阅兼容性说明。
:::

选择 API 用于查询 Bukkit 对象，也可筛选、限制数量或捕获查询结果。模块作者和外部 `JavaPlugin` 开发者都使用 `com.ultikits.ultitools.selection` 中的同一套类。[外部插件](./external-plugin-api)需要声明对 UltiTools 的依赖，但仅使用选择 API 时不需要调用 `UltiToolsAPI.connect(this)`。这些查询不依赖容器或已注册的连接。

## 查询入口

| 查询 | 结果 |
| --- | --- |
| `Players.online()` | `Bukkit.getOnlinePlayers()` 当前返回的玩家，按名称（不区分大小写）及 UUID 排序。 |
| `Players.near(location, radius)` | 同一世界内三维半径范围中的在线玩家，按距离及 UUID 排序。 |
| `Players.visibleTo(viewer)` | 自 v7.10.0 起，返回观看者能看到的在线玩家，顺序与 `online()` 相同。观看者是玩家时，结果包含其本人，不包含对其隐藏的玩家（例如被隐身插件隐藏）。控制台和其他发送者能看到所有人。观看者离线时结果为空。 |
| `Entities.near(location, radius)` | 同一世界内三维半径范围中的已加载实体，包含玩家，按距离及 UUID 排序。 |
| `Entities.type(type)` / `Entities.inWorld(world)` | 指定类型或指定世界中的已加载实体，按 UUID 排序。 |
| `Chunks.inRadius(location, radius)` | 包含该位置的区块周围方形范围内的已加载区块，按距离平方、X、Z 排序。查询不会加载区块。 |

半径为零时，玩家和实体必须与查询位置完全重合，区块查询则只匹配包含该位置的区块。实时选择每次执行取结果的操作时都会重新查询，`filter` 和 `limit` 在求值时按调用顺序应用。例如，只取前五个匹配项时，应先筛选再限制数量。

自 v7.7.0 起，`Entities.near` 也会纳入恰好位于半径边界、碰撞箱为一个点的实体。查询仍按实体位置判断是否在半径内，结果顺序不变。

自 v7.8.0 起，未设上限的 `Players` 和 `Entities` 实时查询可以先筛选再排序。`exists()` 找到匹配项就返回，`count()` 无需排序。`first()` 扫描一遍，找到匹配项后只对能排在它前面的候选项判断条件。条件的调用顺序可能改变，次数可能增减，请保持条件无副作用。`forEach` 仍按结果顺序逐项判断，匹配就立即执行动作。`limit(n)` 也按结果顺序判断，该阶段接收 n 个匹配项后就停止。

## 线程归属与快照

执行实时查询或通过句柄访问解析出的对象时，必须在拥有所查询世界和实体的线程上调用；在 Paper 上，该线程就是服务器线程。UltiTools 目前不声明支持 Folia。将来若声明支持 Folia，只放宽实现，不改变这条线程归属契约。

在该线程上调用 `snapshot()` 可以捕获当前结果集合，调用 `first()` 则最多捕获一个结果。可以用 `toOptional()` 或 `orElse(fallback)` 处理 `first()` 的空结果，后备值可以是 `null`。与快照或单项选择不同，`Players.of(uuid)` 或 `Entities.of(uuid)` 返回的句柄会在每次访问时重新解析当前对象。

快照和单项选择可以从其他线程读取，但其中仍然是实时 Bukkit 对象的引用。这并不使对象、访问对象的筛选条件或回调具备线程安全性。如果后台工作需要对象状态，请先在拥有对象的线程上捕获普通数据。

## 示例

两个方法都应在服务器线程调用。第一个方法向附近拥有 `vip` 权限的玩家发消息。第二个方法在传入的执行器上报告已捕获的数量，不在该线程访问玩家对象。

```java
import java.util.concurrent.Executor;
import java.util.logging.Logger;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import com.ultikits.ultitools.selection.Players;
import com.ultikits.ultitools.selection.SnapshotSelection;

public final class SelectionExamples {
    public static void greetNearbyVips(Location anchor) {
        Players.near(anchor, 10)
                .filter(player -> player.hasPermission("vip"))
                .forEach(player -> player.sendMessage("Hello!"));
    }

    public static void reportNearbyCount(Location anchor, Executor executor, Logger logger) {
        SnapshotSelection<Player> nearby = Players.near(anchor, 10).snapshot();
        executor.execute(() -> logger.info("Nearby players at capture: " + nearby.count()));
    }
}
```
