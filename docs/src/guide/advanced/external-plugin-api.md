# External Plugin API

This guide describes the API for UltiTools 7.x (examples target 7.15) on Paper 26.3 with Java 25. For a 6.x or 7.0 plugin, start with [Migrating from UltiTools 6.x](./upgrading-to-7#external-paper-plugins) or consult the [archived 6.5.0 guide](/v6.5.0/guide/advanced/external-plugin-api.html).

An external plugin remains a regular `JavaPlugin`. Paper loads its JAR from `plugins/`; UltiTools does not load it as a module. Connecting gives its components access to UltiTools dependency injection, commands, data and other services without extending `UltiToolsPlugin`.

## Quick Start

To generate a project instead of setting it up by hand, run `ultikits create --template external-plugin` with CLI 4.1.0 or later. The template supports every UltiTools 7.x version. The `api-version` in its `plugin.yml` is Paper's, such as `'26.3'`, not an UltiTools API level. See [Template Selection](./ultikits-cli#template-selection).

### 1. Build dependency

```xml
<dependency>
    <groupId>com.ultikits</groupId>
    <artifactId>UltiTools-API</artifactId>
    <version>7.15.0</version>
    <scope>provided</scope>
</dependency>
```

Resolve the build dependency from Maven Central. Do not bundle UltiTools-API in your JAR; Gradle uses `compileOnly`. Download the framework JAR from GitHub Releases or Maven Central, as described in [Quick Start](/guide/quick-start).

As of v7.14.1, if Paper loads UltiTools from a plugin JAR with `plugin.yml`, startup names that plugin. Calling `connect` on an unloaded bundled copy gives a packaging diagnostic. If Paper keeps the standalone copy, only Paper’s `Ambiguous plugin name 'UltiTools'` lists both paths, without saying which it chose. Rebuild with Maven `provided` or Gradle `compileOnly`, replace the plugin JAR and restart.

For examples with Lombok imports, also [configure Lombok](../quick-start#lombok) as a provided dependency and annotation processor.

### 2. Dependencies in plugin descriptors

If your plugin calls `connect` unconditionally, declare UltiTools as a required server dependency in the descriptor your plugin uses.

For `plugin.yml`, use `depend`:

```yaml
name: MyExternalPlugin
main: com.ultikits.docs.external.MyExternalPlugin
version: '1.0'
api-version: '26.3'
depend: [UltiTools]
```

For an optional integration in `plugin.yml`, use `softdepend: [UltiTools]` instead.

For `paper-plugin.yml`, use [`dependencies.server`](https://docs.papermc.io/paper/dev/getting-started/paper-plugins/#dependency-declaration):

```yaml
name: MyExternalPlugin
main: com.ultikits.docs.external.MyExternalPlugin
version: '1.0'
api-version: '26.3'
dependencies:
  server:
    UltiTools: {load: BEFORE, required: true, join-classpath: true}
```

Keep `load: BEFORE` explicit. If you omit it, Paper does not guarantee that UltiTools loads before your plugin. If your plugin enables first, `connect` throws `IllegalStateException` with the message `Failed to connect plugin <name> to UltiTools`. `required: true` requires UltiTools to be installed; `join-classpath: true` lets your plugin access UltiTools classes.

For an optional integration, set `required: false` in the `dependencies.server.UltiTools` entry of `paper-plugin.yml`. With either descriptor, check that UltiTools is enabled before entering code that uses its types; do not call `connect` unconditionally.

The following outcomes were observed with UltiTools 7.7.0 and Paper 26.3 build 258. The test plugin kept its integration code in a separate class and entered it only when UltiTools was enabled. Its dependency declared `load: BEFORE` and `join-classpath: true` in all three cases.

| UltiTools | `required` | Observed outcome |
| --- | --- | --- |
| Installed | `false` | UltiTools enabled first. The test plugin then connected successfully. During normal shutdown, its component's `@PreDestroy` ran and the connection was already closed when its `onDisable()` callback ran. UltiTools itself disabled later. In a separate run, an explicit `disconnect` also ran `@PreDestroy` and closed the connection. |
| Not installed | `false` | The same plugin started and stopped on its own. Its standalone command ran, and no load of its integration classes was recorded in the startup trace. |
| Not installed | `true` | Paper reported `UnknownDependencyException`; the test plugin did not enable and its standalone command was not available. Paper had already run its bootstrap code. |

In both descriptors, `api-version: '26.3'` is the Paper API version, not the UltiTools module level `700`.

If the JAR contains both descriptors, Paper 26.3 uses `paper-plugin.yml` and does not read `plugin.yml` as a second descriptor. Put the dependency in `paper-plugin.yml`; Paper does not merge the declarations.

### 3. Connection and disconnection

Call `connect` in `onEnable()`, after any plugin state needed by scanned bean initializers has been prepared, and before using connected services. It creates and refreshes the child container before returning. Both overloads return `void`. Call `disconnect` in `onDisable()`; it is a no-op if there is no adapter. UltiTools also disconnects on `PluginDisableEvent` and during its own shutdown.

<<< @/../examples/src/main/java/com/ultikits/docs/external/MyExternalPlugin.java

On success, the console includes `[UltiTools-API] External plugin connected: <name> v<version>`. Repeating `connect` on the same connected instance is ignored and logs `[UltiTools-API] Plugin <name> is already connected. Ignoring duplicate connect().` It does not rescan or add entities to that connection.

If UltiTools has not loaded, `connect` throws `IllegalStateException`. As of v7.10.0, UltiTools disables itself at startup if the configured [storage backend](/guide/essentials/data-storage#unavailable-backend) cannot be used, and as of v7.10.1 also if its [`config.yml` cannot be read](/guide/essentials/data-storage#unreadable-config). Paper still calls your plugin's `onEnable()`, with `required: true` in `paper-plugin.yml` as well as with `depend: [UltiTools]` in `plugin.yml`, but it closes the class loader of the disabled UltiTools. The first use of `UltiToolsAPI` there then throws `NoClassDefFoundError`, which `catch (IllegalStateException)` does not catch. If the class was already in use, `connect` throws `IllegalStateException`. Do not catch either of them to continue without storage. If UltiTools does not start because of its `config.yml`, `UltiTools.getInstance()` already returns `null` in the `onLoad()` of a plugin that loads after UltiTools; if the storage backend is the cause, it still returns the instance there. If registration throws an `Exception`, the API wraps it in `IllegalStateException`. As of v7.2.0, `getMessage()` starts with `Failed to connect plugin <name> to UltiTools` and appends the first line of the cause's diagnostic, including its `ULTI-` code when available. Use `getCause()` for the original exception. An `Error` that escapes registration, such as `NoClassDefFoundError`, propagates without being wrapped.

On registration failure, UltiTools rolls back its registrations, including partially completed steps, then releases the container and data scope. Cleanup failures are suppressed on the original failure; inspect them before retrying. The framework does not roll back side effects in your plugin code. Treat `isConnected` as a status check outside the connection call, not as a readiness signal from a bean initializer.

As of v7.13.0, [`/ul list`](./startup-phases#did-not-start) shows server owners each connected external plugin, and each one whose `connect` call failed, with the reason and how to fix it. The entry of a failed plugin goes away when it connects later. The exception that `connect` throws is unchanged. Do not put passwords in the text of your exceptions.

As of v7.1.0, `connect` rejects conflicting entity ownership or data folders before creating any components. A message namespace conflict is still refused before component scanning: storage is not opened and the plugin data folder is not created. If scanning itself fails (for example, because a service needs a proxy but its class is `final`), storage may already be open.

Call `disconnect` on the server thread. As of v7.3.0, a call from another thread throws `IllegalStateException` before releasing anything, even if the plugin is already disconnected. If an async task needs to request a disconnect while the plugin is enabled, use `Bukkit.getScheduler().runTask(this, () -> UltiToolsAPI.disconnect(this))`. Do not wait for it from an async framework command that the disconnect must drain.

Paper normally fires `PluginDisableEvent` on the server thread. If a custom plugin manager fires it off-thread, automatic disconnect fails before clearing the connection. A later `connect` under the same name is ignored as a duplicate until the old connection is cleared. Do not disable plugins off-thread.

Do not call `disconnect` from your own registration code. As of v7.3.0, while `connect` is still registering the plugin, `disconnect` is a no-op and does not cancel registration. Call `disconnect` after `connect` returns successfully.

On explicit disconnect or automatic disconnect at disable, UltiTools waits for in-flight framework async command bodies within the [command wait allowance](../essentials/cmd-executor#execution-threads-and-unload). It then ends the connection's `UiService` sessions. As of v7.10.0, it next finishes the work its [serial queues](./scheduled-tasks#ordered-background-work) have accepted, within the same allowance. It then retires its `Scheduler` and waits up to 10 seconds for [player data changes](./player-cache#player-data-unload), including those that callbacks of the cancelled tasks make. Before v7.11.0, it retired the scheduler only after that wait. Finally it releases registrations and runs `@PreDestroy` on managed beans. The retired scheduler rejects new submissions with `RejectedExecutionException`, except [`runOrElse`](./scheduled-tasks#run-or-else), which reports the reason to its callback; reconnecting gives the plugin a new scheduler and UI service. As of v7.10.0, disconnecting also removes the recipes registered with the connection's [`RecipeService`](../essentials/items#registering-recipes).

UltiTools disconnects a plugin before Paper calls its `onDisable()`, so `UiService#deliver` gives nothing there and reports every item as undelivered. Deliver items earlier, or store them with [`OwedItems`](../essentials/items#owed-items).

As of v7.3.0, `isConnected(this)` remains true throughout teardown. `connect` ignores attempts for the same name until teardown completes. Reconnect after `disconnect` returns, not from `@PreDestroy`. Active command bindings, Bukkit listeners, EventBus handlers and data-folder claims are released for that connection. Panel responders are still released by name before a new connection can register. Disconnect does not delete the data folder.

Known limitation as of v7.5.0: After disconnect, `Bukkit.getCommandMap().getCommand(name)` may still return a wrapper that cannot execute the disconnected plugin's command. Use `UltiToolsAPI.isConnected(this)` to check the connection instead. Paper creates the wrapper on each lookup from the current Brigadier node, and UltiTools registers command nodes only during Paper's command lifecycle event. Reconnecting with the same command signature reuses the retained node.

For a programmatic EventBus subscription, supply your plugin's name. Disconnect removes both handlers owned by that connection and handlers filed only under its plugin name, including subscriptions made before `connect` or during teardown. A replacement connection's handlers are not affected. An unnamed subscription outside a registration scope still needs manual `unsubscribe()`. If a loaded module already uses the name, name-based registration resolves to the module first; unsubscribe explicitly from those handlers. Scanned `@ModuleEventHandler` methods already belong to their connection.

As of v7.2.0, if you call `PluginManager.registerExternal` directly, use a new `ExternalPluginAdapter` for every attempt. Reusing an adapter throws `IllegalStateException`, even if the previous registration failed. `UltiToolsAPI.connect` already creates a fresh adapter when connecting, so callers of that API need no change.

During framework shutdown, UltiTools still attempts external disconnections before unloading its modules. As of v7.2.0, it logs each teardown failure by plugin or module name and continues, so a failed disconnect no longer prevents module unload.

As of v7.5.0, if a `VirtualMachineError` escapes a framework shutdown step, UltiTools still attempts the remaining steps in order, then rethrows the first such error to Paper. Paper logs it at `SEVERE` and continues its own plugin cleanup. Other teardown failures still log without interrupting or escaping framework shutdown.

This does not change how UltiTools handles an external plugin's framework-managed `@PreDestroy` callbacks. UltiTools catches and logs failures in those callbacks, including `VirtualMachineError`, instead of forwarding them to Paper.

## Component scanning

As of v7.6.0, use `UltiToolsAPI.getBeanRegistry(this)` for [manual bean registration and lookup](./ioc-container#manual-registration) in your plugin's container. Call it after `connect(this)` returns successfully. Do not keep or use the registry once disconnection begins. As of v7.7.0, asking for a registry while disconnecting throws `IllegalStateException`, just as it does while connecting or disconnected. Module authors use `getBeanRegistry()` on their `UltiToolsPlugin` instead.

The default scan starts at the package of `main` and includes its subpackages. It does not start at the JAR root or include sibling packages. If `main` is in the default package, UltiTools skips component scanning. If you move the example main class, put the example components in the same package or below it. The separate `@Table` scan looks in the plugin's own JAR, not just that component package.

As of v7.2.0, the scan uses the plugin's own JAR or class directory. If the runtime class is a generated test subclass without a code source location, UltiTools uses the author's class location. The scan does not use other classpath roots or require package directory entries in a JAR. A `@ComponentScan` package with no classes in that source is skipped with a `WARNING`. See [automatic scanning](./ioc-container#automatic-scanning).

When sharing a compiled output directory, use disjoint packages. For example, a plugin with entry package `com.example` also discovers components under `com.example.extra`; it can fail to connect if those components depend on the other plugin's beans.

`connect` automatically registers commands and listeners; `@EnableAutoRegister` on a `JavaPlugin` does not change this policy. The individual `manualRegister` flags still apply.

| Component | Registration |
|---|---|
| `@Service` | Creates a managed bean with constructor or `@Autowired` field injection. As of v7.1.0, requesting `Plugin` or any class from the runtime class through `PluginBase` gives you the plugin itself. See [Plugin injection types](#plugin-injection). |
| `@CmdExecutor` | An annotated `BaseCommandExecutor` bean is compiled into a Brigadier tree unless `manualRegister = true`. The framework also discovers managed `BrigadierCommand` beans. |
| `@EventListener` | The scanner registers Bukkit `Listener` beans under UltiTools unless `manualRegister = true`. As of v7.14.1, only repeated framework registrations of the same active object are skipped with a warning. Also calling Bukkit `registerEvents` under either plugin still runs `@EventHandler` methods twice. |
| `@Scheduled` | As of v7.2.0, scheduled methods on managed beans use the same scheduler as work submitted through the connection's injected `Scheduler`. Disconnect cancels pending and repeating work from both sources. Timings can be literal or [bound to configuration](#config-bound-timing). An asynchronous literal period is measured in wall-clock time at 50 ms per configured tick. |
| `@PlayerCache` | Registers per-player cache fields for quit handling, including any configured save hook; the fields stop being tracked on disconnect. |
| `@ModuleEventHandler` | A public method on a managed bean with one `ModuleEvent` parameter (or a subtype) subscribes to the shared EventBus. Publish with `UltiToolsAPI.getEventBus().publish(event)`. |

<<< @/../examples/src/main/java/com/ultikits/docs/external/GreetingService.java

<<< @/../examples/src/main/java/com/ultikits/docs/external/JoinListener.java

## Plugin injection types {#plugin-injection}

As of v7.1.0, the following rules apply to an external plugin that calls `UltiToolsAPI.connect(this)`. Modules are unchanged: injecting Bukkit's `Plugin` into an `UltiToolsPlugin` module still gives you UltiTools.

| Constructor parameter or field type | Injected object |
|---|---|
| `Plugin`, `PluginBase` | The plugin that called `connect`. |
| `JavaPlugin`, the plugin's main class, its runtime class | The same plugin instance. |
| An author-defined base class between the main class and `JavaPlugin` | The same plugin instance. |
| `CommandExecutor`, `TabExecutor`, `TabCompleter` | As of v7.2.0, resolved only from assignable components in the plugin's own container. If none match, an optional dependency stays absent and a required dependency fails. |
| `LifecycleEventOwner`, `Namespaced` | As of v7.2.0, an assignable local component wins; otherwise, injection gives you the connected plugin. |
| `UltiTools` (concrete class) | As of v7.2.0, the framework plugin is not a by-type fallback. Without a matching local component, an optional dependency stays absent and a required dependency fails the connection. |
| `Scheduler`, `UiService` | As of v7.2.0, each connection receives its own [scheduler](./scheduled-tasks#scheduler-api) and [UI service](./ui-service). |
| `Cooldowns` | As of v7.10.0, each connection receives its own [cooldowns](./player-cache#cooldowns-outside-commands). |
| `RecipeService` | As of v7.10.0, each connection receives its own [recipe service](../essentials/items#registering-recipes). |
| `OwedItems` | As of v7.10.0, each connection [keeps the items it owes to players](../essentials/items#owed-items) under the plugin's name. |
| `PlayerDataService` | As of v7.10.0, keeps [one stored row per online player](./player-cache#player-data) in memory. Each connection receives its own. |
| `PlayerToggles` | As of v7.14.0, each connection registers [switches that players turn on or off](./player-toggles) under the plugin's name. |
| `PlayerHolds` | As of v7.14.0, each connection [keeps players' inventories and experience](./player-holds) for the length of a game under the plugin's name. Declare `depend: [UltiTools]`. |

As of v7.2.0, when a by-type lookup falls back to the framework plugin, the container substitutes the connected plugin if it matches the requested type. Otherwise the dependency is absent. Other framework beans remain available. `getBeanNamesForType` still lists the `ultiTools` bean for matching types, and lookup by name (`getBean("ultiTools")`) still returns the framework plugin. To obtain the framework plugin, use `Bukkit.getPluginManager().getPlugin("UltiTools")`.

`getBeanNamesForType` belongs to the legacy container, not the public `BeanRegistry`. External plugins cannot obtain the adapter to call its deprecated `getContext()` through a public API. For manual registration and lookup, use `UltiToolsAPI.getBeanRegistry(this)`.

Declare a component implementing the required command callback interface to inject your own handler. To obtain the connected plugin, inject `Plugin` or the main class. Paper marks `LifecycleEventOwner` as non-extendable, so use the plugin rather than implementing it in a component. A `@Bean` product is registered by its concrete class: declaring the method's return type as `Plugin` or another bound type does not change what is injected for that type.

A `Player` that you keep across asynchronous work can belong to an ended connection. Get the player again with `Bukkit.getPlayer(uuid)`; see [players who died or rejoined](./ui-service#dead-or-rejoined-players).

## Command registration

As of v7.2.0, a bean initializer running during `connect` can register a custom completer with `TabCompletionManager.getInstance().register(key, completer)`. UltiTools attributes it to the connection and removes it on `disconnect`.

As of v7.0.0, `connect` discovers and compiles commands; UltiTools hands the trees to Paper's registrar at `LifecycleEvents.COMMANDS`. The `LifecycleEvents.COMMANDS` handler is registered with the lifecycle manager of UltiTools, not that of the external `JavaPlugin`. On normal Paper 26.3 startup, `POSTWORLD` plugins finish enabling before the initial command event, so connecting in `onEnable()` is early enough. Use `@CmdExecutor` and `@CmdMapping` without a `commands:` entry or a separate Bukkit `onCommand` handler. The Paper event registers command labels; `@CmdExecutor` supplies the aliases, permission and description.

<<< @/../examples/src/main/java/com/ultikits/docs/external/GreetCommand.java

Commands registered through UltiTools use the `ultitools:` namespace, for example `/ultitools:<label>`, not the external plugin's name. You do not need to declare `commands:` in `plugin.yml`.

The following console results were observed with UltiTools 7.7.0 and Paper 26.3 build 258. The same external plugin was tested with only its annotation command and then with an additional Bukkit `commands.d1dupe` declaration and executor.

| Console input | Annotation only | With the Bukkit declaration |
| --- | --- | --- |
| `d1dupe` | Annotation handler once | Annotation handler once |
| `ultitools:d1dupe` | Annotation handler once | Annotation handler once |
| `d1commandprobe:d1dupe` | Unknown command | Bukkit handler once |

The `description` of an external plugin's `@CmdExecutor` is literal even when the plugin has its own message catalogue. The `description` of `@CmdMapping` (as of v7.10.0) is a message key from that catalogue; see [Generated help](/guide/essentials/cmd-executor#generated-help). Use `Messages` explicitly for replies written by your plugin. As of v7.13.0, a command can also [refuse with a reason](/guide/essentials/cmd-executor#refusals), as in a module. See [Command Executor](/guide/essentials/cmd-executor) for parsing and completion.

Leave `manualRegister` at its default of `false` for external annotation executors. `connect` skips executors with `manualRegister = true`, and the external plugin API has no method to register them later. As of v7.10.0, the console names such executors after start-up. If an executor uses a custom `TypeParser`, as of v7.10.0 declare the parser as a `@Component` inside the scanned packages: `connect` finds it, only your plugin's commands use it, and it is released when your plugin disconnects. See [Custom type parsers](/guide/essentials/cmd-executor#custom-type-parsers). If component scanning is skipped for your plugin, you want to share the parser with other plugins, or you use v7.9 or earlier, register it with `TypeParserRegistry.getInstance().register(...)` before calling `connect`, which compiles the command tree, and unregister it when your plugin is disabled. Custom parsers can replace the built-in mapping only for `Duration` and for enum types other than `GameMode` and `Material`.

As of v7.1.0, each diagnostic has three lines: `What happened:`, `How to fix:` and `Where to read:`. The table shows the first line.

| Situation | Console diagnostic |
|---|---|
| A new root or changed tree is connected after the initial event | `[ULTI-4020] What happened: Command /<label> from <owner> (<executor class>) was registered after start-up and will stay inactive until the next Paper command lifecycle.` |
| The root label is already used by another UltiTools command, as of v7.10.0 also by another class of your plugin | `[ULTI-4017] What happened: Command /<label> from <owner> (<executor class>) conflicts with <previous owner> (<previous class>); rejected.` |
| Only an alias is already used by another UltiTools command (as of v7.10.0) | `[ULTI-4017] What happened: Alias /<alias> of /<label> from <owner> (<executor class>) is already used by <holding owner> (<holding class>); the alias was dropped and /<label> still works.` |
| The Paper registrar does not return the requested label | `[ULTI-4019] What happened: Command label /<label> from <owner> (<executor class>) was not registered by Paper (label occupied).` |

An invalid mapping can cause the connection to fail. The registration diagnostic, as of v7.1.0, starts with `[ULTI-<code>] What happened: Cannot register command for <owner>; every command of <owner> was unregistered: <detail>`, where `<owner>` is the plugin name and the code depends on the cause. For a rejected format, `<detail>` has the form described in [Rejected formats](/guide/essentials/cmd-executor#rejected-formats). A label conflict alone does not mean that `connect` failed.

`/minecraft:reload` reloads data packs and fires another commands event; it does not disconnect the plugin. It also drops recipes added at runtime, except those registered with [`RecipeService`](../essentials/items#registering-recipes). As of v7.2.0, `/ul reload` reloads [typed configuration](#typed-configuration) and message overrides for connected external plugins, but does not reconnect them or rebind commands. Stop and restart the server after installing or replacing a JAR. Bukkit `/reload` and plugin-manager hot reload are not supported.

## Data storage and transactions

As of v7.0.0, `connect` discovers `@Table` entities in the plugin's own JAR using that plugin's class loader. For an entity your plugin owns in a separate library on its classpath, pass its class in `UltiToolsAPI.connect(this, LibraryEntity.class)`. This adds to JAR discovery; it does not let you claim another plugin's entities. Use `UltiToolsAPI.getDataOperator(plugin, Entity.class)` with the same plugin instance. A class not registered to that plugin is refused with `ULTI-3010` (`ENTITY_NOT_OWNED`).

As of v7.7.0, both `UltiToolsAPI.getDataOperator(...)` and `UltiToolsAPI.getEventBus()` throw `IllegalStateException` with `UltiTools is not running` if called after the framework has shut down. Stop callbacks that use framework services when disabling your plugin.

<<< @/../examples/src/main/java/com/ultikits/docs/external/StatsEntity.java

<<< @/../examples/src/main/java/com/ultikits/docs/external/StatsService.java

Inject `JavaPlugin` through the constructor of a managed service. The in-process test kit uses MockBukkit’s class loader, under which `JavaPlugin.getPlugin(MyExternalPlugin.class)` throws an exception.

Use mapped column names in queries.

Annotate a managed service method with `@Transactional` and call it through the injected bean, rather than creating the service with `new`. The framework attaches the transaction manager for the external plugin's data scope. The same [proxy and transaction rules](/guide/advanced/transactions) apply as for a module.

As of v7.1.0, the data scope and aspects are ready before component scanning. Even if injection into a `@Configuration` class creates a service during the scan, calls through that service honor `@Transactional` rollback rules and `@ExceptionCatch` fallback values. A component created during the scan can also request data operators for the plugin's own entities from its initializer.

If such a service has a method that would be intercepted, `connect` fails if the class is `final` or `sealed`, or has only private constructors. Make the class subclassable and the target method overridable, and provide a non-private constructor. If interception is unnecessary, remove the annotation instead. Kotlin classes and Lombok `@Value` classes are final by default.

## Data and configuration locations

The server administrator selects the [storage backend](/guide/essentials/data-storage#entity-registration) for the whole server. External plugins cannot choose a different backend through UltiTools. Local files for your plugin go in its own data folder, `plugins/<plugin name>/`, not in UltiTools' module directories.

| Backend or file | Location |
|---|---|
| SQLite | `plugins/<plugin name>/data.db` |
| JSON | `plugins/<plugin name>/data/<table name>/`, where the table name is the value of `@Table`. |
| MySQL | The shared database configured by the server administrator. UltiTools uses the value of `@Table` without a prefix; choose a table name that does not collide with another plugin's or module's table. As of v7.10.0, UltiTools does not start if MySQL is unavailable, unless the administrator allows the [fallback to JSON](/guide/essentials/data-storage#unavailable-backend). The JSON location then applies. |
| Message overrides | `plugins/<plugin name>/messages/<locale>.yml`, if your plugin bundles a [message catalogue](#external-plugin-messages). Put only changed keys in these files. |
| Plugin configuration | Both [typed configuration](#typed-configuration) and Bukkit `config.yml` live under `plugins/<plugin name>/`. For a file managed by Bukkit, use `JavaPlugin.getConfig()` and `reloadConfig()`; the UltiTools reload does not call `reloadConfig()`. |

After a successful connection with a bundled catalogue, UltiTools writes reference copies such as `plugins/<plugin name>/messages/reference/en.yml`. These copies show the bundled messages and are not read as overrides. On each successful connection, UltiTools rewrites them and deletes other message `.yml` files in `messages/reference/` (names containing only letters, digits, underscores or hyphens before `.yml`). Put overrides directly in `messages/`, not in `messages/reference/`. A refused connection does not write reference copies. Disconnect removes the in-memory catalogue without deleting its files.

As of v7.5.0, if writing the reference copies throws a runtime exception, UltiTools logs a warning without disconnecting the plugin or withdrawing its catalogue.

## Typed configuration {#typed-configuration}

As of v7.2.0, `UltiToolsAPI.connect(this)` discovers top-level `@ConfigEntity` and `@ConfigConverterFor` classes under your plugin's main package and its subpackages, in its own JAR or compiled class directory. Define entities as in [Configuration](/guide/essentials/config-file) and inject them into managed components. An entity's path is relative to the plugin's data folder, `plugins/<plugin name>/`. Comments written as `{key}` resolve against the plugin's own [message catalogue](#external-plugin-messages). As of v7.13.0, [`ConfigText`](/guide/essentials/config-file#config-texts) settings, which hold an operator's text with colors and placeholders, work here too.

As of v7.14.1, reload scans registered directories for added and removed `.yml` files. The report names removed files and failed additions. The console lists successful additions. If a new file fails to load, the console names the module or plugin and gives the reason. Fix the file and run `/ul reload` again. No restart is needed. The public plugin API cannot list entries or retrieve the new objects by path. Old lists and references to removed objects stay unchanged. An unreadable file at startup still has an entry with defaults and `isPresentInFile` returns `false`.

UltiTools does not copy bundled YAML for an external plugin. If a file is missing, the framework generates it from the entity's field defaults. If you want to start from a bundled YAML template instead, call `saveResource` before `connect`. If an entity fails constraint validation, `connect` throws `IllegalStateException` with a diagnostic that includes `ULTI-5004`, the file name and Java field name.

Call `UltiToolsAPI.disconnect(this)` on the server thread. It releases the registered configuration entities and warns about any unsaved changes without saving them. The panel configuration editor does not list or edit external plugin files.

Register a `ConfigChangeListener` with the injected entity's `addChangeListener(...)` to react to reloads. A successful entity reload calls `onConfigReload`; a rejected reload leaves that entity's running values unchanged and does not notify its listeners. As of v7.10.0, a bean method marked `@OnConfigChange` or `@OnReload` does this without a listener. See [Reload hooks on beans](/guide/essentials/config-file#bean-reload-hooks).

As of v7.14.1, a missing class or incompatible library in one change listener produces a warning and later listeners still run. Only modules support panel edits. If the module fails to reload because a dependency cannot be linked after a save, the panel reports both the saved file and the failed reload. Server owners should check the dependency named in the warning.

`/ul reload` reloads connected external plugins after the modules, with separate results for each group. `/ul reload <name>` targets one connected plugin by name, ignoring case. Completion includes connected plugins; if a module has the same name, the command selects the module. Use the full reload or `UltiToolsAPI.reload(this)` to reach that external plugin instead.

`UltiToolsAPI.reload(JavaPlugin)` uses the same reload steps as the named command. Call it after `connect` returns, on the server thread. Calling it from another thread for a connected plugin returns a partial `ReloadReport` explaining the refusal without changing anything. Calling it before connection completes or after disconnection throws `IllegalStateException`. The reload reads typed configuration, applies configuration bindings, refreshes messages and framework-owned comments, then checks for [conditional registration drift](/guide/advanced/conditional-registration). If a file fails to reload, the API throws `ConfigurationException` and the remaining steps for that plugin, including message refresh, do not run. A full reload continues with other plugins.

As of v7.10.0, the plugin's own reload command can call `UltiToolsAPI.reloadAndReply(this, sender)`. It runs `UltiToolsAPI.reload(this)` and answers the sender with the messages of `/ul reload <name>`. A failed reload is logged and answered, not thrown; a plugin that is not connected still gets an `IllegalStateException`.

Use one writer per file: either Bukkit or a configuration entity. When the entity saves, it rereads the file, skips conflicting keys changed by Bukkit and logs a warning, but still writes other eligible changes. Bukkit's `saveConfig()` rewrites the whole file from its in-memory copy. If that copy is stale, it can overwrite values and framework comments written by the entity.

### Config-bound timing {#config-bound-timing}

As of v7.2.0, a connected external plugin can bind an `@Scheduled` period or initial delay and an `@CmdCD` cooldown to values in its own registered configuration entities. For tasks, use `config` with `periodKey`, `delayKey`, or both. For cooldowns, use `config` and `key`. See [Config-Bound Timing](./scheduled-tasks#config-bound-timing) and [Command cooldown](/guide/essentials/cmd-executor#binding-the-cooldown-to-a-config-key) for the annotation rules and value ranges. As of v7.13.0, [`Duration` settings and `bareNumber`](/guide/essentials/config-file#durations) work here too, including in these bindings.

`connect` validates bindings using the same declaration and range rules as for modules. The minimum `api-version` check applies only to modules. An invalid binding declaration reports `ULTI-5000`; an out-of-range bound value reports `ULTI-5004`. Either refuses the connection and rolls back its registrations. As of v7.3.0, binding validation runs before the framework writes any missing defaults or refreshes comments. A binding refusal leaves existing configuration bytes unchanged and missing files absent. Fix the declaration or value and connect again.

If a managed component calls `save()` on the plugin's own typed configuration during `connect` (for example, in `@PostConstruct`), the change joins the startup batch and reaches disk only if binding validation passes. Once `connect` returns successfully, `save()` writes immediately as before.

`/ul reload`, `/ul reload <name>` and `UltiToolsAPI.reload(this)` apply valid changes. A rescheduled task keeps its place in the schedule: UltiTools cancels the old trigger before scheduling its replacement on the plugin's scheduler. New cooldown values apply to future invocations without resetting cooldowns already in progress. A rejected update keeps the previous timing and is reported as a partial reload. Disconnect retires the scheduler, including its bound tasks.

As of v7.10.0, the same reload also applies [`enabledKey`](./scheduled-tasks#on-off-setting) on scheduled tasks and [`@EnabledBy`](./conditional-registration#enabled-by) on commands and on listeners the framework discovered. A listener that the plugin registers with Bukkit itself is not switched. UltiTools does not check the framework version for external plugins, and earlier releases ignore these settings; a plugin that uses them should require 7.10.0 or later itself.

## External plugin messages {#external-plugin-messages}

As of v7.0.0, bundle at least one `messages/<locale>.yml` directly under `messages/` in the plugin's own JAR, for example `messages/en.yml` or `messages/zh-CN.yml`. The filename stem must be recognized by the text engine as a locale; `messages/config.yml`, nested files and `.yaml` files do not enable a catalogue. As of v7.1.0 the same catalogue rules apply to the entry class's own output directory, including `target/classes/messages/` in Maven. UltiTools does not search other classpath roots. Use the same [catalogue format and language selection](/guide/essentials/messages) as a module. Choose `source-language` in `paper-plugin.yml` or, if there is no `paper-plugin.yml`, in `plugin.yml`; absent or invalid values use `en`. As of v7.10.1, `en` is also used if Paper accepts the descriptor but it contains an empty key (`'': value`) or an anchor that refers to itself. The connection succeeds, and a warning names the plugin and the mistake. In earlier versions, the connection failed. Correct the descriptor to use `source-language` again.

With a catalogue, the injected `Messages` is bound to your plugin's normalized name. For `MyExternalPlugin`, `messages.key("greet.welcome")` gives `myexternalplugin:greet.welcome`. The framework refuses a connection if that namespace belongs to UltiTools, a loaded module or another external catalogue; a module arriving later cannot take over an existing external catalogue. Without a recognized bundled catalogue, there is no plugin-owned catalogue or generated messages directory. The bean inherits the framework `Messages` instance, with no namespace guarantee. To render a framework key, use an explicit key, such as `MessageKey.of("ultitools", "ul.help")`.

A namespace conflict is refused before component scanning and does not create the plugin data folder. As of v7.13.0, `/ul list` shows the reason. On earlier versions, look under `Caused by` in Paper's console entry for the failed enable. For example, if a loaded module has the same name as the plugin, the cause includes:

`[ULTI-6001] External plugin 'MatchingProbe' cannot use message namespace 'matchingprobe': it is already used by module 'MatchingProbe'`

Catalogue preparation can also fail with a runtime exception, such as `InvalidPathException` for an invalid path or `SecurityException` when signature verification fails while reading a signed JAR. These errors do not necessarily have a catalogue-specific `ULTI-` code. Check the cause of the `connect` exception, and inspect the packaged JAR and its path.

Call `UltiToolsAPI.reloadMessages(this)` to reread the bundled files and overrides without reloading configuration. It can run on any thread, but performs synchronous file I/O under the text engine lock. Call it after `connect` returns successfully, not during bean initialization. Before connection, during registration or after disconnect, it throws `IllegalStateException` with `Plugin <name> is not connected to UltiTools`. A connected plugin without a bundled catalogue gets a no-op. Malformed override files warn in the console and are ignored; bundled text remains the fallback. As of v7.2.0, `/ul reload` and `/ul reload <name>` also refresh the overrides for the connected plugins they reload, after their typed configuration has reloaded successfully.

Do not retain a plugin-owned `Messages` view across disconnection. See [External plugin messages](/guide/essentials/messages#external-plugin-messages) for the lifetime of that view.

## Panel and UltiCloud

After connecting, an external plugin can register [panel responders and observe requests](/guide/advanced/panel-integration#external-plugins). As of v7.2.0, UltiTools advertises late responder registrations to UltiCloud without requiring `/ul reload`, and a `JavaPlugin` can [create player links and handle completions](/guide/advanced/panel-integration#external-plugin-player-links).

## Module-only features

| Feature | External plugin |
|---|---|
| Module lifecycle | No `@UltiToolsModule` lifecycle, `registerSelf()`, or module `onReload()` hook. Use `JavaPlugin` lifecycle methods. As of v7.10.0, beans can use `@OnReload`. |
| Module bootstrap | `connect` is an enable-time API, not an entry point to UltiTools' early bootstrap for module enchantments, tags and data packs. An external plugin does not get `ModuleBootstrapContext`, regardless of which descriptor it uses. |
| Module admission and updates | Module-level `api-version` and `/upm` do not apply. Install your JAR as a server plugin. |

## Command tests

The [UltiTools external-plugin example repository](https://github.com/UltiKits/UltiTools-External-Example) demonstrates the `JavaPlugin` integration. Choose an example revision that targets your framework version.

As of v7.1.0, the experimental test kit can load an ordinary `JavaPlugin` in-process with `@UltiToolsTest(externalPlugins = MyPlugin.class)`. After the plugin calls `UltiToolsAPI.connect(this)` in `onEnable()`, dispatch its registered annotated command through MockBukkit and check the mock player's reply.

Declare `com.ultikits:ultitools-testkit` in test scope and use UltiTools-API on the same major.minor line, such as the 7.15.0 dependency shown above. A 7.15 kit cannot be paired with a 7.14.x framework dependency. The annotation is `com.ultikits.ultitools.testkit.UltiToolsTest`. Add this test dependency inside your existing `<dependencies>` element:

```xml
<dependency>
    <groupId>com.ultikits</groupId>
    <artifactId>ultitools-testkit</artifactId>
    <version>7.15.0</version>
    <scope>test</scope>
</dependency>
```

The kit requires `depend: [UltiTools]` in `plugin.yml`, or the required `paper-plugin.yml` server dependency shown above (`load: BEFORE` with classpath access). It does not accept `softdepend`. The main class must be non-final, have a public no-argument constructor and connect during enable.

As of v7.1.0, when a plugin is loaded from a compiled class directory, UltiTools loads bundled messages and discovers `@Table` entities in the entry class's package and subpackages. An entry class in the unnamed package scans the whole directory. Other classpath roots are not searched. For an entity in a sibling package in the same output directory, `ULTI-3010` names the entity and the scanned package: move it under the entry package or pass it explicitly to `UltiToolsAPI.connect(this, MyEntity.class)`. On Paper, the scan covers the plugin's entire JAR. Under the kit's MockBukkit class loader, `JavaPlugin.getPlugin(MyPlugin.class)` cannot look up the plugin. In a plugin service, use constructor injection with `JavaPlugin` or your own plugin main class instead. See [Testing modules and plugins](./testing) for test examples and dependency setup.

Without the kit, or to test a handler on its own, call command handlers and completion providers directly, or use reflection to check the declared mappings, aliases and permissions. Direct calls bypass framework dispatch and cannot verify argument binding or permission checks.

On Paper, verify that the commands and aliases register, that players with and without permission see the expected commands and suggestions, and that dispatch and syntax-error feedback work through the actual command tree.

If you do not use the kit and your tests depend directly on `org.mockbukkit.mockbukkit:mockbukkit-v26.3:4.123.0` and fail during registry initialization, check the fixture `registries/registry_key_class_relation.json`. That version lacks the `minecraft:timeline` and `minecraft:world_clock` mappings needed by Paper 26.3. The framework's matching fixture lives in `src/test/resources/registries/registry_key_class_relation.json` in [UltiTools-Reborn](https://github.com/UltiKits/UltiTools-Reborn). Keep it under `src/test/resources`, not in your plugin JAR.

As of v7.1.0, the test kit includes `registries/registry_key_class_relation.json` for its pinned MockBukkit and Paper versions. Kit users do not need to copy the registry patch. Declare the test kit before any direct MockBukkit dependency in Maven, or remove that direct dependency and use the version the kit brings.
