# Module Event Bus

The module event bus tells other modules that something happened. The publisher does not need to know who is listening and gets no return value. If you need one, use [shared services](./sharing-services).

Modules and connected external plugins share one bus.

## Publishing and Receiving {#basic-usage}

First define an event that extends `ModuleEvent`:

<<< @/../examples/src/main/java/com/ultikits/docs/market/TradeEvent.java

Publish it:

<<< @/../examples/src/main/java/com/ultikits/docs/market/Trades.java#publish

The receiver writes a method in any [bean](./ioc-container):

<<< @/../examples/src/main/java/com/ultikits/docs/market/TradeAudit.java

- The method must be `public` and have exactly one parameter, of the type of your event. Otherwise it receives nothing, and the log has a warning.
- `publish` runs all handler methods one after another on the current thread and returns when they are done. They run on whatever thread you publish from.
- If one method fails, the log has a warning and the others still run. The publisher is not told.

Both sides must use the same class. Which JAR it belongs in is the same as for [the interface of a shared service](./sharing-services#service-interface).

In tests, do not put assertions in a handler method, because a failed one is just logged like any other error. Store the result first, and check it after publishing.

## Order {#attributes}

```java
@ModuleEventHandler(priority = EventPriority.HIGH,
        ignoreCancelled = true)
```

| Attribute | Default | Purpose |
|---|---|---|
| `priority` | `NORMAL` | The order is `LOWEST`, `LOW`, `NORMAL`, `HIGH`, `HIGHEST`, `MONITOR`. Use `MONITOR` only for recording, and do not change the event there |
| `ignoreCancelled` | `false` | `true` means that the method no longer runs once the event is cancelled |

A method whose parameter is a parent class also receives events of the subclasses. With `ModuleEvent` it receives all events.

## Letting Others Say No {#cancellable}

To ask before doing something, use an event that can be cancelled:

<<< @/../examples/src/main/java/com/ultikits/docs/market/TradeRequestEvent.java

<<< @/../examples/src/main/java/com/ultikits/docs/market/Trades.java#ask

Another module cancels it like this:

<<< @/../examples/src/main/java/com/ultikits/docs/market/TradeRules.java#rule

::: warning Use the Cancellable of the framework
Implement `com.ultikits.ultitools.events.Cancellable`. With the Bukkit interface of the same name, `ignoreCancelled` has no effect, and there is only a warning.
:::

## Handling in the Background {#async}

`publishAsync(event)` does not wait for the handler methods.

- Most of the time they run on a background thread. They cannot call most of the Bukkit API there and have to switch back with the [`Scheduler`](./scheduling/scheduler).
- If too many events are waiting, an event published from a background thread is handled by the publisher itself. From the server thread it still joins the queue, so do not publish large numbers every tick.
- An event that can be cancelled throws an `IllegalArgumentException`.
- When the server stops, it waits at most 5 seconds, and events not handled by then are dropped. Use `publish` if an event has to arrive.

## Subscribing in Code {#subscribe}

To listen only for a while, use `subscribe`:

```java
EventBus events = UltiToolsAPI.getEventBus();
Subscription trades = events.subscribe(TradeEvent.class,
        event -> player.sendMessage("Sold: " + event.getItem()));

// When it is no longer needed
trades.unsubscribe();
```

`@ModuleEventHandler` methods are removed automatically on unload or disconnect. For `subscribe`, it depends on when you call it:

| When you subscribe | On unload or disconnect |
|---|---|
| While the module loads, such as in `registerSelf()` or `@PostConstruct` | Removed automatically |
| In a bean of an external plugin while it connects, such as in `@PostConstruct` | Removed automatically |
| Later, including code after `connect` in `onEnable()` of an external plugin | Not removed. Call `unsubscribe()` yourself |

::: danger If you forget to unsubscribe, events still arrive after unloading
When you subscribe later, keep the returned `Subscription` and cancel it in [`@PreDestroy`](./ioc-container#lifecycle) or `onDisable()`.
:::

You can also give your own name when you subscribe, and then it is removed automatically. A module gives the module name, an external plugin the plugin name:

```java
events.subscribe(TradeEvent.class, EventPriority.NORMAL, false,
        "MyPlugin", event -> { /* … */ });
```

`@ModuleEventHandler` methods are not found in objects registered with [`registerType`](./ioc-container#manual).

## Where Old Links Went {#moved}

If you followed an old link, find the former heading here.

| Page | Former heading |
|---|---|
| This page | [Defining Events](#basic-usage){#defining-events .moved-anchor}, [Annotation-Based Handlers](#basic-usage){#annotation-based-handlers .moved-anchor}, [Annotation Attributes](#attributes){#annotation-attributes .moved-anchor}, [Priority Order](#attributes){#priority-order .moved-anchor}, [Programmatic Subscriptions](#subscribe){#programmatic-subscriptions .moved-anchor}, [Publishing Events](#basic-usage){#publishing-events .moved-anchor}, [Synchronous](#basic-usage){#synchronous .moved-anchor}, [Asynchronous](#async){#asynchronous .moved-anchor}, [Cancellable Events](#cancellable){#cancellable-events .moved-anchor}, [Superclass Matching](#attributes){#superclass-matching .moved-anchor}, [Error Isolation](#basic-usage){#error-isolation .moved-anchor}, [Automatic Lifecycle](#subscribe){#automatic-lifecycle .moved-anchor}, [Complete Example](#basic-usage){#complete-example .moved-anchor} |
