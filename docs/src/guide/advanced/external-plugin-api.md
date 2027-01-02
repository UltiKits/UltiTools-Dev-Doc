---
description: "Use UltiTools in a Paper plugin you already have. Keep your JavaPlugin, call UltiToolsAPI.connect(this), and add commands, data storage and screens."
---

# External Plugins

Follow this page if you already have a Paper plugin and want to use the dependency injection, commands, data storage and screens of UltiTools in it. Your main class stays an ordinary `JavaPlugin`, and the JAR still goes into `plugins/`.

There is a complete example in the [example repository](https://github.com/UltiKits/UltiTools-External-Example). If your plugin comes from 6.x, read the [migration page](./upgrading-to-7#external-paper-plugins) first.

## Module or external plugin {#module-only-features}

| | Module | External plugin |
|---|---|---|
| Main class | Extends `UltiToolsPlugin` | Extends `JavaPlugin` |
| Installing | Goes into the module directory of UltiTools. `/upm` can install and update it. As of v7.19.0, it can also go into [`plugins/`](./modules-in-plugins) | Goes into `plugins/` |
| Start and stop | `registerSelf()`, `onReload()` | `onEnable()`, `onDisable()` |
| Checking the UltiTools version | Automatic, from `api-version` | [Check it yourself](#version-check) |
| Custom enchantments, tags, data packs | With the [early hook](./startup-phases) | With Paper's `bootstrapper` |

Everything else works in both. For a new project, write a [module](../quick-start) unless you have a reason not to.

## Quick start

[UltiKits CLI](./ultikits-cli) can generate a project that compiles:

```bash
ultikits create --template external-plugin
```

If you already have a project, take these three steps.

### 1. Build dependency

::: code-group

```xml [Maven]
<dependency>
    <groupId>com.ultikits</groupId>
    <artifactId>UltiTools-API</artifactId>
    <version>7.18.0</version>
    <scope>provided</scope>
</dependency>
```

```kotlin [Gradle]
dependencies {
    compileOnly("com.ultikits:UltiTools-API:7.18.0")
}
```

:::

You also need the Paper API and its repository. Quick Start has complete build files for [Maven](../quick-start#maven-build) and [Gradle](../quick-start#gradle).

Do not leave out `provided` or `compileOnly`. If UltiTools is packed into your JAR, `connect` fails, and the log names the plugin.

### 2. Dependencies in plugin descriptors

With `plugin.yml`, write `depend`:

```yaml
name: MyExternalPlugin
main: com.example.MyExternalPlugin
version: '1.0'
api-version: '26.1.2'
depend: [UltiTools]
```

With `paper-plugin.yml`, write `dependencies.server`, with all three settings:

```yaml
name: MyExternalPlugin
main: com.example.MyExternalPlugin
version: '1.0'
api-version: '26.1.2'
dependencies:
  server:
    UltiTools: {load: BEFORE, required: true, join-classpath: true}
```

- Without `load: BEFORE` your plugin may start first, and then `connect` fails.
- `api-version` here is the Paper version, not the API level of UltiTools. Write the oldest version you support. With `plugin.yml`, Paper then refuses your plugin on older servers. UltiTools does not check [what the server lacks](./minecraft-versions#warning) for external plugins. See [One JAR for Several Minecraft Versions](./minecraft-versions).
- If the JAR has both files, Paper reads only `paper-plugin.yml`.
- To run without UltiTools too, see [Optional dependency](./external-plugin-reference#optional).

### 3. Connection and disconnection

Connect in `onEnable()` and disconnect in `onDisable()`:

<<< @/../examples/src/main/java/com/ultikits/docs/external/MyExternalPlugin.java

When `connect` returns, your commands, listeners and services are ready. The console has a line `External plugin connected: MyExternalPlugin v1.0`.

![Your plugin calls connect in onEnable. UltiTools scans your package, creates the services and registers commands and listeners, and then the plugin runs. When Paper disables the plugin, UltiTools disconnects first. It stops the tasks and removes the commands. Only then does your onDisable run, and UltiTools is already gone.](./diagrams/external-plugin-lifecycle.svg)

::: warning UltiTools is already gone in onDisable()
When Paper disables your plugin, UltiTools disconnects before your `onDisable()` runs. Put closing work that needs data or services into a `@PreDestroy` method of a service. Items you give to players in `onDisable()` do not arrive, so give them earlier or keep them in [`OwedItems`](../essentials/item/owed-items).
:::

If the connection fails, `connect` throws an exception. See [Failed connections](./external-plugin-reference#connect-failures). Server owners can read the exception text in `/ul list`, so never put a password into it.

## Writing services, commands and listeners {#component-scanning}

`connect` scans the package of your main class and its subpackages and creates the annotated classes. A class in another package is not found, and nothing tells you. To scan another package, put `@ComponentScan` on the main class.

A service gets your plugin through its constructor:

<<< @/../examples/src/main/java/com/ultikits/docs/external/GreetingService.java

A listener and a [command](#command-registration) get this service in the same way:

<<< @/../examples/src/main/java/com/ultikits/docs/external/JoinListener.java

| Annotation | What it does |
|---|---|
| `@Service`, `@Component` | Creates a service. See [IoC container](./ioc-container) |
| `@CmdExecutor` | Registers a command |
| `@EventListener` | Registers a listener. Do not call `registerEvents` as well, or every event is handled twice |
| `@Scheduled` | Runs a [scheduled task](./scheduled-tasks) |
| `@PlayerCache` | Manages a [player cache](./player-cache) |
| `@ModuleEventHandler` | Receives [module events](./module-eventbus) |
| `@Placeholder` <Badge type="info" text="7.14+" /> | Provides [PlaceholderAPI variables](./placeholders) |
| `@ConfigEntity` | Reads and writes a [configuration file](#typed-configuration) |

::: tip Kotlin classes need open
A class that uses annotations like `@Transactional` cannot be `final`, and Kotlin classes are `final` by default.
:::

## What you can inject {#plugin-injection}

Name the type in a constructor, or put `@Autowired` on a field:

| Type | What you get |
|---|---|
| `Plugin`, `JavaPlugin` or your main class | Your own plugin. In a module, `Plugin` gives you UltiTools |
| Your own services and configuration classes | That object |
| `Messages` | [Sending messages](../essentials/messages) |
| `Scheduler` | [Scheduling tasks](./scheduling/scheduler) |
| `UiService` | [Opening screens](./ui-service) |
| `Cooldowns` <Badge type="info" text="7.10+" /> | [Cooldowns](./cooldowns) |
| `PlayerDataService` <Badge type="info" text="7.10+" /> | [Player data](./player-data) |
| `RecipeService`, `OwedItems` <Badge type="info" text="7.10+" /> | [Recipes](../essentials/item/recipes), [items owed to players](../essentials/item/owed-items) |
| `PlayerToggles`, `PlayerHolds` <Badge type="info" text="7.14+" /> | [Player toggles](./player-toggles), [holding a player's inventory](./player-holds) |

UltiTools does not create your main class, so nothing can be injected into it. In the main class, get a service from `UltiToolsAPI.getBeanRegistry(this)` after `connect` has returned.

The [reference page](./external-plugin-reference#injection) has the rare types.

## Command registration

Commands do not go into the descriptor, and you do not write `onCommand`:

<<< @/../examples/src/main/java/com/ultikits/docs/external/GreetCommand.java

- The full form of the command is `/ultitools:greet`. It does not start with your plugin's name.
- Connect in `onEnable()`. If you connect later, new commands work only after the next start.
- Do not set `manualRegister = true`. An external plugin has no way to register it afterwards.
- One wrongly written command makes the whole connection fail. If a name is already taken by another plugin, only that command is missing.

For parameters, completion and cooldowns, see [Command executors](../essentials/cmd-executor).

## Data storage and transactions

It works as in a module. Get an operator from `UltiToolsAPI.getDataOperator(this, PlayerNote.class)`. There is an example in [Data storage](../essentials/data-storage). [`@Transactional`](./transactions) works too.

### Data and configuration locations

All your files are in your own directory `plugins/<plugin name>/`. Disconnecting does not delete them:

| Content | Location |
|---|---|
| SQLite data | `data.db` |
| JSON data | `data/<table name>/` |
| MySQL data | The database the server owner set up. Table names get no prefix, so do not use a name another plugin may have |
| Configuration | The path in your `@ConfigEntity`, for example `config.yml` |
| Messages changed by the server owner | `messages/<locale>.yml` |

The server owner decides which storage is used. A plugin cannot choose it.

## Configuration files {#typed-configuration}

Write a `@ConfigEntity` class and inject it, as described in [Configuration files](../essentials/config-file). A few things differ from modules:

- If the file does not exist, UltiTools creates it from the defaults in the class. It does not copy a YAML file from your JAR. To use your own YAML file, call `saveResource` before `connect`.
- Disconnecting does not save unsaved changes. Call `save()` yourself.
- Do not use a configuration class and Bukkit's `saveConfig()` on the same file. `saveConfig()` overwrites all of it.
- Server owners cannot edit it in the web panel.

`/ul reload` reads your configuration and messages again but does not reconnect the plugin. For a reload command of your own, call `UltiToolsAPI.reloadAndReply(this, sender)` <Badge type="info" text="7.10+" />. It reloads and tells the sender the result. After replacing the JAR, restart the server.

The times of `@Scheduled` and the cooldown of `@CmdCD` can also come from the configuration. See [scheduled tasks](./scheduled-tasks#config-bound) and [command cooldowns](../essentials/command/guards#cooldown-from-config). {#config-bound-timing}

## Messages {#external-plugin-messages}

Put `messages/en.yml` into your JAR and your plugin has its own messages. Inject `Messages` to use them. If your source language is not English, write `source-language` in the descriptor, for example `source-language: zh`. See [Messages and languages](../essentials/messages) for how to write messages.

::: warning Do not use messages.key without a message file of your own
`messages.key("welcome")` then points to a message of UltiTools itself, and there is no error. Add a `messages/en.yml` first, or use `Text.plain(...)`.
:::

The plugin's name must not clash with the messages of UltiTools, a module or another plugin. If it does, `connect` fails.

## Checking the UltiTools version {#version-check}

A descriptor cannot say which UltiTools version you need. On a server with an older one, a newer method throws `NoSuchMethodError`, and a newer annotation setting simply does nothing, without a message. So if you use a feature with a version label, check before `connect`:

```java
if (UltiTools.getPluginVersion() < 71000) { // 7.10.0
    throw new IllegalStateException("MyExternalPlugin needs UltiTools 7.10.0 or newer.");
}
```

[Module versioning](./module-versioning#version-selection-by-api-level) explains the number.

## Panel and UltiCloud

Once connected, you can [answer requests from the web panel](./panel-integration#external-plugins) and [create player links](./player-link#external-plugin-player-links).

## Tests {#command-tests}

The test kit can start your plugin in memory, run a command and check the reply. See [in-process tests](./testing#in-process-external-plugin-tests).
