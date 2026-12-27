# 背包保管

自 v7.14.0 起，`PlayerHolds` 在一局游戏期间替玩家保管背包和经验，结束后原样归还。玩家退出、服务器崩溃或停止、你的模块或插件卸载之后，东西同样会还给玩家。你不需要编写文件、数据表或恢复代码。

```java
holds.take(player, Part.INVENTORY, Part.EXPERIENCE); // refuses, or takes everything
player.getInventory().addItem(new ItemStack(Material.WOODEN_SWORD));
// ... the game ...
holds.giveBack(player); // every slot and the experience are as before
```

## 基本用法

注入 `PlayerHolds`，游戏开始时调用 `take`，结束时调用 `giveBack`：

```java
package com.example.arena;

import com.ultikits.ultitools.abstracts.command.BaseCommandExecutor;
import com.ultikits.ultitools.annotations.command.CmdExecutor;
import com.ultikits.ultitools.annotations.command.CmdMapping;
import com.ultikits.ultitools.annotations.command.CmdSender;
import com.ultikits.ultitools.annotations.command.CmdTarget;
import com.ultikits.ultitools.services.PlayerHolds;
import com.ultikits.ultitools.services.PlayerHolds.Part;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

@CmdExecutor(alias = {"arena"}, permission = "arena.play", description = "Play in the arena")
@CmdTarget(CmdTarget.CmdTargetType.PLAYER)
public class ArenaCommand extends BaseCommandExecutor {
    private final PlayerHolds holds;

    public ArenaCommand(PlayerHolds holds) {
        this.holds = holds;
    }

    @CmdMapping(format = "join")
    public void join(@CmdSender Player player) {
        if (holds.isHeld(player)) {
            return; // already in the game: take would return normally, and the sword would be given again
        }
        // Check everything else first, such as a free place. This line refuses or succeeds completely.
        holds.take(player, Part.INVENTORY, Part.EXPERIENCE);
        player.getInventory().addItem(new ItemStack(Material.WOODEN_SWORD));
    }

    @CmdMapping(format = "leave")
    public void leave(@CmdSender Player player) {
        holds.giveBack(player);
    }

    @Override
    protected void handleHelp(CommandSender sender) { }
}
```

