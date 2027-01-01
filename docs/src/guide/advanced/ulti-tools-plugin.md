# The module main class

A module's main class extends `UltiToolsPlugin` and carries `@UltiToolsModule`. The shortest one is an empty class:

```java
@UltiToolsModule(scanBasePackages = "com.example.arena")
public class ArenaModule extends UltiToolsPlugin {
}
```

UltiTools scans the packages in `scanBasePackages`, creates your services, and registers your commands and listeners.

- `plugin.yml` must have a `name:`, and `main:` must be the full name of this class.
- You do not need a constructor.
- The class is not a Bukkit `Plugin`. When a Bukkit method asks for a `Plugin`, inject one. You get UltiTools.

This page is about modules only. An external plugin extends Bukkit's `JavaPlugin`; see [External plugin API](./external-plugin-api).

## Start, reload and unload {#method-summary}

Override a method when you have work to do at that moment:

<<< @/../examples/src/main/java/com/ultikits/docs/modules/ArenaModule.java

| Method | When it runs | Use it to |
|---|---|---|
| `registerSelf()` | Your services exist and are injected; commands are not registered yet | Read files, open connections, or refuse to start |
| `onReload()` | After `/ul reload` has read the configuration and messages again | Clear what you calculated from the old configuration |
| `onUnregister()` | At unload or shutdown, after commands, UI and scheduled tasks have stopped | Close the connections and threads you opened |

![The steps of a module from start to unload. After registerSelf succeeds, commands are registered and the module runs. At unload, commands and tasks stop first, then onUnregister is called, then the container closes. When registerSelf returns false or throws, the registrations are undone and onUnregister is not called.](./diagrams/module-lifecycle.svg)

- You can leave out all three. Without `registerSelf()`, the inherited one returns `true` and the module starts as usual.
- You cannot override `reloadSelf()` and `unregisterSelf()`.
- In `onUnregister()` your services and data operators still work. The [modules you depend on](./module-dependencies) are still loaded too.
- After unload, a static field named `instance` is set to `null`.
- If only part of a reload worked, override `onReload(ReloadReport report)` instead and call `report.partial("name")` for each part that did not. The server owner sees it.

## Refusing to start {#refuse-to-start}

When something your module needs is missing, throw an exception from `registerSelf()` and say what the server owner has to do:

<<< @/../examples/src/main/java/com/ultikits/docs/modules/ArenaMaps.java#load

The server owner sees this sentence in `/ul list`. Returning `false` also refuses to start, but then the server owner only learns that `registerSelf()` returned false. [Write errors a server owner can act on](./startup-phases#did-not-start) says how to word it.

::: warning onUnregister() is not called after a failed start
UltiTools undoes the commands and listeners you registered, but it does not know what else you opened. Close your own connections and threads before you throw or return `false`.
:::

## What the main class offers {#methods}

| To do this | Use | More |
|---|---|---|
| Read configuration | `getConfig(Class)`, or inject the configuration class | [Configuration files](../essentials/config-file) |
| Store data | `getDataOperator(EntityClass)` | [Data storage](../essentials/data-storage) |
| Send messages | Inject `Messages` | [Messages and languages](../essentials/messages) |
| Look up or register beans by hand | `getBeanRegistry()` | [IoC container](./ioc-container) |
| Write your own reload command <Badge type="info" text="7.10+" /> | `reloadAndReply(sender)` | Reloads this module and tells the sender the result |
| Write to the log | `getLogger()` | Lines carry the module name |

The [Javadoc](/api/) lists every method.

## Where old links went {#moved}

| Old heading | Now at |
|---|---|
| Constructor summary, constructor details | [Writing a main class](#the-module-main-class){#constructor-summary .moved-anchor}. It only needs a [constructor without parameters](#the-module-main-class){#constructor-details .moved-anchor} |
| Methods inherited from classes and interfaces | [What the main class offers](#methods){#methods-inherited-from-classes .moved-anchor} and the [Javadoc](/api/){#methods-inherited-from-interfaces .moved-anchor} |
