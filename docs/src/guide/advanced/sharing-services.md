# Sharing Services

A service is an object that one module or plugin offers and others call. To share one, use `ServicesManager` from the Bukkit API. It works in both directions between UltiTools modules and external plugins, and needs no UltiTools-specific registration.

To announce that something happened without expecting an answer, publish an event on the [Module EventBus](./module-eventbus) instead.

## Service interface {#service-interface}

Publish the service under an interface, and keep its implementation in the module or plugin that offers it. The provider and the consumers must load the same interface class. Where to put the interface depends on who uses it:

| Provider | Consumer | JAR that contains the interface |
|---|---|---|
| Module | Module | The provider module. All modules share one class loader. |
| External plugin | Module | The external plugin. The module lists the plugin under `depend:` or `softdepend:` in its `plugin.yml`. |
| Module | External plugin | The external plugin, or a separate plugin that both declare. The module lists the plugin that contains the interface under `depend:` or `softdepend:` in its `plugin.yml`. An external plugin cannot load classes from a module JAR. |
| External plugin | External plugin | The provider plugin. The consumer declares it as a dependency. |

Add the JAR that contains the interface to the consumer's build with `provided` scope. Do not bundle a copy in the consumer. A second copy can be a different class to the server, and the lookup then returns `null`.

## Offering a service

For in-game mail, implement `GameMailService` and call `Bukkit.getServicesManager().register(GameMailService.class, this, UltiTools.getInstance(), ServicePriority.Normal)` from the module bean. Unregister the same instance on unload. Other modules and external plugins call `Bukkit.getServicesManager().load(GameMailService.class)`. Check for `null` before calling `isAvailable()`. Injection always supplies the framework fallback, whose `isAvailable()` returns `false` even with a mail module installed.

Register the service when its bean is ready, and unregister the same object when the bean is destroyed:

```java
package com.example.quotes;

public interface Quotes {
    String quoteOfTheDay();
}
```

```java
@Service
public class QuoteService implements Quotes {
    @PostConstruct
    public void offer() {
        Bukkit.getServicesManager().register(Quotes.class, this, UltiTools.getInstance(), ServicePriority.Normal);
    }

    @PreDestroy
    public void withdraw() {
        Bukkit.getServicesManager().unregister(Quotes.class, this);
    }

    @Override
    public String quoteOfTheDay() {
        return "Measure twice, cut once.";
    }
}
```

`register` needs a Bukkit plugin as the owner. A module is not a Bukkit plugin, so it passes `UltiTools.getInstance()`. An external plugin passes itself: inject `Plugin` into the service, as described in [Plugin injection types](./external-plugin-api#plugin-injection).

Bukkit removes registrations only when their owner is disabled. For a module, the owner is UltiTools, so Bukkit does not remove the service when only the module is unloaded. Always keep the `@PreDestroy` method in a module. The framework calls it when the module is unloaded, and also when the module fails later in its start-up. In an external plugin, it withdraws the service when the plugin disconnects from UltiTools.

Bukkit fires a server event for each registration, so call `register` and `unregister` on the server's main thread. Singleton services created at module start meet this requirement.

## Using a service

Look the service up each time you need it, and handle its absence. Put the code that refers to the interface in a class of its own:

```java
/** The only class in the consumer that refers to Quotes. */
final class QuoteClient {
    private QuoteClient() {
    }

    static String quoteOrNull() {
        Quotes quotes = Bukkit.getServicesManager().load(Quotes.class);
        return quotes == null ? null : quotes.quoteOfTheDay();
    }
}
```

Before calling that class, check by name that the service is offered:

```java
boolean offered = Bukkit.getServicesManager().getKnownServices().stream()
        .anyMatch(type -> type.getName().equals("com.example.quotes.Quotes"));
String quote = offered ? QuoteClient.quoteOrNull() : null;
player.sendMessage(quote == null ? "No quote is available." : quote);
```

This example works when nobody has registered the service and when an optional provider is not installed. The two cases differ: `load` returns `null` only if the interface class can be loaded. If the interface is in the JAR of a provider that is not installed, `load(Quotes.class)` throws `NoClassDefFoundError` before a `null` check can run. The check by name does not load the interface.

If the provider is a required dependency, the interface is always present and you can call `QuoteClient` without the check by name.

Do not keep the returned object in a field. After its module is unloaded, the object still exists although the module no longer runs. A stored reference also prevents a replacement from being used. If several providers register the same interface, `load` returns the one with the highest `ServicePriority`.

`ServicesManager` does not start providers in any particular order. Between modules, declare the provider in `@PluginDependency` so that it loads first; see [Module Load Ordering](./module-dependencies). External plugins that depend on UltiTools are enabled after all modules have loaded, so a module cannot find their services in `registerSelf()` or `@PostConstruct`. Look them up when a command or event needs them.
