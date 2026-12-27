# 玩家开关

自 v7.14.0 起，`PlayerToggles` 可以注册由每个玩家自己开关的选项，例如计分板或自动出售。框架保存玩家的选择，并把所有开关放在同一个设置页中，玩家用 `/settings` 打开。你不需要编写数据表、命令或界面。

## 基本用法

注入 `PlayerToggles`，注册一次开关，每次执行功能时询问它：

```java
package com.example.mine;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.services.PlayerToggle;
import com.ultikits.ultitools.services.PlayerToggles;
import com.ultikits.ultitools.text.Messages;
import org.bukkit.entity.Player;

@Service
public class BoardToggle {
    private final PlayerToggle board;

    public BoardToggle(PlayerToggles toggles, Messages messages, MineConfig config) {
        board = toggles.define("scoreboard", messages.text("toggle.scoreboard"), config::isScoreboardShown)
                .register();
    }

    public void refresh(Player player) {
        if (board.isOn(player)) {
            // Show or update the scoreboard.
        } else {
            // Hide it, if it is shown.
        }
    }
}
```

| `define` 的参数 | 含义 |
| --- | --- |
| `id` | 在你的模块或插件中标识这个开关，由 1 到 64 个 `a-z`、`0-9`、`_`、`-` 字符组成。以后改名，已保存的选择就不再生效 |
| `name` | 玩家在设置页看到的名称。请描述开关打开时的效果 |
| `byDefault` | 从未选择过的玩家使用的值。每次都会重新询问，因此配置中的值修改后立即生效 |

