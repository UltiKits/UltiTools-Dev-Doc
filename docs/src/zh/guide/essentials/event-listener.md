# 事件监听器

本页说明怎样监听 Bukkit 事件，例如玩家加入或破坏方块。模块之间互相通知用[模块事件总线](../advanced/module-eventbus)。

## 创建监听器 {#basic-usage}

<<< @/../examples/src/main/java/com/ultikits/docs/market/JoinListener.java

框架在启动时创建并注册它，卸载时移除。外部插件[连接](../advanced/external-plugin-api)之后也一样。监听器是 [Bean](../advanced/ioc-container)，需要别的服务时写在构造器里。

事件和方法的写法是 Paper 的，见 [Paper 的说明](https://docs.papermc.io/paper/dev/event-listeners)。

::: danger 不要再自己调用 Bukkit 的 registerEvents
框架已经注册过了。再注册一次，方法会运行两次，例如奖励发两遍，而且没有警告。
:::

类没有实现 `Listener` 时收不到事件，日志里有警告。

要让服主开关一个监听器，用 [`@EnabledBy`](../advanced/conditional-registration#enabled-by)。

## 线程 {#threads}

多数事件在服务器线程上。名字以 `Async` 开头的，例如 `AsyncChatEvent`，可能在别的线程上，在那里不能操作玩家和世界，要交给 [`Scheduler`](../advanced/scheduling/scheduler)：

```java
@EventHandler
public void onChat(AsyncChatEvent event) {
    Player player = event.getPlayer();
    scheduler.entity(player).run(() -> player.giveExp(1));
}
```

要取消或修改事件，必须在方法返回之前做。交给 `Scheduler` 的代码运行时已经太晚了。

## 自己决定什么时候注册 {#manual-registration}

写 `@EventListener(manualRegister = true)`，框架就不会自动注册。模块在需要时注册：

```java
getListenerManager().register(this, JoinListener.class);
```

这样注册的在卸载时也会移除。同一个监听器注册两次只算一次，日志里有警告。不要用 Bukkit 的 `registerEvents`，那样要自己移除。

## 临时监听 {#temporary-listener}

等玩家点一个方块这类事，用 `TempListener`：

<<< @/../examples/src/main/java/com/ultikits/docs/market/StallPicker.java#pick

- 处理方法返回 `true` 表示不再听，返回 `false` 表示继续听。它不会取消事件，要取消就调用 `event.setCancelled(true)`。
- `filter` 返回 `true` 的事件才会交给处理方法。两者都在事件所在的线程上运行。
- 默认优先级是 `NORMAL`，用 `priority(...)` 修改。

::: warning 框架不会替你移除临时监听
玩家可能一直不点。请像上面那样保存它，在玩家离开时和 `@PreDestroy` 里调用 `unregister()`。模块启动失败时，`@PreDestroy` 也会运行。
:::

`listen(handler)` 一步完成创建和注册，但不返回对象，以后无法移除。只在处理方法一定会返回 `true` 时用它。

## 旧链接去哪了 {#moved}

打开旧链接时，可以在这里找到原来的内容。

| 现在的页面 | 原来的标题 |
|---|---|
| 本页 | [创建监听器](#basic-usage){#创建监听器 .moved-anchor}、[监听器注册](#manual-registration){#监听器注册 .moved-anchor}、[临时事件监听](#temporary-listener){#临时事件监听 .moved-anchor}、[临时监听器构建器](#temporary-listener){#临时监听器构建器 .moved-anchor}、[传统临时监听器（SimpleTempListener）](#temporary-listener){#传统临时监听器-simpletemplistener .moved-anchor} |
| 模块事件总线 | [模块事件总线](../advanced/module-eventbus){#module-event-bus .moved-anchor} |
