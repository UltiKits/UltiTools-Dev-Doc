# 模块事件总线

模块事件总线用来告诉别的模块「某件事发生了」。发布的一方不用知道谁在听，也得不到返回值。需要返回值时，用[共享服务](./sharing-services)。

模块和连接的外部插件用的是同一条总线。

## 发布和接收 {#basic-usage}

先定义事件，继承 `ModuleEvent`：

<<< @/../examples/src/main/java/com/ultikits/docs/market/TradeEvent.java

发布：

<<< @/../examples/src/main/java/com/ultikits/docs/market/Trades.java#publish

接收的一方在任何 [Bean](./ioc-container) 里写一个方法：

<<< @/../examples/src/main/java/com/ultikits/docs/market/TradeAudit.java

- 方法必须是 `public`，只有一个参数，类型是你的事件。写错时不会收到事件，日志里有一条警告。
- `publish` 在当前线程上依次运行所有处理方法，全部结束后才返回。从哪个线程发布，处理方法就在哪个线程上。
- 某个方法出错时，日志里有警告，其他方法照常运行。发布的一方不知道。

两边用的必须是同一个类。事件类放在哪个 JAR 里，和[共享服务的接口](./sharing-services#service-interface)一样。

测试时不要在处理方法里写断言，失败也会被当作出错而记录下来。先把结果存起来，发布以后再检查。

## 顺序 {#attributes}

```java
@ModuleEventHandler(priority = EventPriority.HIGH,
        ignoreCancelled = true)
```

| 属性 | 默认值 | 作用 |
|---|---|---|
| `priority` | `NORMAL` | 顺序是 `LOWEST`、`LOW`、`NORMAL`、`HIGH`、`HIGHEST`、`MONITOR`。`MONITOR` 只用来记录，不要改事件 |
| `ignoreCancelled` | `false` | `true` 表示事件被取消后不再运行这个方法 |

参数是父类时，也会收到子类的事件。写 `ModuleEvent` 就能收到所有事件。

## 让别人阻止 {#cancellable}

先问一声再做时，用可以取消的事件：

<<< @/../examples/src/main/java/com/ultikits/docs/market/TradeRequestEvent.java

<<< @/../examples/src/main/java/com/ultikits/docs/market/Trades.java#ask

别的模块这样取消：

<<< @/../examples/src/main/java/com/ultikits/docs/market/TradeRules.java#rule

::: warning 用框架自己的 Cancellable
要实现 `com.ultikits.ultitools.events.Cancellable`。用了 Bukkit 的同名接口时，`ignoreCancelled` 不起作用，只有一条警告。
:::

## 在后台处理 {#async}

`publishAsync(event)` 不等处理方法结束。

- 多数时候在后台线程上运行，这时不能调用大多数 Bukkit API，要用 [`Scheduler`](./scheduling/scheduler) 切换回去。
- 太多事件在排队时，从后台线程发布的事件由发布者自己运行处理方法。从服务器线程发布的仍然排队，所以不要每个 tick 都大量发布。
- 可以取消的事件会抛出 `IllegalArgumentException`。
- 关服时最多再等 5 秒，没处理完的事件会丢掉。一定要送到时用 `publish`。

## 在代码里订阅 {#subscribe}

只想听一段时间时，用 `subscribe`：

```java
EventBus events = UltiToolsAPI.getEventBus();
Subscription trades = events.subscribe(TradeEvent.class,
        event -> player.sendMessage("Sold: " + event.getItem()));

// 不再需要时
trades.unsubscribe();
```

`@ModuleEventHandler` 方法在卸载或断开时自动移除。用 `subscribe` 订阅的要看在什么时候订阅：

| 什么时候订阅 | 卸载或断开时 |
|---|---|
| 模块加载期间，例如 `registerSelf()` 或 `@PostConstruct` 里 | 自动移除 |
| 外部插件的 Bean 在连接期间，例如 `@PostConstruct` 里 | 自动移除 |
| 之后，包括外部插件 `onEnable()` 里 `connect` 后面的代码 | 不移除，要自己 `unsubscribe()` |

::: danger 忘了取消订阅，卸载后还会收到事件
之后才订阅时，保存返回的 `Subscription`，在 [`@PreDestroy`](./ioc-container#lifecycle) 或 `onDisable()` 里取消。
:::

也可以在订阅时写上自己的名字，这样会自动移除。模块写模块名，外部插件写插件名：

```java
events.subscribe(TradeEvent.class, EventPriority.NORMAL, false,
        "MyPlugin", event -> { /* … */ });
```

用 [`registerType`](./ioc-container#manual) 注册的对象，它的 `@ModuleEventHandler` 方法不会被找到。

## 旧链接去哪了 {#moved}

打开旧链接时，可以在这里找到原来的内容。

| 现在的页面 | 原来的标题 |
|---|---|
| 本页 | [定义事件](#basic-usage){#定义事件 .moved-anchor}、[注解方式处理器](#basic-usage){#注解方式处理器 .moved-anchor}、[注解属性](#attributes){#注解属性 .moved-anchor}、[优先级顺序](#attributes){#优先级顺序 .moved-anchor}、[编程式订阅](#subscribe){#编程式订阅 .moved-anchor}、[发布事件](#basic-usage){#发布事件 .moved-anchor}、[同步发布](#basic-usage){#同步发布 .moved-anchor}、[异步发布](#async){#异步发布 .moved-anchor}、[可取消事件](#cancellable){#可取消事件 .moved-anchor}、[父类匹配](#attributes){#父类匹配 .moved-anchor}、[错误隔离](#basic-usage){#错误隔离 .moved-anchor}、[自动生命周期](#subscribe){#自动生命周期 .moved-anchor}、[完整示例](#basic-usage){#完整示例 .moved-anchor} |
