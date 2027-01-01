# Auto Registration

Write `@UltiToolsModule` on the main class of a module, and the framework finds and registers its commands, listeners, configurations, and services. You only annotate those classes. An external plugin does not use this annotation. Its classes are registered when it calls [`UltiToolsAPI.connect(this)`](./external-plugin-api).

## @UltiToolsModule {#ultitoolsmodule}

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/SpawnModule.java

::: warning Without this annotation, commands and listeners do not appear
Configuration classes are not registered either, but the module still loads. The log has a warning with the code `ULTI-6000`.
:::

When `registerSelf()` runs, services and configurations are ready, but commands and listeners are not registered yet. Return `false` if the module should not start. To tell the server owner why, throw an exception instead. Its text is shown in `/ul list`.

## What Is Registered {#what-is-registered}

| Annotation on the class | What it becomes |
|---|---|
| `@CmdExecutor` | A [command](../essentials/cmd-executor) |
| `@EventListener` | A [listener](../essentials/event-listener) |
| `@ConfigEntity` | A [configuration](../essentials/config-file) |
| `@ConfigConverterFor` | A [config converter](./config-converters) |
| `@Service` and other component annotations | A [bean](./ioc-container) |
| `@Table` | A [data entity](../essentials/data-storage) |

[`@Scheduled`](./scheduled-tasks) methods in beans also start automatically.

When a command does not appear, check whether the main class has `@UltiToolsModule`, whether the class is in a scanned package, and whether the startup log has an error about the class.

## Scanned Packages {#packages}

By default, the framework scans the package of the main class and the packages below it, in the module's own JAR only. When classes are in other packages, list them:

```java
@UltiToolsModule(
        scanBasePackages = {"com.example.shop", "com.example.common"})
public class ShopModule extends UltiToolsPlugin {
```

The package of the main class is then no longer included automatically, so list it too.

| Argument | Default | Purpose |
|---|---|---|
| `scanBasePackages` | The package of the main class | Scans these packages and the packages below them |
| `scanBasePackageClasses` | None | Scans the packages of these classes. The compiler notices when you rename a package |
| `additionalEntities` | None | `@Table` entity classes that are not in the module's own JAR, such as those of a shared library |
| `cmdExecutor` | `true` | Whether commands are registered automatically |
| `eventListener` | `true` | Whether listeners are registered automatically |
| `config` | `true` | Whether configurations are registered automatically |

`additionalEntities` cannot name an entity of another module, or your module does not load. To use the data of another module, see [Sharing Services](./sharing-services).

## Manual Registration {#manual}

Set the matching switch to `false` and register the classes yourself. With all three turned off, the warning about the missing annotation does not appear either:

```java
@UltiToolsModule(cmdExecutor = false, eventListener = false, config = false)
```

To register commands yourself, see [Command Registration](../essentials/command/registration). Configurations go into [`getAllConfigs()`](../essentials/config-file#registration).

## Older Forms {#legacy}

- `@EnableAutoRegister` is a part of `@UltiToolsModule`. On its own, it covers only commands, listeners, and configurations. Its `scanPackage` is deprecated. Use `scanBasePackages` instead.
- Replace [`@ContextEntry`](./ioc-container) with `@Service` or `@Bean`. Using both gives you two objects.
- A class that extends `UltiToolsPlugin` and connects your own `JavaPlugin` through the constructor with seven arguments is the older form for external plugins. It still works, but use [`UltiToolsAPI.connect(this)`](./external-plugin-api) in new code.

## Where Old Links Went {#moved}

The headings of this page have changed. An old link takes you to the new place. If it does not, look it up here.

| Page | Former heading |
|---|---|
| This page | [@EnableAutoRegister](#legacy){#enableautoregister .moved-anchor}, [@ContextEntry](#legacy){#contextentry .moved-anchor}, [@CmdExecutor](#what-is-registered){#cmdexecutor .moved-anchor}, [@EventListener](#what-is-registered){#eventlistener .moved-anchor} |
