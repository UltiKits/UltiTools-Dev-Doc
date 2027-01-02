---
description: "在已有的 Paper 插件里使用 UltiTools：保留 JavaPlugin，调用 UltiToolsAPI.connect(this)，就能用它的命令、数据存储和界面。"
---

# 外部插件

你已经有自己的 Paper 插件，想用 UltiTools 的依赖注入、命令、数据存储和界面，就照本页做。你的主类还是普通的 `JavaPlugin`，JAR 还是放进 `plugins/`。

完整的例子见[示例仓库](https://github.com/UltiKits/UltiTools-External-Example)。从 6.x 升级的插件，先看[迁移页](./upgrading-to-7#external-paper-plugins)。

## 写模块还是外部插件 {#模块专属功能}

| | 模块 | 外部插件 |
|---|---|---|
| 主类 | 继承 `UltiToolsPlugin` | 继承 `JavaPlugin` |
| 安装 | 放进 UltiTools 的模块目录，可以用 `/upm` 安装和更新。自 v7.19.0 起，也可以放进 [`plugins/`](./modules-in-plugins) | 放进 `plugins/` |
| 启动和停止 | `registerSelf()`、`onReload()` | `onEnable()`、`onDisable()` |
| 检查 UltiTools 的版本 | 自动，按 `api-version` | 要[自己检查](#version-check) |
| 加自定义附魔、标签、数据包 | 用[早期钩子](./startup-phases) | 用 Paper 的 `bootstrapper` |

其他功能两边都能用。新项目没有特别的理由，就写[模块](../quick-start)。

## 快速开始

用 [UltiKits CLI](./ultikits-cli) 可以直接生成一个能编译的项目：

```bash
ultikits create --template external-plugin
```

已经有项目的，照下面三步改。

### 1. 构建依赖

::: code-group

```xml [Maven]
<dependency>
    <groupId>com.ultikits</groupId>
    <artifactId>UltiTools-API</artifactId>
    <version>7.18.0</version>
    <scope>provided</scope>
</dependency>
```

```kotlin [Gradle]
dependencies {
    compileOnly("com.ultikits:UltiTools-API:7.18.0")
}
```

:::

还要声明 Paper API 和它的仓库。完整的构建文件见快速开始的 [Maven](../quick-start#maven-构建配置) 和 [Gradle](../quick-start#gradle) 两节。

`provided` 和 `compileOnly` 不能省。把 UltiTools 打进你的 JAR，`connect` 会失败，日志会写明是哪个插件。

### 2. 插件描述文件中的依赖

用 `plugin.yml` 时，写 `depend`：

```yaml
name: MyExternalPlugin
main: com.example.MyExternalPlugin
version: '1.0'
api-version: '26.1.2'
depend: [UltiTools]
```

用 `paper-plugin.yml` 时，写 `dependencies.server`，三个设置都要有：

```yaml
name: MyExternalPlugin
main: com.example.MyExternalPlugin
version: '1.0'
api-version: '26.1.2'
dependencies:
  server:
    UltiTools: {load: BEFORE, required: true, join-classpath: true}
```

- 漏掉 `load: BEFORE`，你的插件可能先启动，`connect` 就会失败。
- 这里的 `api-version` 是 Paper 的版本，不是 UltiTools 的 API 级别。写你支持的最旧版本。用 `plugin.yml` 时，更旧的服务端会拒绝加载你的插件。UltiTools 不检查外部插件[用到的内容服务端有没有](./minecraft-versions#warning)。见[一个 JAR 支持多个 Minecraft 版本](./minecraft-versions)。
- 两种文件都有时，Paper 只读 `paper-plugin.yml`。
- 没有 UltiTools 也想运行，见[可选的依赖](./external-plugin-reference#optional)。

### 3. 连接与断开

在 `onEnable()` 里连接，在 `onDisable()` 里断开：

<<< @/../examples/src/main/java/com/ultikits/docs/external/MyExternalPlugin.java

`connect` 返回以后，命令、监听器和服务都已经可以用。控制台会有一行 `External plugin connected: MyExternalPlugin v1.0`。

![你的插件在 onEnable 里调用 connect，UltiTools 扫描你的包，创建服务，注册命令和监听器，然后插件正常运行。Paper 停用插件时，UltiTools 先断开连接，停掉任务并撤销命令，之后才轮到你的 onDisable，这时 UltiTools 已经不能用。](./diagrams/external-plugin-lifecycle.svg)

::: warning onDisable() 里已经用不了 UltiTools
Paper 停用插件时，UltiTools 会先断开，再轮到你的 `onDisable()`。需要数据或服务的收尾工作，写在服务的 `@PreDestroy` 方法里。在 `onDisable()` 里发给玩家的物品不会送达，要提前发，或用 [`OwedItems`](../essentials/item/owed-items) 保存。
:::

连接失败时会抛出异常，原因见[连接失败](./external-plugin-reference#connect-failures)。服主能在 `/ul list` 里看到异常文字，所以不要在里面写密码。

## 写服务、命令和监听器 {#组件扫描}

`connect` 会扫描主类所在的包和它的子包，创建带注解的类。类放在别的包里就不会被找到，也没有提示。要扫描别的包，在主类上加 `@ComponentScan`。

一个服务，通过构造函数取得你的插件：

<<< @/../examples/src/main/java/com/ultikits/docs/external/GreetingService.java

监听器和[命令](#命令注册)用同样的办法取得这个服务：

<<< @/../examples/src/main/java/com/ultikits/docs/external/JoinListener.java

| 注解 | 作用 |
|---|---|
| `@Service`、`@Component` | 创建服务，见 [IoC 容器](./ioc-container) |
| `@CmdExecutor` | 注册命令 |
| `@EventListener` | 注册监听器。不要再调用 `registerEvents`，否则每个事件会处理两次 |
| `@Scheduled` | 运行[定时任务](./scheduled-tasks) |
| `@PlayerCache` | 管理[玩家缓存](./player-cache) |
| `@ModuleEventHandler` | 接收[模块事件](./module-eventbus) |
| `@Placeholder` <Badge type="info" text="7.14+" /> | 提供 [PlaceholderAPI 变量](./placeholders) |
| `@ConfigEntity` | 读写[配置文件](#typed-configuration) |

::: tip Kotlin 类要加 open
要用 `@Transactional` 这类注解的类不能是 `final`，而 Kotlin 的类默认就是 `final`。
:::

## 可以注入的对象 {#plugin-injection}

在构造函数里写上类型，或者给字段加 `@Autowired`，就能取得：

| 类型 | 得到什么 |
|---|---|
| `Plugin`、`JavaPlugin` 或你的主类 | 你自己的插件。在模块里注入 `Plugin`，得到的是 UltiTools |
| 你自己的服务和配置类 | 那个对象 |
| `Messages` | [发送消息](../essentials/messages) |
| `Scheduler` | [安排任务](./scheduling/scheduler) |
| `UiService` | [打开界面](./ui-service) |
| `Cooldowns` <Badge type="info" text="7.10+" /> | [冷却](./cooldowns) |
| `PlayerDataService` <Badge type="info" text="7.10+" /> | [玩家数据](./player-data) |
| `RecipeService`、`OwedItems` <Badge type="info" text="7.10+" /> | [配方](../essentials/item/recipes)、[欠玩家的物品](../essentials/item/owed-items) |
| `PlayerToggles`、`PlayerHolds` <Badge type="info" text="7.14+" /> | [玩家开关](./player-toggles)、[暂存玩家背包](./player-holds) |

主类本身不是由 UltiTools 创建的，不能注入。在主类里用 `UltiToolsAPI.getBeanRegistry(this)` 取得服务，要在 `connect` 返回以后调用。

少见的类型见[参考页](./external-plugin-reference#injection)。

## 命令注册

命令不用写进描述文件，也不用写 `onCommand`：

<<< @/../examples/src/main/java/com/ultikits/docs/external/GreetCommand.java

- 命令的完整写法是 `/ultitools:greet`，前面不是你的插件名。
- 要在 `onEnable()` 里连接。更晚才连接，新命令要到下次启动才能用。
- 不要设置 `manualRegister = true`，外部插件没有办法再注册它。
- 有一条命令写错，整个连接都会失败。和别的插件重名时，只有那一条不能用。

参数、补全和冷却见[命令执行器](../essentials/cmd-executor)。

## 数据存储与事务

用法和模块一样，操作器用 `UltiToolsAPI.getDataOperator(this, PlayerNote.class)` 取得。例子见[在外部插件中使用](../essentials/data-storage#in-an-external-plugin)。[`@Transactional`](./transactions) 也可以用。

### 数据与配置文件位置

你的文件都在自己的目录 `plugins/<插件名>/` 里，断开连接时不会删除：

| 内容 | 位置 |
|---|---|
| SQLite 数据 | `data.db` |
| JSON 数据 | `data/<表名>/` |
| MySQL 数据 | 服主设置的数据库。表名不加前缀，不要和别的插件重名 |
| 配置 | `@ConfigEntity` 里写的路径，例如 `config.yml` |
| 服主改过的消息 | `messages/<语言>.yml` |

数据用哪一种存储由服主决定，插件不能自己选。

## 配置文件 {#typed-configuration}

写一个 `@ConfigEntity` 类再注入它，写法见[配置文件](../essentials/config-file)。有几点和模块不同：

- 文件不存在时，UltiTools 按类里的默认值生成，不会复制 JAR 里的 YAML。要用自己的 YAML，在 `connect` 之前调用 `saveResource`。
- 断开时不会保存没保存的改动，要自己调用 `save()`。
- 同一个文件不要既用配置类又用 Bukkit 的 `saveConfig()`，后者会盖掉整个文件。
- 服主不能在网页面板上编辑它。

`/ul reload` 会重读你的配置和消息，但不会重新连接。自己写重载命令时，调用 `UltiToolsAPI.reloadAndReply(this, sender)` <Badge type="info" text="7.10+" />，它会重读并回复结果。更换 JAR 要重启服务器。

`@Scheduled` 的时间和 `@CmdCD` 的冷却也可以从配置里读，见[定时任务](./scheduled-tasks#config-bound)和[命令冷却](../essentials/command/guards#cooldown-from-config)。{#config-bound-timing}

## 消息 {#external-plugin-messages}

在 JAR 里放 `messages/en.yml`，你的插件就有自己的消息，注入 `Messages` 就能用。源语言不是英文时，在描述文件里写 `source-language`，例如 `source-language: zh`。消息的写法见[消息与语言](../essentials/messages)。

::: warning 没有自己的消息文件时不要用 messages.key
这时 `messages.key("welcome")` 指向 UltiTools 自己的消息，不会报错。请先放一个 `messages/en.yml`，或者用 `Text.plain(...)`。
:::

插件名不能和 UltiTools、模块或另一个插件的消息重名，重名时 `connect` 会失败。

## 检查 UltiTools 的版本 {#version-check}

描述文件不能写要求的 UltiTools 版本。服务器上的版本太旧时，新方法会抛出 `NoSuchMethodError`，新的注解设置则直接不起作用，没有提示。所以用到带版本标记的功能时，在 `connect` 之前检查：

```java
if (UltiTools.getPluginVersion() < 71000) { // 7.10.0
    throw new IllegalStateException("MyExternalPlugin needs UltiTools 7.10.0 or newer.");
}
```

数字的算法见[模块版本规范](./module-versioning#按-api-级别选择版本)。

## 面板与 UltiCloud

连接后可以[响应网页面板的请求](./panel-integration#external-plugins)，也可以[创建玩家链接](./player-link#external-plugin-player-links)。

## 测试 {#命令测试}

测试包可以在内存里启动你的插件，执行命令并检查回复，见[进程内测试](./testing#外部插件进程内测试)。
