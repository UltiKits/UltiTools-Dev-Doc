# Event Listeners

This page explains how to listen to Bukkit events, such as a player joining or breaking a block. Modules notify each other with the [module event bus](../advanced/module-eventbus).

## Creating a Listener {#basic-usage}

<<< @/../examples/src/main/java/com/ultikits/docs/market/JoinListener.java

The framework creates and registers it at startup and removes it on unload. The same happens for an external plugin after it [connects](../advanced/external-plugin-api). A listener is a [bean](../advanced/ioc-container). Put other services it needs in the constructor.

Events and methods are written as in Paper. See the [Paper documentation](https://docs.papermc.io/paper/dev/event-listeners).

::: danger Do not call registerEvents of Bukkit as well
The framework has already registered it. If you register it again, the method runs twice, for example giving a reward twice, without any warning.
:::

If the class does not implement `Listener`, it receives no events, and the log has a warning.

To let the server owner turn a listener on and off, use [`@EnabledBy`](../advanced/conditional-registration#enabled-by).

## Threads {#threads}

Most events are on the server thread. Those whose name starts with `Async`, such as `AsyncChatEvent`, can be on another thread. You must not change players or worlds there. Pass that work to the [`Scheduler`](../advanced/scheduling/scheduler):

```java
@EventHandler
public void onChat(AsyncChatEvent event) {
    Player player = event.getPlayer();
    scheduler.entity(player).run(() -> player.giveExp(1));
}
```

To cancel or change an event, do it before the method returns. Code passed to the `Scheduler` runs too late for that.

## Deciding When to Register {#manual-registration}

With `@EventListener(manualRegister = true)`, the framework does not register the listener by itself. The module registers it when needed:

```java
getListenerManager().register(this, JoinListener.class);
```

A listener registered this way is also removed on unload. Registering the same one twice counts once, and the log has a warning. Do not use `registerEvents` of Bukkit, because then you have to remove it yourself.

## Temporary Listener {#temporary-listener}

To wait for something like a player clicking a block, use a `TempListener`:

<<< @/../examples/src/main/java/com/ultikits/docs/market/StallPicker.java#pick

- The handler returns `true` to stop listening and `false` to go on. This does not cancel the event. To cancel it, call `event.setCancelled(true)`.
- Only events for which `filter` returns `true` reach the handler. Both run on the thread of the event.
- The default priority is `NORMAL`. Change it with `priority(...)`.

::: warning The framework does not remove a temporary listener for you
The player may never click. Keep the listener as shown above, and call `unregister()` when the player leaves and in `@PreDestroy`. If the module fails to start, `@PreDestroy` runs too.
:::

`listen(handler)` creates and registers in one step but returns nothing, so you cannot remove the listener later. Use it only if the handler is sure to return `true`.

## Where Old Links Went {#moved}

If you followed an old link, find the former heading here.

| Page | Former heading |
|---|---|
| This page | [Create a Listener](#basic-usage){#create-a-listener .moved-anchor}, [Register Event Listener](#manual-registration){#register-event-listener .moved-anchor}, [Temporary Listener Builder](#temporary-listener){#temporary-listener-builder .moved-anchor}, [Legacy Temporary Listener (SimpleTempListener)](#temporary-listener){#legacy-temporary-listener-simpletemplistener .moved-anchor} |
| Module Event Bus | [Module Event Bus](../advanced/module-eventbus){#module-event-bus .moved-anchor} |
