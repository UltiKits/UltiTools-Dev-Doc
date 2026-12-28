# 模块事件总线

::: info 自 v6.2.2 起
模块事件总线从 UltiTools-API v6.2.2 开始可用。
:::

模块和已连接外部插件共用同一个事件总线。两者都可以通过 `UltiToolsAPI.getEventBus()` 发布事件，在托管 Bean 上用 `@ModuleEventHandler` 订阅。双方需要使用同一个事件类。

## 定义事件

通过继承 `ModuleEvent` 创建自定义事件：

编译 `BalanceChangeEvent` 示例前，请先[配置 Lombok](../quick-start#lombok)。

<<< @/../examples/src/main/java/com/ultikits/docs/eventbus/BalanceChangeEvent.java

每个 `ModuleEvent` 自动携带：
- `sourceModule` — 发布事件的模块名称（通过 `setSourceModule()` 设置）
- `timestamp` — 事件创建的时间戳（`System.currentTimeMillis()`）

## 注解方式处理器

自 v7.14.1 起，注册时会对非公开处理方法和无效的 `ignoreCancelled` 发出警告。`@ModuleEventHandler` 方法必须公开，取消事件须使用 `com.ultikits.ultitools.events.Cancellable`。

在任何托管 Bean 中使用 `@ModuleEventHandler` 标记方法。框架会自动发现并注册：

<<< @/../examples/src/main/java/com/ultikits/docs/eventbus/AuditService.java

方法必须是 public 的，且必须有**且仅有一个**继承 `ModuleEvent` 的参数。

### 注解属性

| 属性 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| `priority` | `EventPriority` | `NORMAL` | 执行顺序 — `LOWEST` 最先执行，`MONITOR` 最后执行 |
| `ignoreCancelled` | `boolean` | `false` | 如果为 `true`，当事件被取消后跳过此处理器 |

```java
@ModuleEventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
public void onHighPriority(BalanceChangeEvent event) {
    // 在 NORMAL 处理器之后执行，如果事件被取消则跳过
}
```

## 优先级顺序

处理器按优先级从低到高顺序执行：

`LOWEST` → `LOW` → `NORMAL` → `HIGH` → `HIGHEST` → `MONITOR`

::: tip MONITOR 优先级
使用 `MONITOR` 进行只读观察（日志、统计）。在此优先级避免修改事件状态。
:::

## 编程式订阅

对于动态订阅（如临时监听器），可以直接使用 EventBus API：

```java
EventBus eventBus = UltiToolsAPI.getEventBus();

// 简单订阅
Subscription sub = eventBus.subscribe(BalanceChangeEvent.class, event -> {
    player.sendMessage("余额变动: " + BigDecimal.valueOf(event.getAmountCents(), 2));
});

// 稍后不再需要时取消订阅
sub.unsubscribe();
```

也支持完整选项：

```java
Subscription sub = eventBus.subscribe(
    BalanceChangeEvent.class,
    EventPriority.HIGH,
    true,       // ignoreCancelled
    "MyModule", // 所属模块名
    event -> { /* 处理器 */ }
);
```

返回的 `Subscription` 提供：
- `unsubscribe()` — 停止接收事件（可安全多次调用）
- `isActive()` — 检查订阅是否仍然活跃

## 发布事件

### 同步发布

处理器在调用线程上按优先级顺序执行：

```java
EventBus eventBus = UltiToolsAPI.getEventBus();

BalanceChangeEvent event = new BalanceChangeEvent(player.getUniqueId(), 10_000); // 100.00
event.setSourceModule("ExampleBank");
eventBus.publish(event);
```

### 异步发布

自 v7.8.0 起，模块和外部插件共用最多 4 个工作线程。没有匹配的处理器时，`publishAsync` 直接返回。队列中已有 256 个事件时，主线程发布的事件继续排队，其他线程发布的事件由调用线程直接处理。

主线程继续向满队列发布时，框架会记录包含队列深度的 WARNING，两次警告至少间隔 30 秒。持续过载会增加内存占用。请降低发布频率或缩短处理时间。队列达到 `Integer.MAX_VALUE` 条的容量上限后，主线程发布事件会抛出 `RejectedExecutionException`。内存可能在达到上限前就已耗尽。

排队中的事件只会发给发布时已注册、执行时仍在的处理器。模块卸载或外部插件断开连接后，原处理器不会再收到这些事件。关服时，事件总线停止接收新异步事件，最多等待 5 秒，让正在处理和排队中的事件完成投递。超时后丢弃剩余队列并中断工作线程，已开始的处理器仍可能执行完毕。

自 v7.14.1 起，关服时拒绝或丢弃的异步投递按事件类名各警告一次。清理工作请在订阅者注销前用 `publish` 同步投递。

```java
eventBus.publishAsync(event);
```

::: warning 异步限制
- 可取消事件**不能**异步发布 — 框架会抛出 `IllegalArgumentException`
- 异步处理器不能调用大多数 Bukkit API 方法（自 v7.0.0 起，把这部分工作交给模块注入的 [`Scheduler`](/zh/guide/advanced/scheduled-tasks#调度器-api)：与玩家相关用 `scheduler.entity(player).run(...)`，与服务器状态相关用 `scheduler.global().run(...)`）
:::

## 可取消事件

实现 `Cancellable` 接口允许处理器阻止后续处理：

<<< @/../examples/src/main/java/com/ultikits/docs/eventbus/PlayerTradeEvent.java

处理器可以取消事件：

```java
@ModuleEventHandler(priority = EventPriority.LOW)
public void onTrade(PlayerTradeEvent event) {
    if (isBanned(event.getTrader())) {
        event.setCancelled(true); // 设置 ignoreCancelled=true 的后续处理器将被跳过
    }
}
```

设置了 `ignoreCancelled = true` 的处理器在事件被取消后会被跳过。

## 父类匹配

注册到父事件类型的处理器也会接收子事件：

```java
// 捕获所有 ModuleEvent
@ModuleEventHandler
public void onAnyEvent(ModuleEvent event) {
    Bukkit.getLogger().info("事件来自 " + event.getSourceModule());
}
```

注册到 `BalanceChangeEvent` 的处理器**不会**接收其他 `ModuleEvent` 子类型。

## 错误隔离

自 v7.14.1 起，`EventBus.subscribe` 注册的处理器抛出 `Error`（包括 `AssertionError`）时，总线也会记录错误并继续调用后续处理器。测试时请在处理器内记录结果，投递完成后再断言。

## 自动生命周期

外部插件连接时注册带注解的处理器，断开时移除该连接拥有的处理器。下面的 `registerSelf()` 和模块替换流程仅适用于模块。

- **注册**：`registerSelf()` 返回 `true` 之后，模块容器中每个单例上的 `@ModuleEventHandler` 方法都会被注册。通过 `registerType(...)` 添加的对象不会被扫描：手动创建的处理器对象请用 `registerSingleton(...)` 注册，或通过 `EventBus#subscribe(...)` 订阅
- **清理**：当模块卸载时，该模块拥有的所有处理器会被自动注销

自 v6.3.0 起，框架在能确定处理器归属时会记录所属的模块实例。`@ModuleEventHandler` 方法，以及框架加载模块期间（容器刷新，即 `@PostConstruct` 运行时，和 `registerSelf()` 中）的编程式订阅，属于该实例。v6.3.2 文档明确：注册范围在组件扫描和主类单例注册之前打开，覆盖主类及其注入 Bean 的 `@PostConstruct`。加载之后用带 `ownerModule` 的重载订阅的，属于框架以该名称列为已加载的那个实例；新实例正在替换旧实例时，属于旧实例。在模块构造器中按名称订阅的，属于此时以该名称列出的实例：首次加载时没有这样的实例，新实例加载期间则是旧实例。请在 `registerSelf()` 中订阅；如果你手上有模块实例，也可以使用 `subscribe(eventType, priority, ignoreCancelled, ownerModule, ownerInstance, consumer)`，直接记下实例。加载之后不带所属模块名的订阅不属于任何模块，不会被自动注销，需要你自己取消。

代码注册运行中模块的更高版本时，框架会在新实例刷新容器前释放注册在旧实例名下的处理器。这些处理器在交接期间收不到事件。

v7.7.3 的文档明确了处理器的恢复条件。如果新实例在 `registerSelf()` 返回 `true` 前加载失败，框架会注销注册在新实例名下的处理器，恢复先前释放的处理器。一旦该方法返回 `true`，框架就会卸载旧实例。后续注册资源、命令或监听器时若抛出异常，两个实例都可能被卸载，注册在这两个实例名下的处理器也会被注销。首次加载时在构造器里按名称创建的订阅不属于这两个实例中的任何一个，因此仍可能收到事件。

对于注解方式的处理器，你不需要手动管理生命周期。

## 完整示例

**经济模块**在余额变化时发布事件：

```java
// 在 ExampleBank 模块中
public class BalanceChangeEvent extends ModuleEvent {
    @Getter private final UUID player;
    @Getter private final long oldBalanceCents;
    @Getter private final long newBalanceCents;

    public BalanceChangeEvent(UUID player, long oldBalanceCents, long newBalanceCents) {
        this.player = player;
        this.oldBalanceCents = oldBalanceCents;
        this.newBalanceCents = newBalanceCents;
    }
}

@Service
public class EconomyService {
    @Autowired
    private UltiToolsPlugin plugin;

    public void setBalanceCents(UUID player, long newBalanceCents) {
        long oldBalanceCents = getBalanceCents(player);
        // ... 更新数据库 ...

        BalanceChangeEvent event = new BalanceChangeEvent(player, oldBalanceCents, newBalanceCents);
        event.setSourceModule(plugin.getPluginName());
        UltiToolsAPI.getEventBus().publish(event);
    }
}
```

**独立的审计模块**无需调用经济模块即可接收事件，它只需要事件类：

<<< @/../examples/src/main/java/com/ultikits/docs/eventbus/complete/AuditLogService.java

::: tip 跨模块通信
EventBus 非常适合模块需要对彼此的操作做出反应但又不想紧耦合的场景。
常见例子包括经济变化触发审计日志或通知、玩家传送事件触发区域检查、以及自定义游戏事件协调多个模块。
:::
