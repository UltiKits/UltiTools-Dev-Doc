# 条件注册

本页介绍 UltiTools-API 7.x 的条件注册。7.0 的变更概览见 [7.0.0 发布说明](../release-notes/7.0.0)。

`@ConditionalOnConfig` 根据 YAML 设置决定启动时注册哪些组件。

## 基本用法

将 `com.ultikits.ultitools.annotations.ConditionalOnConfig` 加在[组件扫描器](./ioc-container)能发现的类上，例如带 `@Service`、`@CmdExecutor` 或 `@EventListener` 的类。此注解本身不会把类变成组件，也不会限制手动注册。

<<< @/../examples/src/main/java/com/ultikits/docs/conditional/WarpCommands.java

```yaml
# config/config.yml
enableWarp: true
```

如果 `enableWarp` 为 `false` 或缺失，扫描器会跳过 `WarpCommands`，不会记录条件不满足的日志。正常扫描流程不会为它创建 Bean 或注册命令。自 v7.0.0 起，将此项设为 `true` 后，执行器通过 Paper 注册为 Brigadier 命令。此示例只提供根命令的帮助处理方法。

自 v7.2.0 起，[外部插件连接](./external-plugin-api#typed-configuration)时也会判定条件。YAML 路径相对于插件数据目录 `plugins/<插件名>/`。旧版本不读取设置，默认注册外部插件的组件。请确认所需组件的配置键为 `true`，或用 `negate = true` 反转条件。

如果无法取得所属模块或插件，或无法确定其配置目录，框架会记录警告，并按条件满足继续扫描。中英文环境下，警告均以 `@ConditionalOnConfig on <class> could not be evaluated:` 开头，以 `Registering by default (fail-open).` 结尾。这和 YAML 文件缺失不同：文件缺失时，先按 `false` 处理，再应用 `negate`。

自 v7.7.2 起，继承组件身份的子类也会继承声明组件的类上的 `@ConditionalOnConfig`，除非子类声明自己的条件。如果子类应当独立注册，请在子类上显式声明组件注解。重载会报告这些条件的变化；请重启服务器以应用变化。

## 重载漂移报告 <Badge type="tip" text="v6.3.0+" />

组件扫描决定注册哪些组件。执行 `/ul reload` 或 `/ul reload <名称>` 时，框架对照当前文件检查已记录的启动判定，但不会因此创建或移除组件。自 v7.2.0 起，已连接的外部插件也适用此行为，包括调用 `UltiToolsAPI.reload(this)` 时。已记录的判定结果发生变化，或检查本身失败时，会记录警告。重载成功不表示已注册的组件集合发生了变化。

警告说明新的判定结果，以及容器中是否已有构造完成的实例。中英文环境均使用同一条英文诊断：

```text
[UltiTools-API] @ConditionalOnConfig drift after reload: com.example.MyService (config/config.yml -> myFeature.enabled) now evaluates to disabled, but the component is already registered. @ConditionalOnConfig is evaluated once at component scan; a restart is required to remove the component.
```

如果已有实例而条件变为禁用，重启以移除实例。如果没有实例而条件变为启用，重启以创建实例。如果实例状态已符合新的判定，无需操作。如果实例不存在且条件变为禁用，但你原先预期它已注册，请检查启动日志是否有注册失败。

## 随重载生效的开关 {#enabled-by}

自 v7.10.0 起，`com.ultikits.ultitools.annotations.EnabledBy` 可以开关命令执行器或监听器，无需重启。组件始终会被创建，只有它的入口受开关控制。`config` 指定为模块或外部插件注册了一次的配置实体，`key` 指定一个 `@ConfigEntry` 路径，其字段必须是基本类型 `boolean`。

```java
@CmdExecutor(alias = {"warp"})
@EnabledBy(config = FeatureConfig.class, key = "features.warp.enabled")
public class WarpCommands extends BaseCommandExecutor {
    // Command methods
}
```

| 组件 | 设置为 `false` 时 |
|------|-------------------|
| `BaseCommandExecutor` | 每次使用该命令都只得到一条标准回复，中文为 `该功能已关闭。`。命令方法、帮助方法和补全提供者都不会运行，也不会开始冷却。未通过类级别发送者类型或权限检查，或缺少所输入子命令的权限时，发送者会收到相应的拒绝消息。 |
| 由框架注册的监听器 | 不接收事件。重新开启时，框架会再次注册其处理方法。要彻底移除监听器，请调用 `ListenerManager.unregister`；如果用的是 `HandlerList.unregisterAll`，设置关闭再开启后框架会重新注册它。 |

框架在加载或连接时读取该设置，并在每次 `/ul reload` 或 `UltiToolsAPI.reload(this)` 时重新读取。面板修改在下一次重载时生效。关闭功能不会执行清理：正在运行的代码会执行完，已打开的界面、已提交的任务和缓存的数据都会保留。此注解不影响同一个类中的 `@Scheduled` 方法，请为它们设置 [`enabledKey`](./scheduled-tasks#on-off-setting)。

如果配置类或键不匹配、字段不是基本类型 `boolean`，或该类既不是 `BaseCommandExecutor` 也不是监听器，框架会拒绝模块加载或外部插件连接。使用 `@EnabledBy` 的模块至少要声明 `api-version: 71000`，因为更早的版本会忽略此注解，使功能保持开启。

## 注解属性

| 属性 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| `value` | `String` | 必填 | 相对于模块配置目录或外部插件数据目录的 YAML 文件路径 |
| `path` | `String` | 必填 | 以点分隔的布尔设置路径，支持嵌套、扁平点键和混合写法 |
| `negate` | `boolean` | `false` | 将布尔结果取反后再用于注册判定 |

只有 YAML 布尔值 `true` 算真。条件读取器将路径缺失、非布尔值（包括 `"true"`）、无法读取或无法解析的文件视为假。如果同一文件用两种形式定义同一路径，即使两个值相同，组件扫描也会失败，框架会拒绝加载模块或连接外部插件。删掉其中一份定义后重启。共用的路径规则见[配置文件](../essentials/config-file)。

## 示例

### 条件服务

<<< @/../examples/src/main/java/com/ultikits/docs/conditional/EconomyService.java

### 条件事件监听器

<<< @/../examples/src/main/java/com/ultikits/docs/conditional/WelcomeListener.java

### 嵌套配置键

使用点号访问嵌套键：

```yaml
# config/config.yml
features:
  teleport:
    enabled: true
  pvp:
    enabled: false
```

<<< @/../examples/src/main/java/com/ultikits/docs/conditional/TeleportCommands.java

### 反转逻辑（negate）

需要在设置为 `false` 时注册组件，可用 `negate = true`。设置或文件缺失时也会注册，因为默认的假值会被取反。

<<< @/../examples/src/main/java/com/ultikits/docs/conditional/NormalModeService.java

## 完整示例

若模块包含本页的示例类，请在 `plugin.yml` 中声明模块主类。自 v7.0.0 起，可接受的最低 `api-version` 是 `700`。项目配置见[快速开始](../quick-start)。`name` 是必需的：`plugin.yml` 里没有 `name:` 键的模块，框架会拒绝加载。

```yaml
name: ConditionalExample
version: 1.0.0
main: com.ultikits.docs.conditional.MyPlugin
api-version: 700
```

<<< @/../examples/src/main/java/com/ultikits/docs/conditional/MyPlugin.java

将以下设置放入模块数据目录下的 `config/config.yml`：

```yaml
# config/config.yml
enableWarp: true
economy:
  enabled: false
welcomeMessage:
  enabled: true
features:
  teleport:
    enabled: true
maintenance: true
```

按这份设置启动时，传送点和传送命令的执行器以及欢迎监听器会启用，经济服务和普通模式服务会跳过。修改开关后执行 `/ul reload <名称>` 会报告判定差异；重启服务器才会应用新的组件集合。
