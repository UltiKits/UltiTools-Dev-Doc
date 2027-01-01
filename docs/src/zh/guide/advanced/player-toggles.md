# 玩家开关 <Badge type="info" text="7.14+" />

有些功能应该让玩家自己决定开不开，例如计分板、自动出售。用 `PlayerToggles` 登记一个开关，UltiTools 会保存每名玩家的选择，并把所有开关放在一个设置页里，玩家用 `/settings` 打开。你不用写数据表、命令和界面。

模块和外部插件都可以用。

## 基本用法 {#基本用法}

登记一次，每次执行功能时问一下 `isOn`：

<<< @/../examples/src/main/java/com/ultikits/docs/toggles/BoardToggle.java#example

| `define` 的参数 | 含义 |
|---|---|
| `id` | 开关的名字，1 到 64 个 `a-z`、`0-9`、`_`、`-`。以后改了它，玩家以前的选择就没有了。同一个 `id` 登记两次会抛出 `IllegalStateException` |
| `name` | 设置页上显示的文字，说明打开以后有什么效果 |
| `byDefault` | 没选过的玩家用什么值。每次都会重新问，所以改了配置马上生效 |

`toggle.scoreboard` 是你的[语言文件](../essentials/messages#files)里的键，`MineConfig` 是你自己的[配置类](../essentials/config-file)。

::: warning UltiTools 不会替你打开或关闭功能
玩家改了选择，不会通知你的代码。每次执行或刷新时都要问 `isOn`。飞行这类一直有效的功能，也要定时检查，变成关以后自己取消。
:::

### 模块 {#模块}

在 `plugin.yml` 里写 `api-version: 71400`。见[按 API 级别选择版本](./module-versioning#按-api-级别选择版本)。

### 外部插件 {#外部插件}

组件里照常注入。在主类里，`connect` 之后再取：

<<< @/../examples/src/main/java/com/ultikits/docs/toggles/BoardPlugin.java#enable

## 还不知道玩家的选择时 {#unknown-choices}

UltiTools 在玩家登录时就读取他的选择，最多让登录等 2 秒。所以在 `PlayerJoinEvent` 里，一般已经可以用了。数据库很慢或读取失败时，玩家照样能进服，UltiTools 会在进服以后继续读。这段时间里 `isOn` 返回默认值。

答错会让玩家丢东西时，用 `whenUnavailable` 指定一个安全的答案：

<<< @/../examples/src/main/java/com/ultikits/docs/toggles/MineToggles.java#safe

安全的答案不一定是 `false`。自动出售应该关，自动上锁应该开。

`isOn` 只用于在线玩家。玩家不在线时，用 [`storedChoice`](#own-commands) 读取。

## 判断顺序 {#order}

从上往下，第一条符合的决定结果：

| 情况 | 结果 | `reason` |
|---|---|---|
| 玩家没有 `permission(...)` 里写的权限 | 关 | `NO_PERMISSION` |
| 服主把它固定为开或关 | 固定的值 | `FIXED` |
| 还不知道玩家的选择，或者服主写的值不对 | `whenUnavailable` 的值，没写就用默认值 | `UNAVAILABLE` |
| 玩家选过 | 玩家的选择 | `CHOSEN` |
| 玩家没选过 | 默认值 | `DEFAULT` |

玩家失去权限时，他的选择还保存着，重新有了权限就继续生效。

想告诉玩家某件事为什么没有发生，用 `reason`。以后可能增加新的原因，所以要写 `default`：

<<< @/../examples/src/main/java/com/ultikits/docs/toggles/MineToggles.java#reason

`isOn` 和 `reason` 只读内存，在任何线程上都可以频繁调用。开关设了权限时，在别的线程上调用是否安全，要看服务器用的权限插件。

## 设置页 {#settings-page}

`/settings` 列出玩家能改的所有开关，点「保存」以后才会存下来。服主固定的开关只显示文字，没有权限的开关不显示。

- 至少有一个开关在启动时就登记好，才会有这个命令。之后才登记的，要重启以后才有。
- 命令名被别的插件用了，就归那个插件，日志会写明。
- 设置页不知道你的规则。有的开关在某些时候不能改，例如战斗中，就不要登记在这里。

服主可以[改命令名、关掉设置页，或者固定某个开关](../server/player-features#settings-page)。

## 自己的命令 {#own-commands}

`choose` 保存一个选择，`storedChoice` 读取一个选择，离线玩家也可以。两者都返回 `CompletableFuture`：

<<< @/../examples/src/main/java/com/ultikits/docs/toggles/HideBoard.java#choose

- `choose` 不检查权限，也不管是谁调用的。要在你的命令里检查。
- 结果多半在异步线程上返回。要用 Bukkit API，先换到[玩家所在的线程](./scheduling/scheduler)。
- 失败时，不要说设置没有改。保存途中断开了连接，选择可能已经存下来了。请玩家稍后再看一次。

## 存储 {#storage}

只保存玩家做过的选择，没选过的玩家一直跟着你的默认值。模块卸掉以后，选择还会保留。

- 使用 `json` 存储时，选择最长 10 秒后才写进文件，这段时间里服务器崩溃会丢失。SQLite 和 MySQL 没有这个问题。
- 几台服务器共用一个 MySQL 数据库时，选择也共用。玩家在另一台服务器上改了以后，要重新进服或打开 `/settings` 才能在这一台看到。
- 数据表打不开时，你的模块照常启动，玩家的选择在修好之前都是未知的。
