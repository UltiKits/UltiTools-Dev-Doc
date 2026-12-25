# IOC Container

This guide describes IoC (inversion of control) in UltiTools-API 7.x. The container creates and wires objects called beans. See the [7.0.0 release notes](../release-notes/7.0.0) for an overview of the changes.

As of v7.0.0, the module container is assembled during plugin enable, not during [bootstrap](./startup-phases). Bootstrap hooks cannot look up IoC services.

## Module container

Every module and connected external plugin has its own container. Its parent is the framework's shared container. A single-bean lookup falls back to the parent only if the local container has no matching bean; a local ambiguity is an error, not a reason to try the parent. Beans registered only in one child container are not visible to sibling containers. To offer a bean to other modules or plugins, see [Sharing Services](./sharing-services).

As of v7.0.0, obtain the framework `NotificationService` by its interface (`com.ultikits.ultitools.services.NotificationService`), through injection or `getBean(NotificationService.class)`. The old name aliases are gone. The framework creates and caches the service on first type lookup.

As of v7.10.0, `CloudPlayerLinks` and `SensitiveCommandRegistry` (both in `com.ultikits.ultitools.websocket`) are also in the shared container. Modules and connected external plugins can inject them. These are the same objects that `UltiTools.getInstance()` returns. A class that receives them through its constructor can be unit-tested without a running framework.

As of v7.2.0, by-type injection of Bukkit's `CommandExecutor`, `TabExecutor` and `TabCompleter` uses only matching components in the module's own container. It does not use the framework's plugin instance through the parent. If there is no match, optional dependencies stay absent and required injection fails. Inject the module's main class to obtain the running module instance.

## Bean registration

### Bean registry

As of v7.6.0, `com.ultikits.ultitools.context.BeanRegistry` is the public interface for manual registration and lookup. Modules call `getBeanRegistry()` in `registerSelf()` or later and use the registry only while the module is loaded.

External plugins call `UltiToolsAPI.getBeanRegistry(this)` after `UltiToolsAPI.connect(this)` succeeds. Use the registry only until disconnection starts. Do not use a saved reference during or after disconnection; get a new registry after reconnecting. As of v7.7.0, the accessor throws `IllegalStateException` while connecting or disconnecting and reports which phase is in progress. It also throws when the plugin is not connected.

For module authors, `UltiToolsPlugin#getContext()` has been deprecated for removal (`forRemoval = true`) since v7.6.0, but retains its signature. External plugins use the public registry entry point above; `connect()` does not return the adapter for the connection. `BeanRegistry` has no public equivalent for `containsBean` or `getBeanNamesForType`. Move supported registration and lookup to `BeanRegistry` and avoid relying on those container methods.

### Automatic scanning

As of v7.7.2, distinct scanned classes must have distinct bean names in each module or connected external plugin. A collision fails its startup or connection. Use explicit `@Service` or `@Component` names and update named injection sites. Rediscovering the same class or explicitly replacing a bean programmatically is still allowed.

By default, UltiTools scans the module main class's package and its subpackages. Set `@UltiToolsModule(scanBasePackages = {"com.example.module"})` to choose packages instead. `scanBasePackageClasses` selects packages by marker class; `@ComponentScan` is also supported.

