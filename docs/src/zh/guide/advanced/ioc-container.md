# IoC 容器

服务、命令和监听器这些对象由框架创建，它们需要的其他对象由框架传入。框架保管这些对象的地方叫容器，里面的对象叫 Bean。你只写注解和构造器参数，不用自己 `new`，也不用写静态的 `getInstance()`。

## 声明和使用 {#basic-usage}

在类上写 `@Service`，它就是一个 Bean：

<<< @/../examples/src/main/java/com/ultikits/docs/market/Prices.java

另一个 Bean 在构造器里写上它，框架创建时就会传入：

<<< @/../examples/src/main/java/com/ultikits/docs/market/Shop.java

`Discount` 是一个接口，框架会[选出它的实现](#priority)。

每个 Bean 默认只有一个实例，大家用的是同一个。命令类和监听器也是 Bean，用同样的写法。

框架在模块[扫描的包](./auto-register#packages)里查找这些注解：`@Service`、`@Component`、`@CmdExecutor`、`@EventListener` 和 `@Configuration`。外部插件扫描主类所在的包和子包。只扫描你自己的 JAR，别的 JAR 里的类不会被发现，包名相同也一样。

::: warning 两个 Bean 不能同名
名称默认是类名，第一个字母小写。不同包里有两个同名的类时，模块不加载。给其中一个写名称，例如 `@Service("shopPrices")`。
:::

## 构造器和字段 {#injection}

推荐用构造器，并且只写一个。有几个构造器时，框架先用没有参数的那个，没有才用参数最多的。

找不到参数对应的 Bean 时，模块不加载，外部插件连接失败，日志里有类名。

也可以注入到字段。依赖可有可无时只能用字段：

```java
@Autowired(required = false)
private PriceFormatter formatter; // 没有时是 null
```

- `@Autowired` 只对字段有效。写在构造器或方法上时没有作用，日志里有警告。
- 构造器里还不能用字段，它们在构造之后才填入。要用到字段的准备工作放在 [`@PostConstruct`](#lifecycle)。
- 两个类不能在构造器里互相需要对方。把其中一个改成字段。

## 框架提供的对象 {#provided}

| 类型 | 用途 |
|---|---|
| 你的主类 | 模块的主类或外部插件的主类 |
| `UltiToolsPlugin` | 当前模块，只在模块里有 |
| `JavaPlugin`、`Plugin` | 当前插件，只在外部插件里有 |
| 你的 [`@ConfigEntity`](../essentials/config-file) 类 | 配置 |
| `Messages` | [发送消息](../essentials/messages) |
| `Scheduler` | [执行任务](./scheduling/scheduler) |
| `NotificationService` | [标题和 Boss 栏](../essentials/notifications) |
| `PlayerDataService` <Badge type="info" text="7.10+" /> | [玩家数据](./player-data) |
| `Cooldowns` <Badge type="info" text="7.10+" /> | [冷却](./cooldowns) |
| `CloudPlayerLinks` <Badge type="info" text="7.10+" /> | [玩家链接](./player-link) |
| `java.time.Clock` <Badge type="info" text="7.10+" /> | 当前时间，测试里可以[让它前进](./testing-in-process#clock) |
| `GameMailService` <Badge type="info" text="7.15+" /> | [游戏内邮件](./sharing-services#game-mail) |

注入时写接口，不要写实现类。例如写 `InMemoryNotificationService` 时找不到 Bean。

别的模块和插件的 Bean 不能注入，要用[共享服务](./sharing-services)。

[引导阶段](./startup-phases)还没有容器，在那里不能查找 Bean。

## 准备和清理 {#lifecycle}

<<< @/../examples/src/main/java/com/ultikits/docs/market/PriceFeed.java

`@PostConstruct` 在字段都填好之后运行一次，抛出异常时模块不加载。`@PreDestroy` 在模块卸载、插件断开或关服时运行一次，出错只记录日志，其他 Bean 继续清理。后创建的先清理。两种方法都不能有参数。

`@PreDestroy` 运行时，[调度器已经关闭](./scheduling/scheduler#unload)，也不能再创建新的 Bean。

::: danger 不要在这里等另一个线程
构造器和 `@PostConstruct` 里不要等待另一个线程。如果它也要创建 Bean，两边会一直互相等待。
:::

## 用方法创建 Bean {#factories}

别的库里的类不能加 `@Service`。在 `@Configuration` 类里写一个方法来创建它：

<<< @/../examples/src/main/java/com/ultikits/docs/market/JsonConfiguration.java

然后就可以像其他 Bean 一样注入 `Gson`。

- `@Bean` 方法不能有参数，所在的类要有无参构造器。需要别的 Bean 时，注入到配置类的字段里，但不要依赖几个 `@Bean` 方法的先后顺序。模块的主类这时只能用 `UltiToolsPlugin` 类型注入。
- Bean 的名称是方法名，可以用 `@Bean("name")` 换一个。
- 两个方法的名称相同时，模块不加载，错误码是 `ULTI-2004`。两个方法都已经运行过，第二个返回的对象不会被清理。
- 方法抛出异常时，日志里有错误，没有这个 Bean，其他 Bean 照常创建。
- 返回的对象，它的类不能使用 [`@Transactional`](./declarative-transactions#not-applied) 或 `@ExceptionCatch`，否则模块不加载。

## 一个接口有几个实现 {#priority}

```java
@Service
public class NoDiscount implements Discount { /* … */ }

@Service(priority = 10)
public class WeekendDiscount implements Discount { /* … */ }
```

注入 `Discount` 时得到 `WeekendDiscount`，因为它的 `priority` 更高。默认是 `0`。

![判断图：容器里正好有这个类，或有为它绑定的实例时用它，不看 priority。否则在能赋值的 Bean 里比较 priority，唯一最高的被选中，并列时报错。一个都没有时到框架的容器里查找。](./ioc/lookup.svg)

::: warning 写具体的类时不看 priority
`PremiumShop extends Shop` 的优先级再高，注入 `Shop` 得到的还是 `Shop`。需要替换时，注入接口。
:::

要拿到所有的实现，用下一节的 `getOrderedBeansOfType`。

## 在代码里查找和注册 <Badge type="info" text="7.6+" /> {#manual}

模块用 `getBeanRegistry()`，在 `registerSelf()` 里或之后都可以。外部插件在连接之后用 `UltiToolsAPI.getBeanRegistry(this)`。

```java
BeanRegistry beans = getBeanRegistry();
Shop shop = beans.getBean(Shop.class); // 没有时是 null
List<Discount> all = beans.getOrderedBeansOfType(Discount.class);
```

`getOrderedBeansOfType` 按 `priority` 从高到低排列，只包含你自己的 Bean。

| 注册的方法 | 填入字段、运行 `@PostConstruct` | `@Transactional`、`@ExceptionCatch` | 定时方法和事件方法 |
|---|---|---|---|
| `registerBean(Shop.class)` | 是 | 有效 | 有效 |
| `registerSingleton("shop", shop)` | 是 | 无效，类上有这些注解时抛出异常 | 有效 |
| `registerType(Shop.class, shop)` | 否 | 无效 | 无效 |

`registerBean` 到第一次被查找时才创建对象。最后一列只对在 `registerSelf()` 结束之前创建的对象成立。外部插件在连接之后注册的对象，它的定时方法和事件方法不运行。

插件断开或模块卸载后，不要再用保存的 `BeanRegistry`。

## 找不到 Bean {#missing}

1. 类在不在[扫描的包](./auto-register#packages)里。写了一个没有任何类的包时，日志里有警告。
2. 类上有没有注解，有没有被[条件](./conditional-registration)关掉。`/ul reload` 不会改变有哪些 Bean。
3. 日志里有没有 `[ULTI-6017]`。它表示某个类无法加载，例如缺少它用到的库。模块继续运行，但没有这个类提供的功能。

更少见的情况见[容器细节](./ioc/details)。

## 旧链接去哪了 {#moved}

打开旧链接时，可以在这里找到原来的内容。

| 现在的页面 | 原来的标题 |
|---|---|
| 容器细节 | [模块容器](./ioc/details#scope){#模块容器 .moved-anchor}、[上下文连接器](./ioc/details#context-entry){#上下文连接器 .moved-anchor}、[Bean 实例化扩展](./ioc/details#extensions){#bean-实例化扩展 .moved-anchor} |
| 本页 | [Bean注册](#basic-usage){#bean注册 .moved-anchor}、[Bean 注册表](#manual){#bean-注册表 .moved-anchor}、[自动扫描](#basic-usage){#自动扫描 .moved-anchor}、[手动注册](#manual){#手动注册 .moved-anchor}、[依赖获取](#injection){#依赖获取 .moved-anchor}、[自动注入](#injection){#自动注入 .moved-anchor}、[手动获取](#manual){#手动获取 .moved-anchor}、[模块主类](#provided){#模块主类 .moved-anchor}、[通过自动注入获取模块主类](#provided){#通过自动注入获取模块主类 .moved-anchor}、[手动获取](#manual){#手动获取-1 .moved-anchor}、[Bean 生命周期钩子](#lifecycle){#bean-生命周期钩子 .moved-anchor}、[@PostConstruct](#lifecycle){#postconstruct .moved-anchor}、[@PreDestroy](#lifecycle){#predestroy .moved-anchor}、[工厂方法 Bean](#factories){#工厂方法-bean .moved-anchor}、[插件实例注入](#provided){#插件实例注入 .moved-anchor}、[为什么使用此模式](#provided){#为什么使用此模式 .moved-anchor}、[构造函数注入示例](#injection){#构造函数注入示例 .moved-anchor}、[工作原理](#provided){#工作原理 .moved-anchor}、[服务优先级](#priority){#服务优先级 .moved-anchor} |
| 功能开关与可选依赖 | [条件注册](./conditional-registration){#条件注册 .moved-anchor} |
