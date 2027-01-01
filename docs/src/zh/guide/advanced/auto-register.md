# 自动注册

在模块主类上写 `@UltiToolsModule`，框架就会找到并注册模块里的命令、监听器、配置和服务。你只要在那些类上写好注解。外部插件不写这个注解，调用 [`UltiToolsAPI.connect(this)`](./external-plugin-api) 时会自动注册。

## @UltiToolsModule {#ultitoolsmodule}

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/SpawnModule.java

::: warning 忘了写这个注解，命令和监听器都不会出现
配置类也不会注册，但模块照样加载。日志里有一条代码为 `ULTI-6000` 的警告。
:::

`registerSelf()` 运行时，服务和配置已经可以用，命令和监听器还没有注册。返回 `false` 表示不启动这个模块。需要告诉服主原因时，抛出异常，文字会显示在 `/ul list` 里。

## 注册的内容 {#what-is-registered}

| 类上的注解 | 注册成什么 |
|---|---|
| `@CmdExecutor` | [命令](../essentials/cmd-executor) |
| `@EventListener` | [监听器](../essentials/event-listener) |
| `@ConfigEntity` | [配置](../essentials/config-file) |
| `@ConfigConverterFor` | [配置转换器](./config-converters) |
| `@Service` 等组件注解 | [Bean](./ioc-container) |
| `@Table` | [数据实体](../essentials/data-storage) |

Bean 里的 [`@Scheduled`](./scheduled-tasks) 方法也会自动开始运行。

命令没有出现时，先检查：主类有没有 `@UltiToolsModule`，类在不在扫描的包里，启动日志里有没有这个类的错误。

## 扫描的包 {#packages}

默认扫描主类所在的包和它的子包，只看模块自己的 JAR。类放在别的包里时，写出来：

```java
@UltiToolsModule(
        scanBasePackages = {"com.example.shop", "com.example.common"})
public class ShopModule extends UltiToolsPlugin {
```

写了以后，主类所在的包不再自动包含，要一起列出。

| 参数 | 默认值 | 作用 |
|---|---|---|
| `scanBasePackages` | 主类所在的包 | 扫描这些包和它们的子包 |
| `scanBasePackageClasses` | 无 | 扫描这些类所在的包。改包名时编译器会提醒你 |
| `additionalEntities` | 无 | 不在模块自己 JAR 里的 `@Table` 实体类，例如公共库里的 |
| `cmdExecutor` | `true` | 是否自动注册命令 |
| `eventListener` | `true` | 是否自动注册监听器 |
| `config` | `true` | 是否自动注册配置 |

`additionalEntities` 不能写别的模块的实体，否则模块不加载。要用别的模块的数据，见[共享服务](./sharing-services)。

## 手动注册 {#manual}

把对应的开关设成 `false`，再自己注册。三个都关掉时，也不会出现忘写注解的警告：

```java
@UltiToolsModule(cmdExecutor = false, eventListener = false, config = false)
```

手动注册命令的方法，见[命令注册](../essentials/command/registration)。配置要写进 [`getAllConfigs()`](../essentials/config-file#registration)。

## 旧的写法 {#legacy}

- `@EnableAutoRegister` 是 `@UltiToolsModule` 的一部分，单独使用时只管命令、监听器和配置。它的 `scanPackage` 已经弃用，改用 `scanBasePackages`。
- [`@ContextEntry`](./ioc-container) 改用 `@Service` 或 `@Bean`。两种一起写会得到两个对象。
- 让一个类继承 `UltiToolsPlugin`，再用七个参数的构造函数把自己的 `JavaPlugin` 接到框架上，这是外部插件的旧写法。它还能用，新代码请用 [`UltiToolsAPI.connect(this)`](./external-plugin-api)。

## 旧链接去哪了 {#moved}

本页的标题改过。打开旧链接会自动转到新位置；没有转过去时，在这里查找。

| 现在的页面 | 原来的标题 |
|---|---|
| 本页 | [@UltiToolsModule 注解](#ultitoolsmodule){#ultitoolsmodule-注解 .moved-anchor}、[@EnableAutoRegister 注解](#legacy){#enableautoregister-注解 .moved-anchor}、[@ContextEntry 注解](#legacy){#contextentry-注解 .moved-anchor}、[@CmdExecutor 注解](#what-is-registered){#cmdexecutor-注解 .moved-anchor}、[@EventListener 注解](#what-is-registered){#eventlistener-注解 .moved-anchor} |
