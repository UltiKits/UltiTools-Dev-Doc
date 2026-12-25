# Conditional Registration

This guide describes conditional component registration in UltiTools-API 7.x. See the [7.0.0 release notes](../release-notes/7.0.0) for an overview of the 7.0 changes.

`@ConditionalOnConfig` uses a YAML setting to control which components are registered at startup. As of v7.10.0, `@ConditionalOnPlugin` registers a component only when [another plugin is installed](#requiring-another-plugin).

## Basic Usage

Add `com.ultikits.ultitools.annotations.ConditionalOnConfig` to a class discovered by the [component scanner](./ioc-container), such as a `@Service`, `@CmdExecutor` or `@EventListener`. The annotation does not make the class a component on its own, and it does not guard manual registration.

<<< @/../examples/src/main/java/com/ultikits/docs/conditional/WarpCommands.java

```yaml
# config/config.yml
enableWarp: true
```

If `enableWarp` is `false` or missing, the scanner skips `WarpCommands` without logging that the condition failed. It does not create that bean or register its command through the normal scan path. As of v7.0.0, with the setting `true`, the executor is registered through Paper as a Brigadier command. This example only supplies the root help handler.

As of v7.2.0, the condition also evaluates when an [external plugin connects](./external-plugin-api#typed-configuration). Its YAML path is relative to the plugin's data folder, `plugins/<plugin name>/`. Earlier versions registered external components by default without evaluating the setting. Make sure the key is `true` for a component you need, or use `negate = true` to reverse the test.

If the evaluator cannot resolve the owning module or plugin or its configuration directory, it logs a warning and lets scanning proceed as though the condition passed. In either locale the warning begins `@ConditionalOnConfig on <class> could not be evaluated:` and ends `Registering by default (fail-open).` This differs from a missing YAML file, which is treated as `false` before applying `negate`.

As of v7.7.2, a subclass that inherits component status also inherits the declaring component's `@ConditionalOnConfig` unless it declares its own condition. Give the subclass its own component annotation if it should register independently. Reload reports changes to these conditions; restart to apply them.

## Requiring Another Plugin <Badge type="tip" text="v7.10.0+" />

As of v7.10.0, add `com.ultikits.ultitools.annotations.ConditionalOnPlugin` to a class that uses the types of another server plugin. If the plugin is not installed, the framework skips the class without loading it. The class can therefore extend a type of that plugin or use one in its fields and method signatures.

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
    private PriceFormatter formatter; // null when Vault is not installed
}
```

Inject the conditional component through a type of your own, such as `PriceFormatter` above, and set `required = false`. A field declared as `VaultPriceFormatter` makes the JVM load that class, which fails if its superclass belongs to the missing plugin.

The annotation works in modules and in connected external plugins. List the plugin under `softdepend` in your `plugin.yml` as well, because the annotation does not make [other plugins' classes](./startup-phases#other-plugins-classes) visible. An external plugin with a `paper-plugin.yml` declares it under `dependencies.server` instead, with `load: BEFORE`, `required: false` and `join-classpath: true`. To refuse a whole module when a plugin is missing, use `depend` instead.

Versions before 7.10.0 do not know the annotation and scan the class like any other component. A module that uses it must therefore declare `api-version: 71000`. An external plugin must check the UltiTools version itself.

- With several names, such as `@ConditionalOnPlugin({"Vault", "WorldGuard"})`, all of them must be installed.
- The condition also applies to `@Configuration`, `@ConfigEntity`, `@ConfigConverterFor` and `@Table` classes. The framework does not create a file from the defaults of a skipped configuration entity, but it still extracts a YAML file that the module JAR bundles.
- Classes nested in the annotated class and its subclasses need the same plugins. If they have their own annotation, they need the plugins of both.
- The condition does not pass through interfaces. A class that implements an annotated interface needs its own annotation.
- Do not put the annotation on the main class. It does not stop the module or plugin from loading, but components nested in the main class are skipped.
- The annotation has no effect on classes you register or create yourself, or on another annotation.
- If the class also has `@ConditionalOnConfig`, both conditions must hold.

The condition checks that the plugin is installed, not that it is enabled. Vault and PlaceholderAPI enable before UltiTools. Other plugins can enable after the modules load, so a module must not call their API before they are enabled. An external plugin sets this order with the same dependency declaration.

The framework decides once, at module load or external plugin connection. One `INFO` line for each module or external plugin lists the classes skipped in its component scan packages, in English in both locales. A nested class is not listed when its enclosing class is. A `@Table` class outside those packages is skipped without a log line.

```text
Module 'Shop': skipped classes whose @ConditionalOnPlugin plugins are not installed: com.example.shop.VaultPriceFormatter (Vault).
```

## Reload Drift Reporting <Badge type="tip" text="v6.3.0+" />

The component scan decides what to register. `/ul reload` or `/ul reload <name>` compares the recorded startup decisions with the current files, but never creates or removes components in response. As of v7.2.0, this also applies to connected external plugins, including when reloaded through `UltiToolsAPI.reload(this)`. The drift check warns when a recorded decision changes or when the check itself fails. A successful reload does not mean that the registered component set changed.

The warning states the new decision and whether the container already holds a constructed instance. Both locales use the same English diagnostic:

```text
[UltiTools-API] @ConditionalOnConfig drift after reload: com.example.MyService (config/config.yml -> myFeature.enabled) now evaluates to disabled, but the component is already registered. @ConditionalOnConfig is evaluated once at component scan; a restart is required to remove the component.
```

If an instance exists and is now disabled, restart to remove it. If no instance exists and it is now enabled, restart to create it. If the instance state already matches the new decision, no action is needed. If it is absent and now disabled but you expected it to have been present, check the startup log for a registration failure.

## Settings That Follow a Reload {#enabled-by}

As of v7.10.0, `com.ultikits.ultitools.annotations.EnabledBy` turns a command executor or a listener on and off without a restart. The component is always created; only its entry points are switched. `config` names a configuration entity registered once for the module or external plugin, and `key` names a `@ConfigEntry` whose field is a primitive `boolean`.

```java
@CmdExecutor(alias = {"warp"})
@EnabledBy(config = FeatureConfig.class, key = "features.warp.enabled")
public class WarpCommands extends BaseCommandExecutor {
    // Command methods
}
```

| Component | While the setting is `false` |
|-----------|------------------------------|
| `BaseCommandExecutor` | Every use of the command gets one standard reply, `This feature is turned off.` in English. No command method, help method or completion provider runs, and no cooldown starts. A sender who fails the class-level sender-type or permission check, or lacks the permission of the subcommand they typed, gets that refusal instead. |
| Listener registered by the framework | It receives no events. Turning it on registers its handlers again. To remove the listener for good, call `ListenerManager.unregister`; after `HandlerList.unregisterAll`, turning the setting off and on registers it again. |

The setting is read at load or connection and at each `/ul reload` or `UltiToolsAPI.reload(this)`. A panel edit takes effect at the next reload. Turning a feature off does not clean up: running code finishes, and open screens, submitted tasks and cached data stay. The annotation does not affect `@Scheduled` methods of the same class; give them an [`enabledKey`](./scheduled-tasks#on-off-setting).

The framework refuses the module load or external plugin connection when the configuration class or key does not match, the field is not a primitive `boolean`, or the class is neither a `BaseCommandExecutor` nor a listener. A module that uses `@EnabledBy` must declare at least `api-version: 71000`, because earlier releases ignore the annotation and leave the feature on.

## Annotation Attributes

| Attribute | Type | Default | Description |
|-----------|------|---------|-------------|
| `value` | `String` | Required | YAML path relative to the module configuration directory or the external plugin's data folder |
| `path` | `String` | Required | Dot-separated path to a boolean setting; nested, flat dotted and mixed forms are supported |
| `negate` | `boolean` | `false` | Invert the boolean result before applying it |

Only the YAML boolean `true` counts as true. A missing path, a non-boolean value (including `"true"`) or an unreadable or unparseable file counts as false in the condition reader. If one file defines the same path in two forms, the component scan fails and the framework refuses the module load or external plugin connection, even if the values agree. Remove one definition and restart. See [Configuration Files](../essentials/config-file) for the shared path rules.

## Examples

### Conditional Service

<<< @/../examples/src/main/java/com/ultikits/docs/conditional/EconomyService.java

### Conditional Event Listener

<<< @/../examples/src/main/java/com/ultikits/docs/conditional/WelcomeListener.java

### Nested Config Keys

Use dots for nested keys:

```yaml
# config/config.yml
features:
  teleport:
    enabled: true
  pvp:
    enabled: false
```

<<< @/../examples/src/main/java/com/ultikits/docs/conditional/TeleportCommands.java

### Inverted Logic with negate

Use `negate = true` to register when the setting is `false`. It also registers when the setting or file is missing, because the default false result is inverted.

<<< @/../examples/src/main/java/com/ultikits/docs/conditional/NormalModeService.java

## Complete Example

For a module containing the example classes on this page, declare its main class in `plugin.yml`. As of v7.0.0, the minimum accepted `api-version` is `700`; see [Quick Start](../quick-start) for the complete project setup. `name` is required: the framework refuses to load a module whose `plugin.yml` has no `name:` key.

```yaml
name: ConditionalExample
version: 1.0.0
main: com.ultikits.docs.conditional.MyPlugin
api-version: 700
```

<<< @/../examples/src/main/java/com/ultikits/docs/conditional/MyPlugin.java

Place these settings in `config/config.yml` under the module data folder:

```yaml
# config/config.yml
enableWarp: true
economy:
  enabled: false
welcomeMessage:
  enabled: true
features:
  teleport:
    enabled: true
maintenance: true
```

On startup this enables the warp and teleport executors and the welcome listener. It skips the economy service and normal-mode service. Changing a flag and running `/ul reload <name>` reports the difference; restart the server to apply the new component set.
