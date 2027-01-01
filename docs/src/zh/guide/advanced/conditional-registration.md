# 功能开关与可选依赖

本页说明两件事：让服主开关模块里的某个功能，以及在没有安装某个插件时不出错。模块和外部插件都能用。

## 选择方法 {#choosing}

| 要做的事 | 用什么 | 什么时候生效 |
|---|---|---|
| 服主开关一条命令或一个监听器 | [`@EnabledBy`](#enabled-by) <Badge type="info" text="7.10+" /> | 执行 `/ul reload` 后 |
| 开关一个定时任务 | [`@Scheduled` 的 `enabledKey`](./scheduled-tasks#on-off-setting) <Badge type="info" text="7.10+" /> | 执行 `/ul reload` 后 |
| 安装了另一个插件才启用某个类 | [`@ConditionalOnPlugin`](#optional-plugin) <Badge type="info" text="7.10+" /> | 重启后 |
| 按设置决定要不要创建某个服务 | [`@ConditionalOnConfig`](#conditional-on-config) | 重启后 |
| 一小段代码里的开关 | 在方法里读取[配置](../essentials/config-file) | 执行 `/ul reload` 后 |

## 开关命令和监听器 <Badge type="info" text="7.10+" /> {#enabled-by}

在配置类里写一个 `boolean` 设置，例如 `enabled`，再在命令类或监听器上引用它：

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/AutoReplyListener.java

`config` 是配置类，`key` 是 `@ConfigEntry` 的路径。

| 设为 `false` 时 | 效果 |
|---|---|
| 命令 | 发送者看到「该功能已关闭。」，命令方法不运行，冷却不开始 |
| 监听器 | 收不到事件 |

- 字段必须是 `boolean`，不能是 `Boolean`。配置类要恰好注册一次，不能是[目录配置](../essentials/config-file#directory)。写错时模块不加载。
- 在面板里改了开关，要再重载一次才生效。
- 它不影响同一个类里的 `@Scheduled` 方法，要另外写 `enabledKey`。

::: warning 关闭功能时不会清理
正在运行的方法会做完。打开的界面、已提交的任务和缓存的数据都还在。需要清理时，在 [`@OnReload`](../essentials/config/reloading#hooks) 方法里自己处理。
:::

::: danger 旧版本关不掉
7.10.0 之前的 UltiTools 不认识 `@EnabledBy`，功能会一直开着。模块要写 `api-version: 71000` 或更高，外部插件要自己检查 UltiTools 的版本。
:::

## 可选的依赖插件 <Badge type="info" text="7.10+" /> {#optional-plugin}

模块装了 Vault 时显示金额，没装时也要能运行。把用到 Vault 的代码单独放在一个类里，加上 `@ConditionalOnPlugin`。没有安装 Vault 时，框架不加载这个类：

```java
public interface PriceFormatter {
    String format(double amount);
}

@Service
@ConditionalOnPlugin("Vault")
public class VaultPriceFormatter implements PriceFormatter {
    private Economy economy; // net.milkbowl.vault.economy.Economy

    // ...
}

@Service
public class ShopService {
    @Autowired(required = false)
    private PriceFormatter formatter; // 没有安装 Vault 时是 null
}
```

::: warning 字段类型要写你自己的接口
写成 `VaultPriceFormatter` 时，Java 会去加载这个类。没有安装 Vault 时，`ShopService` 也会跟着加载失败。
:::

还要在描述文件里声明这个插件，否则找不到它的类：

| 描述文件 | 怎么写 |
|---|---|
| `plugin.yml` | `softdepend: [Vault]` |
| `paper-plugin.yml` | 在 `dependencies.server` 里写 `load: BEFORE`、`required: false`、`join-classpath: true` |

没有这个插件就不该启动时，用 `depend`，不需要这个注解。

- 写几个名字时，例如 `@ConditionalOnPlugin({"Vault", "WorldGuard"})`，要全部安装。
- 写在接口上，不会传给实现它的类。写在主类上，不会阻止模块加载。
- 也可以用在配置类和实体上。没有安装那个插件时，框架不创建对应的配置文件。
- 启动日志里有一行列出被跳过的类。
- 模块要写 `api-version: 71000` 或更高。

::: warning 装了不等于启用了
它只看插件有没有安装。Vault 和 PlaceholderAPI 会先启用。别的插件可能在模块之后才启用，启动失败的插件也算安装了，所以调用它的 API 之前要检查 `isEnabled()`。
:::

## 按设置决定是否创建 {#conditional-on-config}

`@ConditionalOnConfig` 在启动时读一次文件，条件不满足就不创建这个 Bean。适合启动代价大、大多数服主用不到的服务：

```java
@Service
@ConditionalOnConfig(value = "config/export.yml", path = "web.enabled")
public class WebExporter {
    // ...
}
```

| 参数 | 说明 |
|---|---|
| `value` | YAML 文件，路径和 [`@ConfigEntity`](../essentials/config-file#location) 一样算 |
| `path` | 设置的路径 |
| `negate` | 写 `true` 时反过来：设置是 `false` 时才创建 |

::: warning 键名写错时没有提示
只有不加引号的 `true` 才算打开。文件或键不存在、键名写错、写成 `"true"`，都算关闭，日志里没有任何说明。`negate = true` 时，这些情况反而都会创建。
:::

- 改了设置以后要重启。`/ul reload` 不会增加或去掉组件，只在日志里提醒要重启。
- 注入它的地方要写 `@Autowired(required = false)`，并处理 `null`。
- 和 `@ConditionalOnPlugin` 一起写时，两个条件都要满足。
- 它不会把类变成组件，还是要写 `@Service` 这类注解。

## 旧链接去哪了 {#moved}

本页的标题改过。打开旧链接会自动转到新位置；没有转过去时，在这里查找。

| 现在的页面 | 原来的标题 |
|---|---|
| 本页 | [基本用法](#conditional-on-config){#基本用法 .moved-anchor}、[依赖其他插件](#optional-plugin){#依赖其他插件 .moved-anchor}、[重载漂移报告](#conditional-on-config){#重载漂移报告 .moved-anchor}、[注解属性](#conditional-on-config){#注解属性 .moved-anchor}、[示例](#choosing){#示例 .moved-anchor}、[条件服务](#conditional-on-config){#条件服务 .moved-anchor}、[条件事件监听器](#enabled-by){#条件事件监听器 .moved-anchor}、[嵌套配置键](#conditional-on-config){#嵌套配置键 .moved-anchor}、[反转逻辑（negate）](#conditional-on-config){#反转逻辑-negate .moved-anchor}、[完整示例](#choosing){#完整示例 .moved-anchor} |
