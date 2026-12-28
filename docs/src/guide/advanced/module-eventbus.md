# Module EventBus

::: info Since v6.2.2
The Module EventBus is available starting from UltiTools-API v6.2.2.
:::

Modules and connected external plugins share one event bus. Both can publish through `UltiToolsAPI.getEventBus()` and subscribe with `@ModuleEventHandler` on a managed bean. Both sides need the same event class.

## Defining Events

Create a custom event by extending `ModuleEvent`:

Before compiling the `BalanceChangeEvent` example, [configure Lombok](../quick-start#lombok).

<<< @/../examples/src/main/java/com/ultikits/docs/eventbus/BalanceChangeEvent.java

Every `ModuleEvent` automatically carries:
- `sourceModule` — the name of the module that published the event (set via `setSourceModule()`)
- `timestamp` — the time the event was created (`System.currentTimeMillis()`)

## Annotation-Based Handlers

As of v7.14.1, registration warns about non-public handlers and ineffective `ignoreCancelled`. Make `@ModuleEventHandler` methods public and use `com.ultikits.ultitools.events.Cancellable` for cancellation.

Mark a method with `@ModuleEventHandler` in any managed bean. The framework discovers and registers it automatically:

<<< @/../examples/src/main/java/com/ultikits/docs/eventbus/AuditService.java

The method must be public, and must have **exactly one parameter** that extends `ModuleEvent`.

### Annotation Attributes

| Attribute | Type | Default | Description |
|-----------|------|---------|-------------|
| `priority` | `EventPriority` | `NORMAL` | Execution order — `LOWEST` runs first, `MONITOR` runs last |
| `ignoreCancelled` | `boolean` | `false` | If `true`, skip this handler when the event has been cancelled |

```java
@ModuleEventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
public void onHighPriority(BalanceChangeEvent event) {
    // Runs after NORMAL handlers, skips if event was cancelled
}
```

## Priority Order

Handlers execute in priority order from lowest to highest:

`LOWEST` → `LOW` → `NORMAL` → `HIGH` → `HIGHEST` → `MONITOR`

::: tip MONITOR Priority
Use `MONITOR` for read-only observation (logging, analytics). Avoid modifying event state at this priority.
:::

## Programmatic Subscriptions

For dynamic subscriptions (e.g., temporary listeners), use the EventBus API directly:

```java
EventBus eventBus = UltiToolsAPI.getEventBus();

// Simple subscription
Subscription sub = eventBus.subscribe(BalanceChangeEvent.class, event -> {
    player.sendMessage("Balance changed by " + BigDecimal.valueOf(event.getAmountCents(), 2));
});

// Later, unsubscribe when no longer needed
sub.unsubscribe();
```

Full options are also available:

```java
Subscription sub = eventBus.subscribe(
    BalanceChangeEvent.class,
    EventPriority.HIGH,
    true,       // ignoreCancelled
    "MyModule", // owner module name
    event -> { /* handler */ }
);
```

The returned `Subscription` provides:
- `unsubscribe()` — stop receiving events (safe to call multiple times)
- `isActive()` — check if the subscription is still active

## Publishing Events

### Synchronous

Handlers run on the calling thread in priority order:

```java
EventBus eventBus = UltiToolsAPI.getEventBus();

BalanceChangeEvent event = new BalanceChangeEvent(player.getUniqueId(), 10_000); // 100.00
event.setSourceModule("ExampleBank");
eventBus.publish(event);
```

### Asynchronous

As of v7.8.0, modules and external plugins share up to four workers. `publishAsync` returns immediately if no handler matches. With 256 events already waiting, the server thread keeps queueing events. Other publishers run the handlers on their own thread.

When the server thread queues more events under load, a WARNING reports the queue depth at most once every 30 seconds. Sustained overload increases memory use. Reduce the publishing rate or shorten the handlers. If the queue reaches its physical limit of `Integer.MAX_VALUE` entries, publishing on the server thread throws `RejectedExecutionException`. Memory may run out much earlier.

Queued events reach only handlers registered at publication and still registered at dispatch. Unloading a module or disconnecting an external plugin removes its handlers from future deliveries. At shutdown the bus stops accepting asynchronous events and allows up to five seconds for running and queued deliveries to finish. It then discards the remaining queue and interrupts workers. A running handler may still finish.

As of v7.14.1, rejected or discarded asynchronous deliveries at shutdown produce one warning per event class name. Use `publish` for cleanup while subscribers are still registered.

```java
eventBus.publishAsync(event);
```

::: warning Async Restrictions
- Cancellable events **cannot** be published asynchronously — the framework throws `IllegalArgumentException`
- Async handlers must not call most Bukkit API methods (as of v7.0.0, hand that work to the module's injected [`Scheduler`](/guide/advanced/scheduled-tasks#scheduler-api): `scheduler.entity(player).run(...)` for a player, `scheduler.global().run(...)` for server state)
:::

## Cancellable Events

Implement `Cancellable` to allow handlers to prevent further processing:

<<< @/../examples/src/main/java/com/ultikits/docs/eventbus/PlayerTradeEvent.java

A handler can cancel the event:

```java
@ModuleEventHandler(priority = EventPriority.LOW)
public void onTrade(PlayerTradeEvent event) {
    if (isBanned(event.getTrader())) {
        event.setCancelled(true); // Stops subsequent handlers with ignoreCancelled=true
    }
}
```

Handlers with `ignoreCancelled = true` will be skipped once the event is cancelled.

## Superclass Matching

Handlers registered for a parent event type also receive child events:

```java
// Catches ALL ModuleEvents
@ModuleEventHandler
public void onAnyEvent(ModuleEvent event) {
    Bukkit.getLogger().info("Event from " + event.getSourceModule());
}
```

A handler for `BalanceChangeEvent` will **not** receive other `ModuleEvent` subtypes.

## Error Isolation

As of v7.14.1, `EventBus.subscribe` also isolates `Error`, including `AssertionError`. The bus logs the failure and continues with later handlers. In tests, record the result in the handler and assert it after delivery.

## Automatic Lifecycle

For external plugins, connection registers annotated handlers and disconnection removes handlers owned by that connection. The `registerSelf()` and module replacement rules below apply only to modules.

- **Registration**: `@ModuleEventHandler` methods are registered on every singleton in the module's container once `registerSelf()` returns `true`. An object added with `registerType(...)` is not scanned: register a manually created handler object with `registerSingleton(...)`, or subscribe it with `EventBus#subscribe(...)`
- **Cleanup**: All handlers owned by a module are automatically unregistered when the module is unloaded

Since v6.3.0 the framework tracks which module instance owns a handler when it can identify the owner. `@ModuleEventHandler` methods and programmatic subscriptions made while the framework loads your module (its container refresh, where `@PostConstruct` runs, and `registerSelf()`) belong to that instance. As documented for v6.3.2, the registration scope opens before component scanning and main-class singleton registration, covering `@PostConstruct` on the main class and its injected beans. A programmatic subscription made later with the `ownerModule` overload belongs to the instance the framework lists as loaded under that name, and to the older one while a newer instance is replacing it. A subscription made by name in your module's constructor belongs to the instance listed under that name at that moment: none at the first load, and the older instance while a newer one is being loaded. Subscribe in `registerSelf()`, or, if you hold your module instance, use `subscribe(eventType, priority, ignoreCancelled, ownerModule, ownerInstance, consumer)`, which records it directly. A subscription made after load without an owner name belongs to no module and is never released automatically; unsubscribe it yourself.

When code registers a higher version of a running module, the framework releases the handlers recorded against the old instance before the new instance's container refresh. The released handlers receive no events during the handover.

As of v7.7.3, the documentation clarifies when those handlers can be restored. If loading fails before the new instance's `registerSelf()` returns `true`, the framework removes the handlers recorded against the new instance and restores the released handlers. Once the hook returns `true`, the framework unloads the old instance. An exception during subsequent resource, command or listener registration can leave both instances unloaded, removing the handlers recorded against either instance. A subscription made by name in the first instance's constructor can still receive events because it was recorded against neither instance.

You do not need to manage handler lifecycle manually for annotation-based handlers.

## Complete Example

**Economy module** publishes an event when balance changes:

```java
// In ExampleBank module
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
        // ... update database ...

        BalanceChangeEvent event = new BalanceChangeEvent(player, oldBalanceCents, newBalanceCents);
        event.setSourceModule(plugin.getPluginName());
        UltiToolsAPI.getEventBus().publish(event);
    }
}
```

**Separate audit module** receives it without calling the economy module; it only needs the event class:

<<< @/../examples/src/main/java/com/ultikits/docs/eventbus/complete/AuditLogService.java

::: tip Cross-Module Communication
The EventBus is ideal for scenarios where modules need to react to each other's actions without tight coupling.
Typical examples include economy changes triggering audit logs, player teleport events triggering region checks, and custom game events coordinating multiple modules.
:::