`@Component`, `@Service`, `@EventListener` and `@Configuration` are in `com.ultikits.ultitools.annotations`; `@CmdExecutor` is in `com.ultikits.ultitools.annotations.command`. The scanner also recognizes annotations composed with `@Component`. `@Component` and `@Service` accept a `String value` for the bean name; it defaults to `""`, which leaves the default name (the class's simple name with its first letter lowercased). `@Service` also takes `int priority`, default `0`.

As of v7.0.0, scanned command executors are registered through Paper as Brigadier command trees. Discovery as a bean is distinct from command or listener registration and from AOP interception.

As of v7.2.0, each module or connected external plugin scans only its own JAR or compiled class directory. JARs do not need package directory entries. Separate JARs can use the same or nested scan packages without discovering each other's components. If the class loader resolves the same class name from another location, the scanner logs and skips that class. Use distinct class names where modules share a class loader.

If a package named in `scanBasePackages` or `@ComponentScan` has no classes in the scan source, the framework logs one `WARNING` naming the plugin and package and discovers nothing for that package. It does not search other classpath roots, including during a configuration class's `@ComponentScan`. Scans do not follow symbolic links to package directories inside a compiled class directory. If two plugins share one compiled output directory, use disjoint scan packages: `com.example` includes `com.example.extra`, and the scanner cannot distinguish ownership within the same directory.

For version-specific packaging requirements before v7.2.0, see the [7.1.0 known limitations](../release-notes/7.1.0#known-limitations).

A class may be skipped during discovery or bean creation. Check the warning for the path that skipped it:

- Component scanning starts the warning with `[ULTI-6017]` by default. The underlying cause can supply a different code, such as `[ULTI-6019]`.
- Configuration scanning logs `could not load scanned class` without an error code.
- Bean creation logs `Skipping bean` with an error code. If a server class is missing, an uncoded warning containing `was skipped because server class` can precede it.

The plugin logger emits this `SEVERE` summary (`ERROR` in the console, `error` in the panel stream). These messages are English in both locales.

The owner label can be `Module 'Shop'`, `Plugin 'Shop'` for a connected plugin, or `Package 'com.example'`.

```text
[ULTI-6017] What happened: Module 'Shop' skipped 1 class(es) that failed to load or initialize during startup and continued loading without them: <classes>.
How to fix: Correct the named classes' packaging or names, supply missing runtime dependencies, rebuild against the running API, or update UltiTools-API if the JAR was built for a newer version; then restart to scan the corrected JAR.
Where to read: META-INF/ultitools-docs/errors/ULTI-6017.md in the UltiTools-API JAR
```

As of v7.10.1, a class that does not match the installed framework is listed as `not compatible with the installed UltiTools-API version`, followed by the missing class or member. The message also says what to do for a JAR built for a newer or an older version. Earlier versions said `built against an older UltiTools-API version` in both cases.

As of v7.0.0, the old class-name filter audit and startup audit summaries are gone; this skip diagnostic remains. A skipped class is not registered by that scan.

### Context connectors

Modules only. `@ContextEntry(Connector.class)` constructs the connector separately through its no-argument constructor after the initial container refresh, registers it under its simple class name, and then injects the module instance again. It does not reuse a scanned bean. Keep the connector out of component scanning to avoid creating a second instance.

### Manual registration

In a module, obtain the registry and use the registration method that matches who creates the object:

```java
BeanRegistry registry = getBeanRegistry();
registry.registerType(MyApi.class, existingInstance);
registry.registerSingleton("myHelper", new MyHelper());
registry.registerBean(MyService.class);
```

In an external plugin, obtain its registry in `onEnable()` before calling the same registration methods:

```java
UltiToolsAPI.connect(this);
BeanRegistry registry = UltiToolsAPI.getBeanRegistry(this);
```

- `registerType(Class, instance)` binds an existing instance for exact type lookup. It does not inject fields or run lifecycle hooks.
- `registerSingleton(name, instance)` injects fields and runs `@PostConstruct` when the container first assembles the instance. It cannot attach an AOP proxy to an existing object and rejects unproxied instances that require `@Transactional` or `@ExceptionCatch` interception at assembly time.
- `registerBean(Class, Object...)` registers a definition for the container to construct, just as component scanning registers definitions. Use these paths for classes that need container-created proxies. Register before consumers first need the dependency; `registerSelf()` runs after the initial assembly.

Scanned definitions and definitions registered through `registerBean` are singleton by default, so lookups reuse the instance in that container. `BeanRegistry` does not support configuring prototype scope (a new instance on each lookup).

As of v7.7.1, replacing a singleton's last registered name with a binding to another instance removes all local type bindings to the old instance. If another name still points to the old instance, its type bindings are kept.

`registerSingleton` runs bean post-processors and `@PostConstruct` synchronously on the calling thread. As of v7.6.0, each container serializes first-time singleton creation and its callbacks without holding the lock that protects its published bindings. This applies to module and external plugin registries alike. Other threads can look up already published beans during initialization. The new binding is not visible until initialization succeeds.

While the container creates a singleton from its definition, a lookup of that singleton from another thread waits for creation to finish. In v7.5, it could return an early reference before initialization finished.

Callbacks are not moved to the Paper main thread. Schedule any work that requires that thread yourself. Do not synchronously wait in a creation callback for another thread to create an unpublished singleton in the same container, including by calling `registerSingleton` with a new instance. The threads can wait for each other even when they need different beans. Looking up an already published bean does not wait for creation.

As of v7.6.0, while a container is closing, a lookup that would create a singleton or an attempt to register a new instance throws `ContainerException`. This also applies to calls from `@PreDestroy`. If the container closes before publication, registration fails and the instance is not published after shutdown.

## Dependency acquisition

### Automatic injection

For a container-created component, use a constructor to receive required dependencies. With no explicit constructor arguments, the container tries a no-argument constructor first; only if there is none does it choose a constructor with the most parameters and resolve each parameter by type. Give the component one constructor if you want unambiguous constructor injection.

```java
@Service
public class MyService {
    private final MyBean dependency;

    public MyService(MyBean dependency) {
        this.dependency = dependency;
    }
}
```

For field injection, import `com.ultikits.ultitools.annotations.Autowired`. The container injects annotated fields by type after construction, including inherited fields. `required` defaults to `true`; with `required = false`, a missing bean leaves the field unchanged. A lookup exception, such as ambiguity or a supplier failure, still propagates. The annotation is not used to select a constructor or invoke an injection method.

As of v7.5.0, bean registration during component scanning logs a `WARNING` for each method or constructor annotated with `@Autowired`, naming the class, member and owning module or connected external plugin. The warning does not change constructor selection or field injection. For automatic constructor selection, the container uses the no-argument constructor if present, otherwise the constructor with the most parameters. Move `@Autowired` to a field for field injection, or remove the annotation and keep only the intended parameterized constructor for constructor injection.

As of v7.6.0, constructors of instances returned by `@Bean` factory methods do not warn, since the factory provides the instance. This also covers test doubles returned by a factory and components replaced with a test double in an in-process test. Method warnings still apply.

The singleton cache can expose an already constructed instance on its creating thread while its fields are being injected. As of v7.6.0, lookups on other threads cannot return that early reference. With creation serialized, concurrent first lookups of a resolvable field-injection cycle get the same singleton instances. Do not assume a dependency has finished initialization when using it through a circular reference.

Publication is per bean, not per cycle. If creating A in a field-injection cycle requires creating B, B can finish initialization and be published while A is still initializing. Other threads can look up B before A's `@PostConstruct` finishes. They must not assume that A is ready when using B.

The cache cannot resolve a constructor or supplier cycle with no instance to expose, a prototype cycle, or a cycle between two already-created objects registered through separate `registerSingleton` calls.

As of v7.10.0, `java.time.Clock` can be injected in modules and connected external plugins. It is the system clock in the server's time zone, and an in-process test can [move it with ticks](./testing#clock). A `Clock` bean in your own container is used first.

### Bean instantiation extensions

As of v7.5.0, `com.ultikits.ultitools.context.BeanInstantiationExtension` lets a module or a connected external plugin supply an existing instance or hide constructors that the container should not consider. It applies to container-created beans, not module or plugin entry points, `@Configuration`, `@ConfigEntity`, `@ContextEntry`, or `@Bean` factory methods.

Implement the interface in a public class with a public no-argument constructor. In your module JAR, or in the JAR of the external plugin that calls `UltiToolsAPI.connect(this)`, add `META-INF/services/com.ultikits.ultitools.context.BeanInstantiationExtension`. List the provider's fully qualified class name on its own line. For the example below, that line is `example.plugin.ExistingClockProvider`.

In `@UltiToolsTest` in-process tests, include the descriptor at the same relative path in the compiled class directory containing the module or plugin entry point. Discovery reads only the registering host's own descriptor, not other resources on the classpath. Discovery failures are logged as warnings and ignored. A host without a provider keeps the default behavior; the framework's own container does not discover providers.

```java
package example.plugin;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.context.BeanInstantiationExtension;

public final class ExistingClockProvider implements BeanInstantiationExtension {
    @Override
    public Object existingInstance(Class<?> declaredType) {
        return declaredType == Clock.class ? Clock.INSTANCE : null;
    }

    @Service
    public static final class Clock {
        public static final Clock INSTANCE = new Clock();

        private Clock() {}
    }
}
```

The first non-null `existingInstance` result must be assignable to the declared bean type. The container uses it without constructing a replacement and still performs field injection and lifecycle callbacks for a new bean. It does not create an AOP proxy for a supplied instance, so annotations such as `@Transactional` and `@ExceptionCatch` do not apply advice to an unproxied instance.

As of v7.7.2, for beans the container constructs, the resolver warns on first resolution if `@Transactional` or `@ExceptionCatch` appears only on an interface method. This usually happens at startup or on first use for a lazy bean. Put the annotation on the implementation method to request interception, overriding an interface default method if necessary. Prebuilt instances supplied through `registerSingleton`, including `@Bean` factory results, bypass this check.

Finish registering AOP advisors and unavailable annotations before resolving bean classes concurrently. The v7.7.2 clarification does not change this rule.

As of v7.7.0, the container logs one warning per bean name when an extension supplies a new, unproxied instance that requests AOP advice. The instance is still used. If no extension supplies an instance, the container constructs the bean itself and creates a proxy only if it has a matching AOP advisor. To leave construction to the container, return `null` from `existingInstance`; use `constructorCandidates` if you need to restrict constructor selection.

As of v7.5.0, if the supplied object is a singleton already managed by this container or an ancestor, the new singleton name is an alias for the instance its owner published. The alias does not trigger another lifecycle pass.

As of v7.6.0, supply a fresh object for each prototype creation or return `null` to leave construction to the container. Reusing a previously supplied prototype in the same container fails before field injection or `@PostConstruct` can run again.

If no provider supplies an instance, `constructorCandidates` receives the declared bean type, the actual class to instantiate (possibly an AOP subclass), and the remaining constructors. A provider may only return a non-empty subset of that list. A null or empty result, or a constructor outside the input, fails bean creation and names the provider and bean. The container keeps its original candidate order and selection rule: no-argument first, otherwise most parameters. A provider cannot reorder candidates or change injection rules.

An exception thrown by `existingInstance` or `constructorCandidates` fails creation of that bean. The warning-and-skip behavior applies only during provider discovery.

Both callbacks run synchronously on the thread creating the bean. That may be the thread doing startup assembly or the thread that triggers lazy creation, not necessarily the Paper main thread. As of v7.6.0, callbacks for singleton creation in one container are serialized. Prototype creation and creation in different containers can still call extensions concurrently. Protect any mutable state your extension shares between callbacks.

Modules share a class loader. When more than one module declares the same provider class name, each opts in but all use the copy from the first module JAR containing that class in filename order, regardless of module initialization order. This still applies when the bundled adapter versions differ. Use the same adapter version across modules or relocate its package when bundling it. Connected external plugins resolve providers with their own plugin class loader and are not affected by this rule.

### Manual acquisition

Use `registry.getBean(MyBean.class)` for type lookup or `registry.getBean("myBean", MyBean.class)` for a named bean with a type check. Use `registry.getBean("myBean")` for name lookup without a type check. A lookup returns `null` if the bean is missing or the named bean fails the requested type check.

When two distinct instances of the same concrete class are registered under different names with `registerSingleton`, looking up that exact class returns the last registered instance. Both names still resolve to their own instances. A type lookup can still throw if it reaches the assignable-candidate step and the highest priorities tie.

### Module main class

The container exposes the running module instance, not a new copy.

#### Get the main class through automatic injection

Use the same injection rules in managed services, command executors and listeners. For example:

```java
@Autowired
private MyPlugin plugin;
```

#### Manual acquisition

If you have the module's `BeanRegistry`, use `registry.getBean(MyPlugin.class)` after assembly. Otherwise, pass the running module instance to code outside the container instead of creating another instance.

## Bean Lifecycle Hooks <Badge type="tip" text="v6.2.0+" />

Use `@PostConstruct` to initialize a managed bean after field injection and `@PreDestroy` to release resources when the container closes. Both annotations are in `com.ultikits.ultitools.annotations`. Declare a no-argument `void` method; it may declare checked exceptions.

### @PostConstruct

Initialization runs when the bean is assembled, not on every lookup. An exception from `@PostConstruct` fails that assembly.

As of v7.7.1, if a lookup in `@PostConstruct` encounters a closing container and bean creation is refused, the refusal is logged at `INFO`, including when the lookup is in another container.

::: info Singleton aliases as of v7.4.0
Registering an instance already managed by the same container binds another name to that exact object, including when a `@Bean` method returns it. The alias does not change an existing type binding or rerun bean post-processors, field injection, or `@PostConstruct`.
:::

A named singleton supplier is invoked on the first `getBean(name)` that resolves that binding. As of v7.4.0, a new instance becomes managed when that lookup publishes it. Passing the managed instance to `registerSingleton` creates only an alias. As of v7.6.0, when an internal named supplier returns an ancestor-owned singleton, the new name is an alias for the ancestor's published instance. Closing the child does not destroy that instance. To replace an exact type binding, use `registerType`.

As of v7.5.0, concurrent `registerSingleton` calls with the same new object in one container assemble it only once if the first assembly succeeds. If a bean post-processor replaces a singleton, registering either the original object or the replacement adds an alias for the published replacement. This applies to module containers and to external plugin containers created by `UltiToolsAPI.connect`, including when an `@Bean` method returns the original object.

<<< @/../examples/src/main/java/com/ultikits/docs/ioc/DatabaseConnection.java

### @PreDestroy

On container close, each managed singleton instance is destroyed once, even if it has aliases. The container logs exceptions from `@PreDestroy` and continues cleanup.

As of v7.5.0, unloading a module or disconnecting an external plugin removes its local aliases without destroying singletons owned by an ancestor container. The owner invokes `@PreDestroy` once when its own container closes.

::: info Destruction order as of v7.3.0
Within each container, `@PreDestroy` runs in the reverse order in which singleton instances finished initialization and became available for lookup. Registering an alias does not change the instance's position.
:::

<<< @/../examples/src/main/java/com/ultikits/docs/ioc/ResourceManager.java

## Factory Method Beans <Badge type="tip" text="v6.2.0+" />

Use `@Configuration` and `@Bean` (both from `com.ultikits.ultitools.annotations`) for third-party objects or objects that need several initialization steps.

<<< @/../examples/src/main/java/com/ultikits/docs/ioc/HttpClientConfiguration.java

The scanner discovers component definitions before calling the factories. Give the configuration class an accessible no-argument constructor and declare the `@Bean` methods without parameters. The returned object is registered as a singleton; type lookup uses the stored object's actual class, not just the factory signature. Do not rely on the order of separate `@Bean` methods to inject one factory product into another.

The name defaults to the method name. In `@Bean(name = {"client", "httpClient"})`, `client` is the registered name and `httpClient` is an alias for the same instance. `value` is an alias for `name`; if you set both, their arrays must agree.

As of v7.9.0, two `@Bean` methods with the same primary name in one module or connected external plugin are refused with `ULTI-2004`, as for scanned components. The module does not start, or `UltiToolsAPI.connect(this)` throws. The message names the bean and both methods. Beans already registered for that host are destroyed, and other modules load normally. Both factories run before the refusal, and the second product is not destroyed, so do not open resources in a factory with a duplicate name. v7.8.0 logged a warning and used the later registration.

Remove the method you do not use. If you need both, give them distinct primary names and update named lookups. If both match the same type, give the preferred implementation a higher `@Service(priority = ...)` or look up the beans by name. Otherwise injection by type can be ambiguous.

An alias that matches another method's name is not a duplicate. Neither is a factory that throws or returns `null`, a factory replaced by a test stand-in, or the compiler-generated bridge of a generic or covariant factory. If several scanned configuration classes share one inherited `@Bean` method, the host still starts with a warning and the later registration wins, as in v7.8.0.

As of v7.5.0, when a module or an external plugin using `UltiToolsAPI.connect(this)` returns an injected ancestor-owned singleton from `@Bean`, its container only adds local names. The names resolve to the instance the ancestor published, including a replacement for the original object. The child does not rerun bean post-processors, field injection, or `@PostConstruct`. Return a new instance if your bean needs a lifecycle owned by the child container.

Unlike in v7.4, the child container's resource registration view (`getSingletonValues()`) omits borrowed singletons registered as local aliases, so the child does not register their `@Scheduled` tasks, `@PlayerCache` caches, or `@ModuleEventHandler` handlers or validate their configuration bindings through that view; unloading a module no longer calls `unregisterBean` for such a root service.

## Plugin Instance Injection <Badge type="tip" text="v6.2.0+" />

The framework registers each module's `UltiToolsPlugin` instance in that module's container.

A connected external plugin can inject its own main class, `JavaPlugin` or `Plugin`. The `UltiToolsPlugin` example below is for modules only.

### Why Use This Pattern

Prefer injecting the module instance over calling a static `getInstance()`: the dependency is explicit, and a test can supply its own instance.

### Constructor Injection Example

<<< @/../examples/src/main/java/com/ultikits/docs/ioc/PlayerDataService.java

### How It Works

Before scanning, the framework binds the instance under `UltiToolsPlugin.class`. After scanning, it also registers it as a singleton under the concrete class's simple name. Ordinary beans can therefore inject either the base type or the concrete type once assembly reaches that registration. A factory or bean initialized during the scan can rely on the base-type binding, not on the later concrete-type registration.

## Service Priority

Single-bean type lookup (`getBean(Class)`, field injection and automatic constructor injection) uses this order in the module container:

1. An exact type binding, including a supplier registered for that exact type.
2. A matching bean definition for that exact class, or an assignable definition under the name the requested type explicitly declares in its own `@Component` or `@Service`. An accidental match to the generated name of an interface does not count.
3. The highest `@Service(priority = ...)` among assignable candidates. Default priority is `0`. If the two highest priorities tie, the lookup throws an ambiguity error. Only when there is no local match does lookup fall back to the parent.

For example, `getBean(BaseProcessor.class)` still returns an exact `BaseProcessor` bean even if a `PreferredProcessor extends BaseProcessor` has priority `10`. If you want to choose among implementations of an interface, set their priorities or explicitly bind the interface.

When the following implementations are scanned and there is no explicit `PaymentProcessor` binding, injection selects `PayPalProcessor`.

```java
@Service(priority = 10)
class PayPalProcessor implements PaymentProcessor { /* ... */ }

@Service(priority = 5)
class StripeProcessor implements PaymentProcessor { /* ... */ }

@Service
class DirectBankProcessor implements PaymentProcessor { /* ... */ }
```

```java
@Autowired
private PaymentProcessor processor;

List<PaymentProcessor> processors = registry.getOrderedBeansOfType(PaymentProcessor.class);
```

Both collection lookups consider named beans in the current container only, not bindings made solely through `registerType` or beans in the parent. `getOrderedBeansOfType()` returns instances in descending `@Service` priority, without specifying the order for tied priorities. An instance registered under several names appears only once in the list. `getBeansOfType()` returns an unordered map with an entry for each matching name, including aliases.

## Conditional Registration <Badge type="tip" text="v6.2.0+" />

Use `@ConditionalOnConfig` to control whether the scanner registers a component based on a YAML setting in a module or connected plugin. As of v7.10.0, use `@ConditionalOnPlugin` for a component that needs [another server plugin](./conditional-registration#requiring-another-plugin).

<<< @/../examples/src/main/java/com/ultikits/docs/ioc/EconomyService.java

`/ul reload` reports changed condition results but does not change the registered component set. See [Conditional Registration](./conditional-registration).
