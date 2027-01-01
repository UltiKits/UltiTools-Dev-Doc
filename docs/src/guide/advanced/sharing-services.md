# Shared Services

A shared service lets another module or plugin call your object and get a return value. It uses the `ServicesManager` of Bukkit and works between modules and external plugins in both directions. If you only want to say that something happened, use the [module event bus](./module-eventbus).

## Where the Interface Belongs {#service-interface}

Put the methods for others in an interface. Both sides must use the same interface class, so it can be in only one JAR:

| Provider | Consumer | The interface is in |
|---|---|---|
| Module | Module | The providing module |
| External plugin | Module | The external plugin. The module lists it under `depend:` or `softdepend:` in `plugin.yml` |
| Module | External plugin | The external plugin, or another plugin that both depend on. The module also lists it under `depend:` or `softdepend:` |
| External plugin | External plugin | The providing plugin. The consumer depends on it |

An external plugin cannot use classes from the JAR of a module.

::: danger Do not package the interface into the JAR of the consumer
Two copies of the interface are two different classes. The lookup gives `null`, without any other notice. Mark the dependency as `provided` in your build file.
:::

## Providing a Service {#providing}

<<< @/../examples/src/main/java/com/ultikits/docs/market/Quotes.java

<<< @/../examples/src/main/java/com/ultikits/docs/market/QuoteService.java

- A module passes `UltiTools.getInstance()`, because a module is not a Bukkit plugin. An external plugin passes itself.
- A module must have the `@PreDestroy` method. Without it, others still find the old object after the module unloads.
- Call `register` and `unregister` on the server thread. A [bean](./ioc-container) created at startup does.

## Using a Service {#using}

Put the code that uses the interface in a class of its own:

<<< @/../examples/src/main/java/com/ultikits/docs/market/QuoteClient.java

If the provider may not be installed, check by name before you use this class:

<<< @/../examples/src/main/java/com/ultikits/docs/market/QuoteBoard.java#use

::: warning Calling load directly is not enough
Without the provider, the interface class does not exist either, and `load(Quotes.class)` throws a `NoClassDefFoundError` instead of returning `null`. If the provider is a required dependency, the check by name is not needed.
:::

- Look the service up each time you use it, and do not keep the object in a field. After the provider unloads or is replaced, you would still have the old one.
- If there are several providers, you get the one with the highest `ServicePriority`.
- The service may not be there yet at startup. Between modules, [`@PluginDependency`](./module-dependencies) makes the provider load first. External plugins start after all modules, so a module should look their services up when a command runs or an event arrives.

## In-Game Mail <Badge type="info" text="7.15+" /> {#game-mail}

The framework defines `GameMailService`, an interface for mail. Inject it directly. You do not have to look it up, because each call finds the current mail service:

```java
if (!mail.isAvailable()) {
    return false; // No module or plugin that provides mail
}
MailResult result = mail.sendMailTo(null, "Market", playerId,
        "Your order", "Thank you!", item);
return result == MailResult.SENT;
```

Only `SENT` means that the mail was accepted. For every other result, give the items back to the player. Call it on the server thread.

To provide mail, implement this interface, and register and unregister it under `GameMailService.class` as shown above. Override `sendMailTo` and store the mail under the UUID. The default implementation only knows player names, and returns `UNKNOWN_RECEIVER` if it cannot find one. If you do not know whether the mail was stored, throw an exception and do not return a result, because the caller gives the items back.

## Where Old Links Went {#moved}

If you followed an old link, find the former heading here.

| Page | Former heading |
|---|---|
| This page | [Offering a service](#providing){#offering-a-service .moved-anchor}, [Using a service](#using){#using-a-service .moved-anchor} |
