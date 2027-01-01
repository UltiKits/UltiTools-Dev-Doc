# IoC Container

The framework creates objects such as services, commands and listeners, and passes in the other objects they need. The place where it keeps them is called the container, and the objects in it are called beans. You write only annotations and constructor parameters. There is no `new` of your own and no static `getInstance()`.

## Declaring and Using Beans {#basic-usage}

With `@Service` on a class, it is a bean:

<<< @/../examples/src/main/java/com/ultikits/docs/market/Prices.java

Another bean names it in its constructor, and the framework passes it in:

<<< @/../examples/src/main/java/com/ultikits/docs/market/Shop.java

`Discount` is an interface. The framework [chooses an implementation](#priority).

By default there is one instance of each bean, and everyone uses the same one. Command classes and listeners are beans too and work the same way.

The framework looks for these annotations in the [scanned packages](./auto-register#packages) of a module: `@Service`, `@Component`, `@CmdExecutor`, `@EventListener` and `@Configuration`. For an external plugin, it scans the package of the main class and those below. It scans only your own JAR. Classes in other JARs are not found, even in a package of the same name.

::: warning Two beans cannot have the same name
The default name is the class name with a lower-case first letter. If two packages have classes of the same name, the module does not load. Give one of them a name, for example `@Service("shopPrices")`.
:::

## Constructors and Fields {#injection}

Prefer a constructor, and write only one. If there are several, the framework uses the one without parameters first. Only if there is none does it use the one with the most parameters.

If there is no bean for a parameter, the module does not load or the external plugin cannot connect. The log names the class.

Fields can be injected too. They are the only way for something that may be missing:

```java
@Autowired(required = false)
private PriceFormatter formatter; // null if there is none
```

- `@Autowired` works only on fields. On a constructor or method it has no effect, and the log has a warning.
- Fields cannot be used in the constructor yet, because they are filled in afterwards. Put preparation that needs them in [`@PostConstruct`](#lifecycle).
- Two classes cannot need each other in their constructors. Change one of them to a field.

## Objects the Framework Provides {#provided}

| Type | Purpose |
|---|---|
| Your main class | The main class of the module or external plugin |
| `UltiToolsPlugin` | The current module, only in modules |
| `JavaPlugin`, `Plugin` | The current plugin, only in external plugins |
| Your [`@ConfigEntity`](../essentials/config-file) classes | Configuration |
| `Messages` | [Sending messages](../essentials/messages) |
| `Scheduler` | [Running tasks](./scheduling/scheduler) |
| `NotificationService` | [Titles and boss bars](../essentials/notifications) |
| `PlayerDataService` <Badge type="info" text="7.10+" /> | [Player data](./player-data) |
| `Cooldowns` <Badge type="info" text="7.10+" /> | [Cooldowns](./cooldowns) |
| `CloudPlayerLinks` <Badge type="info" text="7.10+" /> | [Player links](./player-link) |
| `java.time.Clock` <Badge type="info" text="7.10+" /> | The current time, which tests can [move forward](./testing-in-process#clock) |
| `GameMailService` <Badge type="info" text="7.15+" /> | [In-game mail](./sharing-services#game-mail) |

Inject the interface and not the implementation. For example, `InMemoryNotificationService` finds no bean.

Beans of other modules and plugins cannot be injected. Use [shared services](./sharing-services) for them.

There is no container in the [bootstrap phase](./startup-phases) yet, so you cannot look up beans there.

## Preparing and Cleaning Up {#lifecycle}

<<< @/../examples/src/main/java/com/ultikits/docs/market/PriceFeed.java

`@PostConstruct` runs once, after all fields are filled in. If it throws, the module does not load. `@PreDestroy` runs once, when the module unloads, the plugin disconnects or the server stops. If it fails, the error is logged and the other beans are still cleaned up. Beans created later are cleaned up first. Neither method can have parameters.

When `@PreDestroy` runs, [the scheduler is already closed](./scheduling/scheduler#unload), and no new beans can be created.

::: danger Do not wait for another thread here
Do not wait for another thread in a constructor or in `@PostConstruct`. If that thread has to create a bean too, both wait for each other forever.
:::

## Creating Beans With a Method {#factories}

You cannot put `@Service` on a class from another library. Create it with a method of a `@Configuration` class:

<<< @/../examples/src/main/java/com/ultikits/docs/market/JsonConfiguration.java

Then `Gson` can be injected like any other bean.

- A `@Bean` method cannot have parameters, and its class needs a constructor without parameters. Inject other beans into fields of the configuration class, but do not rely on the order of several `@Bean` methods. The module main class can only be injected as `UltiToolsPlugin` at this point.
- The name of the bean is the method name. Change it with `@Bean("name")`.
- If two methods have the same name, the module does not load, with the error code `ULTI-2004`. Both methods have run by then, and the object of the second one is not cleaned up.
- If the method throws, the log has an error and this bean is missing. The other beans are created as usual.
- The class of the returned object cannot use [`@Transactional`](./declarative-transactions#not-applied) or `@ExceptionCatch`. Otherwise the module does not load.

## Several Implementations of One Interface {#priority}

```java
@Service
public class NoDiscount implements Discount { /* … */ }

@Service(priority = 10)
public class WeekendDiscount implements Discount { /* … */ }
```

Injecting `Discount` gives `WeekendDiscount`, because its `priority` is higher. The default is `0`.

![Decision chart: if the container has this exact class or an instance bound to it, that one is used and priority is ignored. Otherwise the beans that fit the type are compared by priority. A single highest one is used, and a tie is an error. If there are none, the container of the framework is searched.](./ioc/lookup.svg)

::: warning With a concrete class, priority is ignored
However high the priority of `PremiumShop extends Shop` is, injecting `Shop` still gives `Shop`. Inject an interface if it should be replaceable.
:::

To get all implementations, use `getOrderedBeansOfType` from the next section.

## Looking Up and Registering in Code <Badge type="info" text="7.6+" /> {#manual}

A module uses `getBeanRegistry()`, in `registerSelf()` or later. An external plugin uses `UltiToolsAPI.getBeanRegistry(this)` after connecting.

```java
BeanRegistry beans = getBeanRegistry();
Shop shop = beans.getBean(Shop.class); // null if there is none
List<Discount> all = beans.getOrderedBeansOfType(Discount.class);
```

`getOrderedBeansOfType` sorts by `priority`, highest first, and contains only your own beans.

| Method for registering | Fills in fields and runs `@PostConstruct` | `@Transactional`, `@ExceptionCatch` | Scheduled and event methods |
|---|---|---|---|
| `registerBean(Shop.class)` | Yes | Work | Run |
| `registerSingleton("shop", shop)` | Yes | Do not work. Throws if the class has them | Run |
| `registerType(Shop.class, shop)` | No | Do not work | Do not run |

`registerBean` creates the object only at the first lookup. The last column holds only for objects created before `registerSelf()` ends. If an external plugin registers an object after connecting, its scheduled and event methods do not run.

Do not use a stored `BeanRegistry` after the plugin disconnects or the module unloads.

## A Bean Is Missing {#missing}

1. Is the class in a [scanned package](./auto-register#packages)? If you list a package without any classes, the log has a warning.
2. Does the class have the annotation, and is it turned off by a [condition](./conditional-registration)? `/ul reload` does not change which beans there are.
3. Is there an `[ULTI-6017]` in the log? It means that a class could not be loaded, for example because a library it uses is missing. The module runs on without what this class provides.

Rarer cases are in [container details](./ioc/details).

## Where Old Links Went {#moved}

If you followed an old link, find the former heading here.

| Page | Former heading |
|---|---|
| Container Details | [Module container](./ioc/details#scope){#module-container .moved-anchor}, [Context connectors](./ioc/details#context-entry){#context-connectors .moved-anchor}, [Bean instantiation extensions](./ioc/details#extensions){#bean-instantiation-extensions .moved-anchor} |
| This page | [Bean registration](#basic-usage){#bean-registration .moved-anchor}, [Bean registry](#manual){#bean-registry .moved-anchor}, [Automatic scanning](#basic-usage){#automatic-scanning .moved-anchor}, [Manual registration](#manual){#manual-registration .moved-anchor}, [Dependency acquisition](#injection){#dependency-acquisition .moved-anchor}, [Automatic injection](#injection){#automatic-injection .moved-anchor}, [Manual acquisition](#manual){#manual-acquisition .moved-anchor}, [Module main class](#provided){#module-main-class .moved-anchor}, [Get the main class through automatic injection](#provided){#get-the-main-class-through-automatic-injection .moved-anchor}, [Manual acquisition](#manual){#manual-acquisition-1 .moved-anchor}, [Bean Lifecycle Hooks](#lifecycle){#bean-lifecycle-hooks .moved-anchor}, [@PostConstruct](#lifecycle){#postconstruct .moved-anchor}, [@PreDestroy](#lifecycle){#predestroy .moved-anchor}, [Factory Method Beans](#factories){#factory-method-beans .moved-anchor}, [Plugin Instance Injection](#provided){#plugin-instance-injection .moved-anchor}, [Why Use This Pattern](#provided){#why-use-this-pattern .moved-anchor}, [Constructor Injection Example](#injection){#constructor-injection-example .moved-anchor}, [How It Works](#provided){#how-it-works .moved-anchor}, [Service Priority](#priority){#service-priority .moved-anchor} |
| Feature Switches and Optional Dependencies | [Conditional Registration](./conditional-registration){#conditional-registration .moved-anchor} |
