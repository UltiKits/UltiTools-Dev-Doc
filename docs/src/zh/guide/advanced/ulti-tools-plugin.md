::: warning 🚧 本页尚待完善
`UltiToolsPlugin` 的完整类参考在 [Javadoc](/api/) 页面。
:::

::: tip 🐌 本页更新速度较慢
当前 API 以 [Javadoc](/api/) 为准。
:::

# 类 `UltiToolsPlugin`

包 `com.ultikits.ultitools.abstracts`

- java.lang.Object
  - com.ultikits.ultitools.abstracts.UltiToolsPlugin

`UltiToolsPlugin` 是 UltiTools 模块的主类基类，提供加载和运行模块所需的方法与字段，直接实现 `IPlugin` 和 `Configurable`。

> 作者: wisdomme
>
> 自 6.0.0 可用
> 
> 版本: 1.0.0

已实现的接口: `IPlugin`, `Configurable`

public abstract class **UltiToolsPlugin** extends java.lang.Object implements IPlugin, Configurable

## 构造器概要

自 v6.3.0 起，六参数构造器已移除。标准模块使用无参构造器，连接器则使用七参数构造器并显式传入 `resourceFolderPath`。`reloadSelf()` 与 `unregisterSelf()` 为 `final`，自定义工作写在 `onReload()` 与 `onUnregister()` 中。

:::tabs
== 构造器
`protected UltiToolsPlugin()`<br>`public UltiToolsPlugin(String pluginName, String version, List<String> authors, List<String> loadAfter, int minUltiToolsVersion, String mainClass, String resourceFolderPath)`
:::

## 方法概要

自 v7.3.0 起，`UltiToolsPlugin` 为已有的 `registerSelf()` 钩子提供默认实现，返回 `true`。如果模块不需要自定义启动工作，可以不重写此方法。如果模块需要获取资源、手动注册，或需要通过返回 `false` 或抛出异常来拒绝启动，则仍应重写。通过 `UltiToolsAPI.connect(this)` 连接的外部 `JavaPlugin` 不使用此钩子。

如果模块使用 v7.3.0 新增的 API，或依赖这个默认实现，模块的 `plugin.yml` 必须声明 `api-version: 730`。UltiTools v7.0–v7.2 会在模块兼容性检查时拒绝该 API 级别。不要在构造函数或字段初始化器中调用新方法：在这些版本上，调用可能在检查前就因 `NoSuchMethodError` 失败。

自 v7.7.4 起，若 `registerSelf()` 返回 `false` 或抛出异常，UltiTools 会移除你通过 `getCommandManager()` 和 `getListenerManager()` 为本实例注册的命令、别名和 Bukkit 监听器。此时模块尚未激活，框架不会调用它的 `onUnregister()`。如果还有自行管理的资源，请在返回 `false` 或抛出异常前释放。

如果模块无法启动，请抛出写明原因的异常，不要返回 `false`。自 v7.13.0 起，[`/ul list`](./startup-phases#did-not-start) 会把这句话显示给服主。返回 `false` 时，它只能说明 `registerSelf()` 返回了 `false`。不要在异常文字中写入密码。

下表只列出部分公开 API。该类还提供 `getConfigs(Class)`、`reloadWithReport()`、`isNewerVersionThan(...)`，受保护的钩子 `onUnregister()`、`onReload()` 与 `onReload(ReloadReport)`，以及 `getPluginName()`、`getVersion()` 等 getter。完整列表见 [Javadoc](/api/)。

自 v7.6.0 起，模块使用 `getBeanRegistry()` [手动注册和查找 Bean](/zh/guide/advanced/ioc-container)。

::: tip 消息服务（自 v7.0.0 起）
模块通过注入的 `Messages` 服务渲染文本，见[消息与语言](/zh/guide/essentials/messages)。
:::

:::tabs
== 所有方法

| 限定符和类型                                          | 方法和说明                                                                       |
|-------------------------------------------------|-----------------------------------------------------------------------------|
| `static CommandManager `                        | getCommandManager\()                                                        |
| `<T extends AbstractConfigEntity> T`            | getConfig\(java.lang.Class\<T> configType)                                  |
| `<T extends AbstractConfigEntity> T`            | getConfig\(java.lang.String path, java.lang.Class\<T> configType)           |
| `static ConfigManager `                         | getConfigManager\()                                                         |
| `final <T extends BaseDataEntity<String>> DataOperator<T>` | getDataOperator\(java.lang.Class\<T> dataClazz)                             |
| `static ListenerManager`                        | getListenerManager\()                                                       |
| `static PluginManager`                          | getPluginManager\()                                                         |
| `<T extends AbstractConfigEntity> void`         | saveConfig\(java.lang.String path, java.lang.Class\<T> configType) throws java.io.IOException |

== 静态方法

| 限定符和类型                                          | 方法和说明                                                                       |
|-------------------------------------------------|-----------------------------------------------------------------------------|
| `static CommandManager `                        | getCommandManager\()                                                        |
| `static ConfigManager `                         | getConfigManager\()                                                         |
| `static ListenerManager`                        | getListenerManager\()                                                       |
| `static PluginManager`                          | getPluginManager\()                                                         |

== 实例方法

| 限定符和类型                                          | 方法和说明                                                                       |
|-------------------------------------------------|-----------------------------------------------------------------------------|
| `<T extends AbstractConfigEntity> T`            | getConfig\(java.lang.Class\<T> configType)                                  |
| `<T extends AbstractConfigEntity> T`            | getConfig\(java.lang.String path, java.lang.Class\<T> configType)           |
| `final <T extends BaseDataEntity<String>> DataOperator<T>` | getDataOperator\(java.lang.Class\<T> dataClazz)                             |
| `<T extends AbstractConfigEntity> void`         | saveConfig\(java.lang.String path, java.lang.Class\<T> configType) throws java.io.IOException |

== 具体方法

| 限定符和类型                                          | 方法和说明                                                                       |
|-------------------------------------------------|-----------------------------------------------------------------------------|
| `static CommandManager `                        | getCommandManager\()                                                        |
| `<T extends AbstractConfigEntity> T`            | getConfig\(java.lang.Class\<T> configType)                                  |
| `<T extends AbstractConfigEntity> T`            | getConfig\(java.lang.String path, java.lang.Class\<T> configType)           |
| `static ConfigManager `                         | getConfigManager\()                                                         |
| `final <T extends BaseDataEntity<String>> DataOperator<T>` | getDataOperator\(java.lang.Class\<T> dataClazz)                             |
| `static ListenerManager`                        | getListenerManager\()                                                       |
| `static PluginManager`                          | getPluginManager\()                                                         |
| `<T extends AbstractConfigEntity> void`         | saveConfig\(java.lang.String path, java.lang.Class\<T> configType) throws java.io.IOException |

:::

### 从类继承的方法
::: info java.lang.Object
equals, getClass, hashCode, notify, notifyAll, toString, wait, wait, wait
:::

### 从接口继承的方法
::: info com.ultikits.ultitools.interfaces.Configurable
getAllConfigs
:::

## 构造器详细资料
::: info UltiToolsPlugin
`protected UltiToolsPlugin()`<br>`public UltiToolsPlugin(String pluginName, String version, List<String> authors, List<String> loadAfter, int minUltiToolsVersion, String mainClass, String resourceFolderPath)`
:::