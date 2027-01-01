# 外部插件参考

本页列出连接、断开和重载的细节，出了问题或者需要自己控制连接时再查。基本用法见[外部插件](./external-plugin-api)。

## 连接失败 {#connect-failures}

| 现象 | 原因 | 怎么做 |
|---|---|---|
| `NoClassDefFoundError`，提到 `UltiToolsAPI` | UltiTools 没有启动，例如存储用不了或 `config.yml` 写错 | 看日志里 UltiTools 自己的错误 |
| `UltiTools is not loaded!` | 同上，或者描述文件里没有声明依赖 | 检查 [`depend` 或 `dependencies.server`](./external-plugin-api#_2-插件描述文件中的依赖) |
| `Your plugin JAR bundles UltiTools-API` | UltiTools 被打进了你的 JAR | 依赖改成 `provided` 或 `compileOnly`，重新打包 |
| `Failed to connect plugin … to UltiTools: …` | 某个类、命令或配置有错，冒号后面是原因 | 用 `getCause()` 看原来的异常 |
| `NoSuchMethodError` 等 `Error` | 服务器上的 UltiTools 太旧，或者你的 JAR 和它不兼容 | 见[二进制兼容](./binary-compatibility) |

- 连接失败时，UltiTools 会撤销它做过的注册，但不会撤销你的代码做过的事，例如你自己启动的线程。
- 不要捕获异常后继续运行。这时没有地方保存数据。

连接过程中 `isConnected(this)` 已经返回 `true`，所以不要在服务的初始化方法里用它判断是否就绪。

## 可选的依赖 {#optional}

没有 UltiTools 时也要能运行的插件，在 `plugin.yml` 里写 `softdepend: [UltiTools]`，或者在 `paper-plugin.yml` 里写 `required: false`。然后把用到 UltiTools 的代码放进单独的类，先检查再使用：

```java
if (getServer().getPluginManager().isPluginEnabled("UltiTools")) {
    UltiToolsIntegration.start(this); // the only class that uses UltiTools
}
```

主类里不能直接出现 UltiTools 的类型，否则没有安装 UltiTools 时主类可能加载不了。

## 断开 {#disconnect}

Paper 停用你的插件，或者你调用 `UltiToolsAPI.disconnect(this)` 时，UltiTools 按这个次序收尾：

1. 等正在运行的异步命令结束，时间有上限。
2. 归还暂存的玩家背包，关闭界面。
3. 做完[排队任务](./scheduling/scheduler#serial)里已经接受的工作。
4. 取消定时任务。
5. 等玩家数据保存完，最多 10 秒。
6. 撤销配方、命令和监听器。
7. 运行服务的 `@PreDestroy` 方法。

断开时要注意：

- 只能在服务器线程调用 `disconnect`，在别的线程会抛出异常。异步代码里用 `Bukkit.getScheduler().runTask(this, () -> UltiToolsAPI.disconnect(this))`，不要在异步命令里等它做完。
- 连接还没完成时，`disconnect` 什么也不做。
- 断开以后，不要再用以前注入的 `Scheduler`、`UiService` 和 `Messages`。给已停用的 `Scheduler` 提交任务会抛出 `RejectedExecutionException`。

### 重新连接 {#reconnect}

`disconnect` 返回以后可以再调用 `connect`，会得到全新的服务。已经连接或还在断开时，重复的 `connect` 会被忽略，只有一条警告。不要在 `@PreDestroy` 里重新连接。

UltiTools 不支持用插件管理器热重载。更换 JAR 请重启服务器。

## 重载 {#reload}

`/ul reload` 会重载所有模块和已连接的插件。自己触发时有三个方法，都要在 `connect` 返回以后调用：

| 方法 | 作用 |
|---|---|
| `UltiToolsAPI.reloadAndReply(this, sender)` <Badge type="info" text="7.10+" /> | 重载配置和消息，把结果回复给执行者。失败时不会抛出异常 |
| `UltiToolsAPI.reload(this)` | 重载配置和消息，返回 `ReloadReport`。有文件写错时抛出 `ConfigurationException` |
| `UltiToolsAPI.reloadMessages(this)` | 只重载消息。这是同步读文件 |

`reload` 要在服务器线程调用。在别的线程调用时**什么也不会重载**，也不抛出异常，只在返回的报告里写明。

## 少见的注入类型 {#injection}

| 类型 | 得到什么 |
|---|---|
| `PluginBase`，或你的主类和 `JavaPlugin` 之间的基类 | 你的插件 |
| `CommandExecutor`、`TabExecutor`、`TabCompleter` | 只找你自己写的组件，不会得到插件 |
| `LifecycleEventOwner`、`Namespaced` | 先找你自己写的组件，没有就是你的插件 |
| `UltiTools` | 得不到。请用 `Bukkit.getPluginManager().getPlugin("UltiTools")` |

## 和模块不同的细节 {#differences}

- 用代码订阅事件：调用 `subscribe` 时要传插件名，断开时才会自动取消。见[模块事件总线](./module-eventbus)。
- 命令的描述：`@CmdExecutor` 的 `description` 按原文显示，不会去消息文件里查。`@CmdMapping` 的 `description` 是消息文件里的键。
- 自定义参数类型：把 `TypeParser` 写成扫描范围内的 `@Component`，只有你的命令会用它 <Badge type="info" text="7.10+" />。
- 消息的参考副本：`messages/reference/` 每次连接都会重新生成。服主改过的消息要放在 `messages/` 里，放进 `reference` 会被删除。
