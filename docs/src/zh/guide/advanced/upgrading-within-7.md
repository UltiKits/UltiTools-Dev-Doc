# 7.x 内升级

从一个 7.x 升级到更新的 7.x，通常不用改代码，也不用重新构建。本页列出要当心的变化。有些不报错，却会影响数据、权限或者玩家的物品。有些会让旧的 JAR 在服主换上新版 UltiTools 以后加载失败或报错。

找到你现在的版本，看它后面的每一行。每个版本的全部变化见[发布说明](../release-notes/7.18.0)。从 6.x 升级的，请看 [UltiTools 6.x 迁移](./upgrading-to-7)。

::: tip 用到新功能时
模块要提高 [`api-version`](./module-versioning#按-api-级别选择版本)，外部插件要[自己检查版本](./external-plugin-api#version-check)。只是换上新的 UltiTools，这两样都不用动。
:::

## 7.1.0 到 7.7.4 {#v7-1}

| 版本 | 检查什么 | 怎么做 |
|---|---|---|
| 7.1.0 | 外部插件里注入的 `Plugin` 变成了你自己的插件，数据目录和键都跟着变了 | 自己[搬旧数据](./upgrading-to-7#external-paper-plugins) |
| 7.1.0 | 外部插件里，带 `@Transactional` 或 `@ExceptionCatch` 的服务类如果是 `final`、`sealed` 或只有私有构造函数，`connect` 会失败 | 让类可以被继承，或者去掉注解 |
| 7.1.0 | UltiTools 停用以后，`UltiTools.getInstance()` 返回 `null`，`getEnv()` 和 `getPluginVersion()` 抛出 `IllegalStateException` | 停服时还可能运行的回调里，先检查 `getInstance()` |
| 7.2.0 | 配置类只在你自己的 JAR 里查找，别处的不再注册 | 把配置类放进自己的 JAR |
| 7.2.0 | 外部插件里带 `@ConditionalOnConfig` 的类，配置里的键不是 `true` 就不注册 | 检查配置文件里的键 |
| 7.2.0 | 外部插件里注入 `UltiTools` 类型的字段或参数，`connect` 会失败 | 改用 `Bukkit.getPluginManager().getPlugin("UltiTools")` |
| 7.3.0 | 在服务器线程以外调用 `UltiToolsAPI.disconnect(this)` 会抛出 `IllegalStateException`，什么都不释放 | 在 `onDisable` 里调用 |
| 7.6.0 | 卸载或断开时，查找还没创建的 Bean 会抛出 `ContainerException`，在 `@PreDestroy` 里也一样 | 提前取好要用的 Bean |
| 7.7.0 | 外部插件断开期间，`UltiToolsAPI.getBeanRegistry(this)` 会抛出 `IllegalStateException` | 断开之前取好 |
| 7.7.0 | 内嵌数据包的 `pack.mcmeta` 里有 `filter` 时，整个模块不加载 | 去掉 `filter`。要移除原版配方，用 `Bukkit.removeRecipe` |
| 7.7.0 | `@CmdExecutor` 和 `@CmdTarget` 写在你自己的组合注解里时，也会检查发送者类型。方法上的类型超出类上的范围，整个命令类不注册，日志报 `ULTI-4018` | 方法上只缩小范围 |
| 7.7.3 | 用 `PluginManager.register` 注册两个主类相同、版本也相同的模块，第二个会被拒绝，日志报 `ULTI-6021` | 给它们不同的主类 |
| 7.7.3 | 以前在 MySQL 上写坏的 `UUID` 数据，升级后不会自动修复 | 见 [7.7.3 发布说明](../release-notes/7.7.3) |

## 7.8.0 到 7.10.1 {#v7-8}

| 版本 | 检查什么 | 怎么做 |
|---|---|---|
| 7.8.0 | 用数字查 `String` 列，命中的行可能和以前不同 | 删除或修改之前，先用 `getAll` 看一眼命中哪些行 |
| 7.8.0 | MySQL 30 秒没有答复就报错，但写入可能已经成功 | 先核实，再重试 |
| 7.8.0 | SQLite 断电时可能丢掉最后几次写入 | 不能接受就把 `sqlite.synchronous` 改成 `FULL` |
| 7.9.0 | 两个 `@Bean` 方法的主名称相同时，模块不启动，外部插件连接失败，报 `ULTI-2004` | 改名或删掉一个，见[工厂方法](./ioc-container#factories) |
| 7.9.0 | 以前写进 MySQL `latin1` 表的字符可能已经损坏 | 备份后[手动修正](../release-notes/7.9.0#mysql-上-latin1-表中的字符) |
| 7.9.0 | 敏感命令注册得太晚，参数会写进磁盘上的日志 | 在启动时注册[敏感命令](./panel/sensitive-commands) |
| 7.10.0 | API 级别的算法变了。`getPluginVersion() >= 800` 在 7.10.0 上也成立 | 和 8.0.0 比较时写 `80000` |
| 7.10.0 | 模块 `plugin.yml` 里的 `permissions:` 开始生效。`default: true` 会把权限给所有玩家 | 逐条检查 |
| 7.10.0 | 大小写写错的枚举值，例如 `both`，现在会生效 | 升级前在日志里找枚举值的警告 |
| 7.10.0 | 设置的存储用不了时，UltiTools 不再启动 | 升级前确认 MySQL 能连上 |
| 7.10.0 | 配置类有自己的 `loadWarnings()`，或命令类有自己的 `refuseWhileOff(CommandContext)` 时，这个类加载失败，报 `IncompatibleClassChangeError` | 改名，重新编译，见[二进制兼容](./binary-compatibility#errors) |
| 7.10.0 | 两个命令类的根命令相同时，后注册的被拒绝，日志报 `ULTI-4017` | 合并两个类，或者改一个命令名 |
| 7.10.0 | 命令格式里既有参数 `<name>`，又有固定文字 `[name]` 时，会被拒绝 | 改掉固定文字 |
| 7.10.1 | `config.yml` 无法读取时，UltiTools 不再启动 | 升级前检查文件格式 |
| 7.10.1 | 保存 `NaN` 或无穷大的数，会抛出 `DataAccessException` | 保存之前用 `Double.isFinite` 检查 |

## 7.11.0 到 7.12.2 {#v7-11}

| 版本 | 检查什么 | 怎么做 |
|---|---|---|
| 7.11.0、7.12.0 | 已绑定 UltiCloud 的服务器，`file-read`、`file-write`、`commands` 和 `monitoring` 开关包含了更多操作，例如下载和上传文件 | 服主检查 `ultipanel.capabilities`，见[面板的权限与日志](../server/panel-access#switches) |
| 7.11.0 | 卸载时用 `DataOperator#modify` 退还东西，可能盖掉玩家刚刚的修改 | 改用 [`PlayerData#change`](./player-data#player-data-unload) |
| 7.11.0、7.12.0 | 框架占用了一批新的面板消息名称。用这些名称注册响应器会失败，报 `ULTI-7003` | 对照 [7.11.0](../release-notes/7.11.0#保留的面板消息名称) 和 [7.12.0](../release-notes/7.12.0#保留的面板消息名称) 的清单，换掉重名的 |
| 7.12.0 | 模块的 `plugin.yml` 里反复引用很大的 YAML 锚点，展开后超过 100,000 个值，模块不加载 | 这些值只写一次 |
| 7.12.1 | 新版本会换算已存的数据时，在运行中替换模块，旧副本最后会写回旧值 | 停服再更新 |
| 7.12.2 | `ignoreCancelled = true` 的点击监听器，不再收到框架箱子界面外的空点击 | 需要这些点击就去掉它 |
| 7.12.2 | 用代码保存设置时，如果会删掉文件里读不出来的条目，会抛出 `ConfigWriteRefusedException`，什么都不写 | 把 `getReason()` 显示给执行命令的人 |

## 7.13.0 到 7.19.0 {#v7-13}

| 版本 | 检查什么 | 怎么做 |
|---|---|---|
| 7.13.0 | 把数字设置改成 `Duration` 以后，旧配置里的数字会被忽略，用的是默认值 | 用 [`bareNumber`](../essentials/config/types#bare-numbers) 写明原来的单位 |
| 7.13.1 | 直接往框架的箱子界面里放物品，会被还原 | 改用 [`GridSession.update`](./ui/chest#update) |
| 7.13.1 | 用 `HttpDownloadUtils` 从自签名证书的服务器下载会失败 | 自己打开这个连接，单独设置证书 |
| 7.14.0 | 框架会建一张叫 `ultitools_player_toggles` 的表 | 你的表不要用这个名字 |
| 7.14.0 | 其他模块正在[保管玩家的背包](./player-holds)时，发给玩家的物品送不到 | 检查 `Delivery.undelivered()` |
| 7.14.0 | 降级以后，旧版本不认识正在保管的物品，玩家暂时拿不回来 | 先结束所有使用 `PlayerHolds` 的游戏，再正常停服，见[退回旧版本](../server/player-features#downgrade) |
| 7.14.1 | 用 `@SerializedName` 起了别名的列，原值现在能读出来 | 已经被覆盖的值回不来 |
| 7.16.0 | 确认界面可能没有回答就关掉了 | 先看 `isCompleted()`，再取 `value()` |
| 7.16.0 | 传给对话框的一段文字超过 65,535 字节时，对话框不显示 | 拆成几段 |
| 7.16.0 | 别人传来的选项列表可能是空的，这时退出按钮的序号是 `-1` | 先检查 `options().isEmpty()` |
| 7.17.0 | 查询条件、`update` 的新值里直接传 `Player`、`OfflinePlayer` 或实体，会抛出 `DataAccessException`，报 `ULTI-3007`。以前在 SQLite 上会存成一段没用的文字，`ne(player)` 还会匹配到所有玩家的行 | 改传 `getUniqueId()`，并检查以前存进去的行 |
| 7.18.0 | 对话框以 `UNSUPPORTED` 结束后，之前的界面一般还开着 | 要重新打开之前的界面时，先检查那个会话是不是还开着，见[对话框与菜单](./ui-service#unsupported) |
| 7.19.0 | 使用 JSON 时，字段改回以前的名字，或两个字段互换名字，升级函数里读到的是初始值。函数留下别的值时，步骤会停下 | 在函数里复制每一个这样的值，见[数据升级](../essentials/data/upgrades#upgrade-step-rules) |

## 没有 default 的 switch {#recompile}

框架会给枚举和接口加新的成员。你的代码如果对 `Text`、`Arg`、`Capability` 或 `UiIntent` 使用 `switch`，请加上 `default` 分支。没有它，旧的 JAR 遇到新成员时会抛出 `MatchException`，重新编译也通不过。

## 服主升级时 {#owners}

服主换 UltiTools 之前要做的事，见[更换 UltiTools](../server/modules#upgrade)。
