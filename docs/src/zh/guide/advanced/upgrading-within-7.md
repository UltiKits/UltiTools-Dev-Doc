# 7.x 内升级

从一个 7.x 升级到更新的 7.x，通常不用改代码，也不用重新构建。本页只列出要当心的变化：它们大多不报错，却会影响数据、权限或者玩家的物品。

找到你现在的版本，看它后面的每一行。每个版本的全部变化见[发布说明](../release-notes/7.16.0)。从 6.x 升级的，请看 [UltiTools 6.x 迁移](./upgrading-to-7)。

::: tip 用到新功能时
模块要提高 [`api-version`](./module-versioning#按-api-级别选择版本)，外部插件要[自己检查版本](./external-plugin-api#version-check)。只是换上新的 UltiTools，这两样都不用动。
:::

## 7.1.0 到 7.7.4 {#v7-1}

| 版本 | 检查什么 | 怎么做 |
|---|---|---|
| 7.1.0 | 外部插件里注入的 `Plugin` 变成了你自己的插件，数据目录和键都跟着变了 | 自己[搬旧数据](./upgrading-to-7#external-paper-plugins) |
| 7.2.0 | 配置类只在你自己的 JAR 里查找，别处的不再注册 | 把配置类放进自己的 JAR |
| 7.2.0 | 外部插件里带 `@ConditionalOnConfig` 的类，配置里的键不是 `true` 就不注册 | 检查配置文件里的键 |
| 7.7.3 | 以前在 MySQL 上写坏的 `UUID` 数据，升级后不会自动修复 | 见 [7.7.3 发布说明](../release-notes/7.7.3) |

## 7.8.0 到 7.10.1 {#v7-8}

| 版本 | 检查什么 | 怎么做 |
|---|---|---|
| 7.8.0 | 用数字查 `String` 列，命中的行可能和以前不同 | 删除或修改之前，先用 `getAll` 看一眼命中哪些行 |
| 7.8.0 | MySQL 30 秒没有答复就报错，但写入可能已经成功 | 先核实，再重试 |
| 7.8.0 | SQLite 断电时可能丢掉最后几次写入 | 不能接受就把 `sqlite.synchronous` 改成 `FULL` |
| 7.9.0 | 以前写进 MySQL `latin1` 表的字符可能已经损坏 | 备份后[手动修正](../release-notes/7.9.0#mysql-上-latin1-表中的字符) |
| 7.9.0 | 敏感命令注册得太晚，参数会写进磁盘上的日志 | 在启动时注册[敏感命令](./panel-integration#敏感命令) |
| 7.10.0 | API 级别的算法变了。`getPluginVersion() >= 800` 在 7.10.0 上也成立 | 和 8.0.0 比较时写 `80000` |
| 7.10.0 | 模块 `plugin.yml` 里的 `permissions:` 开始生效。`default: true` 会把权限给所有玩家 | 逐条检查 |
| 7.10.0 | 大小写写错的枚举值，例如 `both`，现在会生效 | 升级前在日志里找枚举值的警告 |
| 7.10.0 | 设置的存储用不了时，UltiTools 不再启动 | 升级前确认 MySQL 能连上 |
| 7.10.1 | `config.yml` 无法读取时，UltiTools 不再启动 | 升级前检查文件格式 |

## 7.11.0 到 7.12.2 {#v7-11}

| 版本 | 检查什么 | 怎么做 |
|---|---|---|
| 7.11.0、7.12.0 | 已绑定 UltiCloud 的服务器，`file-read`、`file-write`、`commands` 和 `monitoring` 开关包含了更多操作，例如下载和上传文件 | 服主检查 `ultipanel.capabilities`，见[面板集成](./panel-integration#capabilities-7-11) |
| 7.11.0 | 卸载时用 `DataOperator#modify` 退还东西，可能盖掉玩家刚刚的修改 | 改用 [`PlayerData#change`](./player-cache#player-data-unload) |
| 7.12.1 | 新版本会换算已存的数据时，在运行中替换模块，旧副本最后会写回旧值 | 停服再更新 |
| 7.12.2 | `ignoreCancelled = true` 的点击监听器，不再收到框架箱子界面外的空点击 | 需要这些点击就去掉它 |

## 7.13.0 到 7.16.0 {#v7-13}

| 版本 | 检查什么 | 怎么做 |
|---|---|---|
| 7.13.0 | 把数字设置改成 `Duration` 以后，旧配置里的数字会被忽略，用的是默认值 | 用 [`bareNumber`](../essentials/config-file#bare-numbers) 写明原来的单位 |
| 7.13.1 | 直接往框架的箱子界面里放物品，会被还原 | 改用 [`GridSession.update`](./ui-service#redrawing) |
| 7.14.0 | 框架会建一张叫 `ultitools_player_toggles` 的表 | 你的表不要用这个名字 |
| 7.14.0 | 其他模块正在[保管玩家的背包](./player-holds)时，发给玩家的物品送不到 | 检查 `Delivery.undelivered()` |
| 7.14.0 | 降级到更早的版本，会丢掉正在保管的物品 | 先结束所有使用 `PlayerHolds` 的游戏，再正常停服，见[降级](./player-holds#downgrades) |
| 7.14.1 | 用 `@SerializedName` 起了别名的列，原值现在能读出来 | 已经被覆盖的值回不来 |
| 7.16.0 | 确认界面可能没有回答就关掉了 | 先看 `isCompleted()`，再取 `value()` |
| 7.16.0 | 传给对话框的一段文字超过 65,535 字节时，对话框不显示 | 拆成几段 |
| 7.16.0 | 别人传来的选项列表可能是空的，这时退出按钮的序号是 `-1` | 先检查 `options().isEmpty()` |

## 重新编译时 {#recompile}

框架会给枚举和接口加新的成员。你的代码如果对 `Text`、`Arg`、`Capability` 或 `UiIntent` 使用 `switch`，请加上 `default` 分支。没有它，旧的 JAR 遇到新成员时会抛出 `MatchException`，重新编译也通不过。

## 服主升级时 {#owners}

服主换 UltiTools 之前要做的事，见[更换 UltiTools](../server/modules#upgrade)。
