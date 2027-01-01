# 重载配置

服主改完文件，执行 `/ul reload`，新的设置就生效，不用重启服务器。你要做的是：每次用到设置时都从配置对象读取，并在重载后更新自己提前算好的数据。

## 提供重载命令 {#reload-command}

服主可以用这些命令，你不写代码也有：

| 命令 | 重载什么 |
|---|---|
| `/ul reload` | 框架自己的设置、全部模块、已连接的外部插件 |
| `/ul reload <名称>` | 一个模块，或一个已连接的外部插件 |

想在自己的命令里提供同样的功能，调用 `reloadAndReply` <Badge type="info" text="7.10+" />：

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/SpawnCommand.java#reload

它用发送者的语言回复结果。重载失败时也回复，不抛异常。

| | 模块 | 外部插件 |
|---|---|---|
| 重载并回复 | `module.reloadAndReply(sender)` | `UltiToolsAPI.reloadAndReply(this, sender)` |
| 自己写回复 | `module.reloadWithReport()` | `UltiToolsAPI.reload(this)` |

自己写回复的两个方法返回 `ReloadReport`。`isPartial()` 表示有一部分没生效，`getPartialReasons()` 列出原因。它们失败时会记录日志并抛出异常，你要捕获它。

::: warning 不要给重载命令加 @RunAsync
重载只能在服务器线程上做。在别的线程上调用时不会重载任何东西，只写一条警告日志，报告里是部分完成。
:::

改了 JAR 文件要重启服务器，重载不会换上新的代码。

## 重载后更新自己的数据 <Badge type="info" text="7.10+" /> {#hooks}

先考虑不留副本：直接从配置对象读取，就不需要下面的注解。需要提前算好索引、或重新打开界面时，在 Bean 的方法上加注解：

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/ReplyIndex.java#hooks

同一个方法加上 `@PostConstruct`，启动时也会运行一次。

| | `@OnConfigChange(配置类.class)` | `@OnReload` |
|---|---|---|
| 执行 `/ul reload` 或上面的任何一种重载 | 运行一次，即使值没有变 | 运行一次 |
| 面板修改了这个配置（只限模块） | 运行 | 不运行 |
| 代码对这个配置调用 `reload()` | 运行 | 不运行 |
| 启动，或用命令写入 | 不运行 | 不运行 |
| 方法的参数 | 没有 | 没有，或一个 `ReloadReport` |

- 方法不能是静态的，要返回 `void`，可以是私有的。写错时模块不加载。
- 只对单例 Bean 有效。模块主类用 `onReload()`，不能用这两个注解。
- 方法抛出异常时，日志里有一条警告，其他方法照常运行，这次重载算部分完成。
- 不要在 `@OnConfigChange` 里重载它自己的配置。

也可以用 `config.addChangeListener(...)`。它会一直保留到你移除它，所以只在 `@PostConstruct` 里加一次。

## 重载的顺序 {#order}

![重载的顺序：重读配置文件，更新绑定的时间和开关，重读语言文件，运行 OnConfigChange 方法，运行 OnReload 方法，最后运行主类的 onReload。有一个配置文件失败时，停在这个文件，后面只对已经读好的文件运行 OnConfigChange，其他步骤都不做。](./reload-order.svg)

所以在 `@OnConfigChange` 里，所有配置和语言文件都已经是新的。图里最后一步只有模块有。Bean 之间按创建的顺序运行，被注入的先运行。

第二步里的时间和开关，指[命令冷却](../command/guards#cooldown-from-config)、[定时任务的间隔](../../advanced/scheduled-tasks)和 [`@EnabledBy`](../../advanced/conditional-registration#enabled-by)。

`/ul reload` 中一个模块失败，不影响其他模块。

## 重载失败 {#failures}

- 文件读不出来，或有一个值被[校验](../../advanced/config-validation)拒绝时，这个文件的所有设置都保持原来的值。不会出现一半新一半旧。
- 在它之前已经读好的文件用新的值，不会退回去。后面的文件没有读。
- 服主改好文件，再重载一次就行，不用重启。
- 值读不出来但没有被拒绝时，用默认值或跳过那一条，这次重载算部分完成。回复里每个文件最多列 10 个原因。

自己调用某个配置的 `reload()` 时，要捕获 `IOException` 和 `ConfigurationException`。

## 内存里没保存的修改 {#unsaved-changes}

代码改了字段却没有写入文件时，重载按下面的规则处理：

| 谁改过这一项 | 重载后的值 |
|---|---|
| 只有代码改过 | 保留代码的值，仍然没有保存 |
| 只有服主改过文件 | 文件里的值 |
| 两边都改过 | 文件里的值，并警告 |
| 服主从文件里删掉了这个键 | 默认值，并警告一次。代码也改过时保留代码的值 |

映射按条目分别处理。列表和其他值作为一个整体。

用[写入文件的方法](./saving)修改设置，就不会遇到这些情况。

## 只重读文件 {#files-only}

`UltiToolsPlugin.getConfigManager().reloadConfigs(module)` 只重读配置文件，并运行 `@OnConfigChange`。它不更新绑定的时间和开关，也不重读语言文件。通常用不到它。
