---
description: "Let the server owner switch a feature of your module on and off, and keep running without errors when another plugin is not installed."
---

# Feature Switches and Optional Dependencies

This page covers two things: letting the server owner switch a feature of your module on and off, and running without errors when another plugin is not installed. Modules and external plugins can both do this.

## Choosing a Method {#choosing}

| What you want | What to use | When it applies |
|---|---|---|
| Let the server owner switch a command or listener | [`@EnabledBy`](#enabled-by) <Badge type="info" text="7.10+" /> | After `/ul reload` |
| Switch a scheduled task | [`enabledKey` of `@Scheduled`](./scheduled-tasks#on-off-setting) <Badge type="info" text="7.10+" /> | After `/ul reload` |
| Use a class only if another plugin is installed | [`@ConditionalOnPlugin`](#optional-plugin) <Badge type="info" text="7.10+" /> | After a restart |
| Decide by a setting whether to create a service | [`@ConditionalOnConfig`](#conditional-on-config) | After a restart |
| Switch a few lines of code | Read the [configuration](../essentials/config-file) in the method | After `/ul reload` |

## Switching Commands and Listeners <Badge type="info" text="7.10+" /> {#enabled-by}

Declare a `boolean` setting in the configuration class, such as `enabled`, and refer to it on the command class or listener:

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/AutoReplyListener.java

`config` is the configuration class, and `key` is the path of the `@ConfigEntry`.

| When it is `false` | Effect |
|---|---|
| Command | The sender is told that the feature is turned off. The command method does not run, and no cooldown starts |
| Listener | It receives no events |

- The field must be a `boolean`, not a `Boolean`. The configuration class must be registered exactly once and cannot be a [directory](../essentials/config-file#directory). Otherwise the module does not load.
- After a change in the panel, a reload is needed before it applies.
- It does not affect `@Scheduled` methods in the same class. Use `enabledKey` for them.

::: warning Turning a feature off cleans nothing up
A method that is already running finishes. Open menus, submitted tasks, and cached data stay. If something has to be cleaned up, do it in an [`@OnReload`](../essentials/config/reloading#hooks) method.
:::

::: danger Older versions cannot turn it off
UltiTools before 7.10.0 does not know `@EnabledBy`, so the feature is always on. A module has to declare `api-version: 71000` or higher, and an external plugin has to check the version of UltiTools itself.
:::

## Optional Plugins <Badge type="info" text="7.10+" /> {#optional-plugin}

Your module shows prices with Vault, but should also run without it. Put the code that uses Vault in a class of its own and add `@ConditionalOnPlugin`. When Vault is not installed, the framework does not load this class:

```java
public interface PriceFormatter {
    String format(double amount);
}

@Service
@ConditionalOnPlugin("Vault")
public class VaultPriceFormatter implements PriceFormatter {
    private Economy economy; // net.milkbowl.vault.economy.Economy

    // ...
}

@Service
public class ShopService {
    @Autowired(required = false)
    private PriceFormatter formatter; // null without Vault
}
```

::: warning Use your own interface as the type of the field
With `VaultPriceFormatter` as the type, Java loads that class. Without Vault, `ShopService` then fails to load too.
:::

Also declare the plugin in your descriptor, or its classes cannot be found:

| Descriptor | What to write |
|---|---|
| `plugin.yml` | `softdepend: [Vault]` |
| `paper-plugin.yml` | Under `dependencies.server`: `load: BEFORE`, `required: false`, `join-classpath: true` |

If your module should not start at all without the plugin, use `depend`. You do not need this annotation then.

- With several names, such as `@ConditionalOnPlugin({"Vault", "WorldGuard"})`, all of them have to be installed.
- On an interface, it does not apply to the classes that implement it. On the main class, it does not stop the module from loading.
- It also works on configuration classes and entities. Without the plugin, the framework does not create the configuration file.
- One line in the startup log lists the classes that were skipped.
- A module has to declare `api-version: 71000` or higher.

::: warning Installed does not mean enabled
It only looks at whether the plugin is installed. Vault and PlaceholderAPI are enabled first. Another plugin may be enabled after your module, and one that failed to start also counts as installed, so check `isEnabled()` before you call its API.
:::

## Creating a Component by a Setting {#conditional-on-config}

`@ConditionalOnConfig` reads the file once at startup and does not create the bean when the condition is not met. It suits a service that is expensive to start and that most server owners do not need:

```java
@Service
@ConditionalOnConfig(value = "config/export.yml", path = "web.enabled")
public class WebExporter {
    // ...
}
```

| Argument | Meaning |
|---|---|
| `value` | The YAML file, with a path as in [`@ConfigEntity`](../essentials/config-file#location) |
| `path` | The path of the setting |
| `negate` | With `true`, the opposite: the bean is created only when the setting is `false` |

::: warning A misspelled key gives no message
Only `true` without quotes means on. A missing file or key, a misspelled key, and `"true"` all mean off, and the log says nothing. With `negate = true`, the bean is created in all of these cases.
:::

- A change needs a restart. `/ul reload` does not add or remove components and only logs a reminder to restart.
- Where you inject the bean, write `@Autowired(required = false)` and handle `null`.
- Together with `@ConditionalOnPlugin`, both conditions have to be met.
- It does not turn a class into a component. You still need an annotation such as `@Service`.

## Where Old Links Went {#moved}

The headings of this page have changed. An old link takes you to the new place. If it does not, look it up here.

| Page | Former heading |
|---|---|
| This page | [Basic Usage](#conditional-on-config){#basic-usage .moved-anchor}, [Requiring Another Plugin](#optional-plugin){#requiring-another-plugin .moved-anchor}, [Reload Drift Reporting](#conditional-on-config){#reload-drift-reporting .moved-anchor}, [Annotation Attributes](#conditional-on-config){#annotation-attributes .moved-anchor}, [Examples](#choosing){#examples .moved-anchor}, [Conditional Service](#conditional-on-config){#conditional-service .moved-anchor}, [Conditional Event Listener](#enabled-by){#conditional-event-listener .moved-anchor}, [Nested Config Keys](#conditional-on-config){#nested-config-keys .moved-anchor}, [Inverted Logic with negate](#conditional-on-config){#inverted-logic-with-negate .moved-anchor}, [Complete Example](#choosing){#complete-example .moved-anchor} |