| 方法 | 作用 |
| --- | --- |
| `take(player, parts...)` | 保管指定的部分并清空它们；无法保管时抛出 [`Refusal`](#refusals)，不做任何改动 |
| `giveBack(player)` | 归还全部内容。如果你不再保管该玩家的任何东西，返回 `true` |
| `isHeld(player)` | 你是否正在保管该玩家的东西 |

| 部分 | 保管的内容 |
| --- | --- |
| `INVENTORY` | 所有槽位，包括盔甲和副手。之后背包为空 |
| `EXPERIENCE` | 等级、进度和总经验。之后三者都为零 |

- 请在一次调用中写出所有部分。如果你已经保管了这些部分，`take` 正常返回，最初的原件不变。如果之后的代码只能执行一次，请先检查 `isHeld`。如果只保管了其中一部分，抛出 `IllegalStateException`。
- 保管背包时，`take` 会先关闭玩家打开的界面，光标上和合成格中的物品随之回到背包。`giveBack` 同样会关闭界面。
- 所有方法都要在服务器线程上调用，在其他线程上调用会抛出 `IllegalStateException`。
- 生命值、药水效果、游戏模式、末影箱和所在位置不在保管范围内。

### 模块

请在模块的 `plugin.yml` 中声明 `api-version: 71400`。见[按 API 级别选择版本](./module-versioning#按-api-级别选择版本)。

### 外部插件

已连接插件的组件以同样的方式注入 `PlayerHolds`。主类可以在 `connect` 返回后获取它：

```java
package com.example.arenaplugin;

import com.ultikits.ultitools.api.UltiToolsAPI;
import com.ultikits.ultitools.services.PlayerHolds;
import com.ultikits.ultitools.services.PlayerHolds.Part;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class ArenaPlugin extends JavaPlugin {
    private PlayerHolds holds;

    @Override
    public void onEnable() {
        UltiToolsAPI.connect(this);
        holds = UltiToolsAPI.getBeanRegistry(this).getBean(PlayerHolds.class);
    }

    public void startGame(Player player) {
        holds.take(player, Part.INVENTORY, Part.EXPERIENCE);
    }

    public void endGame(Player player) {
        holds.giveBack(player);
    }

    @Override
    public void onDisable() {
        UltiToolsAPI.disconnect(this);
    }
}
```

请声明 `depend: [UltiTools]`，使你的插件先于 UltiTools 停用。服务器需要安装 UltiTools 7.14.0 或更高版本。

## 游戏期间得到的东西 {#void}

归还会替换背包和经验，不会合并。玩家在此期间得到的一切都作废，包括投票奖励、`/give` 的物品和捡到的东西。因此，`PlayerHolds` 不适合需要保留所得的场景，例如登录界面或管理模式。

奖品请用 [`OwedItems`](../essentials/items#owed-items) 发放，它会等到玩家拿回自己的背包后再送达：

```java
owed.give(winner.getUniqueId(), List.of(new ItemStack(Material.DIAMOND, 3)), "arena prize");
holds.giveBack(winner);
```

物品也可能离开游戏。如果不允许，请阻止玩家丢弃物品，以及把物品放进末影箱和其他容器。

你保管背包期间，其他模块和插件的发放会等待，或计为未送达：

| 发放方式 | 结果 |
| --- | --- |
| 任何所有者的 `OwedItems` | 保持 `WAITING`，归还后送达 |
| 其他所有者的 `UiService.deliver` 和 `canDeliver` | 所有物品都计为未送达，`canDeliver` 返回 `false` |
| 其他所有者的容器归还物品 | 交给该容器的未送达处理器 |
| 你自己的 `deliver` 和容器 | 物品放进游戏中的背包，随它一起作废 |

## 在事件中调用 {#events}

在 `PlayerInteractEvent`、`PlayerInteractEntityEvent` 和 `PlayerInteractAtEntityEvent` 中，先调用 `setCancelled(true)`，再调用 `take` 或 `giveBack`。否则服务器会用错的物品做完这次交互。

在其他与物品或打开的界面有关的事件中，例如丢弃、放置、食用、射击、拾取、点击、拖拽和关闭，请在下一 tick 再调用 `take` 或 `giveBack`。如果事件不应生效，还要取消它。否则服务器可能用错的背包做完这个事件，取消之后也一样。

```java
package com.example.arena;

import com.ultikits.ultitools.annotations.EventListener;
import com.ultikits.ultitools.exceptions.Refusal;
import com.ultikits.ultitools.scheduling.Scheduler;
import com.ultikits.ultitools.services.PlayerHolds;
import com.ultikits.ultitools.services.PlayerHolds.Part;
import com.ultikits.ultitools.text.Messages;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;

@EventListener
public class ArenaListener implements Listener {
    private final PlayerHolds holds;
    private final Messages messages;
    private final Scheduler scheduler;
    private final ArenaMap map;

    public ArenaListener(PlayerHolds holds, Messages messages, Scheduler scheduler, ArenaMap map) {
        this.holds = holds;
        this.messages = messages;
        this.scheduler = scheduler;
        this.map = map;
    }

    @EventHandler
    public void onSign(PlayerInteractEvent event) {
        if (!map.isJoinSign(event.getClickedBlock())) {
            return;
        }
        event.setCancelled(true); // before take or giveBack
        try {
            holds.take(event.getPlayer(), Part.INVENTORY, Part.EXPERIENCE);
        } catch (Refusal refusal) {
            messages.send(event.getPlayer(), refusal.getText());
        }
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        if (!holds.isHeld(player)) {
            return;
        }
        event.setCancelled(true); // nothing leaves the arena
        if (event.getItemDrop().getItemStack().getType() == Material.BARRIER) {
            // Dropping the exit item ends the game, on the next tick.
            scheduler.entity(player).run(() -> holds.giveBack(player));
        }
    }
}
```

`ArenaMap` 代表你自己的组件，它知道场地中的各个位置。

## 归还的时机 {#give-back}

| 情况 | 玩家何时拿回全部东西 |
| --- | --- |
| 你调用 `giveBack` | 立即 |
| 你为死亡状态的玩家调用 `giveBack` | 重生时。`giveBack` 返回 `false` |
| 玩家退出 | `PlayerQuitEvent` 的最后阶段，在服务器保存玩家数据之前 |
| 你的模块卸载或启动失败，或你的插件被停用或断开连接 | 下一 tick |
| 服务器停止 | 所有模块和插件结束之后，服务器保存玩家数据之前 |
| 服务器崩溃 | 玩家下次进服时，即使你的模块或插件已不再安装 |

你自己的清理代码先运行。优先级低于 `MONITOR` 的退出监听器、`onUnregister()`、`@PreDestroy` 和 `onDisable()` 可以照常清空背包，因为那时仍是游戏中的背包。它们可以调用 `giveBack`，也可以交给框架处理。不要在 `MONITOR` 优先级的退出监听器中清空背包。

### 死亡 {#deaths}

死亡不会结束保管，玩家重生后仍在游戏中。如果死亡应当结束游戏，请在死亡事件中调用 `giveBack`：

```java
@EventHandler
public void onDeath(PlayerDeathEvent event) {
    if (holds.isHeld(event.getPlayer())) {
        event.getDrops().clear(); // the items of the game stay in the game
        event.setDroppedExp(0);
        holds.giveBack(event.getPlayer()); // false: the hand-back follows on the respawn
    }
}
```

示例适用于同时保管两个部分的情况。如果只保管其中一个部分，请只清除相应的掉落物或经验，因为另一个部分属于玩家自己。

### 模块的新版本 {#new-versions}

保管按名称归属于你的模块或插件。因此，替换正在运行的模块后，新版本仍然保管着旧版本收走的东西，不会归还给任何玩家。你的代码启动时，请用 `isHeld` 检查一遍在线玩家，对不再继续的游戏逐个调用 `giveBack`。

### 崩溃 {#crashes}

原件与背包一起存放在玩家自己的存档文件中。崩溃后，文件中是 `take` 之前或之后的状态，不会只有一半。玩家进服时拿回自己的东西，早于 `PlayerJoinEvent` 中优先级高于 `LOWEST` 的监听器。

归还的只有东西。框架不会移动玩家，因此请把在你的场地内进服的玩家送走。下面的组件同时处理这两种情况：

```java
package com.example.arena;

import com.ultikits.ultitools.annotations.EventListener;
import com.ultikits.ultitools.annotations.PostConstruct;
import com.ultikits.ultitools.services.PlayerHolds;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

@EventListener
public class ArenaRecovery implements Listener {
    private final PlayerHolds holds;
    private final ArenaMap map;

    public ArenaRecovery(PlayerHolds holds, ArenaMap map) {
        this.holds = holds;
        this.map = map;
    }

    /** A replaced version may have left players in a game that this version does not continue. */
    @PostConstruct
    public void endOldGames() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (holds.isHeld(player)) {
                holds.giveBack(player);
                player.teleportAsync(map.lobby());
            }
        }
    }

    /** After a crash the player has their own things again, but still stands in the arena. */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (map.contains(event.getPlayer().getLocation())) {
            event.getPlayer().teleportAsync(map.lobby());
        }
    }
}
```

## 拒绝 {#refusals}

如果无法安全保管，`take` 不做任何改动，并抛出带有玩家提示的 `Refusal`。在命令和菜单按钮中，框架会[显示这段文字](./exception-handling#refusals)。在事件监听器和定时任务中，请自行捕获并发送 `getText()`。

| 原因 | 玩家看到的提示 |
| --- | --- |
| 其他模块或插件正在保管该玩家的东西 | 现在不行：`<owner>` 还替你保管着东西，先从那边退出来。 |
| 玩家处于死亡状态 | 你现在是死亡状态，不能这样做。 |
| 光标上或打开的界面中的物品放不进背包 | 你手上拿着的或打开的界面里的东西放不进背包，先腾出位置。 |
| 某件物品无法存储 | 背包第 `<slot>` 格的东西没法安全保管，先放进箱子里。 |
| 服务器不保存该玩家的数据，例如 `spigot.yml` 中设置了 `players.disable-saving: true` | 现在不行：服务器没有保存你的背包，请告诉管理员。 |
| 已存储的保管记录[无法读取](#unreadable) | 你的东西还在，但没能还给你。东西没有丢，请找管理员。 |

同一时间只能有一个所有者保管某个玩家的东西。同一模块的两个游戏共用一份记录：其中一个归还后，另一个也不再保管任何东西。

## 自己的容器 {#containers}

你的 [`SlotContainer`](./ui-service) 归还给被保管玩家的物品会放进游戏中的背包，并随它一起作废。如果容器中有玩家在游戏之前就拥有的东西，请先结束容器，再调用 `take`。

容器也可能比游戏存在得更久，例如队伍共用的箱子。你保管背包期间玩家放进去的物品，在游戏结束后不再属于该玩家。容器结束时，它的未送达处理器会收到这些物品，对应的 UUID 是 `00000000-0000-0000-0000-000000000000`。请在那里丢弃它们：

```java
package com.example.arena;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.services.OwedItems;
import com.ultikits.ultitools.ui.ContainerSpec;
import com.ultikits.ultitools.ui.Disposition;
import com.ultikits.ultitools.ui.UndeliveredHandler;
import java.util.UUID;

@Service
public class TeamChests {
    private static final UUID NOBODY = new UUID(0, 0);

    private final OwedItems owed;

    public TeamChests(OwedItems owed) {
        this.owed = owed;
    }

    public ContainerSpec teamChest() {
        UndeliveredHandler keep = owed.handler("team chest");
        return ContainerSpec.storage(27)
                .disposition(Disposition.RETURN_TO_CONTRIBUTORS)
                .endWhenUnviewed(false)
                .undelivered((player, items) -> {
                    if (!player.equals(NOBODY)) { // Items of a finished game belong to nobody: discard them.
                        keep.undelivered(player, items);
                    }
                })
                .build();
    }
}
```

如果不做这项检查，`owed.handler` 会存下一条不属于任何玩家的记录，并在日志中给出警告。

## 存储 {#storage}

保管记录以 `ultitools:player_hold` 存放在玩家的持久数据中。没有数据表、配置项或命令。没有代码调用 `take` 的服务器不会存储任何内容。

### 无法读取的记录 {#unreadable}

记录可能已损坏，也可能由更新版本的 UltiTools 或 Minecraft 写入。此时框架既不改动记录，也不改动背包。玩家每次进服时，框架都会提示玩家，并记录一行 `SEVERE` 日志，写明该玩家的存档文件；对该玩家调用 `take` 会被拒绝。没有命令可以移除这样的记录。日志会告诉服主该怎么做：重新使用较新的版本，或停服后从备份恢复该文件。

### 降级 {#downgrades}

服务器退回 7.14.0 之前的版本时，请先结束所有游戏，再正常停服。旧版本不认识保管记录，玩家在那里会继续使用游戏中的背包。重新运行 7.14.0 或更高版本并且玩家进服后，玩家自己的东西会替换那时拥有的一切。

## 已知限制 {#limitations}

- 替换整个背包、清除玩家持久数据或在服务器之间同步背包的其他插件不了解保管记录。把玩家送往其他服务器之前，请先归还。如果每个世界有各自的背包，请先传送再保管，先归还再传送。
- 如果其他插件恰好在归还时从服务器线程以外调用 `Player#saveData()`，存档文件可能缺少物品，直到下一次保存。在那次保存之前崩溃，这些物品会丢失。
- 其他插件的界面之后归还的物品，会放进玩家当时的背包。
- 没有声明 `depend: [UltiTools]` 的插件可能在 UltiTools 之后停用。那时东西已经全部归还，因此它不能在 `onDisable()` 中清空背包。
- 背包中的数据越多，`take` 在服务器线程上所需的时间越长。装满成书的潜影盒占满背包时，可能需要一秒或更久。
