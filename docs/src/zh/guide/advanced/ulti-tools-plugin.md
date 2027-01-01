# 模块主类

模块的主类继承 `UltiToolsPlugin`，并加上 `@UltiToolsModule`。最短的写法是一个空类：

```java
@UltiToolsModule(scanBasePackages = "com.example.arena")
public class ArenaModule extends UltiToolsPlugin {
}
```

UltiTools 会扫描 `scanBasePackages` 里的包，创建服务，注册命令和监听器。

- `plugin.yml` 里必须有 `name:`，`main:` 写这个类的全名。
- 不用写构造函数。
- 它不是 Bukkit 的 `Plugin`。调用 Bukkit 接口需要 `Plugin` 时，注入一个 `Plugin`，得到的是 UltiTools。

本页只讲模块。外部插件继承 Bukkit 的 `JavaPlugin`，见[外部插件 API](./external-plugin-api)。

## 启动、重载和卸载 {#方法概要}

需要在这些时候做自己的工作，就覆写对应的方法：

<<< @/../examples/src/main/java/com/ultikits/docs/modules/ArenaModule.java

| 方法 | 什么时候调用 | 用来做什么 |
|---|---|---|
| `registerSelf()` | 服务已经建好、注入已经完成，命令还没注册 | 读文件、打开连接，条件不满足时拒绝启动 |
| `onReload()` | `/ul reload` 重读配置和消息之后 | 清掉按旧配置算出来的内容 |
| `onUnregister()` | 卸载或停服时，命令、界面和定时任务已经停止 | 关闭自己打开的连接和线程 |

![模块从启动到卸载的步骤。registerSelf 成功后注册命令并运行，卸载时先停止命令和任务，再调用 onUnregister，最后关闭容器。registerSelf 返回 false 或抛出异常时，撤销已做的注册，不调用 onUnregister。](./diagrams/module-lifecycle.svg)

- 这三个方法都可以不写。不写 `registerSelf()` 时，它返回 `true`，模块照常启动。
- `reloadSelf()` 和 `unregisterSelf()` 不能覆写。
- 在 `onUnregister()` 里，你的服务和数据操作器还能用。你[依赖的模块](./module-dependencies)也还没有卸载。
- 卸载以后，静态字段 `instance` 会变成 `null`。
- 重载只成功了一部分时，改为覆写 `onReload(ReloadReport report)`，用 `report.partial("名称")` 记下没成功的部分。服主会看到它。

## 拒绝启动 {#refuse-to-start}

模块缺了必要的东西、不能运行时，在 `registerSelf()` 里抛出异常，写明服主该怎么做：

<<< @/../examples/src/main/java/com/ultikits/docs/modules/ArenaMaps.java#load

服主执行 `/ul list` 就能看到这句话。返回 `false` 也会拒绝启动，但服主只能看到「`registerSelf()` 返回了 false」。异常文字的写法见[让服主看懂你的错误](./startup-phases#did-not-start)。

::: warning 启动失败时不会调用 onUnregister()
UltiTools 会撤销你注册的命令和监听器，但不知道你自己打开了什么。抛出异常或返回 `false` 之前，先关掉已经打开的连接和线程。
:::

## 主类提供的方法 {#methods}

| 要做的事 | 方法 | 详细说明 |
|---|---|---|
| 读配置 | `getConfig(类)`，也可以直接注入配置类 | [配置文件](../essentials/config-file) |
| 存取数据 | `getDataOperator(实体类)` | [数据存储](../essentials/data-storage) |
| 发消息 | 注入 `Messages` | [消息与语言](../essentials/messages) |
| 手动查找或注册 Bean | `getBeanRegistry()` | [IoC 容器](./ioc-container) |
| 写自己的重载命令 <Badge type="info" text="7.10+" /> | `reloadAndReply(sender)` | 重载这个模块，并把结果告诉执行者 |
| 写日志 | `getLogger()` | 日志带有模块名 |

全部方法见 [Javadoc](/api/)。

## 旧链接去哪了 {#moved}

| 原来的标题 | 现在的位置 |
|---|---|
| 构造器概要、构造器详细资料 | [写一个模块主类](#模块主类){#构造器概要 .moved-anchor}。主类只需要[无参构造函数](#模块主类){#构造器详细资料 .moved-anchor} |
| 从类继承的方法、从接口继承的方法 | [主类提供的方法](#methods){#从类继承的方法 .moved-anchor}和 [Javadoc](/api/){#从接口继承的方法 .moved-anchor} |