`toggle.scoreboard` 是你的[语言文件](../essentials/messages#语言文件)中的键，`MineConfig` 是你自己的[配置类](../essentials/config-file)。

::: warning 框架不会施加效果
答案变化时不会有任何回调。每次执行或刷新功能时都要询问 `isOn`，飞行这类持续效果也一样。答案变为关闭后，请自己移除效果。
:::

### 模块

请在模块的 `plugin.yml` 中声明 `api-version: 71400`。见[按 API 级别选择版本](./module-versioning#按-api-级别选择版本)。

### 外部插件

已连接插件的组件用同样的方式注入 `PlayerToggles`。插件主类也可以在 `connect` 返回之后获取这个服务：

```java
package com.example.myplugin;

import com.ultikits.ultitools.api.UltiToolsAPI;
import com.ultikits.ultitools.services.PlayerToggle;
import com.ultikits.ultitools.services.PlayerToggles;
import com.ultikits.ultitools.text.Messages;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class MyPlugin extends JavaPlugin {
    private PlayerToggle board;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        UltiToolsAPI.connect(this);
        PlayerToggles toggles = UltiToolsAPI.getBeanRegistry(this).getBean(PlayerToggles.class);
        Messages messages = UltiToolsAPI.getBeanRegistry(this).getBean(Messages.class);
        board = toggles.define("scoreboard", messages.text("toggle.scoreboard"),
                () -> getConfig().getBoolean("scoreboard", true)).register();
    }

    public boolean showsBoard(Player player) {
        return board.isOn(player);
    }

    @Override
    public void onDisable() {
        UltiToolsAPI.disconnect(this);
    }
}
```

服务器需要安装 UltiTools 7.14.0 或更高版本。

## 未知的选择 {#unknown-choices}

数据库无法读取时，玩家的选择是未知的，此时 `isOn` 返回你的默认值。如果开关只影响玩家看到的内容，这样没有问题。如果答错会让玩家损失物品或金钱，必须用 `whenUnavailable` 指定安全的答案：

```java
package com.example.mine;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.services.PlayerToggle;
import com.ultikits.ultitools.services.PlayerToggles;
import com.ultikits.ultitools.text.Messages;

@Service
public class MineToggles {
    private final PlayerToggle autoSell;
    private final PlayerToggle autoLock;

    public MineToggles(PlayerToggles toggles, Messages messages, MineConfig config) {
        // A sold item is gone, so do not sell while the choice is unknown.
        autoSell = toggles.define("auto-sell", messages.text("toggle.auto-sell"), config::isAutoSell)
                .permission("mine.autosell")
                .whenUnavailable(false)
                .register();
        // An unlocked chest can be emptied, so lock it while the choice is unknown.
        autoLock = toggles.define("auto-lock", messages.text("toggle.auto-lock"), config::isAutoLock)
                .whenUnavailable(true)
                .register();
    }

    public PlayerToggle autoSell() {
        return autoSell;
    }

    public PlayerToggle autoLock() {
        return autoLock;
    }
}
```

安全的答案不一定是 `false`。自动出售应当关闭，自动上锁应当打开。

框架在玩家登录过程中读取选择，因此 `PlayerJoinEvent` 的监听器通常能得到玩家自己的选择。读取最多让登录延迟两秒，不会拒绝玩家进入。在以下情况下，选择要到进服后读取完成时才知道，在此之前是未知的：

- 读取超过两秒。
- 同时有非常多的玩家登录。
- 从登录到进服超过十分钟，例如正在下载资源包。
- 注册第一个开关时玩家已经在线。

`isOn` 用于在线玩家。玩家离开后，选择同样是未知的。离线玩家请使用 `storedChoice`。

## 判断顺序 {#order}

由第一条符合的情况决定：

| 情况 | 答案 | `reason` |
| --- | --- | --- |
| 玩家没有 `permission(node)` 指定的权限 | 关 | `NO_PERMISSION` |
| 服主在 `config.yml` 中把这个开关固定为 `on` 或 `off` | 固定的值 | `FIXED` |
| 选择未知，或服主固定的值不是 `on`、`off` | `whenUnavailable`，未设置时为默认值 | `UNAVAILABLE` |
| 玩家选择过 | 玩家的选择 | `CHOSEN` |
| 玩家从未选择 | 默认值 | `DEFAULT` |

玩家失去权限期间，选择仍然保存，重新获得权限后继续生效。服主固定为打开的开关，对没有相应权限的玩家仍然是关闭的。

`reason(player)` 可以用来说明某件事为什么没有发生。以后可能增加新的原因，因此 `switch` 要写 `default`：

```java
switch (autoSell.reason(player)) {
    case NO_PERMISSION -> messages.sendPath(player, "auto-sell.no-permission");
    case FIXED -> messages.sendPath(player, "auto-sell.fixed");
    case UNAVAILABLE -> messages.sendPath(player, "auto-sell.try-later");
    default -> messages.sendPath(player, "auto-sell.off");
}
```

`isOn` 和 `reason` 只读取内存，可以在任意线程调用，每破坏一个方块调用一次也没有问题。如果开关设置了权限，在其他线程上调用是否安全取决于服务器的权限插件。

## 设置页 {#settings-page}

`/settings` 显示玩家可以修改的所有开关，前面带有模块名或插件名。服主固定的开关显示为文字，没有权限的开关不显示。玩家点击「保存」时才会存储选择。

- 只有在启动期间设置命令时已经注册了开关，这个命令才存在。如果第一个开关在那之后才注册，命令要到下次重启后才出现。
- 如果其他插件已经使用这个命令名，由对方保留，日志会写明是谁。服主可以改用别的名称。
- 设置页不了解你自己的规则。如果某个开关在特定时候不能改变（例如战斗中），请不要注册它。

服主在框架 `config.yml` 的 `player-settings` 下可以给设置页改名、关闭设置页，或替所有有权限使用的玩家固定某个开关。启动日志会列出完整编号，例如 `module:MyMine/scoreboard` 和 `plugin:MyPlugin/scoreboard`。

## 自己的命令 {#own-commands}

`choose` 存储一个选择，可以在你自己的命令中使用；`storedChoice` 读取一个选择。两者也适用于离线玩家，都返回 `CompletableFuture`：

```java
board.choose(player.getUniqueId(), false).whenComplete((done, failure) -> {
    if (failure == null) {
        messages.sendPath(player, "board.hidden");
    } else {
        messages.sendPath(player, "board.not-changed");
    }
});
```

- `choose` 不检查权限，也不检查是谁发起的。请在你的命令中检查这两项。
- 如果玩家在线，`isOn` 在 future 完成之前就已经知道新的选择。
- future 通常在异步线程上完成。如果数据表没有打开，它返回时就已经失败，你的回调在调用线程上运行。使用 Bukkit API 之前，请先切换到[调度上下文](./scheduled-tasks#调度器-api)。
- 失败时，请告诉玩家设置没有改动。如果连接在写入过程中断开，选择仍有可能已经存储。

## 存储 {#storage}

选择保存在所配置[存储](../essentials/data-storage)的 `ultitools_player_toggles` 表中，框架在注册第一个开关时创建它。只存储玩家做过的选择。从未选择的玩家使用你的默认值，默认值改变后也随之改变。

- 选择按名称归属于你的模块或插件，未安装期间仍然保留。
- 使用 SQLite 和 MySQL 时，future 完成后，选择不会因服务器崩溃而丢失。使用 JSON 时，它随下一次周期落盘写入磁盘（`datasource.flushRate`，默认 10 秒）。
- 共用一个 MySQL 数据库的服务器共享这些选择。同时在两个服务器上在线的玩家，打开 `/settings`、重新进服或调用 `storedChoice` 之后才能看到另一个服务器上的选择。
- 如果数据表无法打开，你的模块或插件仍会启动，选择在之后某次尝试成功之前是未知的。框架会在 5 到 60 秒后重试。
- 重复注册同一个 `id` 会抛出 `IllegalStateException`。`id` 含有其他字符时会抛出 `IllegalArgumentException`。
