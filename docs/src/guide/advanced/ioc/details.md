# Container Details

This page lists rare cases of the [IoC container](../ioc-container). Most modules do not need them.

## Where a Lookup Searches {#scope}

Each module and each connected external plugin has a container of its own. Its parent is the container of the framework. A lookup of one bean goes to the parent only if your own container has none. If your own container has several candidates of the same rank, the lookup fails and does not go to the parent.

- `getBeansOfType` and `getOrderedBeansOfType` look only at your own container. They leave out objects bound only with `registerType`. If a bean has several names, the former has one entry for each name.
- Injecting `CommandExecutor`, `TabExecutor` or `TabCompleter` from Bukkit never gives you an object of the framework. If your container has none, there is none.

## Names and Replacing {#names}

`@Bean(name = {"json", "gson"})` gives one object two names. Registering an existing object again with `registerSingleton` also just adds a name, and `@PostConstruct` does not run again.

Registering another object under the same name replaces the former one. If the former object has no other name, the container no longer manages it and does not call its `@PreDestroy`.

If two objects of one class are registered under different names, a lookup by that class gives the one registered last. By name you get either.

If a `@Bean` method returns an object from the container of the framework, this also just adds a name. It is not cleaned up when your module unloads.

## Beans That Need Each Other {#cycles}

If A and B need each other in fields, the framework creates A, then B, and gives B an A that is not ready yet. So do not call A in the `@PostConstruct` of B. Another thread can also get B before A is ready.

These cases cannot be resolved and throw an exception:

- Needing each other in constructors.
- Registering two objects that need each other with one `registerSingleton` call each.

## Threads {#threads}

Beans can be looked up on any thread. If the lookup has to create the bean, the constructor and `@PostConstruct` run on that thread. The framework does not switch to the server thread. A container creates one bean at a time, and another thread that needs it waits until it is ready.

Whether a bean itself is safe to use from several threads depends on your code.

Once the container starts to close, creating or registering a bean throws a `ContainerException`.

## Supplying the Instance Yourself <Badge type="info" text="7.5+" /> {#extensions}

The framework normally calls the constructor itself. To support another language or library, for example one that already has a single instance, implement `BeanInstantiationExtension`:

```java
public final class ExistingClock implements BeanInstantiationExtension {
    @Override
    public Object existingInstance(Class<?> type) {
        return type == GameClock.class ? GameClock.INSTANCE : null;
    }
}
```

The class and its constructor without parameters must be `public`. Also add a file `META-INF/services/com.ultikits.ultitools.context.BeanInstantiationExtension` to the JAR, with the full name of one implementation per line.

- Returning `null` leaves the bean to the framework. An object you return still gets its fields filled in and `@PostConstruct` run.
- For a bean created anew at each lookup (a prototype), return a new object every time. Returning the same one again fails.
- Override `constructorCandidates` to rule out constructors. Return only some of the list you receive, and never an empty list.
- If either method throws, creating this bean fails. If the implementation itself cannot be found or created, there is only a warning.
- They run on the thread that creates the bean, possibly on several threads at once.
- They are not asked about the module or plugin main class, `@Configuration`, `@ConfigEntity`, `@ContextEntry` and `@Bean` methods.

::: danger An instance you supply has no transactions
`@Transactional` and `@ExceptionCatch` do not work on such an object, and the log has only a warning. If you need them, return `null` and let the framework create it.
:::

All modules share one class loader. If two modules contain an implementation with the same name, both use the one from the JAR whose file name comes first. Relocate the package when you build. External plugins do not have this problem.

## Context Connector {#context-entry}

`@ContextEntry(Connector.class)` on the module main class creates one more object with the constructor without parameters, and then fills in the fields of the main class once. This is an early style, and `@Service` is enough for new modules. Do not put `@Service` on the same class as well, or there are two objects.
